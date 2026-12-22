package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.QuantumBlock;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(QuantumEngineering.MODID);
    public static final DeferredBlock<PipeBlock> PIPE = BLOCKS.register("block_36", PipeBlock::new);
    public static final DeferredBlock<QuantumBlock> QUANTUM = BLOCKS.register("quantum_block", QuantumBlock::new);
}
