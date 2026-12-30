package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import com.moyumora.quantum_engineering.block.LevelOneWellBlock;
import com.moyumora.quantum_engineering.block.SquareWellExciterBlock;
import com.moyumora.quantum_engineering.well.WellType;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.registry.ModSounds;
import com.moyumora.quantum_engineering.well.SquareWellStructure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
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
    private static final Map<BlockPos, Theme> USERS = new ConcurrentHashMap<>();

    public static int color(WellType type) {
        return switch (type) {
            case SQUARE -> 0xFF59BEFF;
            case HARMONIC -> 0xFFFFD353;
            case ATOMIC -> 0xFFD78AFF;
        };
    }

    // Mix the light from shared walls independently of chunk load order.
    private record Theme(int red, int green, int blue, int count) {
        Theme(int argb, int delta) {
            this((argb >> 16 & 255) * delta, (argb >> 8 & 255) * delta, (argb & 255) * delta, delta);
        }
        Theme add(Theme other) {
            int n = count + other.count;
            return n == 0 ? null : new Theme(red + other.red, green + other.green, blue + other.blue, n);
        }
        int rgb() { return 0xFF000000 | red / count << 16 | green / count << 8 | blue / count; }
    }

    public static void registerColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, index) -> {
            if (pos == null || !state.getValue(BlockStateProperties.LIT)) return -1;
            if (state.getBlock() instanceof SquareWellExciterBlock exciter) return color(exciter.type());
            var theme = USERS.get(pos);
            return theme == null ? -1 : theme.rgb();
        }, ModBlocks.POTENTIAL_BARRIER_WALL.get(), ModBlocks.INTERFACE.get(), ModBlocks.EXCITER.get(),
                ModBlocks.HARMONIC_EXCITER.get(), ModBlocks.ATOMIC_EXCITER.get(), ModBlocks.WELL_1D.get(),
                ModBlocks.WELL_2D.get(), ModBlocks.WELL_3D.get());
    }

    public static BlockState view(BlockPos pos, BlockState state) {
        if (USERS.isEmpty()) return state;
        if (state.is(ModBlocks.FRAME.get()) && USERS.containsKey(pos)) return Blocks.AIR.defaultBlockState();
        if ((state.is(ModBlocks.POTENTIAL_BARRIER_WALL.get()) || state.is(ModBlocks.INTERFACE.get())
                || state.getBlock() instanceof LevelOneWellBlock) && USERS.containsKey(pos))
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
        if (old != null) change(old, entity.type(), -1);
        if (next != null) change(next, entity.type(), 1);
    }

    private static void change(SquareWellStructure structure, WellType type, int delta) {
        var light = new Theme(color(type), delta);
        var s = structure.shell();
        for (var p : BlockPos.betweenClosed(s.minX(), s.minY(), s.minZ(), s.maxX(), s.maxY(), s.maxZ())) {
            if (delta > 0) USERS.merge(p.immutable(), light, Theme::add);
            else USERS.computeIfPresent(p, (key, theme) -> theme.add(light));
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
            var eventSound = switch (machine.type()) {
                case SQUARE -> ModSounds.WELL_EXCITE;
                case HARMONIC -> ModSounds.HARMONIC_EXCITE;
                case ATOMIC -> ModSounds.ATOMIC_EXCITE;
            };
            sound = new MachineLoop(machine, eventSound.get(), 0.65F);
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
