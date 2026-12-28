package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.ProbabilityObserverEntity;
import com.moyumora.quantum_engineering.block.LogisticsInterfaceEntity;
import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import com.moyumora.quantum_engineering.block.RollerEntity;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, QuantumEngineering.MODID);
    public static final Supplier<BlockEntityType<LogisticsInterfaceEntity>> INTERFACE = TYPES.register(
            ModBlocks.INTERFACE.getId().getPath(),
            () -> BlockEntityType.Builder.of(LogisticsInterfaceEntity::new, ModBlocks.INTERFACE.get()).build(null));
    public static final Supplier<BlockEntityType<SquareWellExciterEntity>> EXCITER = TYPES.register(
            ModBlocks.EXCITER.getId().getPath(),
            () -> BlockEntityType.Builder.of(SquareWellExciterEntity::new, ModBlocks.EXCITER.get()).build(null));
    public static final Supplier<BlockEntityType<RollerEntity>> ROLLER = TYPES.register(
            ModBlocks.ROLLER.getId().getPath(),
            () -> BlockEntityType.Builder.of(RollerEntity::new, ModBlocks.ROLLER.get()).build(null));
    public static final Supplier<BlockEntityType<ProbabilityObserverEntity>> PROBABILITY = TYPES.register(
            ModBlocks.PROBABILITY.getId().getPath(),
            () -> BlockEntityType.Builder.of(ProbabilityObserverEntity::new, ModBlocks.PROBABILITY.get()).build(null));
    public static final Supplier<BlockEntityType<QuantumBlockEntity>> QUANTUM = TYPES.register(
            ModBlocks.QUANTUM.getId().getPath(),
            () -> BlockEntityType.Builder.of(QuantumBlockEntity::new, ModBlocks.QUANTUM.get()).build(null));
}
