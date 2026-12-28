package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.registry.ModComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeModeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, QuantumEngineering.MODID);

    static {
        CREATIVE_MODE_TABS.register("quantum_engineering_tab", () -> CreativeModeTab.builder()
                .icon(() -> ModItems.WRENCH.get().getDefaultInstance())
                .title(Component.translatable("itemGroup.quantum_engineering_tab"))
                .displayItems((parameters, output) -> ModItems.ITEMS.getEntries().forEach(entry -> {
                    var stack = new ItemStack(entry.get());
                    // Match the excited example so the creative sample can be run through the machine.
                    if (stack.is(ModItems.QUANTUM_OBJECT.get())) stack.set(ModComponents.PROBABILITY.get(), Fraction.ONE.divide(6));
                    output.accept(stack);
                }))
                .build());
    }
}
