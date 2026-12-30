package com.moyumora.quantum_engineering.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import com.moyumora.quantum_engineering.block.LevelOneWellBlock;
import com.moyumora.quantum_engineering.block.OrientedMachineBlock;
import com.moyumora.quantum_engineering.block.AdjustableBlock;
import com.moyumora.quantum_engineering.well.WellType;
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
import net.minecraft.util.FastColor;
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
        if (entity.isWorking()) panelGlow(entity, pose.last(), buffers);
        var core = structure.core();
        var pos = entity.getBlockPos();
        int x = core.getXSpan(), y = core.getYSpan(), z = core.getZSpan();
        int horizontal = x >= z ? 0 : 2;
        boolean tall = y > Math.max(x, z);
        int along = tall ? 1 : horizontal;
        int up = tall ? horizontal : 1;
        var span = new Vector3f(x, y, z);
        if (structure.compact()) {
            var center = core.getCenter();
            var state = entity.getLevel().getBlockState(center);
            if (!(state.getBlock() instanceof LevelOneWellBlock block)) return;
            var face = block.displayFace(state, entity.getLevel(), center);
            if (face == null) return;
            along = face.getAxis() == Direction.Axis.X ? 2 : 0;
            up = face.getAxis() == Direction.Axis.Y ? 2 : 1;
            span.set(.74f);
        }
        pose.pushPose();
        pose.translate(core.minX() - pos.getX(), core.minY() - pos.getY(), core.minZ() - pos.getZ());
        if (!structure.compact()) {
            var bars = buffers.getBuffer(FRAME);
            float t = .0625f;
            for (int i = 0; i < 2; i++) {
                for (int j = 0; j < 2; j++) {
                    bar(pose, bars, light, 0, i*(y-t), j*(z-t), x, t, t);
                    bar(pose, bars, light, i*(x-t), t, j*(z-t), t, y-2*t, t);
                    bar(pose, bars, light, i*(x-t), j*(y-t), t, t, t, z-2*t);
                }
            }
        }
        pose.translate(x * .5, y * .5, z * .5);
        float length = span.get(along), height = span.get(up);
        queued = true;
        float radius = Math.min(.135f, .048f * length) * (entity.isWorking() ? 1.15f : 1);
        var points = new Points(pose.last(), POINTS.getBuffer(LIGHT), along, up, radius, WellVisuals.color(entity.type()));
        double time = entity.getLevel().getGameTime() % 60 + partialTick;
        points.graph(entity.type(), length * .45f, height * .33f, time * Math.PI / 30);
        pose.popPose();
    }

    private static void panelGlow(SquareWellExciterEntity entity, PoseStack.Pose pose, MultiBufferSource buffers) {
        var state = entity.getBlockState();
        var front = state.getValue(OrientedMachineBlock.FACING).getNormal();
        var left = AdjustableBlock.right(state).getNormal();
        var up = left.cross(front);
        var buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(ResourceLocation.fromNamespaceAndPath(
                QuantumEngineering.MODID, "textures/block/" + entity.type().id + "_exciter_working.png"), false));
        for (int i = 0; i < 4; i++) {
            int u = i == 1 || i == 2 ? 1 : 0, v = i < 2 ? 1 : 0;
            float dx = .5f - u, dy = .5f - v;
            buffer.addVertex(pose, .5f + .501f*front.getX() + dx*left.getX() + dy*up.getX(),
                            .5f + .501f*front.getY() + dx*left.getY() + dy*up.getY(),
                            .5f + .501f*front.getZ() + dx*left.getZ() + dy*up.getZ())
                    .setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(front.getX(), front.getY(), front.getZ());
        }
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
        final int along, up, color;
        final float radius;
        final Vector3f center = new Vector3f();
        final Vector3f right, vertical;

        Points(PoseStack.Pose pose, VertexConsumer buffer, int along, int up, float radius, int color) {
            this.color = color;
            this.pose = pose;
            this.buffer = buffer;
            this.along = along;
            this.up = up;
            this.radius = radius;
            var rotation = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
            right = new Vector3f(radius, 0, 0).rotate(rotation);
            vertical = new Vector3f(0, radius, 0).rotate(rotation);
        }

        void graph(WellType type, float edge, float depth, double phase) {
            float half = type == WellType.SQUARE ? edge * .76f : edge * .94f;
            int steps = (int) Math.ceil((2 * edge + 9 * depth) / (radius * .44f));
            if (type == WellType.SQUARE) {
                line(-edge, depth, -half, depth);
                line(-half, depth, -half, -depth);
                line(-half, -depth, half, -depth);
                line(half, -depth, half, depth);
                line(half, depth, edge, depth);
            }
            // At half height, the branches of y = 2s² - 1 meet the wave at s = ±1/√2.
            float waveHalf = type == WellType.HARMONIC ? half / (float) Math.sqrt(2) : half;
            float amplitude = depth * .78f * (float) Math.cos(phase);
            int wave = FastColor.ARGB32.lerp(.68f, color, -1);
            for (int i = 0; i <= steps; i++) {
                float u = (float) i / steps, s = 2*u - 1;
                float y = amplitude * (float) Math.sin(u * 5 * Math.PI);
                if (type == WellType.HARMONIC) {
                    dot(s * half, depth * (2*s*s - 1), color);
                    y *= 1 - s*s;
                } else if (type == WellType.ATOMIC) {
                    float x = (float) Math.cos(u * 2 * Math.PI);
                    float offset = .42f * (float) Math.sin(u * 2 * Math.PI);
                    dot(half * x, depth * (.87f*x + offset), color);
                    dot(half * x, depth * (-.87f*x + offset), color);
                }
                dot(s * waveHalf, y, wave);
            }
            if (type == WellType.ATOMIC) dot(0, 0, -1);
        }

        void line(float x, float y, float endX, float endY) {
            int count = (int) Math.ceil(Math.hypot(endX - x, endY - y) / (radius * .4f));
            for (int i = 0; i <= count; i++) {
                float u = (float) i / count;
                dot(x + u * (endX - x), y + u * (endY - y), color);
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
