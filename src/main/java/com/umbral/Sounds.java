package com.umbral;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

public final class Sounds {
    /** Plays a sound that only this player can hear. */
    public static void only(ServerPlayer p, SoundEvent sound, BlockPos at, float volume, float pitch) {
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                SoundSource.HOSTILE, at.getX() + 0.5, at.getY(), at.getZ() + 0.5,
                volume, pitch, p.getRandom().nextLong()));
    }
}
