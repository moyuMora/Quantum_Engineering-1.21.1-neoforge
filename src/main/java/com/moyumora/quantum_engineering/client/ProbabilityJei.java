package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.vanilla.IJeiIngredientInfoRecipe;
import mezz.jei.api.registration.*;
import mezz.jei.api.runtime.IJeiRuntime;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class ProbabilityJei implements IModPlugin {
    private static final ResourceLocation ID = ModBlocks.PROBABILITY.getId();
    private static final RecipeType<ProbabilityDisplay> TYPE = new RecipeType<>(ID, ProbabilityDisplay.class);

    @Override public ResourceLocation getPluginUid() { return ID; }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        ProbabilityScreen.openInJei = () -> {
            var gui = runtime.getRecipesGui();
            gui.showTypes(List.of(TYPE));
            return gui.isOpen();
        };
    }

    @Override public void onRuntimeUnavailable() {
        ProbabilityScreen.openInJei = () -> false;
    }

    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new Category(registration.getJeiHelpers().getGuiHelper()
                .createDrawableItemLike(ModItems.PROBABILITY.get())));
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(TYPE, ProbabilityDisplay.all());
        var stack = ModItems.QUANTUM_OBJECT.get().getDefaultInstance();
        registration.getIngredientManager().createTypedIngredient(stack).ifPresent(item ->
                registration.addRecipes(RecipeTypes.INFORMATION, List.of(new QuantumObjectInfo(item))));
    }

    // JEI's addItemStackInfo expands translations into literal lines during registration.
    private record QuantumObjectInfo(ITypedIngredient<?> item) implements IJeiIngredientInfoRecipe {
        @Override public List<ITypedIngredient<?>> getIngredients() { return List.of(item); }
        @Override public List<FormattedText> getDescription() {
            return List.of(Component.translatable("gui.quantum_engineering.fallback"));
        }
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(TYPE, ModItems.PROBABILITY.get());
    }

    private record Category(IDrawable icon) implements IRecipeCategory<ProbabilityDisplay> {
        @Override public RecipeType<ProbabilityDisplay> getRecipeType() { return TYPE; }
        @Override public Component getTitle() { return ModBlocks.PROBABILITY.get().getName(); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return ProbabilityDisplay.WIDTH; }
        @Override public int getHeight() { return ProbabilityDisplay.HEIGHT; }
        @Override public ResourceLocation getRegistryName(ProbabilityDisplay recipe) { return recipe.id(); }

        @Override public void setRecipe(IRecipeLayoutBuilder builder, ProbabilityDisplay recipe, IFocusGroup focuses) {
            for (int i = 0; i < 3; i++) {
                var slot = builder.addSlot(i == 1 ? RecipeIngredientRole.OUTPUT : RecipeIngredientRole.INPUT)
                        .setPosition(ProbabilityDisplay.itemX(i), ProbabilityDisplay.ITEM_Y).addItemStack(recipe.item(i));
                if (i == 1 && recipe.refund()) slot.addRichTooltipCallback((view, tooltip) ->
                        tooltip.add(Component.translatable("gui.quantum_engineering.refund")));
            }
        }

        @Override public void draw(ProbabilityDisplay recipe, IRecipeSlotsView slots, GuiGraphics g, double x, double y) {
            recipe.draw(g, 0, 0, false);
        }
    }
}
