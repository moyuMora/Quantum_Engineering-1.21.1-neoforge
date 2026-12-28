package com.moyumora.quantum_engineering.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Vector3f;

import java.util.EnumSet;

/** A single frame and a standing wave. The light points live only for this render pass. */
@EventBusSubscriber(modid = QuantumEngineering.MODID, value = Dist.CLIENT)
public final class SquareWellRenderer implements BlockEntityRenderer<SquareWellExciterEntity> {
    private static final RenderType FRAME = RenderType.entitySolid(ResourceLocation.fromNamespaceAndPath(
            QuantumEngineering.MODID, "textures/block/merged_frame.png"));
    private static final RenderType LIGHT = RenderType.entityTranslucentEmissive(ResourceLocation.fromNamespaceAndPath(
            QuantumEngineering.MODID, "textures/particle/well_light.png"), false);
    private static final ModelPart.Cube BAR = new ModelPart.Cube(0, 0, 0, 0, 0, 16, 16, 16,
            0, 0, 0, false, 64, 32, EnumSet.allOf(Direction.class));
    private static final int WALL = 0xFF65FFCE;
    private static final int WAVE = 0xFF72CFFF;

    // Keep the opaque depth test, then composite the visible points over translucent glass.
    // All visible wells share one batch and one target, allocated only while needed.
    private static final MultiBufferSource.BufferSource POINTS =
            MultiBufferSource.immediate(new ByteBufferBuilder(65536));
    private static TextureTarget layer;
    private static boolean queued, ready;

    @SubscribeEvent public static void drawLights(RenderLevelStageEvent event) {
        var main = Minecraft.getInstance().getMainRenderTarget();
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES && queued) {
            queued = false;
            if (layer == null) {
                layer = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
                layer.setClearColor(0, 0, 0, 0);
            } else if (layer.width != main.width || layer.height != main.height) {
                layer.resize(main.width, main.height, Minecraft.ON_OSX);
            }
            layer.clear(Minecraft.ON_OSX);
            layer.copyDepthFrom(main);
            layer.bindWrite(false);
            try {
                POINTS.endBatch(LIGHT);
                ready = true;
            } finally {
                main.bindWrite(false);
            }
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL && ready) {
            ready = false;
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            try {
                layer.blitToScreen(main.width, main.height, false);
            } finally {
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableBlend();
                RenderSystem.enableDepthTest();
            }
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide() && layer != null) {
            layer.destroyBuffers();
            layer = null;
            ready = false;
        }
    }

    @Override public AABB getRenderBoundingBox(SquareWellExciterEntity entity) {
        var well = entity.structure();
        return well == null ? new AABB(entity.getBlockPos()) : AABB.of(well.shell());
    }

    @Override public void render(SquareWellExciterEntity entity, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var structure = entity.structure();
        if (structure == null) return;
        var core = structure.core();
        var pos = entity.getBlockPos();
        int x = core.getXSpan(), y = core.getYSpan(), z = core.getZSpan();
        pose.pushPose();
        pose.translate(core.minX() - pos.getX(), core.minY() - pos.getY(), core.minZ() - pos.getZ());
        var bars = buffers.getBuffer(FRAME);
        float t = 0.0625f;
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                bar(pose, bars, light, 0, i*(y-t), j*(z-t), x, t, t);
                bar(pose, bars, light, i*(x-t), t, j*(z-t), t, y-2*t, t);
                bar(pose, bars, light, i*(x-t), j*(y-t), t, t, t, z-2*t);
            }
        }
        pose.translate(x * .5, y * .5, z * .5);
        // Keep the longest axis, but always include world Y in the wave plane.
        int horizontal = x >= z ? 0 : 2;
        boolean tall = y > Math.max(x, z);
        int along = tall ? 1 : horizontal;
        int up = tall ? horizontal : 1;
        var span = new Vector3f(x, y, z);
        float length = span.get(along), height = span.get(up);
        queued = true;
        var points = new Points(pose.last(), POINTS.getBuffer(LIGHT), along, up, Math.min(.135f, .055f * length));
        float edge = length * .45f, half = length * .34f, depth = height * .33f;
        points.line(-edge, depth, -half, depth);
        points.line(-half, depth, -half, -depth);
        points.line(-half, -depth, half, -depth);
        points.line(half, -depth, half, depth);
        points.line(half, depth, edge, depth);

        double time = entity.getLevel().getGameTime() % 60 + partialTick;
        float amplitude = depth * .78f * (float) Math.cos(time * Math.PI / 30);
        int samples = (int) Math.ceil((2 * half + 10 * Math.abs(amplitude)) / (points.radius * .44f));
        for (int i = 0; i <= samples; i++) {
            float u = (float) i / samples;
            points.dot((2*u-1)*half, amplitude * (float) Math.sin(u * 5 * Math.PI), WAVE);
        }
        pose.popPose();
    }

    private static void bar(PoseStack pose, VertexConsumer buffer, int light,
                            float x, float y, float z, float dx, float dy, float dz) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(dx, dy, dz);
        BAR.compile(pose.last(), buffer, light, OverlayTexture.NO_OVERLAY, -1);
        pose.popPose();
    }

    private static final class Points {
        final PoseStack.Pose pose;
        final VertexConsumer buffer;
        final int along, up;
        final float radius;
        final Vector3f center = new Vector3f();
        final Vector3f right, vertical;

        Points(PoseStack.Pose pose, VertexConsumer buffer, int along, int up, float radius) {
            this.pose = pose;
            this.buffer = buffer;
            this.along = along;
            this.up = up;
            this.radius = radius;
            var rotation = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
            right = new Vector3f(radius, 0, 0).rotate(rotation);
            vertical = new Vector3f(0, radius, 0).rotate(rotation);
        }

        void line(float x, float y, float endX, float endY) {
            int count = (int) Math.ceil(Math.hypot(endX - x, endY - y) / (radius * .4f));
            for (int i = 0; i <= count; i++) {
                float u = (float) i / count;
                dot(x + u * (endX - x), y + u * (endY - y), WALL);
            }
        }

        void dot(float x, float y, int color) {
            center.setComponent(along, x).setComponent(up, y);
            corner(-1, -1, color);
            corner(1, -1, color);
            corner(1, 1, color);
            corner(-1, 1, color);
        }

        void corner(int u, int v, int color) {
            buffer.addVertex(pose, center.x + right.x*u + vertical.x*v, center.y + right.y*u + vertical.y*v,
                            center.z + right.z*u + vertical.z*v)
                    .setColor(color).setUv((u+1)*.5f, (v+1)*.5f).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        }
    }
}
