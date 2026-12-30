package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.BlockPlacerBlock;
import com.moyumora.quantum_engineering.block.BlockPlacerEntity;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class MaterialsTests {
    @GameTest(template = "empty")
    public static void silencingTape(GameTestHelper h) {
        var level = h.getLevel();
        var grid = CraftingInput.of(2, 2, List.of(new ItemStack(Items.SLIME_BALL), ItemStack.EMPTY,
                ItemStack.EMPTY, new ItemStack(Items.PAPER)));
        var tape = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow()
                .value().assemble(grid, level.registryAccess());
        var lookup = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        h.assertTrue(tape.is(ModItems.SILENCING_TAPE.get()) && tape.getMaxDamage() == 128
                && tape.supportsEnchantment(lookup.getHolderOrThrow(Enchantments.UNBREAKING))
                && tape.supportsEnchantment(lookup.getHolderOrThrow(Enchantments.MENDING)), "Tape recipe or enchantments");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, tape);
        var pos = h.absolutePos(new BlockPos(4, 3, 4));
        var hit = new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false);
        var context = new UseOnContext(player, hand, hit);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        tape.onItemUseFirst(context);
        int uses = 0;
        for (var machine : List.of(ModBlocks.BLOCK_PLACER, ModBlocks.ROLLER, ModBlocks.STEPPER_MOTOR, ModBlocks.PULSE_GENERATOR,
                ModBlocks.REMOTE_REPEATER, ModBlocks.PROBABILITY, ModBlocks.TRANSFER, ModBlocks.ACCELERATOR,
                ModBlocks.HARVEST, ModBlocks.INTERFACE, ModBlocks.EXCITER, ModBlocks.HARMONIC_EXCITER, ModBlocks.ATOMIC_EXCITER)) {
            var state = machine.get().defaultBlockState();
            level.setBlockAndUpdate(pos, state);
            var entity = level.getBlockEntity(pos);
            tape.onItemUseFirst(context);
            tape.onItemUseFirst(context);
            h.assertTrue(tape.getDamageValue() == ++uses && level.getBlockEntity(pos) == entity
                    && ModSounds.volume(level.getBlockState(pos), 0.5F) == 0.1F, "Tape failed on " + machine.getId());
            level.destroyBlock(pos, false);
            level.setBlockAndUpdate(pos, state);
            h.assertTrue(ModSounds.volume(level.getBlockState(pos), 0.5F) == 0.5F, "Tape survived replacement");
        }
        tape.setDamageValue(127);
        tape.onItemUseFirst(context);
        h.assertTrue(tape.isEmpty(), "Tape did not break on last use");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void blockPlacerFacesAndPulses(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(4, 3, 4));
        for (var face : Direction.values()) {
            var state = ModBlocks.BLOCK_PLACER.get().defaultBlockState().setValue(BlockPlacerBlock.FACING, face);
            level.setBlockAndUpdate(pos, state);
            var placer = (BlockPlacerEntity) level.getBlockEntity(pos);
            var power = pos.relative(face.getOpposite());
            var target = pos.relative(face);
            h.assertTrue(placer.getContainerSize() == 9, "Placer size");
            placer.setItem(0, new ItemStack(Items.STICK));
            placer.setItem(2, new ItemStack(Items.BRICKS, 2));
            placer.setItem(8, new ItemStack(Items.GOLD_BLOCK));
            level.setBlockAndUpdate(target, Blocks.OBSIDIAN.defaultBlockState());
            level.setBlockAndUpdate(power, Blocks.REDSTONE_BLOCK.defaultBlockState());
            h.assertTrue(level.getBlockState(target).is(Blocks.OBSIDIAN) && placer.getItem(2).getCount() == 2,
                    "Replaced occupied target " + face);
            level.removeBlock(target, false);
            h.assertTrue(level.isEmptyBlock(target), "Repeated activation under constant power");
            for (int i = 0; i < 3; i++) {
                level.removeBlock(power, false);
                level.setBlockAndUpdate(power, Blocks.REDSTONE_BLOCK.defaultBlockState());
                h.assertTrue(level.getBlockState(target).is(i < 2 ? Blocks.BRICKS : Blocks.GOLD_BLOCK)
                        && placer.getItem(2).getCount() == Math.max(0, 1 - i), "Placement order or count " + face);
                level.removeBlock(target, false);
            }
            h.assertTrue(placer.getItem(0).is(Items.STICK) && placer.getItem(8).isEmpty(), "Consumed non-block");
            level.removeBlock(power, false);
            placer.clearContent();
            level.removeBlock(pos, false);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void coldOreBiomes(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        var features = registries.registryOrThrow(Registries.PLACED_FEATURE);
        var low = features.get(ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "cryogenic_metal_ore"));
        var high = features.get(ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "mountain_cryogenic_metal_ore"));
        h.assertTrue(low != null && high != null, "Missing cold ore features");
        registries.registryOrThrow(Registries.BIOME).holders().forEach(biome -> {
            boolean cold = biome.is(Tags.Biomes.IS_COLD_OVERWORLD);
            boolean mountain = biome.is(Tags.Biomes.IS_MOUNTAIN);
            var settings = biome.value().getGenerationSettings();
            h.assertTrue(settings.hasFeature(low) == (cold && !mountain)
                    && settings.hasFeature(high) == (cold && mountain), "Wrong ore distribution in " + biome.key());
        });
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void cryogenicOreLoot(GameTestHelper h) {
        var level = h.getLevel();
        var lookup = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var plain = new ItemStack(Items.IRON_PICKAXE);
        var silk = plain.copy();
        var fortune = plain.copy();
        silk.enchant(lookup.getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        fortune.enchant(lookup.getHolderOrThrow(Enchantments.FORTUNE), 3);
        var pos = h.absolutePos(new BlockPos(4, 3, 4));
        for (var block : List.of(ModBlocks.CRYOGENIC_METAL_ORE.get(), ModBlocks.DEEPSLATE_CRYOGENIC_METAL_ORE.get())) {
            var state = block.defaultBlockState();
            h.assertTrue(state.requiresCorrectToolForDrops() && plain.isCorrectToolForDrops(state)
                    && !new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(state), "Unexpected ore tool tier");
            var drops = Block.getDrops(state, level, pos, null, null, plain);
            h.assertTrue(drops.size() == 1 && drops.getFirst().is(ModItems.RAW_CRYOGENIC_METAL.get())
                    && drops.getFirst().getCount() == 1, "Wrong ore drop");
            h.assertTrue(Block.getDrops(state, level, pos, null, null, silk).getFirst().is(block.asItem()), "Silk touch");
            int total = 0;
            for (int i = 0; i < 48; i++) {
                var stack = Block.getDrops(state, level, pos, null, null, fortune).getFirst();
                h.assertTrue(stack.is(ModItems.RAW_CRYOGENIC_METAL.get()) && stack.getCount() <= 4, "Fortune yield");
                total += stack.getCount();
            }
            h.assertTrue(total > 48, "Fortune was ignored");
        }
        for (var item : List.of(ModItems.CRYOGENIC_METAL_ORE, ModItems.DEEPSLATE_CRYOGENIC_METAL_ORE,
                ModItems.RAW_CRYOGENIC_METAL)) {
            var input = new SingleRecipeInput(new ItemStack(item.get()));
            h.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level).isEmpty()
                    && level.getRecipeManager().getRecipeFor(RecipeType.BLASTING, input, level).isEmpty(), "Smeltable metal");
        }
        h.succeed();
    }
}
