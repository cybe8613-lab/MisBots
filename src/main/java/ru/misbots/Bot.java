package ru.misbots;

import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import org.bukkit.Location;

public class Bot extends ServerPlayer {
    public boolean walking, sprint;
    private int turnTimer;

    private Bot(MinecraftServer s, ServerLevel l, GameProfile p) {
        super(s, l, p, ClientInformation.createDefault());
    }

    public static Bot create(MinecraftServer server, ServerLevel level, GameProfile profile, Location loc) {
        Bot bot = new Bot(server, level, profile);
        FakeConnection conn = new FakeConnection();
        new EmbeddedChannel(conn);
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

    /** Соединение-пустышка: пакеты никуда не уходят. */
    static class FakeConnection extends Connection {
        FakeConnection() { super(PacketFlow.SERVERBOUND); }
        @Override public void send(Packet<?> p) {}
        @Override public void send(Packet<?> p, ChannelFutureListener l) {}
        @Override public void send(Packet<?> p, ChannelFutureListener l, boolean flush) {}
        @Override public boolean isConnected() { return true; }
        @Override public void setReadOnly() {}
        @Override public void handleDisconnection() {}
    }
          }
