package com.umbral.client;

import com.umbral.ClientConfig;
import com.umbral.UmbralMod;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = UmbralMod.ID, value = Dist.CLIENT)
public class ClientEvents {
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END && !Minecraft.getInstance().isPaused()) ClientFx.tick();
    }

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles e) {
        if (ClientFx.shake <= 0 && ClientFx.chase <= 0) return;
        e.setPitch(e.getPitch() + ClientFx.jitter(3f));
        e.setYaw(e.getYaw() + ClientFx.jitter(3f));
        e.setRoll(e.getRoll() + ClientFx.jitter(5f));
    }

    /** The view squeezes in on each heartbeat, and tilts while something watches. */
    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (ClientFx.pulse > 0) e.setFOV(e.getFOV() - Math.sin(ClientFx.pulse * 0.6) * 7);
        if (ClientFx.warp > 0) e.setFOV(e.getFOV() + Math.sin(ClientFx.warp * 0.07) * 22 * ease(ClientFx.warp));
        if (ClientFx.drown > 0) e.setFOV(e.getFOV() - 20 * ease(ClientFx.drown));
    }

    @SubscribeEvent
    public static void lean(ViewportEvent.ComputeCameraAngles e) {
        if (ClientFx.peek > 0) e.setRoll(e.getRoll() + Math.min(ClientFx.peek, 40) * 0.12f);
        if (ClientFx.warp > 0) {
            e.setRoll(e.getRoll() + (float) Math.sin(ClientFx.warp * 0.045) * 25f * ease(ClientFx.warp));
        }
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor e) {
        float keep = 1f - ClientFx.stage * 0.2f;
        e.setRed(e.getRed() * Math.max(keep, 0.2f) + ClientFx.stage * 0.02f);
        e.setGreen(e.getGreen() * keep);
        e.setBlue(e.getBlue() * keep);
    }

    /** 0 to 1, fading a long event out over its last two seconds. */
    private static float ease(int left) {
        return Math.min(1f, left / 40f);
    }

    /** No Minecraft music, so every sound lands. */
    @SubscribeEvent
    public static void music(PlaySoundEvent e) {
        if (e.getSound() != null && e.getSound().getSource() == SoundSource.MUSIC) e.setSound(null);
    }

    /** Screens such as the death screen cover the HUD, so draw the jumpscare over them. */
    @SubscribeEvent
    public static void overScreen(ScreenEvent.Render.Post e) {
        if (ClientFx.scare <= 0) return;
        var g = e.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0, 0, 500);
        ClientFx.jumpscare(g, e.getPartialTick(), e.getScreen().width, e.getScreen().height,
                ClientConfig.FLASHING.get());
        g.pose().popPose();
    }

    @SubscribeEvent
    public static void leave(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientFx.reset();
    }

    @SubscribeEvent
    public static void commands(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("umbralflash").executes(c -> {
            boolean on = !ClientConfig.FLASHING.get();
            ClientConfig.FLASHING.set(on);
            ClientConfig.FLASHING.save();
            c.getSource().sendSuccess(() -> Component.literal("Umbral flashing " + (on ? "on" : "off")), false);
            return 1;
        }));
    }
}
