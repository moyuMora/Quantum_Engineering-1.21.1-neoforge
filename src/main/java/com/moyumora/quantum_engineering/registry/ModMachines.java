package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.menu.AcceleratorMenu;
import com.moyumora.quantum_engineering.menu.HarvestMenu;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.menu.ProbabilityMenu;
import com.moyumora.quantum_engineering.menu.TransferMenu;
import com.moyumora.quantum_engineering.menu.SquareWellMenu;
import com.moyumora.quantum_engineering.recipe.ProbabilityRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public final class ModMachines {
    private static final String ID = ModBlocks.PROBABILITY.getId().getPath();
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, QuantumEngineering.MODID);
    private static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, QuantumEngineering.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, QuantumEngineering.MODID);
    public static final Supplier<MenuType<SquareWellMenu>> EXCITER = MENUS.register(ModBlocks.EXCITER.getId().getPath(),
            () -> new MenuType<>(SquareWellMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<MenuType<AcceleratorMenu>> ACCELERATOR = MENUS.register(ModBlocks.ACCELERATOR.getId().getPath(),
            () -> new MenuType<>(AcceleratorMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<MenuType<HarvestMenu>> HARVEST = MENUS.register(ModBlocks.HARVEST.getId().getPath(),
            () -> new MenuType<>(HarvestMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<MenuType<TransferMenu>> TRANSFER = MENUS.register(ModBlocks.TRANSFER.getId().getPath(),
            () -> new MenuType<>(TransferMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<MenuType<ProbabilityMenu>> MENU = MENUS.register(ID,
            () -> new MenuType<>(ProbabilityMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<RecipeType<ProbabilityRecipe>> TYPE = TYPES.register(ID,
            () -> RecipeType.simple(ModBlocks.PROBABILITY.getId()));
    public static final Supplier<RecipeSerializer<ProbabilityRecipe>> SERIALIZER = SERIALIZERS.register(ID, ProbabilityRecipe.Serializer::new);

    public static void register(IEventBus bus) {
        MENUS.register(bus);
        TYPES.register(bus);
        SERIALIZERS.register(bus);
    }
}
