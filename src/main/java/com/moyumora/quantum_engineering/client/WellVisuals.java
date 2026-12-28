package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.registry.ModSounds;
import com.moyumora.quantum_engineering.well.SquareWellStructure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/** Client-only membership, so a resize never rewrites the blocks in the world. */
@EventBusSubscriber(modid = QuantumEngineering.MODID, value = Dist.CLIENT)
public final class WellVisuals {
    private static final Map<SquareWellExciterEntity, SquareWellStructure> ACTIVE = new IdentityHashMap<>();
    private static final Map<SquareWellExciterEntity, SoundInstance> LOOPS = new IdentityHashMap<>();
    // Chunk compilation reads this on worker threads. Adjacent wells may share a wall.
    private static final Map<BlockPos, Integer> USERS = new ConcurrentHashMap<>();

    public static BlockState view(BlockPos pos, BlockState state) {
        if (USERS.isEmpty()) return state;
        if (state.is(ModBlocks.FRAME.get()) && USERS.containsKey(pos)) return Blocks.AIR.defaultBlockState();
        if ((state.is(ModBlocks.POTENTIAL_BARRIER_WALL.get()) || state.is(ModBlocks.INTERFACE.get())) && USERS.containsKey(pos))
            return state.setValue(BlockStateProperties.LIT, true);
        return state;
    }

    public static void update(SquareWellExciterEntity entity, SquareWellStructure next) {
        if (next == null || !entity.isWorking()) {
            var sound = LOOPS.remove(entity);
            if (sound != null) Minecraft.getInstance().getSoundManager().stop(sound);
        }
        var old = next == null ? ACTIVE.remove(entity) : ACTIVE.put(entity, next);
        if (Objects.equals(old, next)) return;
        if (old != null) change(old, -1);
        if (next != null) change(next, 1);
    }

    private static void change(SquareWellStructure structure, int delta) {
        var s = structure.shell();
        for (var p : BlockPos.betweenClosed(s.minX(), s.minY(), s.minZ(), s.maxX(), s.maxY(), s.maxZ())) {
            USERS.merge(p.immutable(), delta, (a, b) -> a + b == 0 ? null : a + b);
        }
        Minecraft.getInstance().levelRenderer.setBlocksDirty(s.minX(), s.minY(), s.minZ(), s.maxX(), s.maxY(), s.maxZ());
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (ACTIVE.isEmpty()) return;
        var mc = Minecraft.getInstance();
        var manager = mc.getSoundManager();
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        for (var machine : ACTIVE.keySet()) {
            if (!machine.isWorking()) continue;
            var pos = machine.getBlockPos();
            var sound = LOOPS.get(machine);
            if (!pos.closerToCenterThan(camera, 16)) {
                if (sound != null) manager.stop(LOOPS.remove(machine));
                continue;
            }
            // Also recover after a resource reload, without retrying muted audio every tick.
            if (sound != null && (machine.getLevel().getGameTime() % 20 != 0 || manager.isActive(sound))) continue;
            var center = pos.getCenter();
            sound = new SimpleSoundInstance(ModSounds.WELL_EXCITE.get().getLocation(), SoundSource.BLOCKS,
                    0.65F, 1F, SoundInstance.createUnseededRandom(), true, 0, SoundInstance.Attenuation.LINEAR,
                    center.x, center.y, center.z, false);
            LOOPS.put(machine, sound);
            manager.play(sound);
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            LOOPS.values().forEach(Minecraft.getInstance().getSoundManager()::stop);
            LOOPS.clear();
            ACTIVE.clear();
            USERS.clear();
        }
    }
}
