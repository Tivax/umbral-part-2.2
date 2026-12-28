package com.umbral.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.umbral.ClientConfig;
import com.umbral.Net;
import com.umbral.Scary;
import com.umbral.UmbralMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/** Screen effects. Everything here stays inside the game. */
public final class ClientFx {
    private static final ResourceLocation[] FACE = fx("shadowface"), GRAB = fx("grab");
    private static final ResourceLocation FIGURE =
            new ResourceLocation(UmbralMod.ID, "textures/entity/shadow0.png");
    private static final ResourceLocation HAND = fx("hand"), WHITE = fx("white");
    private static final int SCARE_TICKS = 70, BLINK_TICKS = 30, HAND_TICKS = 100;

    private static final RandomSource R = RandomSource.create();
    static int shake, text, scare, blink, peek, hands, tear, pulse, stage;
    static int chase, drag, drown, bleed, warp, watchers;
    private static String message = "";
    private static long seed;

    private static ResourceLocation fx(String name) {
        return new ResourceLocation(UmbralMod.ID, "textures/fx/" + name + ".png");
    }

    public static void handle(Net.Packet p) {
        switch (p.fx()) {
            case SHAKE -> shake = p.ticks();
            case JUMPSCARE -> { reset(); scare = SCARE_TICKS; }
            case CHASE -> chase = p.ticks();
            case DRAG -> drag = p.ticks();
            case DROWN -> drown = p.ticks();
            case BLEED -> { bleed = p.ticks(); seed = R.nextLong(); }
            case WARP -> warp = p.ticks();
            case WATCHERS -> watchers = p.ticks();
            case BLINK -> blink = BLINK_TICKS;
            case PEEK -> { peek = p.ticks(); seed = R.nextLong(); }
            case HANDS -> { hands = HAND_TICKS; seed = R.nextLong(); }
            case TEAR -> tear = p.ticks();
            case PULSE -> pulse = p.ticks();
            case STAGE -> stage = p.ticks();
            case TEXT -> {
                message = p.text();
                text = p.ticks();
            }
        }
    }

    static void tick() {
        if (shake > 0) shake--;
        if (text > 0) text--;
        if (scare > 0) scare--;
        if (blink > 0) blink--;
        if (peek > 0) peek--;
        if (chase > 0) chase--;
        if (drown > 0) drown--;
        if (bleed > 0) bleed--;
        if (warp > 0) warp--;
        if (watchers > 0) watchers--;
        var player = Minecraft.getInstance().player;
        if (drag > 0) {
            drag--;
            // Something turns your head
            if (player != null) player.turn(9, Math.sin(drag * 0.1) * 3);
        }
        if (hands > 0) hands--;
        if (tear > 0) tear--;
        if (pulse > 0) pulse--;
    }

    static void reset() {
        shake = text = scare = blink = peek = hands = tear = pulse = stage = 0;
        chase = drag = drown = bleed = warp = watchers = 0;
    }

    static float jitter(float size) {
        return (R.nextFloat() - 0.5f) * size;
    }

