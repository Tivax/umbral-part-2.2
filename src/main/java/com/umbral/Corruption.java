package com.umbral;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

/** Days of server time, saved with the world. It only ever grows. */
public class Corruption extends SavedData {
    private long ticks;

    public static Corruption get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(tag -> {
            Corruption c = new Corruption();
            c.ticks = tag.getLong("ticks");
            return c;
        }, Corruption::new, "umbral_corruption");
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("ticks", ticks);
        return tag;
    }

    public int day() {
        return (int) (ticks / 24000) + 1;
    }

    /** 0 Unease, 1 Presence, 2 Rot, 3 Collapse, 4 Dominion */
    public int stage() {
        int d = day();
        return d >= 25 ? 4 : d >= 15 ? 3 : d >= 8 ? 2 : d >= 4 ? 1 : 0;
    }

    public void setDay(int day) {
        ticks = (day - 1) * 24000L;
        setDirty();
    }

    public void tick(MinecraftServer server) {
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        ticks++;
        setDirty();
        int stage = stage();
        ServerLevel over = server.overworld();
        long time = over.getDayTime();
        long inDay = time % 24000;
        // Longer nights, then near-permanent dark
        if (stage == 3 && inDay > 13000 && inDay < 23000 && ticks % 2 == 0) over.setDayTime(time - 1);
        if (stage == 4 && inDay > 1000 && inDay < 12000) over.setDayTime(time - inDay + 13000);

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ticks % 40 == 0) Net.send(p, Net.Fx.STAGE, stage);
            if (p.isCreative() || p.isSpectator()) continue;
            ServerLevel level = p.serverLevel();
            if (stage >= 2 && UmbralMod.BLOCK_DAMAGE.get() && ticks % 10 == 0) rot(level, p, stage);
            if (stage >= 3 && ticks % 100 == 0) {
                for (Monster m : level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(24),
                        m -> !(m instanceof UmbralEntity))) {
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
                    m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 0));
                }
            }
            // Roughly once every few minutes, more often as it grows
            if (ticks % 20 == 0 && p.getRandom().nextInt(420 - stage * 60) == 0) ambient(p, stage);
        }
    }

    private void ambient(ServerPlayer p, int stage) {
        RandomSource r = p.getRandom();
        BlockPos near = p.blockPosition().offset(r.nextInt(13) - 6, 0, r.nextInt(13) - 6);
        int roll = r.nextInt(100);
        if (roll < 30) Sounds.only(p, UmbralMod.WHISPER.get(), near, 0.8f, 0.8f + r.nextFloat() * 0.3f);
        else if (roll < 45) Sounds.only(p, UmbralMod.DRONE.get(), p.blockPosition(), 0.6f, 1f);
        else if (roll < 65) Scary.voice(p);
        else if (roll < 75) Nightmare.random(p);
        else if (stage == 0) return;
        else if (roll < 80) Net.send(p, Net.Fx.PEEK, 45);
        else if (roll < 86) Net.send(p, Net.Fx.BLINK, 30);
        else if (roll < 92) Net.send(p, Net.Fx.HANDS, 100);
        else if (roll < 96) Net.send(p, Net.Fx.TEAR, 6);
        else if (roll < 98) Net.send(p, Net.Fx.TEXT, 30, Scary.line(r));
        else Scary.chat(p, stage);
    }

    private void rot(ServerLevel level, ServerPlayer p, int stage) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < stage * 8; i++) {
            BlockPos column = p.blockPosition().offset(r.nextInt(49) - 24, 0, r.nextInt(49) - 24);
            if (!level.isLoaded(column)) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, column).below();
            BlockState s = level.getBlockState(top);
            if (s.is(Blocks.GRASS_BLOCK)) {
                level.setBlockAndUpdate(top, Blocks.COARSE_DIRT.defaultBlockState());
            } else if (s.getBlock() instanceof CropBlock || s.getBlock() instanceof FlowerBlock
                    || s.is(Blocks.GRASS) || s.is(Blocks.TALL_GRASS)
                    || (s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT))) {
                level.removeBlock(top, false);
            }
        }
    }
}
