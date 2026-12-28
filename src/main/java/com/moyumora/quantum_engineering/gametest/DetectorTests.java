package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.Config;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.DetectorBlock;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class DetectorTests {
    private static ItemStack craft(GameTestHelper h, Item... grid) {
        var level = h.getLevel();
        var input = CraftingInput.of(3, 3, List.of(grid).stream().map(ItemStack::new).toList());
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    @GameTest(template = "empty")
    public static void machineRecipesAndTools(GameTestHelper h) {
        Item f = ModItems.FRAME.get(), i = Items.IRON_INGOT, r = Items.REDSTONE;
        Item a = Items.ACACIA_PLANKS, b = Items.BIRCH_PLANKS;
        h.assertTrue(craft(h, a,r,b, b,i,a, f,f,f).is(ModItems.ROLLER.get()), "Mixed plank roller");
        h.assertTrue(craft(h, f,i,f, f,i,f, r,i,r).is(ModItems.STEPPER_MOTOR.get()), "Motor recipe");
        Item wall = ModItems.POTENTIAL_BARRIER_WALL.get(), torch = Items.REDSTONE_TORCH;
        Item quartz = Items.QUARTZ, stone = Items.STONE;
        for (var quantum : List.of(ModItems.QUANTUM_OBJECT, ModItems.EXCITED, ModItems.HARMONIC_EXCITED, ModItems.ATOMIC_EXCITED)) {
            h.assertTrue(craft(h, wall,wall,wall, i,quantum.get(),i, wall,i,wall).is(ModItems.EXCITER.get()),
                    "Exciter recipe " + quantum);
            var pulse = craft(h, torch,torch,torch, quartz,quantum.get(),quartz, stone,stone,stone);
            h.assertTrue(pulse.is(ModItems.PULSE_GENERATOR.get()) && pulse.getCount() == 1, "Pulse recipe " + quantum);
        }
        var blocks = new ArrayList<Block>(List.of(ModBlocks.POTENTIAL_BARRIER_WALL.get(), ModBlocks.BARRIER_GLASS.get(),
                ModBlocks.EXCITER.get(), ModBlocks.PROBABILITY.get(), ModBlocks.TRANSFER.get()));
        ModBlocks.COLORED_GLASS.values().forEach(glass -> blocks.add(glass.get()));
        for (Block block : blocks) {
            var state = block.defaultBlockState();
            h.assertTrue(state.requiresCorrectToolForDrops() && !new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state)
                    && new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(state), "Wrong tool tier for " + block);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void frameRecipes(GameTestHelper h) {
        Item a = ModItems.FRAME.get(), b = Items.STICK, e = Items.AIR;
        var wrench = craft(h, e,e,a, e,b,e, b,e,e);
        h.assertTrue(wrench.is(ModItems.WRENCH.get()) && wrench.getCount() == 1, "Wrong wrench recipe");
        h.assertTrue(craft(h, a,e,e, e,b,e, e,e,b).is(ModItems.WRENCH.get()), "Mirrored wrench recipe");
        var pipes = craft(h, a,a,a, e,e,e, a,a,a);
        h.assertTrue(pipes.is(ModItems.PIPE.get()) && pipes.getCount() == 16, "Wrong pipe recipe");
        h.assertTrue(craft(h, a,a,a, a,a,a, e,e,e).isEmpty(), "Pipe recipe requires a gap");
        var ports = craft(h, e,e,e, a,a,a, e,e,e);
        h.assertTrue(ports.is(ModItems.PORT.get()) && ports.getCount() == 6, "Wrong port recipe");
        h.assertTrue(craft(h, a,e,e, a,e,e, a,e,e).isEmpty(), "Ports require a horizontal row");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void dispenseDetector(GameTestHelper h) {
        var level = h.getLevel();
        var center = h.absolutePos(new BlockPos(5, 3, 5));
        // Side-power vertical dispensers to keep the setup inside the test structure.
        var power = new ArrayList<BlockPos>();
        for (var d : Direction.values()) {
            var pos = center.relative(d, 2);
            level.setBlockAndUpdate(pos, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, d.getOpposite()));
            var dispenser = (DispenserBlockEntity) level.getBlockEntity(pos);
            dispenser.setItem(0, new ItemStack(ModItems.DETECTOR.get(), 2));
            power.add(pos.relative(d.getAxis().isVertical() ? Direction.EAST : d));
        }
        Runnable pulse = () -> power.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.REDSTONE_BLOCK.defaultBlockState()));
        pulse.run();
        h.runAfterDelay(5, () -> {
            for (var d : Direction.values()) {
                var dispenser = (DispenserBlockEntity) level.getBlockEntity(center.relative(d, 2));
                h.assertTrue(level.getBlockState(center.relative(d)).is(ModBlocks.DETECTOR.get())
                        && dispenser.getItem(0).getCount() == 1, "Placement failed toward " + d.getOpposite());
            }
            power.forEach(pos -> level.removeBlock(pos, false));
            pulse.run();
        });
        h.runAfterDelay(10, () -> {
            for (var d : Direction.values()) {
                var dispenser = (DispenserBlockEntity) level.getBlockEntity(center.relative(d, 2));
                h.assertTrue(dispenser.getItem(0).is(ModItems.DETECTOR.get()) && dispenser.getItem(0).getCount() == 1,
                        "Blocked dispenser consumed an item toward " + d.getOpposite());
                h.assertTrue(level.getBlockState(center.relative(d)).is(ModBlocks.DETECTOR.get()), "Lost detector");
            }
            h.assertTrue(level.isEmptyBlock(center), "Dispenser placed through a block");
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(3)).isEmpty(), "Ejected item");
            power.forEach(pos -> level.removeBlock(pos, false));
            for (var d : Direction.values()) level.removeBlock(center.relative(d), false);
            pulse.run();
        });
        h.runAfterDelay(15, () -> {
            for (var d : Direction.values()) {
                var dispenser = (DispenserBlockEntity) level.getBlockEntity(center.relative(d, 2));
                h.assertTrue(dispenser.isEmpty() && level.getBlockState(center.relative(d)).is(ModBlocks.DETECTOR.get()),
                        "Could not place the retained detector toward " + d.getOpposite());
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void detectorRecipeAndMining(GameTestHelper h) {
        var level = h.getLevel();
        var crafted = craft(h,
                Items.STRING, Items.RAIL, Items.STRING,
                Items.RAIL, Items.TNT, Items.RAIL,
                Items.STRING, Items.RAIL, Items.STRING);
        h.assertTrue(crafted.is(ModItems.DETECTOR.get()) && crafted.getCount() == 1, "Wrong detector recipe");
        h.assertTrue(ModItems.FRAME.get().getBlock() == ModBlocks.FRAME.get(), "B36 frame must place the core block");
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, ModBlocks.DETECTOR.get().defaultBlockState());
        var sounds = level.getBlockState(p).getSoundType(level, p, null);
        var tnt = Blocks.TNT.defaultBlockState().getSoundType(level, p, null);
        h.assertTrue(sounds.getPlaceSound() == tnt.getPlaceSound() && sounds.getBreakSound() == tnt.getBreakSound()
                && sounds.getVolume() == tnt.getVolume() && sounds.getPitch() == tnt.getPitch(),
                "Detector placement and break sounds must match TNT");
        level.destroyBlock(p, true);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(p));
        h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(ModItems.DETECTOR.get()), "Normal detector drop");
        h.succeed();
    }

    private static void checkResult(GameTestHelper h, BlockPos pos, boolean primed) {
        var box = new AABB(pos).inflate(1.5);
        var items = h.getLevel().getEntitiesOfClass(ItemEntity.class, box);
        var tnt = h.getLevel().getEntitiesOfClass(PrimedTnt.class, box);
        h.assertTrue(primed ? tnt.size() == 1 && items.isEmpty()
                : tnt.isEmpty() && items.size() == 1 && items.getFirst().getItem().is(ModItems.FRAME.get())
                && items.getFirst().getItem().getCount() == 1, "Expected exactly one " + (primed ? "primed TNT" : "frame"));
        tnt.forEach(PrimedTnt::discard);
    }

    @GameTest(template = "empty")
    public static void detectorChanceAndSwitch(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 4));
        boolean enabled = Config.DETECTOR_TNT_ENABLED.getAsBoolean();
        try {
            // The first nextInt(100) rolls for these seeds are 0 and 1 respectively.
            Config.DETECTOR_TNT_ENABLED.set(true);
            DetectorBlock.dropWhenPushed(level, pos, RandomSource.create(18));
            checkResult(h, pos, true);
            DetectorBlock.dropWhenPushed(level, pos.east(5), RandomSource.create(76));
            checkResult(h, pos.east(5), false);
            Config.DETECTOR_TNT_ENABLED.set(false);
            DetectorBlock.dropWhenPushed(level, pos.east(10), RandomSource.create(18));
            checkResult(h, pos.east(10), false);
        } finally {
            Config.DETECTOR_TNT_ENABLED.set(enabled);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void framePistonAndNetwork(GameTestHelper h) {
        var state = ModBlocks.FRAME.get().defaultBlockState();
        h.assertTrue(state.getCollisionShape(h.getLevel(), h.absolutePos(new BlockPos(3, 2, 4))).isEmpty(),
                "Frame must have no collision");
        var pos = h.absolutePos(new BlockPos(3, 2, 4));
        h.assertTrue(state.propagatesSkylightDown(h.getLevel(), pos)
                && state.getLightBlock(h.getLevel(), pos) == 0 && !state.canOcclude(), "Frame blocked light");
        pistonAndNetwork(h, ModBlocks.FRAME.get());
    }

    @GameTest(template = "empty")
    public static void detectorPistonAndNetwork(GameTestHelper h) {
        pistonAndNetwork(h, ModBlocks.DETECTOR.get());
    }

    private static void pistonAndNetwork(GameTestHelper h, Block block) {
        var level = h.getLevel();
        var direct = h.absolutePos(new BlockPos(3, 2, 4));
        var exit = direct.east(7);
        level.setBlockAndUpdate(direct, block.defaultBlockState());
        level.setBlockAndUpdate(exit, block.defaultBlockState());
        var pipe = ModBlocks.PIPE.get().defaultBlockState()
                .setValue(PipeBlock.FACES.get(Direction.WEST), PipeBlock.Face.PORT)
                .setValue(PipeBlock.FACES.get(Direction.EAST), PipeBlock.Face.PORT);
        level.setBlockAndUpdate(exit.west(), pipe);
        level.setBlockAndUpdate(exit.west(2), Blocks.IRON_BLOCK.defaultBlockState());
        for (var piston : List.of(direct.west(), exit.west(3))) {
            level.setBlockAndUpdate(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
            level.setBlockAndUpdate(piston.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        }
        h.runAfterDelay(5, () -> {
            h.assertTrue(level.getBlockState(direct).is(Blocks.PISTON_HEAD), "Block obstructed piston");
            h.assertTrue(level.getBlockState(exit).is(Blocks.IRON_BLOCK), "Block obstructed network exit");
            for (var pos : List.of(direct, exit)) {
                boolean primed = !level.getEntitiesOfClass(PrimedTnt.class, new AABB(pos).inflate(1.5)).isEmpty();
                h.assertTrue(!primed || block == ModBlocks.DETECTOR.get() && Config.DETECTOR_TNT_ENABLED.getAsBoolean(), "Unexpected TNT");
                checkResult(h, pos, primed);
            }
            h.succeed();
        });
    }
}
