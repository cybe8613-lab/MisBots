package ru.misbots;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class MisBots extends JavaPlugin implements Listener, TabExecutor {
    private BotManager manager;
    private String lastScheduleKey = "";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        manager = new BotManager(this);
        Bukkit.getPluginManager().registerEvents(this, this);
        getCommand("misbots").setExecutor(this);
        getCommand("misbots").setTabCompleter(this);

        // старт сервера: боты заходят после загрузки миров
        Bukkit.getScheduler().runTaskLater(this, () -> manager.spawnRandom(getConfig().getInt("startup-count", 0)), 100L);

        // расписание, раз в 20 сек
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            String now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
            if (now.equals(lastScheduleKey)) return;
            for (Map<?, ?> e : getConfig().getMapList("schedule")) {
                if (now.equals(String.valueOf(e.get("time")))) {
                    lastScheduleKey = now;
                    manager.setTarget(Integer.parseInt(String.valueOf(e.get("count"))));
                }
            }
        }, 200L, 400L);

        // случайные сообщения в чат
        scheduleRandomChat();
        // автосохранение инвентарей
        Bukkit.getScheduler().runTaskTimer(this, manager::saveAllInventories, 6000L, 6000L);
    }

    @Override
    public void onDisable() { manager.saveAllInventories(); manager.removeAll(); }

    private void scheduleRandomChat() {
        var c = getConfig().getConfigurationSection("chat.random");
        if (c == null || !c.getBoolean("enabled")) return;
        int min = c.getInt("interval-min", 60), max = Math.max(min + 1, c.getInt("interval-max", 240));
        long delay = (min + ThreadLocalRandom.current().nextInt(max - min)) * 20L;
        Bukkit.getScheduler().runTaskLater(this, () -> {
            List<String> msgs = c.getStringList("messages");
            if (!manager.all().isEmpty() && !msgs.isEmpty()) {
                List<Bot> l = new ArrayList<>(manager.all());
                manager.say(l.get(ThreadLocalRandom.current().nextInt(l.size())), msgs.get(ThreadLocalRandom.current().nextInt(msgs.size())));
            }
            scheduleRandomChat();
        }, delay);
    }

    @EventHandler
    public void onChat(AsyncChatEvent e) {
        if (manager.get(e.getPlayer().getName()) != null) return; // не реагируем на ботов
        String msg = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();
        // Личное обращение к боту: "!ник текст"
        if (msg.startsWith("!")) {
            String[] parts = msg.substring(1).split("\\s+", 2);
            Bot target = manager.get(parts[0]);
            if (target != null) {
                String text = parts.length > 1 ? parts[1].toLowerCase() : "";
                var rnd = ThreadLocalRandom.current();
                String reply = null;
                for (Map<?, ?> d : getConfig().getMapList("bot-dialogs")) {
                    if (text.contains(String.valueOf(d.get("match")).toLowerCase())) {
                        List<?> rs = (List<?>) d.get("replies");
                        if (rs != null && !rs.isEmpty()) reply = String.valueOf(rs.get(rnd.nextInt(rs.size())));
                        break;
                    }
                }
                if (reply == null) {
                    List<String> def = getConfig().getStringList("bot-default-replies");
                    if (def.isEmpty()) return;
                    reply = def.get(rnd.nextInt(def.size()));
                }
                final String r = reply.replace("%player%", e.getPlayer().getName());
                int dmin = getConfig().getInt("chat.reply-delay-min", 1), dmax = Math.max(dmin + 1, getConfig().getInt("chat.reply-delay-max", 4));
                long d = (dmin + rnd.nextInt(dmax - dmin)) * 20L + rnd.nextInt(20);
                Bukkit.getScheduler().runTaskLater(this, () -> manager.say(target, r), d);
                return;
            }
        }
        ConfigurationSection tr = getConfig().getConfigurationSection("chat.triggers");
        if (tr == null) return;
        for (String key : tr.getKeys(false)) {
            if (!msg.toLowerCase().startsWith(key.toLowerCase())) continue;
            boolean all = msg.substring(key.length()).trim().equalsIgnoreCase("all");
            List<String> replies = tr.getStringList(key + ".replies");
            if (replies.isEmpty()) return;
            List<Bot> l = new ArrayList<>(manager.all());
            if (l.isEmpty()) return;
            if (!all) l = List.of(l.get(ThreadLocalRandom.current().nextInt(l.size())));
            int dmin = getConfig().getInt("chat.reply-delay-min", 1), dmax = Math.max(dmin + 1, getConfig().getInt("chat.reply-delay-max", 4));
            for (Bot b : l) {
                String r = replies.get(ThreadLocalRandom.current().nextInt(replies.size())).replace("%player%", e.getPlayer().getName());
                long d = (dmin + ThreadLocalRandom.current().nextInt(dmax - dmin)) * 20L + ThreadLocalRandom.current().nextInt(20);
                Bukkit.getScheduler().runTaskLater(this, () -> manager.say(b, r), d);
            }
            return;
        }
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (a.length == 0) { s.sendMessage("/misbots spawn <ник|кол-во> [группа] | remove <ник|all> | list | walk <ник> <on|off> | sprint <ник> <on|off> | say <ник> <текст> | inv <ник> | reload"); return true; }
        switch (a[0].toLowerCase()) {
            case "spawn" -> {
                if (a.length < 2) return false;
                if (a[1].matches("\\d+")) { manager.spawnRandom(Integer.parseInt(a[1])); s.sendMessage("Ок, ботов: " + manager.count()); }
                else s.sendMessage(manager.spawn(a[1], a.length > 2 ? a[2] : null) ? "Бот создан" : "Ник занят");
            }
            case "remove" -> {
                if (a.length < 2) return false;
                if (a[1].equalsIgnoreCase("all")) manager.removeAll(); else if (!manager.remove(a[1])) s.sendMessage("Нет такого бота");
            }
            case "list" -> s.sendMessage("Боты (" + manager.count() + "): " + String.join(", ", manager.all().stream().map(b -> b.getBukkitEntity().getName()).toList()));
            case "walk", "sprint" -> {
                if (a.length < 3) return false;
                Bot b = manager.get(a[1]);
                if (b == null) { s.sendMessage("Нет такого бота"); return true; }
                boolean on = a[2].equalsIgnoreCase("on");
                if (a[0].equalsIgnoreCase("walk")) b.walking = on; else b.sprint = on;
            }
            case "say" -> {
                if (a.length < 3) return false;
                Bot b = manager.get(a[1]);
                if (b != null) manager.say(b, String.join(" ", Arrays.copyOfRange(a, 2, a.length)));
            }
            case "inv" -> {
                if (!(s instanceof Player p) || a.length < 2) return false;
                Bot b = manager.get(a[1]);
                if (b == null) { s.sendMessage("Нет такого бота"); return true; }
                p.openInventory(b.getBukkitEntity().getInventory()); // GUI: правка инвентаря бота вживую
            }
            case "reload" -> { reloadConfig(); s.sendMessage("Конфиг перезагружен"); }
            default -> { return false; }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        if (a.length == 1) return List.of("spawn", "remove", "list", "walk", "sprint", "say", "inv", "reload");
        if (a.length == 2 && !a[0].equalsIgnoreCase("spawn") && !a[0].equalsIgnoreCase("reload")) {
            List<String> r = new ArrayList<>(manager.all().stream().map(b -> b.getBukkitEntity().getName()).toList());
            if (a[0].equalsIgnoreCase("remove")) r.add("all");
            return r;
        }
        return List.of();
    }
}
