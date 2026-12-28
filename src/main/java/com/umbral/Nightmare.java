package com.umbral;

import net.minecraft.server.level.ServerPlayer;

/** Long events that play out on one player's screen. */
public final class Nightmare {
    public static final Net.Fx[] LONG = {Net.Fx.DROWN, Net.Fx.BLEED, Net.Fx.WARP, Net.Fx.WATCHERS, Net.Fx.DRAG};

    public static void start(ServerPlayer p, Net.Fx fx) {
        Net.send(p, fx, fx == Net.Fx.DRAG ? 100 : 560);
        Sounds.only(p, UmbralMod.NIGHTMARE.get(), p.blockPosition(), 1.5f, 1f);
    }

    public static void random(ServerPlayer p) {
        start(p, LONG[p.getRandom().nextInt(LONG.length)]);
    }
}
