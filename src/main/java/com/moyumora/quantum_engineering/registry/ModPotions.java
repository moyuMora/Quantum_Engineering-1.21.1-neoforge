package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = QuantumEngineering.MODID)
public final class ModPotions {
    public static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, QuantumEngineering.MODID);
    public static final Holder<Potion> LONG_LUCK = POTIONS.register("long_luck",
            () -> new Potion("luck", new MobEffectInstance(MobEffects.LUCK, 9600)));
    public static final Holder<Potion> STRONG_LUCK = POTIONS.register("strong_luck",
            () -> new Potion("luck", new MobEffectInstance(MobEffects.LUCK, 1800, 1)));

    @SubscribeEvent public static void brew(RegisterBrewingRecipesEvent event) {
        var builder = event.getBuilder();
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (entry.get() instanceof QuantumObjectItem item) builder.addMix(Potions.AWKWARD, item, Potions.LUCK);
        }
        builder.addMix(Potions.LUCK, Items.REDSTONE, LONG_LUCK);
        builder.addMix(Potions.LUCK, Items.GLOWSTONE_DUST, STRONG_LUCK);
        // Vanilla container recipes already handle gunpowder and dragon's breath.
    }
}
