package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.block.ProcessingBlock;
import com.moyumora.quantum_engineering.block.BlockPlacerBlock;
import com.moyumora.quantum_engineering.block.RandomAcceleratorBlock;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.LevelOneWellBlock;
import com.moyumora.quantum_engineering.well.WellType;
import com.moyumora.quantum_engineering.block.ProbabilityTransferBlock;
import com.moyumora.quantum_engineering.block.RemoteRepeaterBlock;
import com.moyumora.quantum_engineering.block.ParadoxTntBlock;
import com.moyumora.quantum_engineering.block.LogisticsInterfaceBlock;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.PortBlock;
import com.moyumora.quantum_engineering.block.PotentialBarrierWallBlock;
import com.moyumora.quantum_engineering.block.ProbabilityCrafterBlock;
import com.moyumora.quantum_engineering.block.PulseGeneratorBlock;
import com.moyumora.quantum_engineering.block.QuantumBlock;
import com.moyumora.quantum_engineering.block.RollerBlock;
import com.moyumora.quantum_engineering.block.StepperMotorBlock;
import com.moyumora.quantum_engineering.block.SquareWellExciterBlock;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.EnumMap;
import java.util.Map;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(QuantumEngineering.MODID);
    public static final DeferredBlock<Block> CRYOGENIC_METAL_BLOCK = BLOCKS.registerSimpleBlock(
            "cryogenic_metal_block", Block.Properties.ofFullCopy(Blocks.IRON_BLOCK));
    public static final DeferredBlock<Block> CRYOGENIC_METAL_ORE = BLOCKS.registerSimpleBlock(
            "cryogenic_metal_ore", Block.Properties.ofFullCopy(Blocks.IRON_ORE));
    public static final DeferredBlock<Block> DEEPSLATE_CRYOGENIC_METAL_ORE = BLOCKS.registerSimpleBlock(
            "deepslate_cryogenic_metal_ore", Block.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE));
    public static final DeferredBlock<PipeBlock> PIPE = BLOCKS.register("b36_pipe", PipeBlock::new);
    public static final DeferredBlock<QuantumBlock> QUANTUM = BLOCKS.register("quantum_block", QuantumBlock::new);
    public static final DeferredBlock<PortBlock> PORT = BLOCKS.register("b36_port", PortBlock::new);
    public static final DeferredBlock<ParadoxTntBlock> PARADOX_TNT = BLOCKS.register("paradox_tnt", ParadoxTntBlock::new);
    public static final DeferredBlock<PulseGeneratorBlock> PULSE_GENERATOR = BLOCKS.register("pulse_generator",
            () -> new PulseGeneratorBlock(Block.Properties.ofFullCopy(Blocks.COMPARATOR)));
    public static final DeferredBlock<RollerBlock> ROLLER = BLOCKS.register("roller", RollerBlock::new);
    public static final DeferredBlock<StepperMotorBlock> STEPPER_MOTOR = BLOCKS.register("stepper_motor", StepperMotorBlock::new);
    public static final DeferredBlock<ProbabilityCrafterBlock> PROBABILITY =
            BLOCKS.register("probability_crafter", ProbabilityCrafterBlock::new);
    public static final DeferredBlock<ProbabilityTransferBlock> TRANSFER =
            BLOCKS.register("probability_transfer", ProbabilityTransferBlock::new);
    public static final DeferredBlock<RandomAcceleratorBlock> ACCELERATOR =
            BLOCKS.register("random_accelerator", RandomAcceleratorBlock::new);
    public static final DeferredBlock<BlockPlacerBlock> BLOCK_PLACER = BLOCKS.register("block_placer", BlockPlacerBlock::new);
    public static final DeferredBlock<ProcessingBlock> HARVEST =
            BLOCKS.register("harvest_enchanter", () -> new ProcessingBlock(() -> ModBlockEntities.HARVEST.get()));
    public static final DeferredBlock<RemoteRepeaterBlock> REMOTE_REPEATER = BLOCKS.register("remote_repeater",
            () -> new RemoteRepeaterBlock(Block.Properties.ofFullCopy(Blocks.REPEATER)));
    public static final DeferredBlock<TransparentBlock> FRAME = BLOCKS.register("b36_frame",
            () -> new TransparentBlock(Block.Properties.ofFullCopy(Blocks.GLASS).noOcclusion()
                    .noCollission().pushReaction(PushReaction.DESTROY)));
    public static final DeferredBlock<LogisticsInterfaceBlock> INTERFACE =
            BLOCKS.register("universal_logistics_interface", LogisticsInterfaceBlock::new);
    public static final DeferredBlock<LevelOneWellBlock> WELL_1D = BLOCKS.register("level_one_well_1d", () -> new LevelOneWellBlock(1));
    public static final DeferredBlock<LevelOneWellBlock> WELL_2D = BLOCKS.register("level_one_well_2d", () -> new LevelOneWellBlock(2));
    public static final DeferredBlock<LevelOneWellBlock> WELL_3D = BLOCKS.register("level_one_well_3d", () -> new LevelOneWellBlock(3));
    public static final DeferredBlock<SquareWellExciterBlock> EXCITER = exciter(WellType.SQUARE);
    public static final DeferredBlock<SquareWellExciterBlock> HARMONIC_EXCITER = exciter(WellType.HARMONIC);
    public static final DeferredBlock<SquareWellExciterBlock> ATOMIC_EXCITER = exciter(WellType.ATOMIC);

    private static DeferredBlock<SquareWellExciterBlock> exciter(WellType type) {
        return BLOCKS.register(type.id + "_exciter", () -> new SquareWellExciterBlock(type));
    }

    public static final DeferredBlock<PotentialBarrierWallBlock> POTENTIAL_BARRIER_WALL =
            BLOCKS.register("potential_barrier_wall", PotentialBarrierWallBlock::new);
    public static final DeferredBlock<TransparentBlock> BARRIER_GLASS = BLOCKS.register("barrier_glass",
            () -> new TransparentBlock(Block.Properties.ofFullCopy(Blocks.GLASS).requiresCorrectToolForDrops()));
    public static final Map<DyeColor, DeferredBlock<StainedGlassBlock>> COLORED_GLASS = new EnumMap<>(DyeColor.class);

    static {
        for (DyeColor color : DyeColor.values()) {
            COLORED_GLASS.put(color, BLOCKS.register(color.getName() + "_barrier_glass",
                    () -> new StainedGlassBlock(color, Block.Properties.ofFullCopy(Blocks.WHITE_STAINED_GLASS).requiresCorrectToolForDrops()
                            .mapColor(color.getMapColor()))));
        }
    }
}
