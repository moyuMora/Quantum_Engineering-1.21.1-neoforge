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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class DetectorTests {
    @GameTest(template = "empty")
    public static void detectorRecipeAndMining(GameTestHelper h) {
        var level = h.getLevel();
        var input = CraftingInput.of(3, 3, List.of(
                Items.STRING, Items.RAIL, Items.STRING,
                Items.RAIL, Items.TNT, Items.RAIL,
                Items.STRING, Items.RAIL, Items.STRING).stream().map(ItemStack::new).toList());
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var crafted = recipe.value().assemble(input, level.registryAccess());
        h.assertTrue(crafted.is(ModItems.DETECTOR.get()) && crafted.getCount() == 1, "Wrong detector recipe");
        h.assertTrue(!(ModItems.FRAME.get() instanceof BlockItem), "Frames must not be placeable");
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
    public static void detectorPistonAndNetwork(GameTestHelper h) {
        var level = h.getLevel();
        var direct = h.absolutePos(new BlockPos(3, 2, 4));
        var exit = direct.east(7);
        level.setBlockAndUpdate(direct, ModBlocks.DETECTOR.get().defaultBlockState());
        level.setBlockAndUpdate(exit, ModBlocks.DETECTOR.get().defaultBlockState());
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
            h.assertTrue(level.getBlockState(direct).is(Blocks.PISTON_HEAD), "Detector blocked piston");
            h.assertTrue(level.getBlockState(exit).is(Blocks.IRON_BLOCK), "Detector blocked network exit");
            for (var pos : List.of(direct, exit)) {
                boolean primed = !level.getEntitiesOfClass(PrimedTnt.class, new AABB(pos).inflate(1.5)).isEmpty();
                h.assertTrue(!primed || Config.DETECTOR_TNT_ENABLED.getAsBoolean(), "TNT is disabled");
                checkResult(h, pos, primed);
            }
            h.succeed();
        });
    }
}
