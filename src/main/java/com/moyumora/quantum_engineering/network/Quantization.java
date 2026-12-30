package com.moyumora.quantum_engineering.network;

import com.moyumora.quantum_engineering.Config;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.RollerBlock;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.capabilities.Capabilities;

import java.util.UUID;

public final class Quantization {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "unquantifiable");
    public static final TagKey<Block> BLOCKS = TagKey.create(Registries.BLOCK, ID);
    public static final TagKey<Item> ITEMS = TagKey.create(Registries.ITEM, ID);

    // A roller's transient spin is client-only. Its entire persistent state fits in BlockState.
    static boolean canStore(BlockState state) {
        return !state.isAir() && (!state.hasBlockEntity() || state.getBlock() instanceof RollerBlock);
    }

    public static boolean allowed(ServerLevel level, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        if (!canStore(state) || state.is(BLOCKS) || block instanceof WorldlyContainerHolder
                || block instanceof LiquidBlock || !state.getFluidState().isEmpty()
                || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || state.getOptionalValue(BlockStateProperties.SLAB_TYPE).orElse(null) == SlabType.DOUBLE
                || block instanceof PistonBaseBlock && state.getValue(PistonBaseBlock.EXTENDED)
                || state.getDestroySpeed(level, pos) < 0) return false;

        Item item = block.asItem();
        if (BuiltInRegistries.ITEM.wrapAsHolder(item).is(ITEMS)) return false;
        var extra = Config.UNQUANTIFIABLE.get();
        if (!extra.isEmpty() && (extra.contains(BuiltInRegistries.BLOCK.getKey(block).toString())
                || extra.contains(BuiltInRegistries.ITEM.getKey(item).toString()))) return false;

        var shape = state.getCollisionShape(level, pos);
        if (!shape.isEmpty() && !state.is(BlockTags.FENCES) && !state.is(BlockTags.FENCE_GATES)) {
            var box = shape.bounds();
            if (box.minX < 0 || box.minY < 0 || box.minZ < 0 || box.maxX > 1 || box.maxY > 1 || box.maxZ > 1) return false;
        }
        // Mods can expose storage without a block entity, sometimes only on one face.
        if (level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) != null) return false;
        for (Direction face : Direction.values()) {
            if (block instanceof PipeBlock && PipeBlock.port(state, face)) return false;
            if (level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face) != null) return false;
        }
        return true;
    }

    public static boolean split(ServerLevel level, BlockPos source, BlockPos target) {
        if (!level.isInWorldBounds(source) || !level.isInWorldBounds(target)
                || !level.getWorldBorder().isWithinBounds(source) || !level.getWorldBorder().isWithinBounds(target)
                || !level.hasChunkAt(source) || !level.hasChunkAt(target)) return false;
        var empty = level.getBlockState(target);
        var original = level.getBlockState(source);
        if (!empty.isAir() || !allowed(level, source, original)) return false;

        // Publish both branches before notifying neighbors, including gravity and redstone updates.
        var quantum = ModBlocks.QUANTUM.get().defaultBlockState();
        if (!level.setBlock(target, quantum, Block.UPDATE_KNOWN_SHAPE)) return false;
        if (!level.setBlock(source, quantum, Block.UPDATE_KNOWN_SHAPE)) {
            level.setBlock(target, empty, Block.UPDATE_KNOWN_SHAPE);
            return false;
        }
        var branch = new Branch(UUID.randomUUID(), original, Fraction.ONE.divide(2));
        var data = QuantumData.get(level);
        data.register(level, source, branch);
        data.register(level, target, branch);
        level.markAndNotifyBlock(source, level.getChunkAt(source), original, quantum, Block.UPDATE_ALL, Block.UPDATE_LIMIT);
        level.markAndNotifyBlock(target, level.getChunkAt(target), empty, quantum, Block.UPDATE_ALL, Block.UPDATE_LIMIT);
        return true;
    }
}
