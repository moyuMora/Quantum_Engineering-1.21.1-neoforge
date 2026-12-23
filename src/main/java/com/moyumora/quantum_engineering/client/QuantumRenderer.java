package com.moyumora.quantum_engineering.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.*;

public final class QuantumRenderer implements BlockEntityRenderer<QuantumBlockEntity> {
    private final BlockRenderDispatcher blocks;

    public QuantumRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(QuantumBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        if (entity.branch() == null || PortAnimations.hidden(entity.getBlockPos(), entity.getBlockState())) return;
        pose.pushPose();
        pose.translate(0.125, 0.125, 0.125);
        pose.scale(0.75F, 0.75F, 0.75F);
        blocks.renderSingleBlock(entity.branch().original(), pose, buffers, light, overlay);
        pose.popPose();
    }
}
