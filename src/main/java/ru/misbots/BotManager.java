package ru.misbots;

import com.mojang.authlib.GameProfile;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.node.NodeType;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class BotManager {
    private final MisBots plugin;
    private final Map<String, Bot> bots = new LinkedHashMap<>();
    private final File dataFile;
    private YamlConfiguration data;
    private LuckPerms lp;

    public BotManager(MisBots plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "data.yml");
        this.data = YamlConfiguration.loadConfiguration(dataFile);
        if (Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            var reg = Bukkit.getServicesManager().getRegistration(LuckPerms.class);
            if (reg != null) lp = reg.getProvider();
        }
    }

    public Collection<Bot> all() { return bots.values(); }
    public Bot get(String name) { return bots.get(name.toLowerCase()); }
    public int count() { return bots.size(); }

    public boolean spawn(String name, String group) {
        if (bots.containsKey(name.toLowerCase()) || Bukkit.getPlayerExact(name) != null) return false;
        World w = Bukkit.getWorld(plugin.getConfig().getString("world", "world"));
        if (w == null) w = Bukkit.getWorlds().get(0);
        UUID id = UUID.nameUUIDFromBytes(("MisBot:" + name).getBytes());
        GameProfile profile = new GameProfile(id, name);
        Bot bot = Bot.create(((CraftServer) Bukkit.getServer()).getServer(), ((CraftWorld) w).getHandle(), profile, w.getSpawnLocation());
        bots.put(name.toLowerCase(), bot);
        var cfg = plugin.getConfig();
        bot.walking = cfg.getBoolean("walk.enabled", true);
        bot.sprint = ThreadLocalRandom.current().nextDouble() < cfg.getDouble("walk.sprint-chance", 0.3);
        if (group != null && lp != null) {
            lp.getUserManager().modifyUser(id, u -> {
                u.data().clear(NodeType.INHERITANCE::matches);
                u.data().add(InheritanceNode.builder(group).build());
            });
        }
        loadInventory(bot);
        return true;
    }

    public void spawnRandom(int n) {
        var cfg = plugin.getConfig();
        List<String> names = new ArrayList<>(cfg.getStringList("names"));
        List<String> groups = cfg.getStringList("groups");
        Collections.shuffle(names);
        for (String nm : names) {
            if (n <= 0) break;
            String g = groups.isEmpty() ? null : groups.get(ThreadLocalRandom.current().nextInt(groups.size()));
            if (spawn(nm, g)) n--;
        }
    }

    public boolean remove(String name) {
        Bot b = bots.remove(name.toLowerCase());
        if (b == null) return false;
        saveInventory(b);
        ((CraftServer) Bukkit.getServer()).getServer().getPlayerList().remove(b);
        return true;
    }

    public void removeAll() { for (String n : new ArrayList<>(bots.keySet())) remove(n); }

    /** Подогнать число ботов к count (расписание). */
    public void setTarget(int target) {
        while (bots.size() > target) remove(new ArrayList<>(bots.keySet()).get(ThreadLocalRandom.current().nextInt(bots.size())));
        if (bots.size() < target) spawnRandom(target - bots.size());
    }

    public void saveInventory(Bot b) {
        Player p = b.getBukkitEntity();
        data.set("inv." + p.getName().toLowerCase(), Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(p.getInventory().getContents())));
        try { data.save(dataFile); } catch (Exception e) { plugin.getLogger().warning("data.yml: " + e.getMessage()); }
    }

    private void loadInventory(Bot b) {
        Player p = b.getBukkitEntity();
        String s = data.getString("inv." + p.getName().toLowerCase());
        if (s != null) p.getInventory().setContents(ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(s)));
    }

    public void saveAllInventories() { for (Bot b : bots.values()) saveInventory(b); }

    public void say(Bot b, String msg) {
        Bukkit.getScheduler().runTask(plugin, () -> b.getBukkitEntity().chat(msg));
    }
}
