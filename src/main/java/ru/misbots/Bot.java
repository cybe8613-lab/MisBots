package ru.misbots;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import org.bukkit.Location;

import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.util.Optional;

public class Bot extends ServerPlayer {
    public boolean walking, sprint;
    private int turnTimer;

    private Bot(MinecraftServer s, ServerLevel l, GameProfile p) {
        super(s, l, p, ClientInformation.createDefault());
    }

    public static Bot create(MinecraftServer server, ServerLevel level, GameProfile profile, Location loc) {
        Bot bot = new Bot(server, level, profile);
        Connection conn = fakeConnection();
        server.getPlayerList().placeNewPlayer(conn, bot, CommonListenerCookie.createInitial(profile, false));
        bot.getBukkitEntity().teleport(loc);
        return bot;
    }

    @Override
    public void tick() {
        super.tick();
        doTick();
        if (!walking) { zza = 0; xxa = 0; setSprinting(false); return; }
        if (--turnTimer <= 0) {
            float yaw = getYRot() + (random.nextFloat() - 0.5f) * 140f;
            setYRot(yaw); setYHeadRot(yaw);
            turnTimer = 40 + random.nextInt(100);
        }
        zza = 1.0f;
        setSprinting(sprint);
        setJumping(horizontalCollision && onGround());
    }

    /**
     * Соединение-пустышка. В 1.21.11 Connection - интерфейс, поэтому делаем прокси:
     * пакеты никуда не уходят, остальные методы возвращают безопасные значения по умолчанию.
     */
    private static Connection fakeConnection() {
        EmbeddedChannel channel = new EmbeddedChannel();
        InetSocketAddress addr = new InetSocketAddress("127.0.0.1", 25565);
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[]{Connection.class}, (proxy, m, args) -> {
            String n = m.getName();
            Class<?> r = m.getReturnType();
            if (m.getDeclaringClass() == Object.class) {
                if (n.equals("hashCode")) return System.identityHashCode(proxy);
                if (n.equals("equals")) return proxy == args[0];
                return "MisBotsFakeConnection";
            }
            if (n.equals("isConnected")) return true;
            if (r == void.class) return null;
            if (r == boolean.class) return false;
            if (r == int.class) return 0;
            if (r == long.class) return 0L;
            if (r == float.class) return 0f;
            if (r == double.class) return 0d;
            if (r == short.class) return (short) 0;
            if (r == byte.class) return (byte) 0;
            if (r == char.class) return (char) 0;
            if (r != Object.class && r.isInstance(channel)) return channel;
            if (r != Object.class && r.isAssignableFrom(InetSocketAddress.class)) return addr;
            if (r == Optional.class) return Optional.empty();
            return null;
        });
    }
                                                                                                                         }
