package com.umbral;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

public final class Scary {
    public static final Style STYLE = Style.EMPTY
            .withFont(new ResourceLocation(UmbralMod.ID, "scary")).withColor(ChatFormatting.DARK_RED);

    private static final String[] LINES = {
            "I SEE YOU", "DONT TURN AROUND", "IT IS BEHIND YOU", "WHY DID YOU STOP",
            "YOUR FRIEND IS NOT YOUR FRIEND", "THE CANDLES WILL NOT SAVE YOU", "I REMEMBER YOUR VOICE",
            "LET ME IN", "RUN", "YOU LOOK SO WARM"};

    public static MutableComponent text(String s) {
        return Component.literal(s).withStyle(STYLE);
    }

    public static String line(RandomSource r) {
        return LINES[r.nextInt(LINES.length)];
    }

    /** A spoken line from somewhere out of sight, heard by one player. */
    public static void voice(ServerPlayer p) {
        var back = p.position().subtract(p.getViewVector(1f).scale(8));
        Sounds.only(p, UmbralMod.VOICE.get(), net.minecraft.core.BlockPos.containing(back), 1.2f, 1f);
    }

    /** A private chat message, sometimes faking a join or a friend. */
    public static void chat(ServerPlayer p, int stage) {
        RandomSource r = p.getRandom();
        if (stage >= 2 && r.nextInt(4) == 0) {
            p.sendSystemMessage(Component.literal(p.getGameProfile().getName() + " joined the game")
                    .withStyle(ChatFormatting.YELLOW));
        } else if (stage >= 3 && r.nextInt(3) == 0) {
            p.level().players().stream().filter(o -> o != p).findAny().ifPresent(o -> p.sendSystemMessage(
                    Component.literal("<" + o.getGameProfile().getName() + "> come here, please")));
        } else {
            p.sendSystemMessage(text(line(r)));
        }
    }
}
