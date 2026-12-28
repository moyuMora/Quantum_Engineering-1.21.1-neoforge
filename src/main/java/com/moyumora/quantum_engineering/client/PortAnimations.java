package com.moyumora.quantum_engineering.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.network.PortMotion;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = QuantumEngineering.MODID, value = Dist.CLIENT)
public final class PortAnimations {
    private record Motion(PortMotion data, double start) {}
    private static final List<Motion> ACTIVE = new ArrayList<>();
    // Chunk meshes are built on worker threads. Never modify the client's actual block states.
    private static final Map<BlockPos, Motion> HIDDEN = new ConcurrentHashMap<>();
    private static ClientLevel world;

    public static boolean hidden(BlockPos pos, BlockState state) {
        if (HIDDEN.isEmpty()) return false;
        Motion motion = HIDDEN.get(pos);
        return motion != null && (motion.data.quantum() ? state.is(ModBlocks.QUANTUM.get()) : state == motion.data.original());
    }

    private static void rebuild(BlockPos pos) {
        // A touching face can belong to another section, including across chunk boundaries.
        var state = world.getBlockState(pos);
        Minecraft.getInstance().levelRenderer.blockChanged(world, pos, state, state, Block.UPDATE_IMMEDIATE);
    }

    private static final class FadingVertices extends VertexConsumerWrapper {
        private final float opacity;

        FadingVertices(VertexConsumer parent, float opacity) {
            super(parent);
            this.opacity = opacity;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return super.setColor(red, green, blue, Math.round(alpha * opacity));
        }
    }

    // The server has already placed the block. Its interior may have zero light even in daylight.
    private static int surfaceLight(PortMotion data) {
        int light = LevelRenderer.getLightColor(world, data.original(), data.pos());
        int block = LightTexture.block(light);
        int sky = LightTexture.sky(light);
        for (Direction face : Direction.values()) {
            int adjacent = LevelRenderer.getLightColor(world, data.pos().relative(face));
            block = Math.max(block, LightTexture.block(adjacent));
            sky = Math.max(sky, LightTexture.sky(adjacent));
        }
        return LightTexture.pack(block, sky);
    }

    private static void checkWorld() {
        var level = Minecraft.getInstance().level;
        if (level != world) {
            ACTIVE.clear();
            HIDDEN.clear();
            world = level;
        }
    }

    public static void start(PortMotion data) {
        checkWorld();
        if (world == null) return;
        Motion motion = new Motion(data, world.getGameTime()
                + (double) Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        // The motion packet can arrive before the server's batched chunk updates.
        // Mask both ends of a slide, including the old mesh on the source side of a section boundary.
        if (data.kind() == PortMotion.Kind.SLIDE) mask(data.pos().relative(data.face().getOpposite()), motion);
        mask(data.pos(), motion);
        ACTIVE.add(motion);
    }

    private static void mask(BlockPos pos, Motion motion) {
        var previous = HIDDEN.put(pos, motion);
        // In a chain an incoming block can replace one entering the next network in this same cell.
        if (previous != null && previous.data.kind() != PortMotion.Kind.ENTER) {
            ACTIVE.remove(previous);
            reveal(previous);
        }
        rebuild(pos);
    }

    private static void reveal(Motion motion) {
        var data = motion.data;
        if (HIDDEN.remove(data.pos(), motion)) rebuild(data.pos());
        if (data.kind() == PortMotion.Kind.SLIDE) {
            var source = data.pos().relative(data.face().getOpposite());
            if (HIDDEN.remove(source, motion)) rebuild(source);
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        checkWorld();
        if (world == null) return;
        ACTIVE.removeIf(motion -> {
            double age = world.getGameTime() - motion.start;
            if (age >= -1 && age < motion.data.duration()) return false;
            reveal(motion);
            return true;
        });
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || ACTIVE.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level != world || world == null) return;
        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        double now = world.getGameTime() + (double) event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Motion motion : ACTIVE) {
            var data = motion.data;
            float t = (float) Math.clamp((now - motion.start) / data.duration(), 0, 1);
            float scale = data.scale(t);
            if (scale < 0.001F) continue;
            var center = data.center(t).subtract(camera);
            boolean solid = !data.quantum() && data.original().isSolidRender(world, data.pos());
            int light = solid ? surfaceLight(data) : LevelRenderer.getLightColor(world, data.pos());
            pose.pushPose();
            pose.translate(center.x, center.y, center.z);
            pose.scale(scale, scale, scale);
            pose.translate(-0.5F, -0.5F, -0.5F);
            if (data.quantum()) {
                mc.getBlockRenderer().renderSingleBlock(ModBlocks.QUANTUM.get().defaultBlockState(),
                        pose, buffers, light, OverlayTexture.NO_OVERLAY);
                pose.translate(0.125, 0.125, 0.125);
                pose.scale(0.75F, 0.75F, 0.75F);
            }
            if (solid && scale < 1) {
                var layer = Sheets.translucentCullBlockSheet();
                var vertices = new FadingVertices(buffers.getBuffer(layer), scale);
                mc.getBlockRenderer().renderSingleBlock(data.original(), pose, ignored -> vertices, light,
                        OverlayTexture.NO_OVERLAY, ModelData.EMPTY, layer);
            } else {
                mc.getBlockRenderer().renderSingleBlock(data.original(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            }
            pose.popPose();
        }
    }
}
