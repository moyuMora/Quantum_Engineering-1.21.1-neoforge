package com.moyumora.quantum_engineering;

import com.moyumora.quantum_engineering.item.ModCreativeModeTabs;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.registry.ModAttachments;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.registry.ModComponents;
import com.moyumora.quantum_engineering.registry.ModFeatures;
import com.moyumora.quantum_engineering.registry.ModMachines;
import com.moyumora.quantum_engineering.registry.ModParticles;
import com.moyumora.quantum_engineering.registry.ModPotions;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.dispenser.ShulkerBoxDispenseBehavior;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(QuantumEngineering.MODID)
public final class QuantumEngineering {
    public static final String MODID = "quantum_engineering";

    public QuantumEngineering(IEventBus modEventBus, ModContainer modContainer) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModAttachments.TYPES.register(modEventBus);
        ModFeatures.FEATURES.register(modEventBus);
        ModParticles.PARTICLES.register(modEventBus);
        ModComponents.TYPES.register(modEventBus);
        modEventBus.addListener(ModComponents::defaults);
        ModBlockEntities.TYPES.register(modEventBus);
        ModMachines.register(modEventBus);
        ModPotions.POTIONS.register(modEventBus);
        ModSounds.SOUNDS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModCreativeModeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        modEventBus.addListener(QuantumEngineering::commonSetup);
        modContainer.registerConfig(ModConfig.Type.SERVER, Config.SERVER_SPEC);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        // Vanilla's shulker behavior places any BlockItem directly ahead, retaining it on failure.
        event.enqueueWork(() -> {
            DispenserBlock.registerBehavior(ModItems.PARADOX_TNT.get(), new ShulkerBoxDispenseBehavior());
            ((FireBlock) Blocks.FIRE).setFlammable(ModBlocks.PARADOX_TNT.get(), 15, 100);
        });
    }
}
