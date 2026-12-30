package com.moyumora.quantum_engineering.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.ProbabilityMachineBlock;
import com.moyumora.quantum_engineering.block.ProbabilityTransferBlock;
import com.moyumora.quantum_engineering.block.RandomAcceleratorEntity;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.item.WrenchItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import java.util.OptionalDouble;

@EventBusSubscriber(modid = QuantumEngineering.MODID, value = Dist.CLIENT)
public final class DetectorGuides {
    private static final RenderType GUIDES = RenderType.create("quantum_engineering_detector_guides",
            DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
                    .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.empty()))
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));
    private static BlockPos detector;
    private static ClientLevel world;
    private static long until;

    public static void transfer(BlockPos pos, Direction direction) {
        var engine = Minecraft.getInstance().particleEngine;
        for (boolean source : new boolean[]{true, false}) {
            var center = pos.relative(source ? direction.getOpposite() : direction).getCenter();
            var dust = new DustParticleOptions(source ? new Vector3f(.1F, 1F, .32F) : new Vector3f(.15F, .55F, 1F), .7F);
            for (int i = 0; i < 52; i++) {
                double y = (i + .5) / 26 - 1;
                double r = Math.sqrt(1 - y * y), angle = i * 2.399963;
                double x = r * Math.cos(angle), z = r * Math.sin(angle);
                double shell = .42 / Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
                double radius = source ? shell + .36 : shell, speed = source ? -.052 : .052;
                var particle = engine.createParticle(dust, center.x + radius * x, center.y + radius * y,
                        center.z + radius * z, 0, 0, 0);
                if (particle != null) {
                    particle.setLifetime(9);
                    particle.setParticleSpeed(x * speed, y * speed, z * speed);
                }
            }
        }
    }

    private static boolean supported(BlockState state) {
        return state.getBlock() instanceof ProbabilityMachineBlock || state.is(ModBlocks.ACCELERATOR.get());
    }

    @SubscribeEvent
    public static void point(RightClickBlock event) {
        if (event.getEntity() != Minecraft.getInstance().player) return;
        var stack = event.getItemStack();
        if (!stack.is(ModItems.WRENCH.get()) || WrenchItem.mode(stack) != WrenchItem.Mode.POINTER) return;
        var level = Minecraft.getInstance().level;
        if (level == null || !supported(level.getBlockState(event.getPos()))) return;
        detector = event.getPos().immutable();
        world = level;
        until = level.getGameTime() + 100;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || world == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level != world || world.getGameTime() >= until
                || !supported(world.getBlockState(detector))) {
            world = null;
            return;
        }
        var camera = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        var lines = buffers.getBuffer(GUIDES);
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(event.getModelViewMatrix());
        var state = world.getBlockState(detector);
        boolean accelerator = state.is(ModBlocks.ACCELERATOR.get());
        for (int index = 0; index < (accelerator ? 1 : 2); index++) {
            var pos = accelerator ? RandomAcceleratorEntity.target(state, detector)
                    : ProbabilityMachineBlock.input(state, detector, index == 0);
            var box = new AABB(pos).deflate(0.31).move(-camera.x, -camera.y, -camera.z);
            boolean empty = world.isEmptyBlock(pos);
            boolean blue = !accelerator && (!(state.getBlock() instanceof ProbabilityTransferBlock)
                    || state.getValue(ProbabilityTransferBlock.REVERSED) == (index == 0));
            if (accelerator) LevelRenderer.renderLineBox(pose, lines, box,
                    empty ? 1F : .78F, empty ? .88F : .57F, empty ? .19F : .04F, 1F);
            else if (blue) LevelRenderer.renderLineBox(pose, lines, box, 0.1F, empty ? .62F : .24F, empty ? 1F : .62F, 1F);
            else LevelRenderer.renderLineBox(pose, lines, box, empty ? 0.19F : 0.02F,
                    empty ? 1F : 0.49F, empty ? 0.39F : 0.19F, 1F);
        }
        pose.popPose();
        // NO_DEPTH_TEST leaves the previous depth state untouched in 1.21.1.
        RenderSystem.disableDepthTest();
        try {
            buffers.endBatch(GUIDES);
        } finally {
            RenderSystem.enableDepthTest();
        }
    }
}
