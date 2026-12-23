package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.QuantumBlock;
import net.minecraft.resources.ResourceLocation;
import com.moyumora.quantum_engineering.block.PortBlock;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(QuantumEngineering.MODID);
    public static final DeferredBlock<PipeBlock> PIPE = BLOCKS.register("b36_pipe", PipeBlock::new);
    public static final DeferredBlock<QuantumBlock> QUANTUM = BLOCKS.register("quantum_block", QuantumBlock::new);

    public static final DeferredBlock<PortBlock> PORT = BLOCKS.register("b36_port", PortBlock::new);

    static {
        BLOCKS.addAlias(ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "block_36"), PIPE.getId());
    }
}
