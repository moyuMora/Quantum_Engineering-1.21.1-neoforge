package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import static com.moyumora.quantum_engineering.block.PulseGeneratorBlock.*;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class PulseGeneratorTests {
    private static BlockState generator() { return ModBlocks.PULSE_GENERATOR.get().defaultBlockState(); }

    @GameTest(template = "empty")
    public static void pulseCraftAndSupport(GameTestHelper h) {
        var level = h.getLevel();
        var input = CraftingInput.of(3, 3, List.of(Items.REDSTONE_TORCH, Items.REDSTONE_TORCH, Items.REDSTONE_TORCH,
                        Items.QUARTZ, ModItems.QUANTUM_OBJECT.get(), Items.QUARTZ, Items.STONE, Items.STONE, Items.STONE)
                .stream().map(ItemStack::new).toList());
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var output = recipe.value().assemble(input, level.registryAccess());
        h.assertTrue(output.is(ModItems.PULSE_GENERATOR.get()) && output.getCount() == 1, "Pulse recipe");
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        h.assertTrue(!generator().canSurvive(level, p), "Generator floated");
        level.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
        h.assertTrue(generator().canSurvive(level, p), "Rejected a solid support");
        level.setBlockAndUpdate(p, generator());
        level.removeBlock(p.below(), false);
        h.assertTrue(level.isEmptyBlock(p), "Did not detach");
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(p));
        h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(ModItems.PULSE_GENERATOR.get()), "Support drop");
        h.succeed();
    }

    private static boolean click(GameTestHelper h, BlockPos p, double x, double z) {
        var level = h.getLevel();
        var state = level.getBlockState(p);
        var rear = state.getValue(FACING);
        Vec3 aim = p.getCenter().relative(rear, (z - 8) / 16.0).relative(rear.getCounterClockWise(), (x - 8) / 16.0);
        BlockHitResult hit = state.getShape(level, p).clip(aim.add(0, 1, 0), aim.add(0, -1, 0), p);
        h.assertTrue(hit != null && hit.getLocation().y > p.getY() + 0.4, "Ray missed torch");
        return state.useWithoutItem(level, h.makeMockPlayer(GameType.SURVIVAL), hit).consumesAction();
    }

    @GameTest(template = "empty")
    public static void pulseControls(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 2, 4));
        level.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
        for (var rear : Direction.Plane.HORIZONTAL) {
            var initial = generator().setValue(FACING, rear);
            level.setBlockAndUpdate(p, initial);
            h.assertTrue(!click(h, p, 2, 12), "Fixed torch changed the setting");
            // Aiming anywhere along the travel path must still work after the torch moves away.
            for (double x : new double[]{4.05, 6.5, 9.5, 12.5, 14.95}) {
                for (int i = 0; i < 4; i++) {
                    h.assertTrue(click(h, p, x, i % 2 == 0 ? 10.1 : 13.9), "Missed slider track at " + x);
                    h.assertTrue(level.getBlockState(p).getValue(DELAY) == (i + 1) % 4 + 1, "Track missed a step");
                }
            }
            for (int i = 0; i < 4; i++) {
                h.assertTrue(click(h, p, 5 + 3 * i, 12), "Missed slider " + rear + " at " + i);
                h.assertTrue(level.getBlockState(p).getValue(DELAY) == (i + 1) % 4 + 1, "Wrong period setting");
            }
            h.assertTrue(click(h, p, 8, 3) && !level.getBlockState(p).getValue(AUTOMATIC), "Did not enter input mode");
            h.assertTrue(click(h, p, 8, 3) && level.getBlockState(p) == initial, "Did not restore automatic mode");
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 190)
    public static void pulseTiming(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(3, 2, 4));
        var start = level.getGameTime();
        for (int i = 0; i < 4; i++) {
            var p = origin.east(4 * i);
            level.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(p, generator().setValue(FACING, Direction.from2DDataValue(i)));
            for (int step = 0; step < i; step++) click(h, p, 5 + step * 3, 12);
        }
        h.onEachTick(() -> {
            long elapsed = level.getGameTime() - start;
            for (int i = 0; i < 4; i++) {
                var p = origin.east(4 * i);
                int period = 10 << i;
                for (var d : Direction.values()) {
                    int expected = d == Direction.from2DDataValue(i) && elapsed >= period && elapsed % period < 2 ? 15 : 0;
                    if (level.getSignal(p, d) != expected || level.getDirectSignal(p, d) != expected) {
                        h.fail("Wrong output on " + d + " at tick " + elapsed + " for period " + period);
                    }
                }
            }
            if (elapsed >= 163) h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void pulseRearStrength(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        for (var pos : List.of(p, p.north(), p.south())) level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p, generator());
        click(h, p, 8, 3);
        level.setBlockAndUpdate(p.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        var plate = Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState();
        h.runAfterDelay(12, () -> {
            h.assertTrue(!level.getBlockTicks().hasScheduledTick(p, generator().getBlock()), "Side input started the clock");
            level.removeBlock(p.east(), false);
            level.setBlockAndUpdate(p.north(), Blocks.REDSTONE_WIRE.defaultBlockState());
            level.setBlockAndUpdate(p.south(), plate.setValue(POWER, 7));
        });
        h.runAfterDelay(13, () -> {
            h.assertTrue(level.getBlockState(p.north()).getValue(POWER) == 7, "Dust failed to receive strength 7");
            level.setBlockAndUpdate(p.south(), plate.setValue(POWER, 11));
        });
        h.runAfterDelay(14, () -> h.assertTrue(level.getSignal(p, Direction.SOUTH) == 7, "Input changed mid-pulse"));
        h.runAfterDelay(15, () -> h.assertTrue(level.getBlockState(p.north()).getValue(POWER) == 0, "Pulse stuck on"));
        h.runAfterDelay(23, () -> {
            h.assertTrue(level.getBlockState(p.north()).getValue(POWER) == 11, "Did not resample rear signal");
            level.removeBlock(p.south(), false);
        });
        h.runAfterDelay(34, () -> {
            h.assertTrue(level.getSignal(p, Direction.SOUTH) == 0 && !level.getBlockTicks().hasScheduledTick(p, generator().getBlock()),
                    "Clock continued after input stopped");
            h.succeed();
        });
    }
}
