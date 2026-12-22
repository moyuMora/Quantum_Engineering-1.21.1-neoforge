package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.QuantumEngineering;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModCreativeModeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, QuantumEngineering.MODID);

    public static final Supplier<CreativeModeTab> QUANTUM_ENGINEERTING_TAB =
            CREATIVE_MODE_TABS.register("quantum_engineering_tab", () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ModItems.WRENCH.get()))
                    .title(Component.translatable("itemGroup.quantum_engineering_tab"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.WRENCH);
                        output.accept(ModItems.PIPE);
                        output.accept(ModItems.PORT);
                    }).build());


    public static void register(IEventBus eventBus){
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
