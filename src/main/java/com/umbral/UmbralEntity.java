package com.umbral;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class UmbralEntity extends Monster {
    private static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(UmbralMod.ID, "shadow"));

    private UmbralState state = UmbralState.WATCHING;
    private ServerPlayer target;
    private int life;

    public UmbralEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setMaxUpStep(1.5f);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.FOLLOW_RANGE, 96);
    }

    public void begin(UmbralState newState, ServerPlayer player) {
        state = newState;
        target = player;
        setInvisible(newState == UmbralState.HAUNTING);
        life = switch (newState) {
            case WATCHING -> 600;
            case STALKING -> 900;
            case HAUNTING -> 500;
            case HUNTING -> 700;
        };
        if (newState == UmbralState.HUNTING) {
            Sounds.only(player, UmbralMod.SCREECH.get(), blockPosition(), 3f, 1f);
            Sounds.only(player, UmbralMod.CHASE.get(), blockPosition(), 3f, 1f);
            Net.send(player, Net.Fx.CHASE, 30);
        }
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    public boolean onClimbable() {
        return state == UmbralState.HUNTING && horizontalCollision;
    }

    @Override
    protected void customServerAiStep() {
        if (target == null || !target.isAlive() || target.isSpectator() || target.isCreative()
                || target.hasDisconnected() || target.level() != level() || --life <= 0) {
            discard();
            return;
        }
        getLookControl().setLookAt(target, 60f, 60f);
        double dist = distanceTo(target);
        switch (state) {
            case WATCHING -> {
                getNavigation().stop();
                if (dist < 24) {
                    Net.send(target, Net.Fx.BLINK, 30);
                    discard();
                } else if (isSeenBy(target) && life % 30 == 0) {
                    Net.send(target, Net.Fx.TEAR, 4);
                    discard();
                }
            }
            case STALKING -> stalk(dist);
            case HAUNTING -> haunt();
            case HUNTING -> hunt(dist);
        }
    }

    private boolean isSeenBy(ServerPlayer p) {
        Vec3 to = getEyePosition().subtract(p.getEyePosition()).normalize();
        return p.getViewVector(1f).dot(to) > 0.95 && p.hasLineOfSight(this);
    }

    private void stalk(double dist) {
        boolean seen = isSeenBy(target);
        if (seen && dist < 30) {
            Net.send(target, Net.Fx.PEEK, 30);
            discard();
            return;
        }
        // Freezes while watched, creeps closer when not
        if (seen || dist < 24) getNavigation().stop();
        else if (tickCount % 10 == 0) getNavigation().moveTo(target, 0.8);

        if (tickCount % 60 == 0 && target.getDeltaMovement().horizontalDistanceSqr() > 0.001) {
            BlockPos behind = BlockPos.containing(target.position().subtract(target.getViewVector(1f).scale(4)));
            Sounds.only(target, SoundEvents.STONE_STEP, behind, 0.8f, 0.8f);
        }
        if (tickCount % 100 == 0) meddle();
    }

    /** Puts out a nearby torch or opens a door. */
    private void meddle() {
        for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-3, -1, -3), blockPosition().offset(3, 2, 3))) {
            BlockState s = level().getBlockState(pos);
            if (s.getBlock() instanceof TorchBlock && UmbralMod.BLOCK_DAMAGE.get()) {
                level().destroyBlock(pos, true);
                return;
            }
            if (s.getBlock() instanceof DoorBlock door && !door.isOpen(s)) {
                door.setOpen(this, level(), s, pos, true);
                return;
            }
        }
    }

    private void haunt() {
        if (life == 440 && random.nextBoolean()) Nightmare.random(target);
        if (life % 160 != 0) return;
        BlockPos near = target.blockPosition().offset(random.nextInt(17) - 8, 0, random.nextInt(17) - 8);
        switch (random.nextInt(6)) {
            case 0 -> Scary.voice(target);
            case 1 -> Sounds.only(target, SoundEvents.WOODEN_DOOR_OPEN, near, 0.8f, 0.7f);
            case 2 -> Sounds.only(target, UmbralMod.WHISPER.get(), near, 1f, 1f);
            case 3 -> Net.send(target, Net.Fx.PEEK, 45);
            case 4 -> Net.send(target, Net.Fx.HANDS, 100);
            default -> target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
        }
    }

    /** Blocks per tick: 10 blocks a second. */
    private static final double HUNT_SPEED = 0.5;

    private void hunt(double dist) {
        if (tickCount % 5 == 0) getNavigation().moveTo(target, 1.5);
        // Shake and "Run" for as long as the chase lasts
        if (tickCount % 10 == 0) Net.send(target, Net.Fx.CHASE, 20);
        if (tickCount % 80 == 0) Sounds.only(target, UmbralMod.CHASE.get(), target.blockPosition(), 2f, 1f);
        Vec3 goal = null;
        if (hasLineOfSight(target)) {
            goal = target.position();
        } else if (getNavigation().getPath() != null && !getNavigation().getPath().isDone()) {
            goal = Vec3.atBottomCenterOf(getNavigation().getPath().getNextNodePos());
        }
        if (goal != null && dist > 1.5) {
            Vec3 to = goal.subtract(position());
            double flat = Math.sqrt(to.x * to.x + to.z * to.z);
            if (flat > 0.01) {
                double step = Math.min(HUNT_SPEED, flat);
                double y = getDeltaMovement().y;
                if (onGround() && (horizontalCollision || to.y > 1.5)) y = 0.55;
                setDeltaMovement(to.x / flat * step, y, to.z / flat * step);
            }
        }
        if (tickCount % 20 == 0) {
            Sounds.only(target, SoundEvents.WARDEN_HEARTBEAT, target.blockPosition(), 1f, 1.4f);
            if (dist < 20) Net.send(target, Net.Fx.PULSE, 6);
        }
        if (horizontalCollision && tickCount % 10 == 0 && UmbralMod.BLOCK_DAMAGE.get()) smash();
        if (dist < 2.5 && hasLineOfSight(target) && tickCount % 20 == 0) strike();
        if (tickCount % 60 == 0 && dist > 24) {
            BlockPos p = Director.findSpot((ServerLevel) level(), target, 10, 16);
            if (p != null) moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        }
    }

    /** True damage: two hits kill, whatever the armour. */
    private void strike() {
        float amount = target.getMaxHealth() * UmbralMod.DAMAGE_PERCENT.get() / 100f;
        target.hurt(new DamageSource(level().registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE), this), amount);
    }

    private void smash() {
        BlockPos front = blockPosition().relative(getDirection());
        for (int y = 0; y < 3; y++) {
            BlockPos pos = front.above(y);
            BlockState s = level().getBlockState(pos);
            float hardness = s.getDestroySpeed(level(), pos);
            // Weak blocks only, never chests or other block entities
            if (!s.isAir() && !s.hasBlockEntity() && hardness >= 0 && hardness <= 1f) {
                level().destroyBlock(pos, true);
            }
        }
    }

    // It cannot be defeated
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public void kill() {
        discard(); // /kill only scatters it; the director brings it back
    }

    @Override public void checkDespawn() {}
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity other) {}
    @Override public boolean canBreatheUnderwater() { return true; }
}
