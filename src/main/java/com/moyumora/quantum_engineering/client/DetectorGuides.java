package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.ProbabilityObserverBlock;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.item.WrenchItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;

@EventBusSubscriber(modid = QuantumEngineering.MODID, value = Dist.CLIENT)
public final class DetectorGuides {
    private static BlockPos detector;
    private static ClientLevel world;
    private static long until;

    @SubscribeEvent(receiveCanceled = true)
    public static void point(LeftClickBlock event) {
        if (event.getAction() != LeftClickBlock.Action.START || event.getEntity() != Minecraft.getInstance().player) return;
        var stack = event.getEntity().getMainHandItem();
        if (!stack.is(ModItems.WRENCH.get()) || WrenchItem.mode(stack) != WrenchItem.Mode.POINTER) return;
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getBlockState(event.getPos()).getBlock() instanceof ProbabilityObserverBlock)) return;
        detector = event.getPos().immutable();
        world = level;
        until = level.getGameTime() + 100;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || world == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level != world || world.getGameTime() >= until
                || !(world.getBlockState(detector).getBlock() instanceof ProbabilityObserverBlock)) {
            world = null;
            return;
        }
        var camera = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        var lines = buffers.getBuffer(RenderType.lines());
        for (int index = 0; index < 2; index++) {
            var pos = ProbabilityObserverBlock.input(world.getBlockState(detector), detector, index == 0);
            if (world.isEmptyBlock(pos)) {
                var box = new AABB(pos).deflate(0.31).move(-camera.x, -camera.y, -camera.z);
                LevelRenderer.renderLineBox(event.getPoseStack(), lines, box, 0.19F, 1F, 0.39F, 1F);
            }
        }
        buffers.endBatch(RenderType.lines());
    }
}
