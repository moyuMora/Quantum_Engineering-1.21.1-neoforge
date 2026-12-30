package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.worldgen.CryogenicOreFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, QuantumEngineering.MODID);

    static {
        FEATURES.register("cryogenic_metal_ore", CryogenicOreFeature::new);
    }
}
