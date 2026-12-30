package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.registry.ModAttachments;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.capabilities.Capabilities;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class MachineSilencing {
    private MachineSilencing() {}
    private static final ThreadLocal<BlockPos> QUIET_OUTPUT = new ThreadLocal<>();

    // Some machines emit their sound and game event at the output instead of the source.
    public static <T> T atQuietOutput(BlockPos target, Supplier<T> action) {
        var previous = QUIET_OUTPUT.get();
        QUIET_OUTPUT.set(target);
        try {
            return action.get();
        } finally {
            if (previous == null) QUIET_OUTPUT.remove();
            else QUIET_OUTPUT.set(previous);
        }
    }

    static boolean quietAt(BlockPos pos) {
        return pos.equals(QUIET_OUTPUT.get());
    }

    public static boolean supports(Level level, BlockPos pos, BlockState state) {
        if (state.hasProperty(ModSounds.MUFFLED)) return true;
        var block = state.getBlock();
        if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("minecraft")) return false;
        return block instanceof PistonBaseBlock || block instanceof CampfireBlock
                || block instanceof EnderChestBlock || block instanceof LecternBlock
                || block instanceof JukeboxBlock || block instanceof DecoratedPotBlock
                || block instanceof WorldlyContainerHolder || level.getBlockEntity(pos) instanceof Container
                || state.hasBlockEntity() && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) != null;
    }

    public static boolean apply(Level level, BlockPos pos, BlockState state) {
        if (state.hasProperty(ModSounds.MUFFLED)) {
            return !state.getValue(ModSounds.MUFFLED)
                    && level.setBlock(pos, state.setValue(ModSounds.MUFFLED, true), Block.UPDATE_CLIENTS);
        }
        if (isTaped(level, pos)) return false;
        var chunk = level.getChunkAt(pos);
        var positions = new ArrayList<>(chunk.getData(ModAttachments.TAPED));
        positions.add(pos.immutable());
        chunk.setData(ModAttachments.TAPED, List.copyOf(positions));
        return true;
    }

    public static void replaced(LevelChunk chunk, BlockPos pos, BlockState old, BlockState next) {
        var positions = chunk.getExistingDataOrNull(ModAttachments.TAPED);
        if (positions == null || !positions.contains(pos)) return;
        // A retracting piston temporarily replaces its base with a moving piston.
        if ((old.getBlock() instanceof PistonBaseBlock && old.getValue(PistonBaseBlock.EXTENDED)
                && next.is(Blocks.MOVING_PISTON))
                || (old.is(Blocks.MOVING_PISTON) && next.getBlock() instanceof PistonBaseBlock)) return;
        if (positions.size() == 1) chunk.removeData(ModAttachments.TAPED);
        else chunk.setData(ModAttachments.TAPED, positions.stream().filter(p -> !p.equals(pos)).toList());
    }

    private static boolean marked(Level level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        var positions = chunk.getExistingDataOrNull(ModAttachments.TAPED);
        return positions != null && positions.contains(pos);
    }

    public static boolean isTaped(Level level, BlockPos pos) {
        if (marked(level, pos)) return true;
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            return marked(level, pos.relative(ChestBlock.getConnectedDirection(state)));
        }
        return false;
    }

    public static boolean suppresses(Level level, BlockPos pos, Holder<GameEvent> event) {
        if (event.is(GameEvent.BLOCK_PLACE) || event.is(GameEvent.FLUID_PICKUP) || event.is(GameEvent.FLUID_PLACE)
                || event.is(GameEvent.ENTITY_PLACE) || event.is(GameEvent.PROJECTILE_SHOOT)) {
            return quietAt(pos) || (marked(level, pos) && level.getBlockState(pos).getBlock() instanceof DispenserBlock);
        }
        if (!(event.is(GameEvent.BLOCK_ACTIVATE) || event.is(GameEvent.BLOCK_DEACTIVATE)
                || event.is(GameEvent.BLOCK_OPEN) || event.is(GameEvent.BLOCK_CLOSE)
                || event.is(GameEvent.CONTAINER_OPEN) || event.is(GameEvent.CONTAINER_CLOSE)
                || event.is(GameEvent.BLOCK_CHANGE) || event.is(GameEvent.JUKEBOX_PLAY)
                || event.is(GameEvent.JUKEBOX_STOP_PLAY) || event.is(GameEvent.NOTE_BLOCK_PLAY))) return false;
        return quietAt(pos) || isTaped(level, pos) || level.hasChunkAt(pos)
                && level.getBlockState(pos).getOptionalValue(ModSounds.MUFFLED).orElse(false);
    }
}
