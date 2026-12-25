package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.DetectorBlock;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.PortBlock;
import com.moyumora.quantum_engineering.block.ProbabilityObserverBlock;
import com.moyumora.quantum_engineering.block.QuantumBlock;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.TransparentBlock;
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
    public static final DeferredBlock<ProbabilityObserverBlock> PROBABILITY =
            BLOCKS.register("probability_observer", ProbabilityObserverBlock::new);
    public static final DeferredBlock<Block> BARRIER_FRAME = BLOCKS.register("barrier_frame",
            () -> new Block(Block.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));
    public static final DeferredBlock<TransparentBlock> BARRIER_GLASS = BLOCKS.register("barrier_glass",
            () -> new TransparentBlock(Block.Properties.ofFullCopy(Blocks.GLASS)));
    public static final Map<DyeColor, DeferredBlock<StainedGlassBlock>> COLORED_GLASS = new EnumMap<>(DyeColor.class);

    static {
        for (DyeColor color : DyeColor.values()) {
            COLORED_GLASS.put(color, BLOCKS.register(color.getName() + "_barrier_glass",
                    () -> new StainedGlassBlock(color, Block.Properties.ofFullCopy(Blocks.WHITE_STAINED_GLASS)
                            .mapColor(color.getMapColor()))));
        }
    }
}
