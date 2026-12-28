package com.moyumora.quantum_engineering.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.RollerBlock;
import com.moyumora.quantum_engineering.block.RollerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.model.data.ModelData;

public final class RollerRenderer implements BlockEntityRenderer<RollerEntity> {
    public static final ModelResourceLocation DRUM = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "block/roller_drum"));

    @Override public void render(RollerEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        var mc = Minecraft.getInstance();
        var state = entity.getBlockState();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        switch (RollerBlock.axle(state).getAxis()) {
            case Y -> pose.mulPose(Axis.ZP.rotationDegrees(90));
            case Z -> pose.mulPose(Axis.YP.rotationDegrees(-90));
        }
        pose.mulPose(Axis.XP.rotationDegrees(entity.angle(entity.getLevel().getGameTime(), partialTick)));
        pose.translate(-0.5, -0.5, -0.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.solidBlockSheet()),
                state, mc.getModelManager().getModel(DRUM), 1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.solid());
        pose.popPose();
    }
}
