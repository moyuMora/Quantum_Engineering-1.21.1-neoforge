package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.ProbabilityObserverBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import com.moyumora.quantum_engineering.block.ProbabilityObserverEntity;
import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.menu.ProbabilityMenu;
import com.moyumora.quantum_engineering.network.Branch;
import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.network.QuantumData;
import com.moyumora.quantum_engineering.recipe.ProbabilityRecipe;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.registry.ModBlocks;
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
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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

    private static ProbabilityObserverEntity storage(ServerLevel level, BlockPos pos) {
        return (ProbabilityObserverEntity) level.getBlockEntity(pos);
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
    public static void observerOrientations(GameTestHelper h) {
        var observer = ModBlocks.PROBABILITY.get();
        var key = ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "probability_observer");
        h.assertTrue(key.equals(BuiltInRegistries.BLOCK.getKey(observer))
                && key.equals(BuiltInRegistries.ITEM.getKey(observer.asItem())), "Observer registry name");
        h.assertTrue(key.equals(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(ModBlockEntities.PROBABILITY.get())),
                "Observer block entity ID");
        var origin = BlockPos.ZERO;
        var orientations = new java.util.HashSet<BlockPos>();
        for (var state : observer.getStateDefinition().getPossibleStates()) {
            var front = state.getValue(ProbabilityObserverBlock.FACING);
            var right = ProbabilityObserverBlock.input(state, origin, false);
            var left = ProbabilityObserverBlock.input(state, origin, true);
            h.assertTrue(left.equals(origin.subtract(right)) && right.cross(front.getNormal()).distManhattan(origin) == 1, "Invalid input axis");
            orientations.add(right.offset(origin.relative(front, 3)));
            for (var face : Direction.values()) {
                var turned = ProbabilityObserverBlock.adjust(state, face);
                var expected = face.getAxis() == front.getAxis() ? front.getNormal() : face.getNormal().cross(front.getNormal());
                h.assertTrue(turned.getValue(ProbabilityObserverBlock.FACING).getNormal().equals(expected), "Wrong turn " + face);
                h.assertTrue(ProbabilityObserverBlock.adjust(turned, face.getOpposite()) == state, "Reverse turn failed");
                for (int i = 0; i < 3; i++) turned = ProbabilityObserverBlock.adjust(turned, face);
                h.assertTrue(turned == state, "Four turns failed " + face);
            }
        }
        h.assertTrue(orientations.size() == 24, "Expected 24 distinct orientations");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void verticalObserver(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var initial = level.getBlockState(p);
        var state = ProbabilityObserverBlock.adjust(initial, Direction.NORTH);
        h.assertTrue(ProbabilityObserverBlock.input(state, p, true).equals(p.above())
                && ProbabilityObserverBlock.input(state, p, false).equals(p.below()), "Vertical inputs reversed");
        var player = h.makeMockPlayer(GameType.CREATIVE);
        var hit = new net.minecraft.world.phys.BlockHitResult(p.getCenter(), Direction.NORTH, p.south(), false);
        var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new ItemStack(ModItems.PROBABILITY.get()), hit);
        h.assertTrue(ModBlocks.PROBABILITY.get().getStateForPlacement(context) == state, "Wall placement");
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
    public static void pipeToProbabilityObserver(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var pipe = ModBlocks.PIPE.get().defaultBlockState();
        var outlet = pipe.setValue(PipeBlock.FACES.get(Direction.SOUTH), PipeBlock.Face.PORT);
        level.setBlockAndUpdate(p.north(), pipe.setValue(PipeBlock.FACES.get(Direction.NORTH), PipeBlock.Face.PORT));
        level.setBlockAndUpdate(p.north().west(), outlet);
        level.setBlockAndUpdate(p.north().east(), outlet);
        level.setBlockAndUpdate(p.north(2), Blocks.IRON_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.north(3), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.SOUTH));
        power(level, p.north(3));
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockEntity(p.west()) instanceof QuantumBlockEntity, "No pipe output");
            var branch = ((QuantumBlockEntity) level.getBlockEntity(p.west())).branch();
            h.assertTrue(QuantumData.get(level).valid(level, p.east(), branch), "Missing paired pipe output");
            power(level, p);
            assertCleared(h, branch.id(), p.west(), p.east());
            var result = storage(level, p).getItem(0);
            h.assertTrue(result.is(ModItems.BARRIER_FRAME.get()) && result.getCount() == 4,
                    "Iron halves should produce four frames");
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
            h.assertTrue(machine.getItem(1).is(ModItems.QUANTUM_OBJECT.get()), "Missing default output");
            var copy = new ProbabilityObserverEntity(p, machine.getBlockState());
            copy.loadWithComponents(machine.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            h.assertTrue(copy.getItem(1).is(ModItems.QUANTUM_OBJECT.get()), "Lost inventory on reload");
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
        var state = ProbabilityObserverBlock.adjust(level.getBlockState(p), Direction.UP);
        h.assertTrue(ProbabilityObserverBlock.input(state, p, true).equals(p.south())
                && ProbabilityObserverBlock.input(state, p, false).equals(p.north()), "Expected counterclockwise rotation");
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
    public static void equalGlassDefaultsAndStacks(GameTestHelper h) {
        var level = h.getLevel();
        var p = machine(h);
        var storage = storage(level, p);
        storage.setItem(0, new ItemStack(ModItems.QUANTUM_OBJECT.get(), 63));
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
        var pattern = CraftingInput.of(3, 3, List.of(frame, frame, frame, Items.OBSERVER, frame,
                Items.OBSERVER, frame, frame, frame).stream().map(ItemStack::new).toList());
        var crafted = recipes.getRecipeFor(RecipeType.CRAFTING, pattern, level).orElseThrow().value()
                .assemble(pattern, level.registryAccess());
        h.assertTrue(crafted.is(ModItems.PROBABILITY.get()) && crafted.getCount() == 1, "Machine crafting recipe");
        for (var color : DyeColor.values()) {
            var glass = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(color.getName() + "_stained_glass"));
            var input = new ProbabilityRecipe.Input(glass, THIRD, TWO_THIRDS);
            h.assertTrue(recipes.getRecipeFor(ModMachines.TYPE.get(), new ProbabilityRecipe.Input(glass, HALF, HALF), level)
                    .isEmpty(), "Old glass recipe still matches " + color);
            h.assertTrue(recipes.getRecipeFor(ModMachines.TYPE.get(), new ProbabilityRecipe.Input(glass, TWO_THIRDS, THIRD), level)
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
