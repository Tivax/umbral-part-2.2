package com.umbral;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(UmbralMod.ID)
public class UmbralMod {
    public static final String ID = "umbral";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);

    public static final RegistryObject<EntityType<UmbralEntity>> UMBRAL = ENTITIES.register("umbral",
            () -> EntityType.Builder.of(UmbralEntity::new, MobCategory.MONSTER)
                    .sized(0.6f, 2.8f).fireImmune().clientTrackingRange(10).build("umbral"));

    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    public static final RegistryObject<SoundEvent> SCREECH = sound("screech"), WHISPER = sound("whisper"),
            DRONE = sound("drone"), JUMPSCARE = sound("jumpscare"), VOICE = sound("voice"),
            NIGHTMARE = sound("nightmare"), CHASE = sound("chase");

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, name)));
    }

    public static final ForgeConfigSpec.IntValue DAMAGE_PERCENT;
    public static final ForgeConfigSpec CONFIG;
    public static final ForgeConfigSpec.BooleanValue BLOCK_DAMAGE;
    public static final ForgeConfigSpec.IntValue MIN_QUIET, MAX_QUIET;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        BLOCK_DAMAGE = b.comment("Lets the Umbral break torches and weak blocks").define("blockDamage", true);
        MIN_QUIET = b.comment("Shortest pause between events, seconds").defineInRange("quietMinSeconds", 180, 1, 3600);
        MAX_QUIET = b.comment("Longest pause between events, seconds").defineInRange("quietMaxSeconds", 480, 1, 3600);
        DAMAGE_PERCENT = b.comment("Damage per hit, percent of max health")
                .defineInRange("damagePercent", 60, 1, 100);
        CONFIG = b.build();
    }

    public UmbralMod() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        Net.register();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(UMBRAL.get(), UmbralEntity.attributes().build()));
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, CONFIG);
        MinecraftForge.EVENT_BUS.register(new Director());
    }
}
