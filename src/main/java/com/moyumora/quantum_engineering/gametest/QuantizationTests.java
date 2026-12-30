package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.Config;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.*;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.menu.TransferMenu;
import com.moyumora.quantum_engineering.network.*;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.registry.ModComponents;
import com.moyumora.quantum_engineering.well.WellLevels;
import com.moyumora.quantum_engineering.well.WellType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class QuantizationTests {
    private static BlockPos center(GameTestHelper h) {
        return h.absolutePos(new BlockPos(5, 3, 4));
    }

    private static ProbabilityTransferEntity machine(GameTestHelper h) {
        var p = center(h);
        h.getLevel().setBlockAndUpdate(p, ModBlocks.TRANSFER.get().defaultBlockState());
        return (ProbabilityTransferEntity) h.getLevel().getBlockEntity(p);
    }

    private static void pulse(ServerLevel level, BlockPos p) {
        level.setBlockAndUpdate(p.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.removeBlock(p.below(), false);
    }

    private static ItemStack fuel(int dimensions, int count) {
        var stack = new ItemStack(ModItems.HARMONIC_EXCITED.get(), count);
        stack.set(ModComponents.levels(WellType.HARMONIC), new WellLevels(5, dimensions >= 2 ? 3 : 0, dimensions == 3 ? 1 : 0));
        return stack;
    }

    @GameTest(template = "empty")
    public static void chargePriorityAndMenu(GameTestHelper h) {
        var machine = machine(h);
        var p = center(h);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(p.getCenter());
        var menu = new TransferMenu(1, player.getInventory(), machine);
        for (var bad : List.of(new ItemStack(Items.STONE), new ItemStack(ModItems.QUANTUM_OBJECT.get()))) {
            h.assertTrue(!menu.getSlot(8).mayPlace(bad) && !machine.canPlaceItem(0, bad), "Accepted invalid fuel");
            player.getInventory().setItem(9, bad);
            h.assertTrue(menu.quickMoveStack(player, 9).isEmpty() && machine.isEmpty(), "Shift-click bypass");
        }
        player.getInventory().setItem(9, fuel(2, 2));
        menu.quickMoveStack(player, 9);
        machine.setItem(1, fuel(3, 1));
        machine.setItem(2, new ItemStack(ModItems.ATOMIC_EXCITED.get(), 2));
        h.assertTrue(machine.charge() == 0 && machine.getItem(0).getCount() == 2, "Charged while off");
        h.assertTrue(menu.clickMenuButton(player, 0) && menu.enabled() && menu.charge() == 3, "Toggle failed");
        h.assertTrue(machine.getItem(0).getCount() == 1 && machine.getItem(1).getCount() == 1
                && machine.getItem(2).getCount() == 1, "Did not skip overflowing slots in order");
        menu.clickMenuButton(player, 0);
        h.assertTrue(!menu.enabled() && menu.charge() == 3, "Lost stored charge");
        h.getLevel().setBlockAndUpdate(p.east(), Blocks.STONE.defaultBlockState());
        pulse(h.getLevel(), p);
        h.assertTrue(h.getLevel().getBlockState(p.east()).is(Blocks.STONE), "Disabled machine split a block");
        var loaded = new ProbabilityTransferEntity(p, machine.getBlockState());
        loaded.loadWithComponents(machine.saveWithFullMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(loaded.charge() == 3 && !loaded.enabled() && ProbabilityTransferEntity.dimensions(loaded.getItem(1)) == 3,
                "Charge or inventory not persistent");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void skipOversizedCharge(GameTestHelper h) {
        var m = machine(h);
        var level = h.getLevel();
        var p = center(h);
        m.toggle();
        m.setItem(0, fuel(2, 2));
        h.runAfterDelay(3, () -> {
            h.assertTrue(m.charge() == 2 && m.getItem(0).getCount() == 1, "Overfilled or missed automatic charge");
            level.setBlockAndUpdate(p.east(), Blocks.OBSIDIAN.defaultBlockState());
            level.setBlockAndUpdate(p.west(), Blocks.STONE.defaultBlockState());
            pulse(level, p);
            h.assertTrue(m.charge() == 2 && level.getBlockState(p.west()).is(Blocks.STONE), "Overwrote target");
            level.removeBlock(p.west(), false);
            pulse(level, p);
            h.assertTrue(m.charge() == 3 && m.isEmpty(), "Two dimensions did not refill after spending one");
            var a = (QuantumBlockEntity) level.getBlockEntity(p.east());
            var b = (QuantumBlockEntity) level.getBlockEntity(p.west());
            h.assertTrue(a.branch().equals(b.branch()) && a.branch().probability().equals(Fraction.ONE.divide(2))
                    && QuantumData.get(level).valid(level, p.east(), a.branch()), "Invalid split");
            pulse(level, p);
            h.assertTrue(a.branch().probability().equals(Fraction.parse("1/4"))
                    && b.branch().probability().equals(Fraction.parse("3/4")) && m.charge() == 3, "Transfer cost charge");
            QuantumData.observeInPlace(level, p.east());
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.OBSIDIAN) ^ level.getBlockState(p.west()).is(Blocks.OBSIDIAN),
                    "Collapse did not restore exactly one block");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void reversedQuantization(GameTestHelper h) {
        var level = h.getLevel();
        var p = center(h);
        var m = machine(h);
        m.setItem(0, new ItemStack(ModItems.EXCITED.get()));
        m.toggle();
        ModBlocks.TRANSFER.get().switchMode(level, p, level.getBlockState(p));
        for (var block : List.of(Blocks.CHEST, Blocks.COMPARATOR, Blocks.BEDROCK, Blocks.WATER, ModBlocks.ROLLER.get())) {
            level.setBlockAndUpdate(p.west(), block.defaultBlockState());
            pulse(level, p);
            h.assertTrue(m.charge() == 1 && level.isEmptyBlock(p.east()) && level.getBlockState(p.west()).is(block),
                    "Consumed prohibited source " + block);
        }
        level.setBlockAndUpdate(p.west(), ModBlocks.FRAME.get().defaultBlockState());
        pulse(level, p);
        h.assertTrue(m.charge() == 0 && level.getBlockState(p.east()).is(ModBlocks.QUANTUM.get()), "Drop-on-push source failed");
        pulse(level, p);
        var branch = ((QuantumBlockEntity) level.getBlockEntity(p.west())).branch();
        h.assertTrue(branch.probability().equals(Fraction.parse("1/4")), "Empty charge blocked ordinary transfer");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void supportedAndRedstoneBlocks(GameTestHelper h) {
        var level = h.getLevel();
        var p = center(h);
        for (var block : List.of(Blocks.TORCH, Blocks.WALL_TORCH, Blocks.LADDER, Blocks.WHEAT, Blocks.CARROTS,
                Blocks.DANDELION, Blocks.OAK_SAPLING, Blocks.RAIL, Blocks.POWERED_RAIL, Blocks.REDSTONE_WIRE,
                Blocks.REDSTONE_TORCH, Blocks.STONE_BUTTON, Blocks.LEVER, Blocks.STONE_PRESSURE_PLATE,
                Blocks.REPEATER, Blocks.REDSTONE_LAMP, Blocks.NOTE_BLOCK, Blocks.OAK_TRAPDOOR, Blocks.OAK_FENCE_GATE,
                Blocks.COPPER_BULB, Blocks.EXPOSED_COPPER_BULB, Blocks.WEATHERED_COPPER_BULB, Blocks.OXIDIZED_COPPER_BULB,
                Blocks.WAXED_COPPER_BULB, Blocks.WAXED_EXPOSED_COPPER_BULB, Blocks.WAXED_WEATHERED_COPPER_BULB,
                Blocks.WAXED_OXIDIZED_COPPER_BULB, ModBlocks.PULSE_GENERATOR.get(), ModBlocks.REMOTE_REPEATER.get(),
                ModBlocks.STEPPER_MOTOR.get())) {
            h.assertTrue(Quantization.allowed(level, p, block.defaultBlockState()), "Rejected " + block);
        }
        var machine = machine(h);
        machine.toggle();
        machine.setItem(0, fuel(3, 1));
        for (var side : List.of(p.east(), p.west())) {
            level.setBlockAndUpdate(side.below(), Blocks.STONE.defaultBlockState());
        }
        for (var state : List.of(Blocks.TORCH.defaultBlockState(), Blocks.REDSTONE_LAMP.defaultBlockState(),
                Blocks.WAXED_COPPER_BULB.defaultBlockState().setValue(BlockStateProperties.LIT, true))) {
            level.setBlockAndUpdate(p.east(), state);
            pulse(level, p);
            for (var side : List.of(p.east(), p.west())) {
                h.assertTrue(level.getBlockEntity(side) instanceof QuantumBlockEntity be && be.branch().original() == state,
                        "Failed to split or preserve " + state);
            }
            QuantumData.observeInPlace(level, p.east());
            h.assertTrue((level.getBlockState(p.east()) == state) ^ (level.getBlockState(p.west()) == state),
                    "Failed to restore " + state);
            level.removeBlock(p.east(), false);
            level.removeBlock(p.west(), false);
        }
        h.assertTrue(machine.charge() == 0, "Expected one charge per split");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void forbiddenAndGravityBlocks(GameTestHelper h) {
        var level = h.getLevel();
        var p = center(h);
        for (var block : List.of(Blocks.REINFORCED_DEEPSLATE, Blocks.CAKE, Blocks.SEA_PICKLE, Blocks.COMPARATOR,
                Blocks.SUNFLOWER, Blocks.TALL_GRASS, Blocks.PINK_PETALS, Blocks.OAK_SIGN, Blocks.WHITE_BANNER,
                Blocks.RED_BED, Blocks.IRON_DOOR, Blocks.CANDLE, Blocks.CAULDRON, Blocks.SOUL_CAMPFIRE, Blocks.SPAWNER,
                Blocks.COMMAND_BLOCK, Blocks.STRUCTURE_BLOCK, Blocks.PISTON_HEAD, Blocks.WATER, Blocks.LAVA, Blocks.BUBBLE_COLUMN)) {
            h.assertTrue(block.defaultBlockState().is(Quantization.BLOCKS)
                    && !Quantization.allowed(level, p, block.defaultBlockState()), "Missing block " + block);
        }
        for (var item : List.of(Items.ITEM_FRAME, Items.END_CRYSTAL, Items.GLOW_ITEM_FRAME)) {
            h.assertTrue(new ItemStack(item).is(Quantization.ITEMS), "Missing item " + item);
        }
        h.assertTrue(!Quantization.allowed(level, p, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.EXTENDED, true)),
                "Accepted extended piston");
        for (var block : List.of(Blocks.OAK_FENCE, Blocks.PISTON, Blocks.STICKY_PISTON, Blocks.OBSIDIAN, Blocks.TNT,
                Blocks.SAND, Blocks.RED_SAND, Blocks.GRAVEL, Blocks.ANVIL, Blocks.BLUE_CONCRETE_POWDER)) {
            h.assertTrue(Quantization.allowed(level, p, block.defaultBlockState()), "Rejected " + block);
        }
        for (var block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("minecraft")) continue;
            var state = block.defaultBlockState();
            if (state.is(Quantization.BLOCKS) && block.asItem() != Items.AIR) {
                h.assertTrue(new ItemStack(block).is(Quantization.ITEMS), "Missing matching item tag for " + block);
            }
        }
        h.assertTrue(!Quantization.allowed(level, p, Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(BlockStateProperties.WATERLOGGED, true)), "Accepted waterlogged trapdoor");
        var panel = ModBlocks.PIPE.get().defaultBlockState().setValue(PipeBlock.FACES.get(Direction.EAST), PipeBlock.Face.PORT);
        h.assertTrue(!Quantization.allowed(level, p, panel), "Attached panels would be lost on observation");
        level.setBlockAndUpdate(p, Blocks.SAND.defaultBlockState());
        h.assertTrue(Quantization.split(level, p, p.east()), "Unsupported sand rejected");
        h.runAfterDelay(5, () -> {
            h.assertTrue(level.getBlockState(p).is(ModBlocks.QUANTUM.get()) && level.getBlockState(p.east()).is(ModBlocks.QUANTUM.get()),
                    "Scheduled falling tick disturbed pair");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void singleOutletRestrictions(GameTestHelper h) {
        var level = h.getLevel();
        var pipe = center(h);
        var input = pipe.west();
        level.setBlockAndUpdate(pipe, ModBlocks.PIPE.get().defaultBlockState()
                .setValue(PipeBlock.FACES.get(Direction.EAST), PipeBlock.Face.PORT)
                .setValue(PipeBlock.FACES.get(Direction.WEST), PipeBlock.Face.PORT));
        var previous = Config.UNQUANTIFIABLE.get();
        try {
            Config.UNQUANTIFIABLE.set(List.of("minecraft:lapis_block", "minecraft:redstone_lamp", "minecraft:waxed_copper_bulb"));
            for (var block : List.of(Blocks.REDSTONE_LAMP, Blocks.WAXED_COPPER_BULB, ModBlocks.ROLLER.get(), Blocks.LAPIS_BLOCK)) {
                level.setBlockAndUpdate(input, block.defaultBlockState());
                var resolver = new PistonStructureResolver(level, input.west(), Direction.EAST, true);
                h.assertTrue(resolver.resolve() && !PistonTransfer.push(level, input.west(), resolver), "Pushed " + block);
                PistonTransfer.roll(level, Map.of(input, Direction.EAST));
                h.assertTrue(!PistonTransfer.pull(level, pipe, Direction.EAST) && level.getBlockState(input).is(block)
                        && level.isEmptyBlock(pipe.east()), "Rolled or pulled " + block);
            }
        } finally {
            Config.UNQUANTIFIABLE.set(previous);
        }
        for (var block : List.of(Blocks.LAPIS_BLOCK, Blocks.REDSTONE_LAMP, Blocks.WAXED_COPPER_BULB)) {
            level.setBlockAndUpdate(input, block.defaultBlockState());
            PistonTransfer.roll(level, Map.of(input, Direction.EAST));
            h.assertTrue(level.getBlockState(pipe.east()).is(block), "Failed to roll " + block);
            h.assertTrue(PistonTransfer.pull(level, pipe, Direction.WEST) && level.getBlockState(input).is(block),
                    "Failed to pull " + block);
            var resolver = new PistonStructureResolver(level, input.west(), Direction.EAST, true);
            h.assertTrue(resolver.resolve() && PistonTransfer.push(level, input.west(), resolver)
                    && level.getBlockState(pipe.east()).is(block), "Failed to push " + block);
            level.removeBlock(pipe.east(), false);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void pistonMovesRoller(GameTestHelper h) {
        var level = h.getLevel();
        var p = center(h);
        var roller = RollerBlock.orient(ModBlocks.ROLLER.get().defaultBlockState(), Direction.NORTH, Direction.DOWN);
        h.assertTrue(roller.is(Quantization.BLOCKS) && new ItemStack(roller.getBlock()).is(Quantization.ITEMS),
                "Roller missing from quantization blacklist");
        level.setBlockAndUpdate(p, roller);
        level.setBlockAndUpdate(p.west(), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(p.west(2), Blocks.REDSTONE_BLOCK.defaultBlockState());
        h.runAfterDelay(6, () -> {
            var target = p.east();
            h.assertTrue(level.getBlockState(target) == roller && level.getBlockEntity(target) instanceof RollerEntity,
                    "Roller did not survive piston move");
            var pipe = target.east();
            level.setBlockAndUpdate(pipe, ModBlocks.PIPE.get().defaultBlockState()
                    .setValue(PipeBlock.FACES.get(Direction.WEST), PipeBlock.Face.PORT)
                    .setValue(PipeBlock.FACES.get(Direction.NORTH), PipeBlock.Face.PORT)
                    .setValue(PipeBlock.FACES.get(Direction.SOUTH), PipeBlock.Face.PORT));
            PistonTransfer.roll(level, Map.of(target, Direction.EAST));
            h.assertTrue(level.getBlockState(target) == roller && level.getBlockEntity(target) instanceof RollerEntity
                    && level.isEmptyBlock(pipe.south()) && level.isEmptyBlock(pipe.north()), "Roller entered a multi-outlet pipe");
            h.succeed();
        });
    }
}
