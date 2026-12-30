package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PulseGeneratorBlock;
import com.moyumora.quantum_engineering.block.RemoteRepeaterBlock;
import com.moyumora.quantum_engineering.block.ProcessingBlock;
import com.moyumora.quantum_engineering.block.ProcessingEntity;
import com.moyumora.quantum_engineering.block.SquareWellExciterBlock;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class JadeCompat implements IWailaPlugin {
    @Override public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Progress.INSTANCE, ProcessingEntity.class);
        registration.registerBlockDataProvider(Progress.INSTANCE, SquareWellExciterEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Progress.INSTANCE, ProcessingBlock.class);
        registration.registerBlockComponent(Progress.INSTANCE, SquareWellExciterBlock.class);
        registration.usePickedResult(ModBlocks.PIPE.get());
        registration.registerBlockComponent(Controls.INSTANCE, RemoteRepeaterBlock.class);
        registration.registerBlockComponent(Controls.INSTANCE, PulseGeneratorBlock.class);
    }

    private enum Progress implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override public ResourceLocation getUid() {
            return ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "machine_progress");
        }

        @Override public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof ProcessingEntity machine && machine.duration() > 0) {
                tag.putInt("qeProgress", machine.progress());
                tag.putInt("qeDuration", machine.duration());
            } else if (accessor.getBlockEntity() instanceof SquareWellExciterEntity well && well.structure() != null) {
                tag.putInt("qeProgress", well.progress());
                tag.putInt("qeDuration", SquareWellExciterEntity.TICKS);
            }
        }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            var tag = accessor.getServerData();
            int time = tag.getInt("qeDuration");
            if (time <= 0) return;
            int done = tag.getInt("qeProgress");
            var label = Component.translatable("jade.quantum_engineering.progress", seconds(done), seconds(time)).withColor(0xffffff);
            var ui = IElementHelper.get();
            var style = ui.progressStyle().color(0xff228642, 0xff269949).textColor(0xfffafffa);
            tooltip.add(ui.progress((float) done / time, label, style, BoxStyle.getNestedBox(), false));
        }

        private static String seconds(int ticks) {
            int tenths = (ticks + 1) / 2;
            return tenths / 10 + "." + tenths % 10;
        }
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
