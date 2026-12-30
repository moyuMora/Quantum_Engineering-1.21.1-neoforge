package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.ProbabilityCrafterBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import com.moyumora.quantum_engineering.block.ProbabilityCrafterEntity;
import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.menu.ProbabilityMenu;
import com.moyumora.quantum_engineering.network.Branch;
import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.network.QuantumData;
import com.moyumora.quantum_engineering.recipe.ProbabilityRecipe;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.registry.ModComponents;
import com.moyumora.quantum_engineering.registry.ModMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.math.BigInteger;
import java.util.List;
import java.util.UUID;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class ProbabilityTests {
    private static final Fraction HALF = Fraction.ONE.divide(2);
    private static final Fraction THIRD = Fraction.ONE.divide(3);
    private static final Fraction TWO_THIRDS = THIRD.add(THIRD);

    private static BlockPos machine(GameTestHelper h) {
        var p = h.absolutePos(new BlockPos(5, 2, 4));
        h.getLevel().setBlockAndUpdate(p, ModBlocks.PROBABILITY.get().defaultBlockState());
        return p;
    }

    private static ProbabilityCrafterEntity storage(ServerLevel level, BlockPos pos) {
        return (ProbabilityCrafterEntity) level.getBlockEntity(pos);
    }

    private static void place(ServerLevel level, BlockPos pos, Branch branch) {
        level.setBlockAndUpdate(pos, ModBlocks.QUANTUM.get().defaultBlockState());
        QuantumData.get(level).put(pos, branch);
        ((QuantumBlockEntity) level.getBlockEntity(pos)).initialize(branch);
    }

    private static UUID pair(ServerLevel level, Block block, BlockPos a, BlockPos b) {
        var branch = new Branch(UUID.randomUUID(), block.defaultBlockState(), HALF);
        place(level, a, branch);
        place(level, b, branch);
        return branch.id();
    }

    private static UUID thirds(ServerLevel level, Block glass, BlockPos a, BlockPos b) {
        var branch = new Branch(UUID.randomUUID(), glass.defaultBlockState(), THIRD);
        place(level, a, branch);
        place(level, b, branch.withProbability(TWO_THIRDS));
        return branch.id();
    }

    private static void power(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
    }

    private static void assertCleared(GameTestHelper h, UUID id, BlockPos... positions) {
        var level = h.getLevel();
        var tag = QuantumData.get(level).save(new CompoundTag(), level.registryAccess());
        for (var row : tag.getList("Branches", Tag.TAG_COMPOUND)) {
            h.assertTrue(!id.equals(((CompoundTag) row).getUUID("Group")), "Orphaned saved branch " + id);
        }
        for (var pos : positions) {
            h.assertTrue(!level.getBlockState(pos).is(ModBlocks.QUANTUM.get())
                    && !(level.getBlockEntity(pos) instanceof QuantumBlockEntity), "Unresolved branch " + pos);
        }
    }

    private static void oneWinner(GameTestHelper h, Block original, BlockPos... positions) {
        int count = 0;
        for (var pos : positions) {
            if (h.getLevel().getBlockState(pos).is(original)) count++;
            else h.assertTrue(h.getLevel().isEmptyBlock(pos), "Unexpected collapse result");
        }
        h.assertTrue(count == 1, "Expected one original in the world, got " + count);
    }

    @GameTest(template = "empty")
    public static void probabilityTransfer(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 3, 4));
        var machine = ModBlocks.TRANSFER.get();
        level.setBlockAndUpdate(p, machine.defaultBlockState());
        var id = pair(level, Blocks.IRON_ORE, p.west(), p.east());
        power(level, p);
        var a = (QuantumBlockEntity) level.getBlockEntity(p.east());
        var b = (QuantumBlockEntity) level.getBlockEntity(p.west());
        h.assertTrue(a.branch().probability().equals(Fraction.parse("1/4"))
                && b.branch().probability().equals(Fraction.parse("3/4")), "Incorrect half-transfer");
        machine.switchMode(level, p, level.getBlockState(p));
        h.assertTrue(a.branch().probability().equals(Fraction.parse("1/4")), "Repeated while powered");
        level.removeBlock(p.below(), false);
        power(level, p);
        h.assertTrue(a.branch().probability().equals(Fraction.parse("5/8"))
                && b.branch().probability().equals(Fraction.parse("3/8")), "Incorrect reverse transfer");
        var restored = QuantumData.load(QuantumData.get(level).save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        h.assertTrue(restored.valid(level, p.east(), a.branch()), "Updated weights failed to persist");
        QuantumData.observeInPlace(level, p.east());
        assertCleared(h, id, p.east(), p.west());
        oneWinner(h, Blocks.IRON_ORE, p.east(), p.west());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void transferPreservesOtherCopies(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 3, 5));
        var block = ModBlocks.TRANSFER.get();
        var state = block.turnWithWrench(block.defaultBlockState(), Direction.NORTH);
        level.setBlockAndUpdate(p, state);
        var a = ProbabilityCrafterBlock.input(state, p, false);
        var b = ProbabilityCrafterBlock.input(state, p, true);
        var branch = new Branch(UUID.randomUUID(), Blocks.STONE.defaultBlockState(), THIRD);
        for (var site : List.of(a, b, p.east(2))) place(level, site, branch);
        level.setBlockAndUpdate(p.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        var data = QuantumData.get(level);
        h.assertTrue(data.valid(level, a, branch.withProbability(Fraction.ONE.divide(6)))
                && data.valid(level, b, branch.withProbability(HALF)) && data.valid(level, p.east(2), branch),
                "Three-way transfer failed");
        var separate = pair(level, Blocks.STONE, p.west(), p.west(2));
        h.assertTrue(!data.transferHalf(level, p.west(), b), "Transferred across groups");
        ((QuantumBlockEntity) level.getBlockEntity(p.east(2))).initialize(branch.withProbability(HALF));
        h.assertTrue(!data.transferHalf(level, a, b), "Transferred from a corrupt group");
        QuantumData.observeInPlace(level, b);
        QuantumData.observeInPlace(level, p.west());
        assertCleared(h, branch.id(), a, b, p.east(2));
        assertCleared(h, separate, p.west(), p.west(2));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void paradoxTntProducts(GameTestHelper h) {
        var w = h.getLevel();
        var p = machine(h);
        var block = ModBlocks.PARADOX_TNT.get();
        var chest = storage(w, p);
        for (var left : List.of(HALF, THIRD, TWO_THIRDS)) {
            var right = left.equals(HALF) ? HALF : left.equals(THIRD) ? TWO_THIRDS : THIRD;
            var input = new ProbabilityRecipe.Input(block.defaultBlockState(), left, right);
            var matches = w.getRecipeManager().getRecipesFor(ModMachines.TYPE.get(), input, w);
            h.assertTrue(matches.size() == 1 && matches.getFirst().value().result().is(Items.TNT),
                    "Overlapping or missing paradox TNT recipe " + left);
        }
        var id = pair(w, block, p.west(), p.east());
        power(w, p);
        assertCleared(h, id, p.west(), p.east());
        h.assertTrue(chest.getItem(0).is(Items.TNT) && chest.getItem(0).getCount() == 1
                && chest.getItem(1).isEmpty(), "Equal pair must give just one TNT");
        w.removeBlock(p.below(), false);
        var d = BigInteger.TEN.pow(40);
        var branch = new Branch(UUID.randomUUID(), block.defaultBlockState(), new Fraction(BigInteger.ONE, d));
        place(w, p.west(), branch);
        place(w, p.east(), branch.withProbability(new Fraction(d.subtract(BigInteger.ONE), d)));
        power(w, p);
        assertCleared(h, branch.id(), p.west(), p.east());
        h.assertTrue(chest.getItem(0).is(Items.TNT) && chest.getItem(0).getCount() == 2
                && chest.getItem(1).is(ModItems.PARADOX_TNT.get()) && chest.getItem(1).getCount() == 1,
                "Unequal pair did not yield TNT plus the guaranteed refund at this precision");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void variableTnt(GameTestHelper h) {
        var w = h.getLevel();
        var pos = machine(h);
        var chest = storage(w, pos);
        var pair = pair(w, Blocks.TNT, pos.west(), pos.east());
        power(w, pos);
        assertCleared(h, pair, pos.west(), pos.east());
        h.assertTrue(chest.getItem(0).is(ModItems.PARADOX_TNT.get()) && chest.getItem(1).isEmpty(), "Half pair refunded TNT");
        h.assertTrue(ProbabilityRecipe.refundChance(HALF) == 0
                && Math.abs(ProbabilityRecipe.refundChance(Fraction.parse("1/5")) - 0.2) < 0.000001
                && ProbabilityRecipe.refundChance(Fraction.parse("4/5")) == ProbabilityRecipe.refundChance(Fraction.parse("1/5")),
                "Incorrect return chance");
        w.removeBlock(pos.below(), false);
        // The chance rounds to exactly one, so this test never depends on a lucky roll.
        var denominator = BigInteger.TEN.pow(40);
        var branch = new Branch(UUID.randomUUID(), Blocks.TNT.defaultBlockState(), new Fraction(BigInteger.ONE, denominator));
        place(w, pos.east(), branch);
        place(w, pos.west(), branch.withProbability(new Fraction(denominator.subtract(BigInteger.ONE), denominator)));
        power(w, pos);
        assertCleared(h, branch.id(), pos.west(), pos.east());
        h.assertTrue(chest.getItem(0).getCount() == 2 && chest.getItem(1).is(Items.TNT)
                && chest.getItem(1).getCount() == 1, "ParadoxTnt and TNT payout");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void transitionCoreAndAncientDebris(GameTestHelper h) {
        record Case(BlockState state, String left, String right, Item output, int count) {}
        var level = h.getLevel();
        var pos = machine(h);
        var lamp = Blocks.REDSTONE_LAMP.defaultBlockState();
        for (var recipe : List.of(
                new Case(lamp.setValue(BlockStateProperties.LIT, true), "5/12", "7/12", ModItems.TRANSITION_CORE.get(), 1),
                new Case(lamp, "5/12", "7/12", ModItems.QUANTUM_OBJECT.get(), 1),
                new Case(ModBlocks.FRAME.get().defaultBlockState(), "5/12", "7/12", ModItems.QUANTUM_OBJECT.get(), 1),
                new Case(Blocks.ANCIENT_DEBRIS.defaultBlockState(), "1/4", "3/4", Items.NETHERITE_SCRAP, 2))) {
            var halves = new ProbabilityRecipe.Input(recipe.state, HALF, HALF);
            h.assertTrue(level.getRecipeManager().getRecipeFor(ModMachines.TYPE.get(), halves, level).isEmpty(),
                    "Unexpected half recipe for " + recipe.state);
            for (var side : List.of(Direction.WEST, Direction.EAST)) {
                var branch = new Branch(UUID.randomUUID(), recipe.state, Fraction.parse(recipe.left));
                place(level, pos.relative(side), branch);
                place(level, pos.relative(side.getOpposite()), branch.withProbability(Fraction.parse(recipe.right)));
                power(level, pos);
                var result = storage(level, pos).removeItemNoUpdate(0);
                h.assertTrue(result.is(recipe.output) && result.getCount() == recipe.count,
                        "Wrong output for " + recipe.state + " with smaller share on " + side);
                if (result.is(ModItems.QUANTUM_OBJECT.get())) {
                    h.assertTrue(branch.probability().equals(result.get(ModComponents.PROBABILITY.get())), "Lost probability");
                }
                assertCleared(h, branch.id(), pos.west(), pos.east());
                level.removeBlock(pos.below(), false);
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void oreYields(GameTestHelper h) {
        record Ore(Block normal, Block deep, Item product, int count) {}
        var level = h.getLevel();
        var pos = machine(h);
        for (var ore : List.of(
                new Ore(Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE, Items.COAL, 2),
                new Ore(Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, Items.RAW_IRON, 2),
                new Ore(ModBlocks.CRYOGENIC_METAL_ORE.get(), ModBlocks.DEEPSLATE_CRYOGENIC_METAL_ORE.get(),
                        ModItems.RAW_CRYOGENIC_METAL.get(), 2),
                new Ore(Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Items.RAW_GOLD, 2),
                new Ore(Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE, Items.RAW_COPPER, 6),
                new Ore(Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE, Items.LAPIS_LAZULI, 12),
                new Ore(Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, Items.REDSTONE, 6),
                new Ore(Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE, Items.EMERALD, 2),
                new Ore(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Items.DIAMOND, 2),
                new Ore(Blocks.NETHER_GOLD_ORE, null, Items.GOLD_NUGGET, 6),
                new Ore(Blocks.NETHER_QUARTZ_ORE, null, Items.QUARTZ, 2))) {
            for (var block : new Block[]{ore.normal, ore.deep}) {
                if (block == null) continue;
                boolean deep = block == ore.deep;
                var left = deep ? Fraction.parse("3/4") : HALF;
                var right = deep ? Fraction.ONE.divide(4) : HALF;
                var input = new ProbabilityRecipe.Input(block.defaultBlockState(), right, left);
                h.assertTrue(level.getRecipeManager().getRecipeFor(ModMachines.TYPE.get(), input, level).isPresent(),
                        "Missing ore recipe " + block);
                var branch = new Branch(UUID.randomUUID(), block.defaultBlockState(), left);
                place(level, pos.west(), branch);
                place(level, pos.east(), branch.withProbability(right));
                power(level, pos);
                var result = storage(level, pos).removeItemNoUpdate(0);
                h.assertTrue(result.is(ore.product) && result.getCount() == (deep ? ore.count * 3 / 2 : ore.count),
                        "Wrong output for " + block + ": " + result);
                assertCleared(h, branch.id(), pos.west(), pos.east());
                level.removeBlock(pos.below(), false);
            }
        }
        pair(level, Blocks.DEEPSLATE_DIAMOND_ORE, pos.west(), pos.east());
        power(level, pos);
        h.assertTrue(storage(level, pos).getItem(0).is(Items.DEEPSLATE_DIAMOND_ORE), "Expected the original deep ore");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void crafterOrientations(GameTestHelper h) {
        var crafter = ModBlocks.PROBABILITY.get();
        var key = ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "probability_crafter");
        h.assertTrue(key.equals(BuiltInRegistries.BLOCK.getKey(crafter))
                && key.equals(BuiltInRegistries.ITEM.getKey(crafter.asItem())), "Crafter registry name");
        h.assertTrue(key.equals(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(ModBlockEntities.PROBABILITY.get())),
                "Crafter block entity ID");
        var origin = BlockPos.ZERO;
        var orientations = new java.util.HashSet<BlockPos>();
        for (var state : crafter.getStateDefinition().getPossibleStates()) {
            var front = state.getValue(ProbabilityCrafterBlock.FACING);
            var right = ProbabilityCrafterBlock.input(state, origin, false);
            var left = ProbabilityCrafterBlock.input(state, origin, true);
            h.assertTrue(left.equals(origin.subtract(right)) && right.cross(front.getNormal()).distManhattan(origin) == 1, "Invalid input axis");
            orientations.add(right.offset(origin.relative(front, 3)));
            for (var face : Direction.values()) {
                var turned = ModBlocks.PROBABILITY.get().turnWithWrench(state, face);
                var expected = face.getAxis() == front.getAxis() ? front.getNormal() : face.getNormal().cross(front.getNormal());
                h.assertTrue(turned.getValue(ProbabilityCrafterBlock.FACING).getNormal().equals(expected), "Wrong turn " + face);
                h.assertTrue(ModBlocks.PROBABILITY.get().turnWithWrench(turned, face.getOpposite()) == state, "Reverse turn failed");
                for (int i = 0; i < 3; i++) turned = ModBlocks.PROBABILITY.get().turnWithWrench(turned, face);
                h.assertTrue(turned == state, "Four turns failed " + face);
            }
        }
        h.assertTrue(orientations.size() == 24, "Expected 24 distinct orientations");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void verticalCrafter(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var initial = level.getBlockState(p);
        var state = ModBlocks.PROBABILITY.get().turnWithWrench(initial, Direction.NORTH);
        h.assertTrue(ProbabilityCrafterBlock.input(state, p, true).equals(p.above())
                && ProbabilityCrafterBlock.input(state, p, false).equals(p.below()), "Vertical inputs reversed");
        var player = h.makeMockPlayer(GameType.CREATIVE);
        var hit = new net.minecraft.world.phys.BlockHitResult(p.getCenter(), Direction.NORTH, p.south(), false);
        var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new ItemStack(ModItems.PROBABILITY.get()), hit);
        for (var block : java.util.List.of(ModBlocks.PROBABILITY.get(), ModBlocks.TRANSFER.get())) {
            var placed = block.getStateForPlacement(context);
            h.assertTrue(placed.getValue(ProbabilityCrafterBlock.FACING) == context.getHorizontalDirection().getOpposite()
                    && ProbabilityCrafterBlock.input(placed, p, true).getY() == p.getY()
                    && ProbabilityCrafterBlock.input(placed, p, false).getY() == p.getY(), "Wall placement rolled " + block);
        }
        var entity = storage(level, p);
        entity.setItem(8, new ItemStack(Items.DIAMOND));
        level.setBlockAndUpdate(p, state);
        var id = thirds(level, Blocks.BLUE_STAINED_GLASS, p.below(), p.above());
        level.setBlockAndUpdate(p.south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        assertCleared(h, id, p.above(), p.below());
        h.assertTrue(storage(level, p) == entity && entity.getItem(8).is(Items.DIAMOND)
                && entity.getItem(0).is(ModBlocks.COLORED_GLASS.get(DyeColor.BLUE).get().asItem()), "Vertical craft or inventory failed");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void pipeToProbabilityCrafter(GameTestHelper h) {
        pipeCraft(h, Blocks.IRON_BLOCK, ModItems.POTENTIAL_BARRIER_WALL.get(), 4);
    }

    @GameTest(template = "empty")
    public static void pipeParadoxToTnt(GameTestHelper h) {
        pipeCraft(h, ModBlocks.PARADOX_TNT.get(), Items.TNT, 1);
    }

    private static void pipeCraft(GameTestHelper h, Block input, Item output, int count) {
        var level = h.getLevel();
        var p = machine(h);
        var pipe = ModBlocks.PIPE.get().defaultBlockState();
        var outlet = pipe.setValue(PipeBlock.FACES.get(Direction.SOUTH), PipeBlock.Face.PORT);
        level.setBlockAndUpdate(p.north(), pipe.setValue(PipeBlock.FACES.get(Direction.NORTH), PipeBlock.Face.PORT));
        level.setBlockAndUpdate(p.north().west(), outlet);
        level.setBlockAndUpdate(p.north().east(), outlet);
        level.setBlockAndUpdate(p.north(2), input.defaultBlockState());
        level.setBlockAndUpdate(p.north(3), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.SOUTH));
        power(level, p.north(3));
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockEntity(p.west()) instanceof QuantumBlockEntity, "No pipe output");
            var branch = ((QuantumBlockEntity) level.getBlockEntity(p.west())).branch();
            h.assertTrue(QuantumData.get(level).valid(level, p.east(), branch), "Missing paired pipe output");
            power(level, p);
            assertCleared(h, branch.id(), p.west(), p.east());
            var result = storage(level, p).getItem(0);
            h.assertTrue(result.is(output) && result.getCount() == count, "Unexpected pipe recipe result " + result);
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void glassCraftAndRisingEdge(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var id = thirds(level, Blocks.GLASS, p.west(), p.east());
        power(level, p);
        var machine = storage(level, p);
        assertCleared(h, id, p.west(), p.east());
        h.assertTrue(level.isEmptyBlock(p.west()) && level.isEmptyBlock(p.east()), "Craft caused collapse");
        h.assertTrue(machine.getItem(0).is(ModItems.BARRIER_GLASS.get()), "Missing barrier glass");
        h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(2)).isEmpty(), "Unexpected drops");
        var next = pair(level, Blocks.STONE, p.west(), p.east());
        h.runAfterDelay(4, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(ModBlocks.QUANTUM.get()), "Repeated while powered");
            level.removeBlock(p.below(), false);
            power(level, p);
            assertCleared(h, next, p.west(), p.east());
            h.assertTrue(machine.getItem(1).is(Items.STONE), "Missing original block item");
            var copy = new ProbabilityCrafterEntity(p, machine.getBlockState());
            copy.loadWithComponents(machine.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            h.assertTrue(copy.getItem(1).is(Items.STONE), "Lost inventory on reload");
            var player = h.makeMockPlayer(GameType.SURVIVAL);
            var menu = machine.createMenu(1, player.getInventory(), player);
            h.assertTrue(menu instanceof ProbabilityMenu && menu.getType() == ModMachines.MENU.get()
                    && menu.slots.size() == 45 && machine.getContainerSize() == 9, "Invalid 3x3 menu");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void unrelatedPairsObserveInOrder(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var left = pair(level, Blocks.GLASS, p.west(), p.west(3));
        var right = pair(level, Blocks.GLASS, p.east(), p.east(3));
        power(level, p);
        assertCleared(h, left, p.west(), p.west(3));
        oneWinner(h, Blocks.GLASS, p.west(), p.west(3));
        level.removeBlock(p.below(), false);
        h.runAfterDelay(1, () -> h.assertTrue(level.getBlockState(p.east()).is(ModBlocks.QUANTUM.get()), "Right resolved early"));
        h.runAfterDelay(2, () -> {
            assertCleared(h, right, p.east(), p.east(3));
            oneWinner(h, Blocks.GLASS, p.east(), p.east(3));
            h.assertTrue(storage(level, p).isEmpty(), "Mixed groups crafted");
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(3)).isEmpty(), "Observation dropped an item");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void incompletePairObservesWholeGroup(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var branch = new Branch(UUID.randomUUID(), Blocks.GOLD_BLOCK.defaultBlockState(), Fraction.ONE.divide(3));
        for (var pos : List.of(p.west(), p.east(), p.north(2))) place(level, pos, branch);
        power(level, p);
        assertCleared(h, branch.id(), p.west(), p.east(), p.north(2));
        oneWinner(h, Blocks.GOLD_BLOCK, p.west(), p.east(), p.north(2));
        h.assertTrue(storage(level, p).isEmpty(), "Two thirds cannot craft");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void missingBranchCannotCraft(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var id = pair(level, Blocks.GLASS, p.west(), p.east());
        level.setBlockAndUpdate(p.east(), Blocks.STONE.defaultBlockState());
        power(level, p);
        assertCleared(h, id, p.west(), p.east());
        h.assertTrue(level.isEmptyBlock(p.west()) && level.getBlockState(p.east()).is(Blocks.STONE)
                && storage(level, p).isEmpty(), "Invalid pair minted a result or removed a normal block");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void fullInventoryAndRotation(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var storage = storage(level, p);
        for (int i = 0; i < 9; i++) storage.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        var state = ModBlocks.PROBABILITY.get().turnWithWrench(level.getBlockState(p), Direction.UP);
        h.assertTrue(ProbabilityCrafterBlock.input(state, p, true).equals(p.south())
                && ProbabilityCrafterBlock.input(state, p, false).equals(p.north()), "Expected counterclockwise rotation");
        level.setBlockAndUpdate(p, state);
        var id = thirds(level, Blocks.RED_STAINED_GLASS, p.north(), p.south());
        power(level, p);
        assertCleared(h, id, p.north(), p.south());
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(2));
        h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(ModBlocks.COLORED_GLASS.get(DyeColor.RED).get().asItem()),
                "Expected a single matching colored item");
        var point = drops.getFirst().position();
        h.assertTrue(point.equals(p.north().getCenter()) || point.equals(p.south().getCenter()), "Drop was not centered");
        h.assertTrue(storage.getItem(8).getCount() == 64, "Lost items on rotation");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void replacedRightSideStaysUnobserved(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var right = p.east();
        var original = pair(level, Blocks.IRON_BLOCK, right, right.east(2));
        power(level, p);
        QuantumData.observeInPlace(level, right);
        assertCleared(h, original, right, right.east(2));
        var replacement = pair(level, Blocks.GLASS, right, right.east(2));
        h.runAfterDelay(3, () -> {
            var expected = new Branch(replacement, Blocks.GLASS.defaultBlockState(), HALF);
            h.assertTrue(QuantumData.get(level).valid(level, right, expected), "Delayed scan consumed a replacement");
            QuantumData.observeInPlace(level, right);
            assertCleared(h, replacement, right, right.east(2));
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void crafterStoresLesserProbability(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var storage = storage(level, p);
        for (boolean reverse : new boolean[]{true, false}) {
            var id = thirds(level, Blocks.STONE, reverse ? p.east() : p.west(), reverse ? p.west() : p.east());
            power(level, p);
            assertCleared(h, id, p.west(), p.east());
            level.removeBlock(p.below(), false);
        }
        var stack = storage.getItem(0);
        h.assertTrue(stack.is(ModItems.QUANTUM_OBJECT.get()) && stack.getCount() == 2
                && THIRD.equals(stack.get(ModComponents.PROBABILITY.get())), "Unordered pair must store one third");
        pair(level, Blocks.STONE, p.west(), p.east());
        power(level, p);
        h.assertTrue(stack.getCount() == 2 && storage.getItem(1).is(Items.STONE)
                && storage.getItem(1).getCount() == 1, "Equal pair should return one stone");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void equalPairWithoutItemIsObserved(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var id = pair(level, Blocks.FROSTED_ICE, p.west(), p.east());
        power(level, p);
        h.assertTrue(storage(level, p).isEmpty(), "Unexpected output for a block without an item");
        assertCleared(h, id, p.west(), p.east());
        oneWinner(h, Blocks.FROSTED_ICE, p.west(), p.east());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void equalGlassDefaultsAndStacks(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var storage = storage(level, p);
        storage.setItem(0, new ItemStack(Items.GLASS, 63));
        var id = pair(level, Blocks.GLASS, p.west(), p.east());
        power(level, p);
        h.assertTrue(storage.getItem(0).getCount() == 64 && storage.getItem(1).isEmpty(), "Expected stacked default output");
        assertCleared(h, id, p.west(), p.east());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void allColorsAndReversedWeights(GameTestHelper h) {
        var level = h.getLevel();
        var recipes = level.getRecipeManager();
        var frame = ModItems.FRAME.get();
        var pattern = CraftingInput.of(3, 3, List.of(frame, frame, frame, Items.QUARTZ, Items.REDSTONE,
                Items.QUARTZ, frame, frame, frame).stream().map(ItemStack::new).toList());
        var crafted = recipes.getRecipeFor(RecipeType.CRAFTING, pattern, level).orElseThrow().value()
                .assemble(pattern, level.registryAccess());
        h.assertTrue(crafted.is(ModItems.PROBABILITY.get()) && crafted.getCount() == 1, "Machine crafting recipe");
        for (var color : DyeColor.values()) {
            var glass = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(color.getName() + "_stained_glass"));
            var state = glass.defaultBlockState();
            var input = new ProbabilityRecipe.Input(state, THIRD, TWO_THIRDS);
            h.assertTrue(recipes.getRecipeFor(ModMachines.TYPE.get(), new ProbabilityRecipe.Input(state, HALF, HALF), level)
                    .isEmpty(), "Old glass recipe still matches " + color);
            h.assertTrue(recipes.getRecipeFor(ModMachines.TYPE.get(), new ProbabilityRecipe.Input(state, TWO_THIRDS, THIRD), level)
                    .isPresent(), "Reversed input missing for " + color);
            var output = recipes.getRecipeFor(ModMachines.TYPE.get(), input, level).orElseThrow().value()
                    .assemble(input, level.registryAccess());
            h.assertTrue(output.is(ModBlocks.COLORED_GLASS.get(color).get().asItem()), "Wrong color " + color);
            var items = new java.util.ArrayList<ItemStack>();
            for (int i = 0; i < 9; i++) items.add(new ItemStack(i == 4 ? DyeItem.byColor(color) : ModItems.BARRIER_GLASS.get()));
            var grid = CraftingInput.of(3, 3, items);
            var dyed = recipes.getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow().value()
                    .assemble(grid, level.registryAccess());
            h.assertTrue(dyed.is(output.getItem()) && dyed.getCount() == 8, "Dye recipe for " + color);
        }
        h.succeed();
    }
}
