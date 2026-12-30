package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.registry.ModComponents;
import com.moyumora.quantum_engineering.registry.ModPotions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class LuckBrewingTests {
    private static void check(GameTestHelper h, ItemStack stack, Holder<Potion> potion, int ticks, int amplifier) {
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        h.assertTrue(contents != null && contents.is(potion), "Wrong potion " + stack);
        var effect = contents.getAllEffects().iterator().next();
        h.assertTrue(effect.is(MobEffects.LUCK) && effect.getDuration() == ticks && effect.getAmplifier() == amplifier,
                "Wrong luck effect " + effect);
    }

    @GameTest(template = "empty")
    public static void luckModifiers(GameTestHelper h) {
        var brewing = h.getLevel().potionBrewing();
        var awkward = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD);
        for (var item : List.of(ModItems.QUANTUM_OBJECT, ModItems.EXCITED, ModItems.HARMONIC_EXCITED, ModItems.ATOMIC_EXCITED)) {
            var reagent = new ItemStack(item.get());
            h.assertTrue(brewing.isIngredient(reagent) && brewing.hasMix(awkward, reagent), "Invalid reagent " + reagent);
            check(h, brewing.mix(reagent, awkward), Potions.LUCK, 6000, 0);
        }
        var redstone = new ItemStack(Items.REDSTONE);
        var glowstone = new ItemStack(Items.GLOWSTONE_DUST);
        var luck = PotionContents.createItemStack(Items.POTION, Potions.LUCK);
        var longer = brewing.mix(redstone, luck);
        var stronger = brewing.mix(glowstone, luck);
        check(h, longer, ModPotions.LONG_LUCK, 9600, 0);
        check(h, stronger, ModPotions.STRONG_LUCK, 1800, 1);
        h.assertTrue(!brewing.hasMix(longer, glowstone) && !brewing.hasMix(stronger, redstone), "Stackable modifiers");
        for (var bottle : List.of(luck, longer, stronger)) {
            var splash = brewing.mix(new ItemStack(Items.GUNPOWDER), bottle);
            h.assertTrue(splash.is(Items.SPLASH_POTION) && splash.get(DataComponents.POTION_CONTENTS)
                    .equals(bottle.get(DataComponents.POTION_CONTENTS)), "Gunpowder changed potion effects");
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 440)
    public static void luckBrewingStand(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 4));
        level.setBlockAndUpdate(pos, Blocks.BREWING_STAND.defaultBlockState());
        var stand = (BrewingStandBlockEntity) level.getBlockEntity(pos);
        var bottles = List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION);
        for (int i = 0; i < 3; i++) stand.setItem(i, PotionContents.createItemStack(bottles.get(i), Potions.AWKWARD));
        var reagent = new ItemStack(ModItems.QUANTUM_OBJECT.get(), 2);
        reagent.set(ModComponents.PROBABILITY.get(), Fraction.ONE.divide(6));
        stand.setItem(3, reagent);
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        h.runAfterDelay(410, () -> {
            h.assertTrue(stand.getItem(3).getCount() == 1, "Expected one reagent per batch");
            for (int i = 0; i < 3; i++) {
                h.assertTrue(stand.getItem(i).is(bottles.get(i)), "Changed bottle type");
                check(h, stand.getItem(i), Potions.LUCK, 6000, 0);
            }
            h.succeed();
        });
    }
}
