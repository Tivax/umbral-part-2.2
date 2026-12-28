package com.umbral;

import net.minecraftforge.common.ForgeConfigSpec;

/** Kept apart from the client classes so a dedicated server can load it. */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue FLASHING;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        FLASHING = b.comment("Flashes and static. Turn off if you are sensitive to flashing light.")
                .define("flashing", true);
        SPEC = b.build();
    }
}
