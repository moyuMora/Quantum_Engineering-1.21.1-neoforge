package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.block.RandomAcceleratorEntity;
import com.moyumora.quantum_engineering.block.BlockPlacerEntity;
import com.moyumora.quantum_engineering.block.HarvestEnchanterEntity;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.ProbabilityCrafterEntity;
import com.moyumora.quantum_engineering.block.LogisticsInterfaceEntity;
import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import com.moyumora.quantum_engineering.block.RollerEntity;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import com.moyumora.quantum_engineering.block.ProbabilityTransferEntity;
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
            () -> BlockEntityType.Builder.of(SquareWellExciterEntity::new, ModBlocks.EXCITER.get(),
                    ModBlocks.HARMONIC_EXCITER.get(), ModBlocks.ATOMIC_EXCITER.get()).build(null));
    public static final Supplier<BlockEntityType<RollerEntity>> ROLLER = TYPES.register(
            ModBlocks.ROLLER.getId().getPath(),
            () -> BlockEntityType.Builder.of(RollerEntity::new, ModBlocks.ROLLER.get()).build(null));
    public static final Supplier<BlockEntityType<RandomAcceleratorEntity>> ACCELERATOR = TYPES.register(
            ModBlocks.ACCELERATOR.getId().getPath(),
            () -> BlockEntityType.Builder.of(RandomAcceleratorEntity::new, ModBlocks.ACCELERATOR.get()).build(null));
    public static final Supplier<BlockEntityType<BlockPlacerEntity>> BLOCK_PLACER = TYPES.register(
            ModBlocks.BLOCK_PLACER.getId().getPath(),
            () -> BlockEntityType.Builder.of(BlockPlacerEntity::new, ModBlocks.BLOCK_PLACER.get()).build(null));
    public static final Supplier<BlockEntityType<HarvestEnchanterEntity>> HARVEST = TYPES.register(
            ModBlocks.HARVEST.getId().getPath(),
            () -> BlockEntityType.Builder.of(HarvestEnchanterEntity::new, ModBlocks.HARVEST.get()).build(null));
    public static final Supplier<BlockEntityType<ProbabilityTransferEntity>> TRANSFER = TYPES.register(
            ModBlocks.TRANSFER.getId().getPath(),
            () -> BlockEntityType.Builder.of(ProbabilityTransferEntity::new, ModBlocks.TRANSFER.get()).build(null));
    public static final Supplier<BlockEntityType<ProbabilityCrafterEntity>> PROBABILITY = TYPES.register(
            ModBlocks.PROBABILITY.getId().getPath(),
            () -> BlockEntityType.Builder.of(ProbabilityCrafterEntity::new, ModBlocks.PROBABILITY.get()).build(null));
    public static final Supplier<BlockEntityType<QuantumBlockEntity>> QUANTUM = TYPES.register(
            ModBlocks.QUANTUM.getId().getPath(),
            () -> BlockEntityType.Builder.of(QuantumBlockEntity::new, ModBlocks.QUANTUM.get()).build(null));
}
