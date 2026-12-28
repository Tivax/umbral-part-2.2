package com.umbral;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class Director {
    private final RandomSource random = RandomSource.create();
    private UmbralEntity active;
    private int cooldown = 600;

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Corruption.get(event.getServer()).tick(event.getServer());
        if (active != null && !active.isRemoved()) return;
        if (active != null) {
            active = null;
            int min = UmbralMod.MIN_QUIET.get(), max = Math.max(min, UmbralMod.MAX_QUIET.get());
            int stage = Corruption.get(event.getServer()).stage();
            cooldown = (min + random.nextInt(max - min + 1)) * 20 * (8 - stage) / 8;
        }
        if (--cooldown > 0) return;
        cooldown = 100; // retry delay if nothing can spawn
        ServerPlayer target = pickTarget(event.getServer());
        if (target != null) spawn(target, pickState(target));
    }

    /** Favours players who are alone, underground or in the dark. */
    private ServerPlayer pickTarget(MinecraftServer server) {
        ServerPlayer best = null;
        double bestScore = -1;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            // One minute of grace after joining or respawning
            if (p.isCreative() || p.isSpectator() || !p.isAlive() || p.tickCount < 1200) continue;
            ServerLevel level = p.serverLevel();
            double score = random.nextDouble() * 3;
            if (level.players().stream().noneMatch(o -> o != p && o.distanceToSqr(p) < 32 * 32)) score += 2;
            if (!level.canSeeSky(p.blockPosition())) score += 1;
            if (level.getBrightness(LightLayer.BLOCK, p.blockPosition()) < 7) score += 1;
            if (score > bestScore) { best = p; bestScore = score; }
        }
        return best;
    }

    private UmbralState pickState(ServerPlayer p) {
        // Later stages shift the odds towards hunting
        int roll = Math.min(99, random.nextInt(100) + Corruption.get(p.server).stage() * 3);
        if (roll < 45) return UmbralState.WATCHING;
        if (roll < 80) return UmbralState.STALKING;
        if (roll < 94) return UmbralState.HAUNTING;
        return UmbralState.HUNTING;
    }

    private boolean spawn(ServerPlayer target, UmbralState state) {
        ServerLevel level = target.serverLevel();
        int min = state == UmbralState.HUNTING ? 20 : 45;
        BlockPos pos = findSpot(level, target, min, min + 15);
        if (pos == null) return false;
        UmbralEntity e = UmbralMod.UMBRAL.get().create(level);
        if (e == null) return false;
        e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        e.begin(state, target);
        level.addFreshEntity(e);
        active = e;
        return true;
    }

    public static BlockPos findSpot(ServerLevel level, ServerPlayer p, int min, int max) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < 40; i++) {
            double angle = r.nextDouble() * Math.PI * 2;
            int d = min + r.nextInt(max - min + 1);
            BlockPos base = p.blockPosition().offset((int) (Math.cos(angle) * d), 0, (int) (Math.sin(angle) * d));
            if (!level.isLoaded(base)) continue;
            for (int y = 8; y >= -8; y--) {
                BlockPos pos = base.above(y);
                if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                        && level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())
                        && level.isEmptyBlock(pos.above(2))) return pos;
            }
        }
        return null;
    }

    /** The jumpscare only happens when the Umbral kills you. */
    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getSource().getEntity() instanceof UmbralEntity) {
            Net.send(p, Net.Fx.JUMPSCARE, 70);
            Sounds.only(p, UmbralMod.JUMPSCARE.get(), p.blockPosition(), 2f, 1f);
        }
    }

    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent event) {
        var root = Commands.literal("umbral").requires(s -> s.hasPermission(2));
        for (UmbralState state : UmbralState.values()) {
            root.then(Commands.literal(state.name().toLowerCase(java.util.Locale.ROOT))
                    .executes(c -> force(c, state)));
        }
        root.then(Commands.literal("stop").executes(c -> {
            if (active != null) active.discard();
            active = null;
            cooldown = 20 * 600;
            c.getSource().sendSuccess(() -> Component.literal("Umbral paused for 10 minutes"), false);
            return 1;
        }));
        root.then(Commands.literal("day")
                .then(Commands.argument("day", IntegerArgumentType.integer(1, 1000)).executes(c -> {
                    int day = IntegerArgumentType.getInteger(c, "day");
                    Corruption.get(c.getSource().getServer()).setDay(day);
                    c.getSource().sendSuccess(() -> Component.literal("Corruption day set to " + day), true);
                    return 1;
                })));
        var events = Commands.literal("event");
        for (Net.Fx fx : Nightmare.LONG) {
            events.then(Commands.literal(fx.name().toLowerCase(java.util.Locale.ROOT)).executes(c -> {
                Nightmare.start(c.getSource().getPlayerOrException(), fx);
                return 1;
            }));
        }
        root.then(events);
        root.then(Commands.literal("voice").executes(c -> {
            Scary.voice(c.getSource().getPlayerOrException());
            return 1;
        }));
        event.getDispatcher().register(root);
    }

    private int force(CommandContext<CommandSourceStack> c, UmbralState state)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (active != null) active.discard();
        active = null;
        if (p.isCreative() || p.isSpectator()) {
            c.getSource().sendFailure(Component.literal("Switch to survival or adventure first"));
            return 0;
        }
        if (!spawn(p, state)) {
            c.getSource().sendFailure(Component.literal("No room to spawn here"));
            return 0;
        }
        return 1;
    }

    @SubscribeEvent
    public void onStop(ServerStoppedEvent event) {
        active = null;
        cooldown = 600;
    }
}
