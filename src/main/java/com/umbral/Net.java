package com.umbral;

import com.umbral.client.ClientFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    public enum Fx { SHAKE, TEXT, JUMPSCARE, BLINK, PEEK, HANDS, TEAR, PULSE, STAGE, CHASE, DRAG, DROWN, BLEED, WARP, WATCHERS }

    /** ticks = duration; for STAGE it holds the corruption stage. */
    public record Packet(Fx fx, int ticks, String text) {
        void write(FriendlyByteBuf b) {
            b.writeEnum(fx);
            b.writeVarInt(ticks);
            b.writeUtf(text);
        }

        static Packet read(FriendlyByteBuf b) {
            return new Packet(b.readEnum(Fx.class), b.readVarInt(), b.readUtf());
        }
    }

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(UmbralMod.ID, "main"), () -> "4", "4"::equals, "4"::equals);

    public static void register() {
        CHANNEL.registerMessage(0, Packet.class, Packet::write, Packet::read, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientFx.handle(msg)));
            ctx.get().setPacketHandled(true);
        });
    }

    public static void send(ServerPlayer p, Fx fx, int ticks, String text) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Packet(fx, ticks, text));
    }

    public static void send(ServerPlayer p, Fx fx, int ticks) {
        send(p, fx, ticks, "");
    }
}
