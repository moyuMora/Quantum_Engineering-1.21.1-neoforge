package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, QuantumEngineering.MODID);
    public static final Supplier<SimpleParticleType> ACCELERATION =
            PARTICLES.register("acceleration", () -> new SimpleParticleType(false));
}
