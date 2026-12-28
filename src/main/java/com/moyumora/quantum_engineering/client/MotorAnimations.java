package com.moyumora.quantum_engineering.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.StepperMotorBlock;
import com.moyumora.quantum_engineering.network.PortMotion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.HashMap;
import java.util.Map;

/** Animate only the five indicator surfaces during the block event. No block ticks or chunk rebuilds. */
@EventBusSubscriber(modid = QuantumEngineering.MODID, value = Dist.CLIENT)
public final class MotorAnimations {
    private static final RenderType ARROWS = RenderType.entityCutout(ResourceLocation.fromNamespaceAndPath(
            QuantumEngineering.MODID, "textures/motor_rotation.png"));
    private record Step(ClientLevel level, Direction shaft, boolean clockwise, long tick) {}
    private static final Map<BlockPos, Step> ACTIVE = new HashMap<>();

    public static void start(BlockPos pos, Direction shaft, boolean clockwise) {
        var level = Minecraft.getInstance().level;
        if (level != null) ACTIVE.put(pos.immutable(), new Step(level, shaft, clockwise, level.getGameTime()));
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { ACTIVE.clear(); }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || ACTIVE.isEmpty()) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) return;
        var pose = event.getPoseStack();
        var camera = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            var pos = entry.getKey();
            var step = entry.getValue();
            float age = level.getGameTime() - step.tick + partial;
            var state = level.getBlockState(pos);
            if (step.level != level || age < 0 || age >= PortMotion.STEP_TICKS
                    || !(state.getBlock() instanceof StepperMotorBlock)
                    || state.getValue(StepperMotorBlock.FACING) != step.shaft
                    || state.getValue(StepperMotorBlock.CLOCKWISE) != step.clockwise) {
                it.remove();
                continue;
            }
            int frame = Math.round(8 * PortMotion.stepProgress(age / PortMotion.STEP_TICKS));
            if (frame == 0 || frame == 8) continue;
            var center = pos.getCenter().subtract(camera);
            pose.pushPose();
            pose.translate(center.x, center.y, center.z);
            if (step.shaft.getAxis().isVertical()) {
                pose.mulPose(Axis.XP.rotationDegrees(step.shaft == Direction.UP ? 90 : -90));
            } else {
                pose.mulPose(Axis.YP.rotationDegrees(180 - step.shaft.toYRot()));
            }
            pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
            draw(pose, buffers.getBuffer(ARROWS), frame, step.clockwise, LevelRenderer.getLightColor(level, pos));
            pose.popPose();
        }
        buffers.endBatch(ARROWS);
    }

    // Model-local coordinates, shaft pointing north. Each row contains the cap and a side panel.
    private static void draw(PoseStack pose, VertexConsumer out, int frame, boolean clockwise, int light) {
        float v = frame / 8F, bottom = v + 1 / 8F;
        float left = clockwise ? 0 : .5F, right = .5F - left;
        vertex(pose, out,  7,  7, -5.02F, left, v, light, false);
        vertex(pose, out,  7, -7, -5.02F, left, bottom, light, false);
        vertex(pose, out, -7, -7, -5.02F, right, bottom, light, false);
        vertex(pose, out, -7,  7, -5.02F, right, v, light, false);
        for (int i = 0; i < 4; i++) {
            vertex(pose, out, -4, 7.27F, -1, left + .5F, v, light, true);
            vertex(pose, out, -4, 7.27F,  4, left + .5F, bottom, light, true);
            vertex(pose, out,  4, 7.27F,  4, right + .5F, bottom, light, true);
            vertex(pose, out,  4, 7.27F, -1, right + .5F, v, light, true);
            pose.mulPose(Axis.ZP.rotationDegrees(90));
        }
    }

    private static void vertex(PoseStack pose, VertexConsumer out, float x, float y, float z,
                               float u, float v, int light, boolean side) {
        out.addVertex(pose.last(), x, y, z).setColor(-1).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(), 0, side ? 1 : 0, side ? 0 : -1);
    }
}
