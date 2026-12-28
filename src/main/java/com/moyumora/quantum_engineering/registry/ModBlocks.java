package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.ProbabilityTransferBlock;
import com.moyumora.quantum_engineering.block.RemoteRepeaterBlock;
import com.moyumora.quantum_engineering.block.DetectorBlock;
import com.moyumora.quantum_engineering.block.LogisticsInterfaceBlock;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.PortBlock;
import com.moyumora.quantum_engineering.block.PotentialBarrierWallBlock;
import com.moyumora.quantum_engineering.block.ProbabilityObserverBlock;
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
    public static final DeferredBlock<PipeBlock> PIPE = BLOCKS.register("b36_pipe", PipeBlock::new);
    public static final DeferredBlock<QuantumBlock> QUANTUM = BLOCKS.register("quantum_block", QuantumBlock::new);
    public static final DeferredBlock<PortBlock> PORT = BLOCKS.register("b36_port", PortBlock::new);
    public static final DeferredBlock<DetectorBlock> DETECTOR = BLOCKS.register("b36_detector", DetectorBlock::new);
    public static final DeferredBlock<PulseGeneratorBlock> PULSE_GENERATOR = BLOCKS.register("pulse_generator",
            () -> new PulseGeneratorBlock(Block.Properties.ofFullCopy(Blocks.COMPARATOR)));
    public static final DeferredBlock<RollerBlock> ROLLER = BLOCKS.register("roller", RollerBlock::new);
    public static final DeferredBlock<StepperMotorBlock> STEPPER_MOTOR = BLOCKS.register("stepper_motor", StepperMotorBlock::new);
    public static final DeferredBlock<ProbabilityObserverBlock> PROBABILITY =
            BLOCKS.register("probability_observer", ProbabilityObserverBlock::new);
    public static final DeferredBlock<ProbabilityTransferBlock> TRANSFER =
            BLOCKS.register("probability_transfer", ProbabilityTransferBlock::new);
    public static final DeferredBlock<RemoteRepeaterBlock> REMOTE_REPEATER = BLOCKS.register("remote_repeater",
            () -> new RemoteRepeaterBlock(Block.Properties.ofFullCopy(Blocks.REPEATER)));
    public static final DeferredBlock<TransparentBlock> FRAME = BLOCKS.register("b36_frame",
            () -> new TransparentBlock(Block.Properties.ofFullCopy(Blocks.GLASS).noOcclusion()
                    .noCollission().pushReaction(PushReaction.DESTROY)));
    public static final DeferredBlock<LogisticsInterfaceBlock> INTERFACE =
            BLOCKS.register("universal_logistics_interface", LogisticsInterfaceBlock::new);
    public static final DeferredBlock<SquareWellExciterBlock> EXCITER =
            BLOCKS.register("square_well_exciter", SquareWellExciterBlock::new);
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
