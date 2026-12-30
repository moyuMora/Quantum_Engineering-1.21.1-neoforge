package com.moyumora.quantum_engineering.worldgen;

import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;

/** Vanilla ore size controls an ellipsoid, not the number of ore blocks. */
public final class CryogenicOreFeature extends Feature<NoneFeatureConfiguration> {
    public CryogenicOreFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var random = context.random();
        var origin = context.origin();
        boolean mountain = level.getBiome(origin).is(Tags.Biomes.IS_MOUNTAIN);
        int size = 1 + random.nextInt(mountain ? 12 : 8);
        int ceiling = mountain ? 64 : 32;
        var frontier = new ArrayList<BlockPos>();
        var seen = new HashSet<BlockPos>();
        var vein = new LinkedHashMap<BlockPos, BlockState>();
        frontier.add(origin);
        seen.add(origin);
        while (!frontier.isEmpty() && vein.size() < size) {
            var pos = frontier.remove(random.nextInt(frontier.size()));
            if (pos.getY() < -32 || pos.getY() > ceiling || !level.ensureCanWrite(pos)) continue;
            var host = level.getBlockState(pos);
            Block ore;
            if (host.is(BlockTags.STONE_ORE_REPLACEABLES)) ore = ModBlocks.CRYOGENIC_METAL_ORE.get();
            else if (host.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES)) ore = ModBlocks.DEEPSLATE_CRYOGENIC_METAL_ORE.get();
            else continue;
            var biome = level.getBiome(pos);
            if (!biome.is(Tags.Biomes.IS_COLD_OVERWORLD) || biome.is(Tags.Biomes.IS_MOUNTAIN) != mountain) continue;
            vein.put(pos, ore.defaultBlockState());
            for (var direction : Direction.values()) {
                var next = pos.relative(direction);
                if (seen.add(next)) frontier.add(next);
            }
        }
        // Never turn a failed large vein into a smaller, more frequent one.
        if (vein.size() != size) return false;
        vein.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS));
        return true;
    }
}
