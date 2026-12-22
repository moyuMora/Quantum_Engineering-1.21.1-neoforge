package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import com.moyumora.quantum_engineering.network.*;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.item.ModItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.*;
import static net.minecraft.core.Direction.*;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class PipeTests {
    private static BlockState pipe(Direction... faces) {
        var state = ModBlocks.PIPE.get().defaultBlockState();
        for (Direction d : faces) state = state.setValue(PipeBlock.FACES.get(d), PipeBlock.Face.PORT);
        return state;
    }

    private static void power(ServerLevel level, BlockPos pos, Direction d) {
        level.setBlockAndUpdate(pos, Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, d));
        level.setBlockAndUpdate(pos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
    }

    private static BlockPos setup(GameTestHelper h, Block input) {
        ServerLevel level = h.getLevel();
        BlockPos p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, pipe(WEST, NORTH, SOUTH));
        level.setBlockAndUpdate(p.west(), input.defaultBlockState());
        power(level, p.west(2), EAST);
        return p;
    }

    @GameTest(template = "empty")
    public static void simultaneousMerge(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.GOLD_BLOCK);
        h.runAfterDelay(6, () -> {
            level.setBlockAndUpdate(p, pipe(EAST, NORTH, SOUTH));
            power(level, p.north(2), SOUTH);
            power(level, p.south(2), NORTH);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.GOLD_BLOCK), "Two pistons failed to merge");
            h.assertTrue(level.getBlockState(p.north()).is(Blocks.PISTON_HEAD)
                    && level.getBlockState(p.south()).is(Blocks.PISTON_HEAD), "Both pistons must extend");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void simultaneousConflict(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.GOLD_BLOCK);
        level.setBlockAndUpdate(p.north(), Blocks.GOLD_BLOCK.defaultBlockState());
        power(level, p.north(2), SOUTH);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.north()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK)
                    && level.isEmptyBlock(p.south()), "Unrelated equal blocks must not merge");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void simultaneousExtraExit(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.GOLD_BLOCK);
        h.runAfterDelay(6, () -> {
            level.setBlockAndUpdate(p, pipe(EAST, UP, NORTH, SOUTH));
            power(level, p.north(2), SOUTH);
            power(level, p.south(2), NORTH);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(branch(h, p.north()).equals(branch(h, p.south()))
                    && level.isEmptyBlock(p.east()) && level.isEmptyBlock(p.above()), "Multiple exits must block merge");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void splitAgain(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.DIAMOND_BLOCK);
        var q = p.north().east();
        h.runAfterDelay(6, () -> {
            level.setBlockAndUpdate(q, pipe(WEST, UP, EAST));
            power(level, p.north().west(), EAST);
        });
        h.runAfterDelay(12, () -> {
            var quarter = branch(h, q.east());
            h.assertTrue(quarter.probability().equals(Fraction.ONE.divide(4))
                    && quarter.equals(branch(h, q.above()))
                    && QuantumData.get(level).valid(level, q.east(), quarter), "Bad recursive split");
            level.removeBlock(p.north().west().below(), false);
        });
        h.runAfterDelay(18, () -> {
            h.assertTrue(branch(h, p.north()).equals(branch(h, p.south())), "Expected two halves");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void installAndRemove(GameTestHelper h) {
        var level = h.getLevel();
        var local = new BlockPos(4, 2, 4);
        var p = h.absolutePos(local);
        level.setBlockAndUpdate(p, pipe());
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PORT.get(), 6));
        for (Direction d : Direction.values()) {
            var hit = new BlockHitResult(p.getCenter().relative(d, 0.125), d, p, false);
            h.useBlock(local, player, hit);
            h.assertTrue(PipeBlock.port(level.getBlockState(p), d), "Failed mounting " + d);
        }
        h.assertTrue(player.getMainHandItem().isEmpty(), "Port consumption");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        h.useBlock(local, player, new BlockHitResult(p.getCenter().relative(UP, 0.5), UP, p, false));
        h.assertTrue(PipeNetwork.at(level, p).ports().size() == 5 && !PipeBlock.port(level.getBlockState(p), UP),
                "Wrong wrench target");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void playerBreak(GameTestHelper h) {
        observe(h, false);
    }

    @GameTest(template = "empty")
    public static void explosionBreak(GameTestHelper h) {
        observe(h, true);
    }

    private static void observe(GameTestHelper h, boolean blast) {
        var level = h.getLevel();
        var p = setup(h, Blocks.DIAMOND_BLOCK);
        h.runAfterDelay(6, () -> {
            var pos = p.north();
            var state = level.getBlockState(pos);
            h.assertTrue(state.getCollisionShape(level, pos).isEmpty(), "Quantum collision");
            if (blast) {
                var explosion = new Explosion(level, null, pos.getX(), pos.getY(), pos.getZ(), 1, false,
                        Explosion.BlockInteraction.DESTROY);
                state.onExplosionHit(level, pos, explosion, (drop, at) -> Block.popResource(level, at, drop));
            } else {
                state.onDestroyedByPlayer(level, pos, h.makeMockPlayer(GameType.SURVIVAL), true, level.getFluidState(pos));
            }
            int drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                    item -> item.getItem().is(Blocks.DIAMOND_BLOCK.asItem())).size();
            int restored = level.getBlockState(p.south()).is(Blocks.DIAMOND_BLOCK) ? 1 : 0;
            h.assertTrue(drops + restored == 1 && level.isEmptyBlock(pos)
                    && !level.getBlockState(p.south()).is(ModBlocks.QUANTUM.get()), "Invalid observation result");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void partialMerge(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.DIAMOND_BLOCK);
        level.setBlockAndUpdate(p, pipe(WEST, NORTH, SOUTH, EAST));
        h.runAfterDelay(6, () -> {
            h.assertTrue(branch(h, p.east()).probability().equals(Fraction.ONE.divide(3)), "Expected a third");
            power(level, p.east().below(), UP);
        });
        h.runAfterDelay(12, () -> level.removeBlock(p.west(2).below(), false));
        h.runAfterDelay(18, () -> {
            var merged = branch(h, p.west());
            var other = branch(h, p.east().above());
            h.assertTrue(merged.probability().equals(Fraction.parse("2/3"))
                    && other.probability().equals(Fraction.parse("1/3"))
                    && QuantumData.get(level).valid(level, p.west(), merged), "Partial merge lost probability");
            level.destroyBlock(p.west(), true);
            int drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(p.west()).inflate(1),
                    item -> item.getItem().is(Blocks.DIAMOND_BLOCK.asItem())).size();
            int restored = level.getBlockState(p.east().above()).is(Blocks.DIAMOND_BLOCK) ? 1 : 0;
            h.assertTrue(drops + restored == 1, "Unequal weights must still yield one result");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void noExit(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.STONE);
        level.setBlockAndUpdate(p.north(), Blocks.OBSIDIAN.defaultBlockState());
        level.setBlockAndUpdate(p.south(), Blocks.BEDROCK.defaultBlockState());
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.STONE)
                    && !level.getBlockState(p.west(2)).getValue(PistonBaseBlock.EXTENDED), "Input lost without exits");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void mixedPull(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.IRON_BLOCK);
        h.runAfterDelay(6, () -> {
            level.setBlockAndUpdate(p, pipe(WEST, NORTH, SOUTH, EAST));
            level.setBlockAndUpdate(p.east(), Blocks.IRON_BLOCK.defaultBlockState());
            level.removeBlock(p.west(2).below(), false);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.IRON_BLOCK) && level.isEmptyBlock(p.west())
                    && branch(h, p.north()).equals(branch(h, p.south())), "Mixed inputs must not pull");
            h.succeed();
        });
    }

    private static Branch branch(GameTestHelper h, BlockPos pos) {
        h.assertTrue(h.getLevel().getBlockEntity(pos) instanceof QuantumBlockEntity, "Missing branch " + pos);
        return ((QuantumBlockEntity) h.getLevel().getBlockEntity(pos)).branch();
    }

    @GameTest(template = "empty")
    public static void splitSavePull(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos p = setup(h, Blocks.GOLD_BLOCK);
        h.runAfterDelay(6, () -> {
            Branch north = branch(h, p.north());
            h.assertTrue(north.equals(branch(h, p.south())) && north.probability().equals(Fraction.ONE.divide(2)), "Bad split");
            var tag = QuantumData.get(level).save(new CompoundTag(), level.registryAccess());
            h.assertTrue(QuantumData.load(tag, level.registryAccess()).valid(level, p.north(), north), "Save roundtrip");
            level.removeBlock(p.west(2).below(), false);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK), "Failed to merge");
            h.assertTrue(level.isEmptyBlock(p.north()) && level.isEmptyBlock(p.south()), "Leftover branch");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void blockedPortAndSinglePull(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.STONE);
        level.setBlockAndUpdate(p.north(), Blocks.OBSIDIAN.defaultBlockState());
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.south()).is(Blocks.STONE), "One exit must produce original");
            level.removeBlock(p.west(2).below(), false);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.STONE) && level.isEmptyBlock(p.south()), "Single pull");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void moveThenObserve(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.DIAMOND_BLOCK);
        h.runAfterDelay(6, () -> power(level, p.north().west(), EAST));
        h.runAfterDelay(12, () -> {
            var next = p.north().east();
            var value = branch(h, next);
            h.assertTrue(QuantumData.get(level).valid(level, next, value), "Lost position after piston push");
            level.destroyBlock(next, true);
            int drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(next).inflate(1),
                    item -> item.getItem().is(Blocks.DIAMOND_BLOCK.asItem())).size();
            int restored = level.getBlockState(p.south()).is(Blocks.DIAMOND_BLOCK) ? 1 : 0;
            h.assertTrue(drops + restored == 1 && level.isEmptyBlock(next)
                    && !level.getBlockState(p.south()).is(ModBlocks.QUANTUM.get()), "Observation must yield exactly one block");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void missingBranch(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.EMERALD_BLOCK);
        h.runAfterDelay(6, () -> {
            level.setBlockAndUpdate(p.north(), Blocks.AIR.defaultBlockState());
            h.assertTrue(!QuantumData.get(level).valid(level, p.south(), branch(h, p.south())), "Accepted illegal removal");
            level.destroyBlock(p.south(), true);
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(2)).isEmpty()
                    && level.isEmptyBlock(p.north()) && level.isEmptyBlock(p.south()), "Illegal reward");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void topology(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p.west(), pipe(WEST));
        level.setBlockAndUpdate(p.east(), pipe(EAST));
        h.assertTrue(PipeNetwork.at(level, p.west()).ports().size() == 1, "Disconnected");
        level.setBlockAndUpdate(p, pipe());
        h.assertTrue(PipeNetwork.at(level, p.west()).ports().size() == 2, "Merge");
        level.setBlockAndUpdate(p, pipe(UP));
        h.assertTrue(PipeNetwork.at(level, p.east()).ports().size() == 3, "Attach port");
        level.removeBlock(p, false);
        h.assertTrue(PipeNetwork.at(level, p.east()).ports().size() == 1, "Split");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void refuseStickyInputs(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.HONEY_BLOCK);
        var q = p.east(6);
        level.setBlockAndUpdate(q, pipe(WEST, EAST));
        level.setBlockAndUpdate(q.west(), Blocks.SLIME_BLOCK.defaultBlockState());
        power(level, q.west(2), EAST);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.HONEY_BLOCK)
                    && level.getBlockState(q.west()).is(Blocks.SLIME_BLOCK), "Sticky block passed port");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void pushLimit(GameTestHelper h) {
        var level = h.getLevel();
        for (int count : new int[]{11, 12}) {
            var p = h.absolutePos(new BlockPos(4, 2, count == 11 ? 2 : 6));
            level.setBlockAndUpdate(p, pipe(WEST, EAST));
            level.setBlockAndUpdate(p.west(), Blocks.IRON_BLOCK.defaultBlockState());
            for (int i = 1; i <= count; i++) level.setBlockAndUpdate(p.east(i), Blocks.STONE.defaultBlockState());
            power(level, p.west(2), EAST);
        }
        h.runAfterDelay(6, () -> {
            var p = h.absolutePos(new BlockPos(4, 2, 2));
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.IRON_BLOCK)
                    && level.getBlockState(p.east(12)).is(Blocks.STONE), "12 must move");
            h.assertTrue(level.getBlockState(p.south(4).west()).is(Blocks.IRON_BLOCK)
                    && level.isEmptyBlock(p.south(4).east(13)), "13 must not move");
            h.succeed();
        });
    }
}
