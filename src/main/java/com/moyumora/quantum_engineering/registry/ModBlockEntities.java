package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.ProbabilityObserverEntity;
import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, QuantumEngineering.MODID);
    public static final Supplier<BlockEntityType<ProbabilityObserverEntity>> PROBABILITY = TYPES.register(
            ModBlocks.PROBABILITY.getId().getPath(),
            () -> BlockEntityType.Builder.of(ProbabilityObserverEntity::new, ModBlocks.PROBABILITY.get()).build(null));
    public static final Supplier<BlockEntityType<QuantumBlockEntity>> QUANTUM = TYPES.register(
            ModBlocks.QUANTUM.getId().getPath(),
            () -> BlockEntityType.Builder.of(QuantumBlockEntity::new, ModBlocks.QUANTUM.get()).build(null));
}
