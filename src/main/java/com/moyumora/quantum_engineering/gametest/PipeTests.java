package com.moyumora.quantum_engineering.gametest;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.world.item.Items;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import com.moyumora.quantum_engineering.network.*;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.item.WrenchItem;
import com.moyumora.quantum_engineering.block.PortBlock;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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
    @GameTest(template = "empty")
    public static void registryNames(GameTestHelper h) {
        var pipe = ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "b36_pipe");
        var port = pipe.withPath("b36_port");
        h.assertTrue(pipe.equals(BuiltInRegistries.BLOCK.getKey(ModBlocks.PIPE.get())), "Pipe block ID");
        h.assertTrue(pipe.equals(BuiltInRegistries.ITEM.getKey(ModBlocks.PIPE.get().asItem())), "Pipe item ID");
        h.assertTrue(port.equals(BuiltInRegistries.ITEM.getKey(ModItems.PORT.get())), "Port item ID");
        h.assertTrue(BuiltInRegistries.BLOCK.get(pipe.withPath("block_36")) == ModBlocks.PIPE.get(), "Old pipe");
        h.assertTrue(BuiltInRegistries.ITEM.get(pipe.withPath("block_36")) == ModItems.PIPE.get(), "Old pipe item");
        h.assertTrue(BuiltInRegistries.ITEM.get(pipe.withPath("block_36_port")) == ModItems.PORT.get(), "Old port");
        h.succeed();
    }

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
        player.moveTo(p.getX() + .5, p.getY() + 1.1, p.getZ() + .5, 0, 90);
        var wrench = player.getMainHandItem();
        h.assertTrue(WrenchItem.mode(wrench) == WrenchItem.Mode.POINTER, "Default mode");
        NeoForge.EVENT_BUS.post(new LeftClickBlock(player, p, UP, LeftClickBlock.Action.START));
        h.assertTrue(PipeNetwork.at(level, p).ports().size() == 6, "Pointer broke panel");
        wrench.use(level, player, InteractionHand.MAIN_HAND);
        h.assertTrue(WrenchItem.mode(wrench) == WrenchItem.Mode.BREAK, "Break mode");
        h.runAfterDelay(6, () -> {
            NeoForge.EVENT_BUS.post(new LeftClickBlock(player, p, UP, LeftClickBlock.Action.START));
            h.assertTrue(PipeNetwork.at(level, p).ports().size() == 5 && !PipeBlock.port(level.getBlockState(p), UP),
                    "Wrong wrench target");
            player.moveTo(p.getX() + 2, p.getY() - 1.12, p.getZ() + .5, 90, 0);
            NeoForge.EVENT_BUS.post(new LeftClickBlock(player, p, EAST, LeftClickBlock.Action.START));
            h.assertTrue(PipeBlock.port(level.getBlockState(p), EAST), "Cooldown failed");
            var stone = Blocks.STONE.defaultBlockState();
            h.assertTrue(wrench.getDestroySpeed(stone) == ItemStack.EMPTY.getDestroySpeed(stone)
                    && !wrench.isCorrectToolForDrops(stone), "Wrench must mine stone like a bare hand");
            wrench.use(level, player, InteractionHand.MAIN_HAND);
            h.assertTrue(WrenchItem.mode(wrench) == WrenchItem.Mode.ADJUST, "Adjust mode");
            wrench.use(level, player, InteractionHand.MAIN_HAND);
            h.assertTrue(WrenchItem.mode(wrench) == WrenchItem.Mode.POINTER, "Cycle modes");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void wrenchKeepsPanels(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, pipe(WEST, EAST, DOWN));
        level.setBlockAndUpdate(p.north(), pipe(NORTH));
        h.assertTrue(PipeNetwork.at(level, p).ports().size() == 4, "Initial network");
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "pipe_wrench"));
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
        player.moveTo(p.getX() + .5, p.getY() + 1.1, p.getZ() + .5, 0, 90);
        NeoForge.EVENT_BUS.post(new LeftClickBlock(player, p, UP, LeftClickBlock.Action.START));
        var result = level.getBlockState(p);
        h.assertTrue(result.is(ModBlocks.PORT.get()), "Pipe was not converted to a panel block");
        for (Direction d : Direction.values()) {
            h.assertTrue(PipeBlock.port(result, d) == (d == WEST || d == EAST || d == DOWN), "Wrong panel on " + d);
        }
        h.assertTrue(PipeNetwork.at(level, p).ports().size() == 3
                && PipeNetwork.at(level, p.north()).ports().size() == 1, "Stale network after pipe removal");
        checkDrops(h, p, 0);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void ordinaryMiningDropsPanels(GameTestHelper h) {
        var level = h.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "pipe_miner"));
        player.setGameMode(GameType.SURVIVAL);
        for (int i = 0; i < 2; i++) {
            var p = h.absolutePos(new BlockPos(4 + i * 5, 2, 4));
            level.setBlockAndUpdate(p, pipe(EAST, UP, DOWN));
            player.setItemInHand(InteractionHand.MAIN_HAND, i == 0 ? ItemStack.EMPTY : new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(player.gameMode.destroyBlock(p) && level.isEmptyBlock(p), "Mining left panels behind");
            checkDrops(h, p, 3);
        }
        h.succeed();
    }

    private static void checkDrops(GameTestHelper h, BlockPos pos, int panels) {
        var stacks = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1))
                .stream().map(ItemEntity::getItem).toList();
        int pipes = stacks.stream().filter(s -> s.is(ModItems.PIPE.get())).mapToInt(ItemStack::getCount).sum();
        int ports = stacks.stream().filter(s -> s.is(ModItems.PORT.get())).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(pipes == 1 && ports == panels, "Unexpected drops: " + pipes + " pipes, " + ports + " panels");
    }

    @GameTest(template = "empty")
    public static void chainPushLimit(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 3));
        for (int count : new int[]{10, 11}) {
            var first = p.south((count - 10) * 3);
            var second = first.east(2);
            level.setBlockAndUpdate(first, pipe(WEST, EAST));
            level.setBlockAndUpdate(second, pipe(WEST, EAST));
            level.setBlockAndUpdate(first.west(), Blocks.GOLD_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(first.east(), Blocks.IRON_BLOCK.defaultBlockState());
            for (int i = 1; i <= count; i++) level.setBlockAndUpdate(second.east(i), Blocks.STONE.defaultBlockState());
            power(level, first.west(2), EAST);
        }
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(p.east(3)).is(Blocks.IRON_BLOCK)
                    && level.getBlockState(p.east(13)).is(Blocks.STONE), "12 across networks should pass");
            var blocked = p.south(3);
            h.assertTrue(level.getBlockState(blocked.west()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(blocked.east()).is(Blocks.IRON_BLOCK)
                    && level.isEmptyBlock(blocked.east(14)), "13 across networks must fail atomically");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sameNetworkReentry(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, pipe(WEST, EAST, UP));
        level.setBlockAndUpdate(p.east(2), pipe(WEST));
        for (int i = 0; i < 3; i++) level.setBlockAndUpdate(p.south().east(i), pipe());
        level.setBlockAndUpdate(p.west(), Blocks.GOLD_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(), Blocks.IRON_BLOCK.defaultBlockState());
        power(level, p.west(2), EAST);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.isEmptyBlock(p.above()) && level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(p.east()).is(Blocks.IRON_BLOCK), "Same-network entry leaked a branch");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void chainedNetworks(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        for (int x : new int[]{0, 2, 5}) level.setBlockAndUpdate(p.east(x), pipe(WEST, EAST));
        level.setBlockAndUpdate(p.west(), Blocks.GOLD_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(), Blocks.DIAMOND_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(3), Blocks.IRON_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(4), Blocks.STONE.defaultBlockState());
        power(level, p.west(2), EAST);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(p.east(3)).is(Blocks.DIAMOND_BLOCK)
                    && level.getBlockState(p.east(4)).is(Blocks.IRON_BLOCK)
                    && level.getBlockState(p.east(6)).is(Blocks.STONE), "Three-network push changed order");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void adjacentAndEmptyGap(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        for (int gap = 0; gap <= 1; gap++) {
            var a = p.south(3 * gap);
            var b = a.east(1 + gap);
            level.setBlockAndUpdate(a, pipe(WEST, EAST));
            level.setBlockAndUpdate(b, pipe(WEST, EAST));
            level.setBlockAndUpdate(a.west(), Blocks.GOLD_BLOCK.defaultBlockState());
            h.assertTrue(PipeNetwork.at(level, a).ports().size() == 2, "Adjacent panels merged networks");
            power(level, a.west(2), EAST);
        }
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK) && level.isEmptyBlock(p.east(2)),
                    "Touching panels illegally forwarded a block");
            h.assertTrue(level.getBlockState(p.south(3).east()).is(Blocks.GOLD_BLOCK)
                    && level.isEmptyBlock(p.south(3).east(3)), "Empty output gap was skipped");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void rejectReentry(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        // A -> B -> A, returning through a different pipe of the original component.
        level.setBlockAndUpdate(p, pipe(WEST, EAST));
        level.setBlockAndUpdate(p.south(), pipe());
        level.setBlockAndUpdate(p.south(2), pipe(EAST));
        level.setBlockAndUpdate(p.east(2), pipe(WEST));
        level.setBlockAndUpdate(p.east(2).south(), pipe());
        level.setBlockAndUpdate(p.east(2).south(2), pipe(WEST));
        level.setBlockAndUpdate(p.west(), Blocks.GOLD_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p.east().south(2), Blocks.IRON_BLOCK.defaultBlockState());
        power(level, p.west(2), EAST);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(p.east()).is(Blocks.STONE)
                    && level.getBlockState(p.east().south(2)).is(Blocks.IRON_BLOCK), "Cyclic push partly applied");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void standalonePanels(GameTestHelper h) {
        var level = h.getLevel();
        var support = new BlockPos(4, 2, 4);
        var first = h.absolutePos(support);
        var p = first.east();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PORT.get(), 2));
        level.setBlockAndUpdate(first, Blocks.STONE.defaultBlockState());
        h.useBlock(support, player, new BlockHitResult(first.getCenter().relative(EAST, .5), EAST, first, false));
        level.removeBlock(first, false);
        h.assertTrue(level.getBlockState(p).getBlock() instanceof PortBlock
                && PipeBlock.port(level.getBlockState(p), WEST), "Missing independent panel");
        h.useBlock(support.east(), player, new BlockHitResult(p.getCenter().relative(WEST, .375), EAST, p, false));
        h.assertTrue(PipeNetwork.at(level, p).ports().size() == 2, "Standalone pair");
        level.setBlockAndUpdate(first, Blocks.IRON_BLOCK.defaultBlockState());
        power(level, first.west(), EAST);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.IRON_BLOCK), "Panel pair did not transfer");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PIPE.get()));
            h.useBlock(support.east(), player, new BlockHitResult(p.getCenter().relative(WEST, .375), EAST, p, false));
            h.assertTrue(level.getBlockState(p).is(ModBlocks.PIPE.get())
                    && PipeNetwork.at(level, p).ports().size() == 2, "Lost panels on upgrade");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void adjustLink(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, pipe(WEST));
        level.setBlockAndUpdate(p.east(), pipe(EAST));
        h.assertTrue(PipeNetwork.at(level, p).ports().size() == 2, "Initial network");
        h.assertTrue(PipeBlock.toggle(level, p, EAST), "Disconnect");
        h.assertTrue(PipeNetwork.at(level, p.east()).ports().size() == 1
                && PipeNetwork.at(level, p).ports().size() == 1, "Disconnected graph still reachable");
        h.assertTrue(PipeBlock.toggle(level, p.east(), WEST)
                && PipeNetwork.at(level, p).ports().size() == 2, "Reconnect from reverse side");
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