    static void render(GuiGraphics g, float partial, int w, int h) {
        boolean flashing = ClientConfig.FLASHING.get();
        if (hands > 0) {
            // Handprints appear one after another, then fade
            RandomSource r = RandomSource.create(seed);
            for (int i = 0; i < 3; i++) {
                if (HAND_TICKS - hands < i * 12) break;
                int size = h / 3;
                int x = r.nextBoolean() ? r.nextInt(w / 6 + 1) : w - size - r.nextInt(w / 6 + 1);
                image(g, HAND, x, r.nextInt(h - size), size, size, 128, 128, Math.min(0.85f, hands / 40f));
            }
        }
        if (peek > 0) {
            // The shadow leans in from one side
            boolean left = (seed & 1) == 0;
            int size = h, x = left ? -size / 5 : w - size / 4;
            image(g, FIGURE, x, h / 8, size / 2, size, 128, 256, Math.min(0.95f, peek / 20f));
        }
        if (watchers > 0) {
            RandomSource r = RandomSource.create(watchers / 45);
            for (int i = 0; i < 4; i++) {
                int size = h / 3 + r.nextInt(h / 2);
                int x = r.nextBoolean() ? r.nextInt(w / 5 + 1) - size / 4 : w - size / 3 - r.nextInt(w / 5 + 1);
                image(g, FIGURE, x + (int) jitter(3), h - size, size / 2, size, 128, 256, Math.min(0.85f, watchers / 60f));
            }
        }
        if (drown > 0) {
            // The dark closes over you in slow waves
            float wave = (float) (0.5 + 0.5 * Math.sin(drown * 0.09));
            float ease = Math.min(1f, Math.min(drown / 40f, (560 - drown) / 40f));
            int alpha = (int) (Math.max(0, ease) * (90 + 150 * wave * wave));
            g.fill(0, 0, w, h, alpha << 24);
        }
        if (bleed > 0) {
            RandomSource r = RandomSource.create(seed);
            float age = 560 - bleed + partial;
            int alpha = (int) (Math.min(1f, bleed / 60f) * 220);
            for (int i = 0; i < 45; i++) {
                int x = r.nextInt(w), width = 2 + r.nextInt(7);
                int len = (int) Math.max(0, (age - r.nextInt(200)) * (0.3f + r.nextFloat()) * h / 400f);
                if (len == 0) continue;
                g.fill(x, 0, x + width, len, (alpha << 24) | 0x4A0003);
                g.fill(x - 1, len - 3, x + width + 1, len + 3, (alpha << 24) | 0x5E0004);
            }
        }
        if (tear > 0) {
            for (int i = 0; i < 9; i++) {
                int y = R.nextInt(h), height = 1 + R.nextInt(h / 18 + 1), shift = (int) jitter(w / 3f);
                g.fill(shift, y, w + shift, y + height, 0xF0000000);
                if (flashing && i < 3) invert(g, 0, y + height, w, 2 + R.nextInt(5));
            }
        }
        if (blink > 0) {
            // Eyelids shut, something is there in the dark, then they open
            float t = BLINK_TICKS - blink + partial;
            float closed = Math.max(0, Math.min(1, Math.min(t / 6f, (BLINK_TICKS - t) / 8f)));
            int lid = (int) (closed * h / 2) + (closed >= 1 ? 1 : 0);
            g.fill(0, 0, w, lid, 0xFF000000);
            g.fill(0, h - lid, w, h, 0xFF000000);
            if (t > 12 && t < 18) {
                image(g, FACE, w / 2 - h / 3, h / 2 - h / 3, h * 2 / 3, h * 2 / 3, 256, 256, 1f);
            }
        }
        if (chase > 0) {
            Component run = Component.literal("Run").withStyle(Scary.STYLE);
            var font = Minecraft.getInstance().font;
            g.pose().pushPose();
            g.pose().translate(w / 2f + jitter(9), h / 3f + jitter(9), 0);
            g.pose().scale(5, 5, 1);
            g.drawString(font, run, -font.width(run) / 2, -5, 0xFFC00000, true);
            g.pose().popPose();
        }
        if (scare > 0 && Minecraft.getInstance().screen == null) jumpscare(g, partial, w, h, flashing);
        if (text > 0) {
            Component c = Component.literal(message).withStyle(Scary.STYLE);
            var font = Minecraft.getInstance().font;
            int width = Math.max(1, font.width(c));
            float scale = Math.min(3f, w * 0.8f / width);
            g.pose().pushPose();
            g.pose().translate(w / 2f + jitter(3), h / 3f + jitter(3), 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, c, -width / 2, -5, 0xFFB00000, true);
            g.pose().popPose();
        }
    }

    /** Two hands seize the camera and drag it into the shadow's face. */
    static void jumpscare(GuiGraphics g, float partial, int w, int h, boolean flashing) {
        float t = SCARE_TICKS - scare + partial;
        g.fill(0, 0, w, h, 0xFF2A0306);
        float grab = Math.min(1f, t / 10f);
        float pull = Math.max(0f, Math.min(1f, (t - 14) / 40f));
        pull *= pull;
        float struggle = t < 10 ? 3 : h / 25f;

        int face = (int) (h * (0.55f + pull * 2.6f));
        int fx = w / 2 - face / 2 + (int) jitter(struggle);
        // Zoom towards the mouth
        int fy = (int) (h / 2 - face * (0.5f + pull * 0.17f) + jitter(struggle));
        image(g, FACE, fx, fy, face, face, 256, 256, 1f);

        int hand = (int) (h * 1.1f);
        int reach = (int) (-hand + grab * (hand * 0.8f));
        int hy = h / 2 - hand / 2 + (int) jitter(struggle);
        image(g, GRAB, reach, hy, hand, hand, 256, 256, 1f);
        // The right hand is the left one mirrored
        RenderSystem.enableBlend();
        g.blit(GRAB, w - reach - hand, hy, hand, hand, 256f, 0f, -256, 256, 256, 256);

        if (flashing && (int) t == 56) invert(g, 0, 0, w, h);
        if (t > 58) g.fill(0, 0, w, h, (int) Math.min(255, (t - 58) * 30) << 24);
    }

    private static void image(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h,
                              int texW, int texH, float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1f, 1f, 1f, alpha);
        g.blit(tex, x, y, w, h, 0f, 0f, texW, texH, texW, texH);
        g.setColor(1f, 1f, 1f, 1f);
    }

    /** Turns a strip of the screen into its negative. */
    private static void invert(GuiGraphics g, int x, int y, int w, int h) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ZERO);
        g.blit(WHITE, x, y, w, h, 0f, 0f, 4, 4, 4, 4);
        RenderSystem.defaultBlendFunc();
    }
}
