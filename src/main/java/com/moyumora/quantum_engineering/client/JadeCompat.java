package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PulseGeneratorBlock;
import com.moyumora.quantum_engineering.block.RemoteRepeaterBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class JadeCompat implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.usePickedResult(ModBlocks.PIPE.get());
        registration.registerBlockComponent(Controls.INSTANCE, RemoteRepeaterBlock.class);
        registration.registerBlockComponent(Controls.INSTANCE, PulseGeneratorBlock.class);
    }

    private enum Controls implements IBlockComponentProvider {
        INSTANCE;

        @Override public ResourceLocation getUid() {
            return ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "redstone_controls");
        }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            var state = accessor.getBlockState();
            if (state.getBlock() instanceof PulseGeneratorBlock pulse) {
                tooltip.add(Component.translatable("jade.quantum_engineering.period", pulse.getDelay(state)));
                tooltip.add(Component.translatable(state.getValue(PulseGeneratorBlock.AUTOMATIC)
                        ? "jade.quantum_engineering.auto" : "jade.quantum_engineering.manual"));
            } else if (state.getBlock() instanceof RemoteRepeaterBlock) {
                int delay = state.getValue(RemoteRepeaterBlock.DELAY);
                tooltip.add(Component.translatable("jade.quantum_engineering.delay", delay, delay * 2));
                tooltip.add(Component.translatable(state.getValue(RemoteRepeaterBlock.SIDE_INPUT)
                        ? "jade.quantum_engineering.merge" : "jade.quantum_engineering.bypass"));
            }
        }
    }
}
