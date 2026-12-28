package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.RemoteRepeaterBlock;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class RemoteRepeaterTests {
    @GameTest(template = "empty")
    public static void remoteAcrossGap(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 3, 5));
        var lamp = p.north(2);
        w.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(p, ModBlocks.REMOTE_REPEATER.get().defaultBlockState());
        w.setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
        w.setBlockAndUpdate(p.south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        h.assertTrue(!w.hasNeighborSignal(lamp), "Skipped delay");
        h.runAfterDelay(4, () -> {
            h.assertTrue(w.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "No second-cell update");
            w.setBlockAndUpdate(lamp, Blocks.GLASS.defaultBlockState());
            for (var block : List.of(Blocks.GLASS, Blocks.OBSIDIAN, Blocks.AIR)) {
                w.setBlockAndUpdate(p.north(), block.defaultBlockState());
                h.assertTrue(w.hasNeighborSignal(lamp) && w.getBestNeighborSignal(lamp) == 15, "Blocked by " + block);
                h.assertTrue(w.getDirectSignal(p.north(), Direction.SOUTH) == 0, "Strong remote output");
                h.assertTrue(!w.hasNeighborSignal(lamp.north()) && (block == Blocks.OBSIDIAN || !w.hasNeighborSignal(p.north().west())), "Signal leaked through " + block);
            }
            w.setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
            w.removeBlock(p.south(), false);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(!w.hasNeighborSignal(lamp) && !w.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "Stale signal");
            w.setBlockAndUpdate(p.south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        h.runAfterDelay(16, () -> {
            w.removeBlock(p, false);
            h.assertTrue(!w.hasNeighborSignal(lamp), "Breaking left power behind");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void weakConductor(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 3, 5));
        var target = p.east(2);
        var lamp = target.above();
        var dust = target.east();
        w.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(p, ModBlocks.REMOTE_REPEATER.get().defaultBlockState()
                .setValue(RemoteRepeaterBlock.FACING, Direction.WEST));
        w.setBlockAndUpdate(p.east(), Blocks.GLASS.defaultBlockState());
        w.setBlockAndUpdate(target, Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
        w.setBlockAndUpdate(dust.below(), Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(dust, Blocks.REDSTONE_WIRE.defaultBlockState());
        w.setBlockAndUpdate(p.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        h.runAfterDelay(4, () -> {
            h.assertTrue(w.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "Weak block did not operate lamp");
            h.assertTrue(w.getBlockState(dust).getValue(RedStoneWireBlock.POWER) == 0, "Weak block powered dust");
            w.removeBlock(p, false);
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(!w.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "Stale weak power");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void transverseWire(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 3, 5));
        for (int i = -3; i <= 3; i++) w.setBlockAndUpdate(p.east(i).below(), Blocks.STONE.defaultBlockState());
        var repeater = ModBlocks.REMOTE_REPEATER.get();
        w.setBlockAndUpdate(p, repeater.defaultBlockState());
        for (int i : new int[]{-1, 1, -2, 2}) w.setBlockAndUpdate(p.east(i), Blocks.REDSTONE_WIRE.defaultBlockState());
        for (var side : List.of(Direction.EAST, Direction.WEST)) {
            var source = p.relative(side, 3);
            var end = p.relative(side.getOpposite(), 2);
            w.setBlockAndUpdate(source, Blocks.REDSTONE_BLOCK.defaultBlockState());
            var power = w.getBlockState(end).getValue(RedStoneWireBlock.POWER);
            h.assertTrue(power == 11 && !w.hasNeighborSignal(p.north()), "Expected 11 immediately, got " + power);
            w.removeBlock(source, false);
            h.assertTrue(w.getBlockState(end).getValue(RedStoneWireBlock.POWER) == 0, "Wire latched");
        }
        w.setBlockAndUpdate(p.west(3), Blocks.REDSTONE_BLOCK.defaultBlockState());
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        w.getBlockState(p).useWithoutItem(w, player, new BlockHitResult(p.getCenter(), Direction.UP, p, false));
        w.getBlockState(p).useWithoutItem(w, player, new BlockHitResult(p.getCenter().relative(Direction.NORTH, 5/16.0), Direction.UP, p, false));
        h.assertTrue(w.getBlockState(p).getValue(RemoteRepeaterBlock.DELAY) == 2
                && w.getBlockState(p).getValue(RemoteRepeaterBlock.SIDE_INPUT), "Control hit mismatch");
        h.runAfterDelay(2, () -> h.assertTrue(!w.hasNeighborSignal(p.north()), "Shortened delay"));
        h.runAfterDelay(6, () -> {
            h.assertTrue(w.hasNeighborSignal(p.north()), "Side input did not trigger front");
            repeater.switchMode(w, p, w.getBlockState(p));
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(!w.hasNeighborSignal(p.north()) && w.getBlockState(p.east(2)).getValue(RedStoneWireBlock.POWER) == 11,
                    "Side mode affected crossing");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void crafting(GameTestHelper h) {
        var w = h.getLevel();
        var r = Items.REDSTONE;
        var t = Items.REDSTONE_TORCH;
        var s = Items.STONE;
        for (var item : List.of(ModItems.QUANTUM_OBJECT, ModItems.EXCITED, ModItems.HARMONIC_EXCITED, ModItems.ATOMIC_EXCITED)) {
            var input = CraftingInput.of(3, 3, List.of(r, r, r, t, item.get(), t, s, s, s).stream().map(ItemStack::new).toList());
            var result = w.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, w).orElseThrow().value().assemble(input, w.registryAccess());
            h.assertTrue(result.is(ModItems.REMOTE_REPEATER.get()), "Non-matching quantum object " + item);
        }
        var a = ModItems.FRAME.get();
        var b = Items.ENDER_PEARL;
        var input = CraftingInput.of(3, 3, List.of(a, a, a, b, r, b, a, a, a).stream().map(ItemStack::new).toList());
        var result = w.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, w).orElseThrow().value().assemble(input, w.registryAccess());
        h.assertTrue(result.is(ModItems.TRANSFER.get()), "Transfer recipe");
        h.succeed();
    }
}
