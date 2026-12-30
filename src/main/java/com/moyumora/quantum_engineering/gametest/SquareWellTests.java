package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.AdjustableBlock;
import com.moyumora.quantum_engineering.block.OrientedMachineBlock;
import com.moyumora.quantum_engineering.block.LogisticsInterfaceBlock;
import com.moyumora.quantum_engineering.block.LogisticsInterfaceEntity;
import com.moyumora.quantum_engineering.block.SquareWellExciterBlock;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.item.WrenchItem;
import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.menu.SquareWellMenu;
import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.registry.ModComponents;
import com.moyumora.quantum_engineering.well.SquareWellStructure;
import com.moyumora.quantum_engineering.well.WellLevels;
import com.moyumora.quantum_engineering.well.WellType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class SquareWellTests {
    private static final Fraction SIXTH = Fraction.ONE.divide(6);

    private static ItemStack sample() {
        return QuantumObjectItem.fromPair(Fraction.parse("5/6"), SIXTH);
    }

    private static void layer(ServerLevel level, BlockPos origin, String... rows) {
        for (int z = 0; z < rows.length; z++) {
            for (int x = 0; x < rows[z].length(); x++) {
                Block block = switch (rows[z].charAt(x)) {
                    case 'a' -> ModBlocks.FRAME.get();
                    case 'b' -> ModBlocks.POTENTIAL_BARRIER_WALL.get();
                    case 'c' -> ModBlocks.BARRIER_GLASS.get();
                    case 'i' -> ModBlocks.INTERFACE.get();
                    case 'd' -> ModBlocks.EXCITER.get();
                    case 's' -> ModBlocks.COLORED_GLASS.get(DyeColor.BLUE).get();
                    case '.' -> Blocks.AIR;
                    default -> throw new IllegalArgumentException(rows[z]);
                };
                level.setBlockAndUpdate(origin.offset(x, 0, z), block.defaultBlockState());
            }
        }
    }

    private static SquareWellStructure largest(ServerLevel level, BlockPos controller, SquareWellStructure previous) {
        var match = SquareWellStructure.largest(level, controller, previous);
        return match == null ? null : match.structure();
    }

    private static void expect(GameTestHelper h, BlockPos pos, WellLevels expected) {
        var well = largest(h.getLevel(), pos, null);
        var actual = well == null ? WellLevels.NONE : well.limits();
        h.assertTrue(actual.equals(expected), "Expected " + expected + ", got " + actual);
    }

    private static void size(GameTestHelper h, BlockPos pos, int x, int y, int z, int axes) {
        var well = largest(h.getLevel(), pos, null);
        h.assertTrue(well != null && well.core().getXSpan() == x && well.core().getYSpan() == y
                && well.core().getZSpan() == z && well.axes() == axes,
                "Expected " + x + "x" + y + "x" + z + " axes " + axes + ", got " + well);
    }

    @GameTest(template = "empty")
    public static void wrenchOnSharedInterface(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 3, 4));
        layer(level, p, "daiaad");
        var a = (SquareWellExciterEntity) level.getBlockEntity(p);
        var b = (SquareWellExciterEntity) level.getBlockEntity(p.east(5));
        a.rescan();
        b.rescan();
        var pos = p.east(2);
        var port = (LogisticsInterfaceEntity) level.getBlockEntity(pos);
        ModBlocks.INTERFACE.get().switchMode(level, pos, port.getBlockState());
        port.setMark(2, sample());
        port.setMatchNbt(true);
        port.setItem(5, harmonic(2, 0, 0));
        var previous = port.getBlockState();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, new ItemStack(ModItems.WRENCH.get()));
        WrenchItem.cycle(player, hand);
        WrenchItem.cycle(player, hand);
        player.moveTo(pos.getX() + .5, pos.getY() - 1.12, pos.getZ() - 2, 0, 0);
        var hit = (BlockHitResult) player.pick(player.blockInteractionRange(), 1, false);
        h.assertTrue(hit.getBlockPos().equals(pos) && hit.getDirection() == previous.getValue(LogisticsInterfaceBlock.FACING),
                "Did not aim at the interface front");
        player.getMainHandItem().onItemUseFirst(new UseOnContext(player, hand, hit));
        var rotated = level.getBlockState(pos);
        h.assertTrue(rotated != previous && rotated.getValue(AdjustableBlock.ROLL) == 1
                && rotated.getValue(LogisticsInterfaceBlock.FACING) == Direction.NORTH, "Interface front did not rotate");
        h.assertTrue(level.getBlockEntity(pos) == port && port.output() && port.matchNbt()
                && ItemStack.matches(port.mark(2), sample()) && ItemStack.matches(port.getItem(5), harmonic(2, 0, 0)),
                "Rotation reset the interface");
        h.assertTrue(a.ports().contains(port) && b.ports().contains(port), "Rotation broke a shared well");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyFaceRotates(GameTestHelper h) {
        for (var block : List.of(ModBlocks.EXCITER.get(), ModBlocks.INTERFACE.get(),
                ModBlocks.HARMONIC_EXCITER.get(), ModBlocks.ATOMIC_EXCITER.get(),
                ModBlocks.WELL_1D.get(), ModBlocks.WELL_2D.get(), ModBlocks.WELL_3D.get(),
                ModBlocks.PROBABILITY.get(), ModBlocks.TRANSFER.get())) {
            for (var state : block.getStateDefinition().getPossibleStates()) {
                for (var face : Direction.values()) {
                    var next = block.turnWithWrench(state, face);
                    var front = state.getValue(OrientedMachineBlock.FACING);
                    var right = AdjustableBlock.right(state);
                    h.assertTrue(next.getValue(OrientedMachineBlock.FACING).getNormal().equals(rotatedVector(front, face))
                            && AdjustableBlock.right(next).getNormal().equals(rotatedVector(right, face)),
                            "Wrong rotation " + state + " on " + face);
                    h.assertTrue(state.setValue(OrientedMachineBlock.FACING, next.getValue(OrientedMachineBlock.FACING))
                            .setValue(AdjustableBlock.ROLL, next.getValue(AdjustableBlock.ROLL)) == next,
                            "Rotation changed a non-orientation property");
                    h.assertTrue(next != state && block.turnWithWrench(next, face.getOpposite()) == state,
                            "Non-reversible turn " + state + " on " + face);
                    var turn = next;
                    for (int i = 1; i < 4; i++) turn = block.turnWithWrench(turn, face);
                    h.assertTrue(turn == state, "Four quarter turns changed the model");
                }
            }
        }
        h.succeed();
    }

    private static net.minecraft.core.Vec3i rotatedVector(Direction vector, Direction face) {
        return vector.getAxis() == face.getAxis() ? vector.getNormal() : face.getNormal().cross(vector.getNormal());
    }

    @GameTest(template = "empty")
    public static void workSound(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 3));
        layer(w, p, "daab");
        var machine = (SquareWellExciterEntity) w.getBlockEntity(p);
        machine.setItem(0, new ItemStack(ModItems.QUANTUM_OBJECT.get()));
        h.runAfterDelay(5, () -> {
            h.assertTrue(!machine.isWorking(), "Underpowered input must be silent");
            machine.setItem(1, sample().copyWithCount(2));
        });
        for (int tick = 7; tick <= 44; tick++) {
            h.runAfterDelay(tick, () -> h.assertTrue(machine.isWorking()
                    && machine.getUpdateTag(w.registryAccess()).getBoolean("Working"),
                    "Loop interrupted during consecutive excitations"));
        }
        h.runAfterDelay(50, () -> {
            h.assertTrue(!machine.isWorking() && machine.getItem(9).getCount() == 2, "Loop did not stop on idle");
            machine.setItem(1, sample());
        });
        h.runAfterDelay(54, () -> {
            h.assertTrue(machine.isWorking(), "Loop did not resume");
            w.removeBlock(p.east(), false);
            h.assertTrue(!machine.isWorking() && !machine.getUpdateTag(w.registryAccess()).getBoolean("Working"),
                    "Loop continued after structure was broken");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void immediateRebuild(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 3));
        layer(w, p, "dbbb", "baab", "bbbb");
        layer(w, p.above(), "bbbb", "baab", "bbbb");
        var machine = (SquareWellExciterEntity) w.getBlockEntity(p);
        h.runAfterDelay(3, () -> {
            h.assertTrue(machine.structure().core().getYSpan() == 2, "Initial height");
            w.destroyBlock(p.above().south().east(), false);
            h.assertTrue(machine.structure().core().getYSpan() == 1, "Did not shrink immediately");
            w.removeBlock(p.east(3).south(2), false);
            h.assertTrue(machine.structure() == null && machine.limits().equals(WellLevels.NONE)
                    && !machine.getBlockState().getValue(SquareWellExciterBlock.LIT), "Still formed after rim removal");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void singleLayerAndStack(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 1, 2));
        var d = p.offset(3, 0, 1);
        layer(w, p, "bccb", "caad", "bccb");
        expect(h, d, WellLevels.NONE);
        layer(w, p, "bbbb", "baad", "bbbb");
        size(h, d, 2, 1, 1, 5);
        layer(w, p.above(), "bbbb", "baab", "bbbb");
        size(h, d, 2, 2, 1, 5);
        layer(w, p.above(), "bssb", "caac", "bccb");
        size(h, d, 2, 1, 1, 5);
        layer(w, p.above(2), "bccb", "saas", "bccb");
        size(h, d, 2, 1, 1, 5);
        layer(w, p.above(2), "bbbb", "baab", "bbbb");
        size(h, d, 2, 3, 1, 5);
        w.setBlockAndUpdate(p.east(), ModBlocks.BARRIER_GLASS.get().defaultBlockState());
        size(h, d, 2, 1, 1, 1);
        w.setBlockAndUpdate(p.east(), ModBlocks.POTENTIAL_BARRIER_WALL.get().defaultBlockState());
        w.removeBlock(p.offset(1, 1, 1), false);
        size(h, d, 2, 1, 1, 5);
        w.setBlockAndUpdate(p.offset(1, 1, 1), ModBlocks.FRAME.get().defaultBlockState());
        w.removeBlock(p.above(2), false);
        size(h, d, 2, 1, 1, 5);
        w.setBlockAndUpdate(p.above(2), ModBlocks.EXCITER.get().defaultBlockState());
        size(h, d, 2, 1, 1, 5);
        // The second controller prevents the full stack, but each end layer is valid on its own.
        size(h, p.above(2), 2, 1, 1, 5);
        w.setBlockAndUpdate(p.above(2), ModBlocks.POTENTIAL_BARRIER_WALL.get().defaultBlockState());
        layer(w, p.above(3), "bbbb", "bccb", "bbbb");
        size(h, d, 2, 3, 1, 5);
        layer(w, p.below(), "bbbb", "bcsb", "bbbb");
        size(h, d, 2, 3, 1, 5);
        // Closing the third axis moves the upper and lower rims onto the new end caps.
        layer(w, p, "bccb", "caad", "bccb");
        layer(w, p.above(2), "bccb", "saas", "bccb");
        expect(h, d, new WellLevels(3, 2, 1));
        w.removeBlock(p.offset(1, 3, 1), false);
        expect(h, d, WellLevels.NONE);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void adjacentFramesAndLargestCandidate(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(7, 2, 3));
        layer(w, p, "daab");
        var initial = largest(w, p, null);
        layer(w, p.south(), "caaa");
        layer(w, p.west(2), "ba");
        h.assertTrue(initial != null && initial.equals(largest(w, p, initial)),
                "An incomplete extension or smaller alternative broke the well");
        layer(w, p.west(3), "baa");
        h.assertTrue(initial.equals(largest(w, p, initial)), "Tie displaced an active well");
        layer(w, p.south(), "baab");
        var larger = largest(w, p, initial);
        h.assertTrue(larger != null && larger.core().getZSpan() == 2, "Failed to grow on an open axis");
        layer(w, p.west(6), "baaaaa");
        var other = largest(w, p, larger);
        h.assertTrue(other != null && other.core().getXSpan() == 5, "Did not select the larger candidate");
        w.removeBlock(p.west(), false);
        h.assertTrue(larger.equals(largest(w, p, other)), "Did not restore next largest candidate");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void sharedShell(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 2));
        layer(w, p.below(), "bbbbbb", "babaab", "bbbbbb");
        layer(w, p, "dcbccd", "cacaac", "bcbccb");
        layer(w, p.above(), "bbbbbb", "babaab", "bbbbbb");
        var a = p;
        var b = p.east(5);
        expect(h, a, new WellLevels(1, 1, 0));
        expect(h, b, new WellLevels(2, 1, 0));
        var first = (SquareWellExciterEntity) w.getBlockEntity(a);
        var second = (SquareWellExciterEntity) w.getBlockEntity(b);
        first.rescan();
        second.rescan();
        w.removeBlock(p.offset(2, 0, 1), false);
        h.assertTrue(first.structure() == null && second.structure() == null, "Shared glass did not invalidate both wells");
        expect(h, a, WellLevels.NONE);
        expect(h, b, WellLevels.NONE);
        w.setBlockAndUpdate(p.offset(2, 0, 1), ModBlocks.BARRIER_GLASS.get().defaultBlockState());
        w.removeBlock(p.east(2), false);
        expect(h, a, WellLevels.NONE);
        expect(h, b, WellLevels.NONE);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void oneDimensionAndLengthLimit(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(2, 2, 3));
        for (int length : new int[]{1, 10, 11}) {
            var right = p.east(length + 1);
            layer(level, p, "d" + "a".repeat(length));
            expect(h, p, WellLevels.NONE);
            layer(level, right, "c");
            expect(h, p, WellLevels.NONE);
            layer(level, right, "b");
            expect(h, p, length <= 10 ? new WellLevels(length, 0, 0) : WellLevels.NONE);
            level.removeBlock(right, false);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void endFacePerimeters(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(2, 1, 2));
        // One covered axis, 1x4 and 2x4 end faces. Neither has an interior cell.
        layer(w, p, "daab", "baab", "baab", "baab");
        size(h, p, 2, 1, 4, 1);
        layer(w, p.above(), "baab", "baab", "baab", "baab");
        size(h, p, 2, 2, 4, 1);
        layer(w, p.above().south(), "caac", "saas");
        size(h, p, 2, 1, 4, 1);
        // At 3x4 the same two glass cells per end are now interior.
        layer(w, p.above(2), "baab", "baab", "baab", "baab");
        size(h, p, 2, 3, 4, 1);
        var center = p.above().south();
        layer(w, center, "b");
        size(h, p, 2, 1, 4, 1);
        layer(w, p, "b");
        layer(w, center, "d");
        expect(h, center, new WellLevels(2, 0, 0));
        // The same rule applies to a vertical well, with a 1x4 horizontal footprint.
        var v = p.east(7);
        layer(w, v, "bbdb");
        layer(w, v.above(), "aaaa");
        layer(w, v.above(2), "aaaa");
        layer(w, v.above(3), "bbbb");
        expect(h, v.east(2), new WellLevels(2, 0, 0));
        layer(w, v.above(3).east(), "s");
        size(h, v.east(2), 2, 2, 1, 2);
        h.succeed();
    }

    @GameTest(template = "empty_well")
    public static void maximumWell(GameTestHelper h) {
        var level = h.getLevel();
        var corner = h.absolutePos(new BlockPos(2, 2, 2));
        int cores = 0;
        for (int x = 0; x <= 11; x++) {
            for (int y = 0; y <= 11; y++) {
                for (int z = 0; z <= 11; z++) {
                    int edges = (x == 0 || x == 11 ? 1 : 0) + (y == 0 || y == 11 ? 1 : 0) + (z == 0 || z == 11 ? 1 : 0);
                    Block block = switch (edges) {
                        case 0 -> ModBlocks.FRAME.get();
                        case 1 -> ModBlocks.BARRIER_GLASS.get();
                        default -> ModBlocks.POTENTIAL_BARRIER_WALL.get();
                    };
                    if (edges == 0) cores++;
                    level.setBlock(corner.offset(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        var d = corner.offset(11, 6, 0);
        level.setBlockAndUpdate(d, ModBlocks.EXCITER.get().defaultBlockState());
        h.assertTrue(cores == 1000, "Expected 1000 frames");
        expect(h, d, new WellLevels(10, 10, 10));
        level.removeBlock(corner.offset(1, 10, 10), false);
        expect(h, d, WellLevels.NONE);
        level.setBlockAndUpdate(corner.offset(1, 10, 10), ModBlocks.FRAME.get().defaultBlockState());
        level.setBlockAndUpdate(corner, ModBlocks.EXCITER.get().defaultBlockState());
        expect(h, d, WellLevels.NONE);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void shiftClickAndContinuousProcessing(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 3));
        layer(w, p, "dbb", "bab", "bbb");
        var machine = (SquareWellExciterEntity) w.getBlockEntity(p);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var inventory = player.getInventory();
        var menu = (SquareWellMenu) machine.createMenu(1, inventory, player);
        inventory.setItem(9, sample().copyWithCount(3));
        h.assertTrue(menu.quickMoveStack(player, 18).getCount() == 3 && inventory.getItem(9).isEmpty(),
                "Shift-click failed to fill input grid");
        w.setBlockAndUpdate(p.south(2).east(), Blocks.AIR.defaultBlockState());
        h.runAfterDelay(23, () -> {
            h.assertTrue(machine.getItem(0).getCount() == 3 && machine.getItem(9).isEmpty(), "Unformed processing");
            w.setBlockAndUpdate(p.south(2).east(), ModBlocks.POTENTIAL_BARRIER_WALL.get().defaultBlockState());
        });
        h.runAfterDelay(84, () -> {
            h.assertTrue(machine.getItem(9).getCount() == 2 && machine.getItem(0).getCount() == 1, "Wrong cycle rate");
            var out = menu.quickMoveStack(player, 9);
            h.assertTrue(out.getCount() == 2 && machine.getItem(9).isEmpty() && out.is(ModItems.EXCITED.get())
                    && new WellLevels(1, 1, 0).equals(out.get(ModComponents.levels(WellType.SQUARE))), "Output shift-click lost levels");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void insufficientEnergyPreservesInput(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 3));
        layer(w, p.below(), "bbbb", "baab", "bbbb");
        layer(w, p, "bccb", "caad", "bccb");
        layer(w, p.above(), "bbbb", "baab", "bbbb");
        var d = p.offset(3, 0, 1);
        var machine = (SquareWellExciterEntity) w.getBlockEntity(d);
        var half = Fraction.ONE.divide(2);
        var equal = QuantumObjectItem.fromPair(half, half).copyWithCount(3);
        var near = QuantumObjectItem.fromPair(Fraction.parse("51/100"), Fraction.parse("49/100")).copyWithCount(2);
        h.assertTrue(half.equals(equal.get(ModComponents.PROBABILITY.get())), "Lost exact half probability");
        machine.setItem(0, equal.copy());
        machine.setItem(1, near.copy());
        h.runAfterDelay(24, () -> {
            h.assertTrue(w.getBlockState(d).getValue(SquareWellExciterBlock.LIT), "Glass position did not form");
            for (int i = 9; i < 18; i++) h.assertTrue(machine.getItem(i).isEmpty(), "Underpowered item produced output");
            machine.setItem(8, sample());
        });
        h.runAfterDelay(48, () -> {
            h.assertTrue(ItemStack.matches(equal, machine.getItem(0)) && ItemStack.matches(near, machine.getItem(1)),
                    "Underpowered input lost count or probability");
            var out = machine.getItem(9);
            h.assertTrue(machine.getItem(8).isEmpty() && out.is(ModItems.EXCITED.get()) && out.getCount() == 1
                    && !out.has(ModComponents.PROBABILITY.get()), "Valid input was blocked or duplicated");
            h.succeed();
        });
    }

    private static ItemStack harmonic(int x, int y, int z) {
        var input = new ItemStack(ModItems.HARMONIC_EXCITED.get());
        input.set(ModComponents.levels(WellType.HARMONIC), new WellLevels(x, y, z));
        return input;
    }

    private static void checkSquare(GameTestHelper h, ItemStack stack, int count, int x, int y, int z) {
        h.assertTrue(stack.is(ModItems.EXCITED.get()) && stack.getCount() == count
                && new WellLevels(x, y, z).equals(stack.get(ModComponents.levels(WellType.SQUARE)))
                && !stack.has(ModComponents.levels(WellType.HARMONIC)) && !stack.has(ModComponents.levels(WellType.ATOMIC))
                && !stack.has(ModComponents.PROBABILITY.get()), "Invalid square well output " + stack);
    }

    @GameTest(template = "empty")
    public static void excitedTypesAndBudgets(GameTestHelper h) {
        var atomic = new ItemStack(ModItems.ATOMIC_EXCITED.get());
        for (var item : List.of(ModItems.EXCITED, ModItems.HARMONIC_EXCITED, ModItems.ATOMIC_EXCITED)) {
            var stack = new ItemStack(item.get());
            var levels = stack.get(ModComponents.levels(item.get().type()));
            h.assertTrue(new WellLevels(5, 0, 0).equals(levels) && !stack.has(ModComponents.PROBABILITY.get()),
                    "Wrong defaults for " + item);
        }
        var a = WellType.ATOMIC;
        var r = WellType.HARMONIC;
        h.assertTrue(a.energy(5) == 800 && a.energy(100) == 990 && a.energy(1) == 0 && r.energy(25) == 1020
                && r.energy(5) == 220 && r.energy(new WellLevels(1, 2, 0)) == 160, "Energy formula");
        var ops = net.minecraft.nbt.NbtOps.INSTANCE;
        h.assertTrue(a.codec().encodeStart(ops, new WellLevels(100, 0, 0)).isSuccess()
                && a.codec().encodeStart(ops, new WellLevels(101, 0, 0)).isError()
                && a.codec().encodeStart(ops, new WellLevels(5, 1, 0)).isError()
                && r.codec().encodeStart(ops, new WellLevels(1, 2, 25)).isSuccess()
                && r.codec().encodeStart(ops, new WellLevels(26, 0, 0)).isError()
                && r.codec().encodeStart(ops, new WellLevels(1, 0, 1)).isError(), "Invalid level bounds");
        var limits = new WellLevels(10, 9, 0);
        checkSquare(h, QuantumObjectItem.products(atomic, limits).getFirst(), 1, 6, 6, 0);
        atomic.set(ModComponents.levels(a), new WellLevels(1, 0, 0));
        h.assertTrue(QuantumObjectItem.products(atomic, limits).isEmpty(), "Zero energy output");
        var outputs = QuantumObjectItem.products(harmonic(1, 2, 25), limits);
        h.assertTrue(outputs.size() == 3, "Input axes were pooled");
        checkSquare(h, outputs.get(0), 1, 1, 1, 0);
        checkSquare(h, outputs.get(1), 1, 2, 2, 0);
        checkSquare(h, outputs.get(2), 1, 7, 7, 0);
        checkSquare(h, QuantumObjectItem.products(harmonic(25, 0, 0), new WellLevels(10, 7, 4)).getFirst(),
                1, 4, 4, 4);
        h.assertTrue(QuantumObjectItem.products(outputs.get(0), limits).isEmpty(), "Pooled two sub-threshold axes");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void splitExcitedItem(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 3));
        layer(w, p, "daaaaab");
        var machine = (SquareWellExciterEntity) w.getBlockEntity(p);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var inventory = player.getInventory();
        var menu = (SquareWellMenu) machine.createMenu(1, inventory, player);
        var source = harmonic(1, 2, 0);
        inventory.setItem(9, source.copy());
        h.assertTrue(machine.canPlaceItem(0, source) && menu.quickMoveStack(player, 18).getCount() == 1,
                "Cannot insert excited item");
        var copy = new SquareWellExciterEntity(p, machine.getBlockState());
        copy.loadWithComponents(machine.saveWithoutMetadata(w.registryAccess()), w.registryAccess());
        h.assertTrue(ItemStack.matches(source, copy.getItem(0)), "Lost harmonic axes when loading");
        for (int i = 11; i < 18; i++) machine.setItem(i, new ItemStack(ModItems.EXCITED.get(), 64));
        h.runAfterDelay(10, () -> machine.setItem(10, new ItemStack(ModItems.EXCITED.get(), 64)));
        h.runAfterDelay(25, () -> {
            h.assertTrue(ItemStack.matches(source, machine.getItem(0)) && machine.getItem(9).isEmpty(),
                    "Insufficient output slots caused partial conversion");
            machine.removeItem(10, 64);
        });
        h.runAfterDelay(48, () -> {
            h.assertTrue(machine.getItem(0).isEmpty(), "Input was not consumed");
            checkSquare(h, machine.getItem(9), 1, 2, 0, 0);
            checkSquare(h, machine.getItem(10), 1, 3, 0, 0);
            machine.setItem(9, machine.getItem(9).copyWithCount(62));
            machine.setItem(0, harmonic(1, 1, 1));
        });
        h.runAfterDelay(71, () -> {
            checkSquare(h, machine.getItem(9), 62, 2, 0, 0);
            h.assertTrue(!machine.getItem(0).isEmpty(), "Repeated results overflowed a stack");
            machine.removeItem(10, 1);
        });
        h.runAfterDelay(94, () -> {
            checkSquare(h, machine.getItem(9), 64, 2, 0, 0);
            checkSquare(h, machine.getItem(10), 1, 2, 0, 0);
            h.assertTrue(machine.getItem(0).isEmpty(), "Input was duplicated");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void standaloneTransfer(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 3, 4));
        layer(level, p, "i");
        var port = (LogisticsInterfaceEntity) level.getBlockEntity(p);
        level.setBlockAndUpdate(p.north(), Blocks.BARREL.defaultBlockState());
        var barrel = (net.minecraft.world.Container) level.getBlockEntity(p.north());
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(p.getCenter());
        var menu = (SquareWellMenu) port.createMenu(1, player.getInventory(), player);
        h.assertTrue(menu.standalone() && menu.stillValid(player) && menu.selection() > 0
                && menu.getSlot(0).container == port && !menu.getSlot(9).isActive()
                && !menu.clickMenuButton(player, SquareWellMenu.SELECT), "Standalone page exposed controller slots");
        var target = harmonic(2, 0, 0);
        menu.setGhost(player, menu.selection(), 7, target);
        menu.clickMenuButton(player, SquareWellMenu.NBT);
        h.assertTrue(port.matchNbt() && menu.matchNbt() && ItemStack.matches(menu.mark(7), target),
                "Standalone filter failed to sync");
        barrel.setItem(0, harmonic(3, 0, 0));
        barrel.setItem(1, target.copyWithCount(64));
        barrel.setItem(2, target.copyWithCount(4));
        h.runAfterDelay(5, () -> {
            h.assertTrue(port.getItem(0).getCount() == 64 && barrel.getItem(1).isEmpty()
                    && barrel.getItem(2).getCount() == 4 && !barrel.getItem(0).isEmpty(), "Standalone import filter or rate");
            int inputPage = menu.selection();
            ModBlocks.INTERFACE.get().switchMode(level, p, port.getBlockState());
            menu.broadcastChanges();
            menu.setGhost(player, inputPage, 1, sample());
            h.assertTrue(menu.selection() < 0 && menu.standalone() && port.mark(1).isEmpty()
                    && menu.getSlot(1).mayPlace(sample()), "Reversed interface kept stale page");
            menu.getSlot(1).set(sample());
        });
        h.runAfterDelay(12, () -> h.assertTrue(port.getItem(0).getCount() == 64, "Reversing bypassed cooldown"));
        h.runAfterDelay(26, () -> h.assertTrue(port.getItem(0).isEmpty() && !port.getItem(1).isEmpty()
                && barrel.getItem(1).getCount() + barrel.getItem(2).getCount() == 68, "Standalone export rate"));
        h.runAfterDelay(47, () -> {
            h.assertTrue(port.isEmpty() && ItemStack.matches(barrel.getItem(3), sample()),
                    "Output routing marks blocked existing items");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void standaloneRebind(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 3, 4));
        var site = p.east(2);
        layer(level, site, "i");
        var port = (LogisticsInterfaceEntity) level.getBlockEntity(site);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(site.getCenter());
        var independent = (SquareWellMenu) port.createMenu(1, player.getInventory(), player);
        independent.setCarried(sample());
        independent.clickMenuButton(player, SquareWellMenu.MARK);
        h.assertTrue(!independent.getCarried().isEmpty() && port.isEmpty(), "Mark consumed an item");
        independent.setCarried(ItemStack.EMPTY);
        independent.getSlot(4).set(harmonic(2, 0, 0));
        layer(level, p, "da");
        var controller = (SquareWellExciterEntity) level.getBlockEntity(p);
        controller.rescan();
        var linked = (SquareWellMenu) port.createMenu(2, player.getInventory(), player);
        h.assertTrue(!independent.stillValid(player) && linked.stillValid(player) && !linked.standalone()
                && linked.selection() == linked.tab(0) && ItemStack.matches(linked.mark(0), sample())
                && ItemStack.matches(linked.getSlot(4).getItem(), harmonic(2, 0, 0)), "Joining a well lost the port state");
        level.removeBlock(p.east(), false);
        var reopened = (SquareWellMenu) port.createMenu(3, player.getInventory(), player);
        h.assertTrue(!linked.stillValid(player) && reopened.standalone() && reopened.stillValid(player)
                && reopened.getSlot(4).container == port && ItemStack.matches(reopened.mark(0), sample()),
                "Broken structure did not release the physical interface");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void interfaceTabsAndFilters(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 3));
        layer(w, p, "diii", "iaab", "bbbb");
        var controller = (SquareWellExciterEntity) w.getBlockEntity(p);
        controller.rescan();
        h.assertTrue(controller.ports().size() == 4 && controller.structure() != null, "Four interfaces did not form");
        var input = controller.ports().getLast();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var menu = (SquareWellMenu) input.createMenu(1, player.getInventory(), player);
        h.assertTrue(menu.selection() == menu.tab(3) && menu.getSlot(0).container == input && !menu.getSlot(9).isActive()
                && !input.filtered() && input.accepts(sample()), "Did not open the clicked interface");
        var carried = harmonic(1, 1, 0).copyWithCount(12);
        menu.setCarried(carried);
        h.assertTrue(menu.clickMenuButton(player, SquareWellMenu.MARK + 8) && menu.getCarried().getCount() == 12
                && menu.mark(8).getCount() == 1 && input.isEmpty() && input.accepts(harmonic(3, 2, 0))
                && !input.accepts(sample()), "Item-only mark consumed or inserted real items");
        menu.setCarried(ItemStack.EMPTY);
        menu.clickMenuButton(player, SquareWellMenu.NBT);
        h.assertTrue(input.accepts(harmonic(1, 1, 0)) && !input.accepts(harmonic(1, 1, 2)), "NBT ignored");
        player.setPos(input.getBlockPos().getCenter());
        h.assertTrue(menu.stillValid(player), "Mock player cannot reach interface");
        menu.setGhost(player, menu.selection(), 0, sample());
        menu.setGhost(player, menu.tab(0), 1, sample());
        h.assertTrue(input.accepts(sample()), "Ghost edit did not reach selected interface");
        h.assertTrue(input.mark(1).isEmpty(), "Accepted stale page");
        h.assertTrue(menu.quickMoveStack(player, 17).isEmpty(), "Ghost mark allowed extraction");
        input.setItem(4, harmonic(1, 1, 0));
        var copy = new LogisticsInterfaceEntity(input.getBlockPos(), input.getBlockState());
        copy.loadWithComponents(input.saveWithoutMetadata(w.registryAccess()), w.registryAccess());
        h.assertTrue(copy.filtered() && copy.matchNbt() && copy.accepts(sample()) && !copy.accepts(harmonic(3, 2, 0))
                && ItemStack.matches(copy.getItem(4), input.getItem(4)), "Lost interface settings");
        menu.clickMenuButton(player, SquareWellMenu.MARK + 8);
        menu.clickMenuButton(player, SquareWellMenu.MARK);
        h.assertTrue(!input.filtered() && input.accepts(harmonic(3, 2, 0)), "Cleared marks still restrict input");
        h.assertTrue(menu.clickMenuButton(player, SquareWellMenu.SELECT) && menu.getSlot(0).container == controller
                && menu.getSlot(9).isActive(), "Could not return to controller");
        for (var port : controller.ports()) {
            ModBlocks.INTERFACE.get().switchMode(w, port.getBlockPos(), port.getBlockState());
        }
        menu.broadcastChanges();
        h.assertTrue(menu.tab(3) < 0 && menu.clickMenuButton(player, SquareWellMenu.SELECT + Math.abs(menu.tab(3)))
                && menu.getSlot(0).container == input && !menu.getSlot(0).mayPlace(sample())
                && !menu.getSlot(9).isActive() && !menu.clickMenuButton(player, Integer.MAX_VALUE), "Output tab mismatch");
        input.removeItem(4, 1);
        input.setMatchNbt(false);
        input.setMark(0, new ItemStack(ModItems.EXCITED.get()));
        controller.setItem(0, sample());
        h.runAfterDelay(24, () -> {
            h.assertTrue(controller.getItem(0).isEmpty() && input.getItem(0).is(ModItems.EXCITED.get()),
                    "Fourth output was excluded from logistics");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sharedInterfaceLimit(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(2, 2, 3));
        layer(w, p, "diibiid", "iaaiaai", "bbbbbbb");
        var a = (SquareWellExciterEntity) w.getBlockEntity(p);
        var b = (SquareWellExciterEntity) w.getBlockEntity(p.east(6));
        var shared = (LogisticsInterfaceEntity) w.getBlockEntity(p.east(3).south());
        a.rescan();
        b.rescan();
        h.assertTrue(a.ports().size() == 4 && b.ports().size() == 4, "Shared interface counted incorrectly");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(shared.getBlockPos().getCenter());
        var left = a.menu(1, player.getInventory(), shared);
        var right = b.menu(2, player.getInventory(), shared);
        int oldLocation = left.selection();
        ModBlocks.INTERFACE.get().switchMode(w, shared.getBlockPos(), shared.getBlockState());
        left.broadcastChanges();
        right.broadcastChanges();
        h.assertTrue(left.selection() == -oldLocation && right.selection() < 0
                && !left.getSlot(0).mayPlace(sample()) && !right.getSlot(0).mayPlace(sample()), "Shared port did not switch");
        left.setGhost(player, oldLocation, 0, sample());
        h.assertTrue(!shared.filtered(), "Stale JEI drag changed a reversed port");
        right.setGhost(player, right.selection(), 3, sample());
        left.broadcastChanges();
        h.assertTrue(ItemStack.matches(left.mark(3), sample()), "Shared mark did not follow the physical port");
        var fifth = p.south(2);
        w.setBlockAndUpdate(fifth, ModBlocks.INTERFACE.get().defaultBlockState());
        h.assertTrue(a.structure() == null && a.ports().isEmpty() && !left.stillValid(player),
                "Fifth interface did not invalidate the overfull structure");
        h.assertTrue(b.ports().size() == 4 && right.stillValid(player) && !right.mark(3).isEmpty(),
                "Other controller lost its shared interface");
        w.setBlockAndUpdate(fifth, ModBlocks.POTENTIAL_BARRIER_WALL.get().defaultBlockState());
        h.runAfterDelay(23, () -> {
            h.assertTrue(a.ports().size() == 4 && a.ports().contains(shared) && !shared.mark(3).isEmpty(),
                    "Structure did not recover after removing the fifth interface");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void interfaceLogistics(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 4));
        layer(w, p, "diii", "baab", "bbbb");
        var machine = (SquareWellExciterEntity) w.getBlockEntity(p);
        var in = (LogisticsInterfaceEntity) w.getBlockEntity(p.east());
        in.setMark(0, harmonic(5, 0, 0));
        for (int i = 1; i <= 3; i++) {
            var site = p.east(i);
            if (i > 1) ModBlocks.INTERFACE.get().switchMode(w, site, w.getBlockState(site));
            w.setBlockAndUpdate(site.north(), Blocks.BARREL.defaultBlockState());
        }
        var source = (net.minecraft.world.Container) w.getBlockEntity(p.east().north());
        var regular = (net.minecraft.world.Container) w.getBlockEntity(p.east(2).north());
        var priority = (net.minecraft.world.Container) w.getBlockEntity(p.east(3).north());
        var chosen = (LogisticsInterfaceEntity) w.getBlockEntity(p.east(3));
        chosen.setMatchNbt(true);
        chosen.setMark(0, QuantumObjectItem.products(sample(), new WellLevels(1, 1, 0)).getFirst());
        source.setItem(0, sample());
        source.setItem(1, harmonic(1, 0, 0).copyWithCount(41));
        source.setItem(2, harmonic(1, 0, 0).copyWithCount(42));
        source.setItem(3, harmonic(3, 0, 0));
        h.runAfterDelay(5, () -> {
            h.assertTrue(source.getItem(1).isEmpty() && source.getItem(2).getCount() == 19 && !source.getItem(0).isEmpty()
                    && in.getItem(0).getCount() == 64 && machine.getItem(0).isEmpty(), "Did not pull 64 of first matching type");
            in.transfer(w.getGameTime());
            h.assertTrue(source.getItem(2).getCount() == 19 && !source.getItem(3).isEmpty(), "Shared cooldown bypassed");
        });
        h.runAfterDelay(26, () -> {
            checkSquare(h, priority.getItem(0), 1, 1, 1, 0);
            h.assertTrue(regular.isEmpty() && source.getItem(2).isEmpty() && !source.getItem(3).isEmpty(), "Output priority or one-kind limit");
            machine.setItem(10, new ItemStack(ModItems.EXCITED.get(), 5));
        });
        h.runAfterDelay(48, () -> {
            checkSquare(h, machine.getItem(10), 5, 5, 0, 0);
            h.assertTrue(regular.isEmpty(), "Existing main output was rerouted");
            h.assertTrue(source.getItem(3).isEmpty() && source.getItem(0).getCount() == 1, "Input filter");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sharedInterface(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 4));
        layer(w, p, "daiaad");
        var a = (SquareWellExciterEntity) w.getBlockEntity(p);
        var b = (SquareWellExciterEntity) w.getBlockEntity(p.east(5));
        a.rescan();
        b.rescan();
        var port = (LogisticsInterfaceEntity) w.getBlockEntity(p.east(2));
        h.assertTrue(a.ports().getFirst() == port && b.ports().getFirst() == port, "Interface not shared");
        ModBlocks.INTERFACE.get().switchMode(w, port.getBlockPos(), port.getBlockState());
        h.assertTrue(a.ports().getFirst() == port && b.ports().getFirst() == port && port.output(), "Shared reversal failed");
        w.removeBlock(port.getBlockPos(), false);
        h.assertTrue(a.structure() == null && b.structure() == null, "Removed port not detected");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void directInterfaceInputs(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 4));
        layer(w, p, "diii", "baab", "bbbb");
        var machine = (SquareWellExciterEntity) w.getBlockEntity(p);
        machine.rescan();
        var first = machine.ports().getFirst();
        var second = machine.ports().get(1);
        var third = machine.ports().get(2);
        first.setItem(0, new ItemStack(ModItems.QUANTUM_OBJECT.get()));
        h.runAfterDelay(6, () -> {
            h.assertTrue(!machine.isWorking() && machine.isEmpty() && !first.isEmpty(), "Invalid input left interface");
            var player = h.makeMockPlayer(GameType.SURVIVAL);
            var menu = (SquareWellMenu) second.createMenu(1, player.getInventory(), player);
            menu.getSlot(1).set(harmonic(1, 0, 0));
            third.setItem(0, sample());
        });
        h.runAfterDelay(9, () -> h.assertTrue(machine.isWorking() && machine.isEmpty() && !second.isEmpty(),
                "Delayed start or premature input transfer"));
        h.runAfterDelay(28, () -> {
            checkSquare(h, machine.getItem(9), 1, 1, 1, 0);
            h.assertTrue(second.isEmpty() && !third.isEmpty() && machine.isWorking(), "Gap between interfaces");
        });
        h.runAfterDelay(48, () -> {
            checkSquare(h, machine.getItem(9), 2, 1, 1, 0);
            h.assertTrue(machine.getItem(0).isEmpty() && !first.isEmpty() && third.isEmpty(), "Interface inputs mixed");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sharedInterfaceConsumption(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 4));
        layer(w, p, "daiaad");
        var a = (SquareWellExciterEntity) w.getBlockEntity(p);
        var b = (SquareWellExciterEntity) w.getBlockEntity(p.east(5));
        var port = (LogisticsInterfaceEntity) w.getBlockEntity(p.east(2));
        port.setItem(0, sample());
        h.runAfterDelay(23, () -> {
            h.assertTrue(port.isEmpty() && a.getItem(9).getCount() + b.getItem(9).getCount() == 1,
                    "Shared item committed twice");
            port.setItem(0, sample());
        });
        h.runAfterDelay(31, () -> ModBlocks.INTERFACE.get().switchMode(w, port.getBlockPos(), port.getBlockState()));
        h.runAfterDelay(46, () -> {
            h.assertTrue(!a.isWorking() && !b.isWorking() && !port.isEmpty()
                    && a.getItem(9).getCount() + b.getItem(9).getCount() + port.getItem(0).getCount() + port.getItem(1).getCount() == 2,
                    "Reversed interface consumed an in-flight input");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void interfaceWithBlockedStorage(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 4));
        layer(w, p, "diii", "baab", "bbbb");
        var machine = (SquareWellExciterEntity) w.getBlockEntity(p);
        var in = (LogisticsInterfaceEntity) w.getBlockEntity(p.east(3));
        for (int i = 0; i < 9; i++) machine.setItem(i, new ItemStack(ModItems.QUANTUM_OBJECT.get(), 64));
        var pos = in.getBlockPos().north();
        w.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        var barrel = (net.minecraft.world.Container) w.getBlockEntity(pos);
        h.runAfterDelay(8, () -> barrel.setItem(0, sample()));
        h.runAfterDelay(11, () -> {
            h.assertTrue(barrel.isEmpty() && !in.isEmpty() && machine.isWorking(), "Full primary input blocked automatic input");
            for (int i = 9; i < 18; i++) machine.setItem(i, new ItemStack(ModItems.EXCITED.get(), 64));
        });
        h.runAfterDelay(31, () -> {
            h.assertTrue(!machine.isWorking() && !in.isEmpty(), "Consumed item despite full outputs");
            machine.removeItem(9, 64);
        });
        h.runAfterDelay(54, () -> {
            checkSquare(h, machine.getItem(9), 1, 1, 1, 0);
            h.assertTrue(in.isEmpty() && machine.getItem(0).getCount() == 64, "Did not resume from the same interface");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void whitelistOutputBatch(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 4));
        layer(w, p, "diii", "baab", "bbbb");
        var machine = (SquareWellExciterEntity) w.getBlockEntity(p);
        var input = (LogisticsInterfaceEntity) w.getBlockEntity(p.east());
        var ordinary = (LogisticsInterfaceEntity) w.getBlockEntity(p.east(2));
        var priority = (LogisticsInterfaceEntity) w.getBlockEntity(p.east(3));
        for (var port : List.of(ordinary, priority))
            ModBlocks.INTERFACE.get().switchMode(w, port.getBlockPos(), port.getBlockState());
        var product = QuantumObjectItem.products(sample(), new WellLevels(1, 1, 0)).getFirst();
        priority.setMark(0, product);
        priority.setMatchNbt(true);
        for (int i = 0; i < 9; i++) {
            machine.setItem(i + 9, product.copyWithCount(64));
            ordinary.setItem(i, product.copyWithCount(i == 0 ? 63 : 64));
            priority.setItem(i, product.copyWithCount(i == 0 ? 63 : 64));
        }
        input.setMark(0, sample());
        input.setItem(0, harmonic(1, 2, 3));
        h.runAfterDelay(6, () -> {
            h.assertTrue(!machine.isWorking() && !input.isEmpty() && !input.accepts(input.getItem(0))
                    && priority.getItem(0).getCount() == 63 && ordinary.getItem(0).getCount() == 63,
                    "Partial batch inserted or started");
            machine.removeItem(9, 1);
        });
        h.runAfterDelay(9, () -> h.assertTrue(machine.isWorking(), "Whitelist blocked manually inserted input"));
        h.runAfterDelay(29, () -> {
            h.assertTrue(input.isEmpty() && priority.getItem(0).getCount() == 64 && ordinary.getItem(0).getCount() == 64
                    && machine.getItem(9).getCount() == 64, "Batch not split across all three destinations");
            priority.removeItem(0, 64);
            ordinary.removeItem(0, 64);
            input.setItem(0, sample());
        });
        h.runAfterDelay(52, () -> {
            h.assertTrue(priority.getItem(0).getCount() == 1 && ordinary.getItem(0).isEmpty()
                    && machine.getItem(9).getCount() == 64, "Existing main stacks moved or matching port bypassed");
            priority.setMark(0, harmonic(1, 0, 0));
            input.setItem(0, sample());
        });
        h.runAfterDelay(76, () -> {
            h.assertTrue(priority.getItem(0).getCount() == 1 && ordinary.getItem(0).getCount() == 1,
                    "Filter change redistributed old stacks");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void compactWellOwnership(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 3, 4));
        var q = p.east();
        var well = ModBlocks.WELL_2D.get();
        level.setBlockAndUpdate(p, ModBlocks.EXCITER.get().defaultBlockState());
        level.setBlockAndUpdate(q.above(), well.defaultBlockState());
        var first = (SquareWellExciterEntity) level.getBlockEntity(p);
        first.rescan();
        h.assertTrue(first.structure() == null, "Diagonal contact must not bind");
        level.removeBlock(q.above(), false);
        level.setBlockAndUpdate(q, well.defaultBlockState());
        level.setBlockAndUpdate(q.above(), ModBlocks.INTERFACE.get().defaultBlockState());
        first.rescan();
        h.assertTrue(first.structure().compact() && first.ports().isEmpty()
                && first.limits().equals(new WellLevels(1, 1, 0)), "Compact well picked up an extra block");
        level.setBlockAndUpdate(q.east(), ModBlocks.HARMONIC_EXCITER.get().defaultBlockState());
        var second = (SquareWellExciterEntity) level.getBlockEntity(q.east());
        second.rescan();
        h.assertTrue(second.structure() == null, "Two exciters claimed the same well");
        level.setBlockAndUpdate(q, well.turnWithWrench(level.getBlockState(q), Direction.UP));
        first.rescan();
        h.assertTrue(first.structure().compact(), "Rotation detached a well");
        var copy = new SquareWellExciterEntity(p, first.getBlockState());
        copy.handleUpdateTag(first.getUpdateTag(level.registryAccess()), level.registryAccess());
        h.assertTrue(first.structure().equals(copy.structure()), "Lost compact geometry on sync");
        level.removeBlock(p, false);
        second.rescan();
        h.assertTrue(second.structure() != null && second.structure().compact(), "Owner failed to release well");
        level.removeBlock(q, false);
        h.assertTrue(second.structure() == null, "Removed well still registered");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void compactWallGeometry(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 3, 4));
        for (var block : List.of(ModBlocks.WELL_1D.get(), ModBlocks.WELL_2D.get(), ModBlocks.WELL_3D.get())) {
            for (var state : block.getStateDefinition().getPossibleStates()) {
                h.assertTrue(Block.isShapeFullBlock(state.getShape(level, p)), "Partial selection outline");
                var shape = state.getCollisionShape(level, p);
                double volume = shape.toAabbs().stream().mapToDouble(b -> b.getXsize()*b.getYsize()*b.getZsize()).sum();
                h.assertTrue(volume == 1 - Math.pow(.75, block.dimensions()), "Incorrect panel thickness");
                var open = block.displayFace(state, level, p);
                h.assertTrue(open == null ? block.dimensions() == 3 : !Block.isFaceFull(shape, open),
                        "Wave facing a covered side");
            }
        }
        var one = ModBlocks.WELL_1D.get();
        var state = one.defaultBlockState();
        h.assertTrue(one.displayFace(state, level, p).getAxis().isHorizontal(), "Prefer a horizontal opening");
        level.setBlockAndUpdate(p.north(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p.south(), Blocks.STONE.defaultBlockState());
        h.assertTrue(one.displayFace(state, level, p) == Direction.UP, "No vertical fallback");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void compactExcitation(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(2, 3, 4));
        var blocks = List.of(ModBlocks.EXCITER.get(), ModBlocks.HARMONIC_EXCITER.get(), ModBlocks.ATOMIC_EXCITER.get());
        var wells = List.of(ModBlocks.WELL_3D.get(), ModBlocks.WELL_2D.get(), ModBlocks.WELL_1D.get());
        var expected = List.of(new WellLevels(1, 1, 1), new WellLevels(1, 1, 0), new WellLevels(1, 0, 0));
        for (int i = 0; i < 3; i++) {
            var pos = p.east(i * 2);
            level.setBlockAndUpdate(pos, blocks.get(i).defaultBlockState());
            level.setBlockAndUpdate(pos.above(), wells.get(i).defaultBlockState());
            var machine = (SquareWellExciterEntity) level.getBlockEntity(pos);
            machine.rescan();
            machine.setItem(0, sample());
        }
        h.runAfterDelay(6, () -> {
            for (int i = 0; i < 3; i++) {
                var machine = (SquareWellExciterEntity) level.getBlockEntity(p.east(i * 2));
                h.assertTrue(machine.isWorking() && machine.getUpdateTag(level.registryAccess()).getBoolean("Working"),
                        "Working light not synced");
            }
        });
        h.runAfterDelay(24, () -> {
            for (int i = 0; i < 3; i++) {
                var machine = (SquareWellExciterEntity) level.getBlockEntity(p.east(i * 2));
                var output = machine.getItem(9);
                h.assertTrue(machine.getItem(0).isEmpty() && !machine.isWorking()
                        && output.getItem() instanceof QuantumObjectItem item && item.type() == blocks.get(i).type()
                        && expected.get(i).equals(output.get(ModComponents.levels(item.type()))),
                        "Unexpected compact product " + output);
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void ordinaryWellTypes(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(2, 3, 2));
        layer(level, p, "bbbbb", "daaab", "bbbbb");
        level.setBlockAndUpdate(p.south(), ModBlocks.ATOMIC_EXCITER.get().defaultBlockState());
        var atom = (SquareWellExciterEntity) level.getBlockEntity(p.south());
        atom.rescan();
        h.assertTrue(atom.limits().equals(new WellLevels(3, 0, 0)), "Atomic must use only the longest axis");
        atom.setItem(0, harmonic(25, 0, 0));
        var q = p.south(5);
        layer(level, q, "daaaab");
        level.setBlockAndUpdate(q, ModBlocks.HARMONIC_EXCITER.get().defaultBlockState());
        level.setBlockAndUpdate(q.above(), ModBlocks.WELL_1D.get().defaultBlockState());
        var oscillator = (SquareWellExciterEntity) level.getBlockEntity(q);
        oscillator.rescan();
        h.assertTrue(oscillator.limits().equals(new WellLevels(4, 0, 0)), "Ordinary structure lost priority");
        oscillator.setItem(0, sample());
        h.runAfterDelay(24, () -> {
            h.assertTrue(atom.getItem(9).is(ModItems.ATOMIC_EXCITED.get())
                    && atom.limits().equals(atom.getItem(9).get(ModComponents.levels(WellType.ATOMIC))), "Atomic conversion");
            h.assertTrue(oscillator.getItem(9).is(ModItems.HARMONIC_EXCITED.get())
                    && oscillator.limits().equals(oscillator.getItem(9).get(ModComponents.levels(WellType.HARMONIC))), "Harmonic excitation");
            level.removeBlock(q.east(2), false);
            h.assertTrue(oscillator.structure().compact(), "Lost adjacent compact well on structure break");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void excitationTypeLimits(GameTestHelper h) {
        var caps = new WellLevels(10, 10, 0);
        var half = Fraction.ONE.divide(2);
        var equal = QuantumObjectItem.fromPair(half, half);
        for (var type : WellType.values()) {
            h.assertTrue(QuantumObjectItem.products(equal, caps, type).isEmpty(), "Equal probability consumed by " + type);
            var result = QuantumObjectItem.products(harmonic(25, 0, 0), caps, type).getFirst();
            var expected = switch (type) {
                case SQUARE -> new WellLevels(7, 7, 0);
                case HARMONIC -> caps;
                case ATOMIC -> new WellLevels(10, 0, 0);
            };
            h.assertTrue(expected.equals(result.get(ModComponents.levels(type))), "Invalid conversion limit " + type);
        }
        var harmonicOutput = QuantumObjectItem.products(sample(), caps, WellType.HARMONIC).getFirst();
        h.assertTrue(new WellLevels(3, 3, 0).equals(harmonicOutput.get(ModComponents.levels(WellType.HARMONIC))),
                "Two harmonic dimensions must share the energy budget");
        var atomic = QuantumObjectItem.products(harmonic(1, 12, 22), caps, WellType.ATOMIC);
        h.assertTrue(atomic.size() == 3, "Expected independent conversion of three input axes");
        for (int i = 0; i < 3; i++) {
            int level = List.of(1, 2, 10).get(i);
            h.assertTrue(new WellLevels(level, 0, 0).equals(atomic.get(i).get(ModComponents.levels(WellType.ATOMIC))),
                    "Atomic energy boundary " + level);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void energyBudget(GameTestHelper h) {
        var cap = new WellLevels(1, 0, 0);
        var third = QuantumObjectItem.fromPair(Fraction.parse("1/3"), Fraction.parse("2/3"));
        h.assertTrue(ItemStack.isSameItemSameComponents(QuantumObjectItem.products(sample(), cap).getFirst(),
                QuantumObjectItem.products(third, cap).getFirst()) && !new ItemStack(ModItems.EXCITED.get()).has(ModComponents.PROBABILITY.get()),
                "Same energy levels must stack regardless of input probability");
        h.assertTrue(WellLevels.maxEnergy(SIXTH) == 349.98, "Entropy rounding");
        for (var caps : List.of(new WellLevels(10, 0, 0), new WellLevels(10, 8, 0),
                new WellLevels(10, 8, 7), new WellLevels(9, 2, 0))) {
            int n = caps.y() == 2 ? 2 : switch (caps.dimensions()) { case 1 -> 5; case 2 -> 4; default -> 3; };
            var out = QuantumObjectItem.products(sample(), caps).getFirst();
            var actual = out.get(ModComponents.levels(WellType.SQUARE));
            h.assertTrue(out.is(ModItems.EXCITED.get()) && !out.has(ModComponents.PROBABILITY.get())
                    && actual != null && actual.x() == n && actual.dimensions() == caps.dimensions()
                    && WellType.SQUARE.energy(actual) == 10 * n * n * caps.dimensions(), "Incorrect excitation " + caps);
        }
        h.assertTrue(WellLevels.maxEnergy(Fraction.ONE.divide(2)) == 0
                && QuantumObjectItem.products(new ItemStack(ModItems.QUANTUM_OBJECT.get()), new WellLevels(2, 1, 0)).isEmpty(),
                "Equal pair had non-zero energy");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void excitationInventoryAndRotation(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 2));
        layer(level, p, "dbbbbb", "baaaab", "baaaab", "baaaab", "baaaab", "bbbbbb");
        var machine = (SquareWellExciterEntity) level.getBlockEntity(p);
        var input = sample();
        input.setCount(3);
        machine.setItem(0, input);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var menu = (SquareWellMenu) machine.createMenu(1, player.getInventory(), player);
        h.assertTrue(menu.slots.size() == 54 && menu.getSlot(0).mayPlace(sample())
                && !menu.getSlot(9).mayPlace(sample()) && !machine.canPlaceItem(9, sample()), "Invalid menu slots");
        h.runAfterDelay(10, () -> {
            var state = level.getBlockState(p);
            h.assertTrue(state.getValue(SquareWellExciterBlock.LIT) && machine.getItem(9).isEmpty(), "Setup or timing");
            level.setBlockAndUpdate(p, ModBlocks.EXCITER.get().turnWithWrench(state, Direction.UP));
            h.assertTrue(machine == level.getBlockEntity(p) && level.getBlockState(p).getValue(SquareWellExciterBlock.LIT),
                    "Rotation broke machine");
        });
        h.runAfterDelay(22, () -> {
            var out = machine.getItem(9);
            h.assertTrue(machine.getItem(0).getCount() == 2 && out.is(ModItems.EXCITED.get()) && out.getCount() == 1
                    && new WellLevels(4, 4, 0).equals(out.get(ModComponents.levels(WellType.SQUARE))), "Expected one 320 eV product");
            var copy = new SquareWellExciterEntity(p, machine.getBlockState());
            copy.loadWithComponents(machine.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            h.assertTrue(ItemStack.matches(out, copy.getItem(9)) && ItemStack.matches(machine.getItem(0), copy.getItem(0)),
                    "Lost components on reload");
            for (int i = 9; i < 18; i++) machine.setItem(i, out.copyWithCount(64));
        });
        h.runAfterDelay(44, () -> {
            h.assertTrue(machine.getItem(0).getCount() == 2, "Full output consumed input");
            level.removeBlock(p.east(), false);
            machine.removeItem(9, 64);
        });
        h.runAfterDelay(66, () -> {
            h.assertTrue(!level.getBlockState(p).getValue(SquareWellExciterBlock.LIT) && machine.getItem(9).isEmpty()
                    && machine.getItem(0).getCount() == 2, "Invalid structure processed a load");
            h.succeed();
        });
    }
}
