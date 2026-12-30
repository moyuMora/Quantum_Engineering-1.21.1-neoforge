package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.menu.SquareWellMenu;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import net.minecraft.client.renderer.Rect2i;
import java.util.ArrayList;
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
            var gui = runtime.getGuiRuntime().getRecipesGui();
            gui.showTypes(List.of(TYPE));
            return gui.isOpen();
        };
    }

    @Override public void onRuntimeUnavailable() {
        ProbabilityScreen.openInJei = () -> false;
    }

    @Override public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(TransferScreen.class, new mezz.jei.api.gui.handlers.IGuiContainerHandler<>() {
            @Override public List<Rect2i> getGuiExtraAreas(TransferScreen screen) { return List.of(screen.tabArea()); }
        });
        registration.addGhostIngredientHandler(SquareWellScreen.class, new IGhostIngredientHandler<>() {
            @Override public <I> List<Target<I>> getTargetsTyped(SquareWellScreen screen, ITypedIngredient<I> ingredient, boolean start) {
                var item = ingredient.getItemStack();
                if (!screen.open() || item.isEmpty()) return List.of();
                int location = screen.getMenu().selection();
                var targets = new ArrayList<Target<I>>(9);
                for (int i = 0; i < 9; i++) {
                    int slot = i;
                    targets.add(new Target<>() {
                        @Override public Rect2i getArea() { return screen.markArea(slot); }
                        @Override public void accept(I ignored) { screen.dragMark(location, slot, item.get()); }
                    });
                }
                return targets;
            }
            @Override public void onComplete() {}
        });
        registration.addGuiContainerHandler(SquareWellScreen.class, new mezz.jei.api.gui.handlers.IGuiContainerHandler<>() {
            @Override public List<Rect2i> getGuiExtraAreas(SquareWellScreen screen) {
                return screen.filterArea();
            }
            @Override public List<IGuiClickableArea> getGuiClickableAreas(SquareWellScreen screen, double x, double y) {
                if (screen.getMenu().selection() != 0) return List.of();
                return List.of(IGuiClickableArea.createBasic(SquareWellMenu.MARGIN + 76, 51, 24, 16, WellExcitationCategory.TYPE));
            }
        });
    }

    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new Category(gui.createDrawableItemLike(ModItems.PROBABILITY.get())),
                new WellExcitationCategory(gui.createDrawableItemLike(ModItems.EXCITER.get())));
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(TYPE, ProbabilityDisplay.all());
        registration.addRecipes(WellExcitationCategory.TYPE, WellExcitationCategory.examples());
        registration.getIngredientManager().createTypedIngredient(ProbabilityDisplay.fallbackExample().output(), false)
                .ifPresent(ingredient -> registration.addRecipes(RecipeTypes.INFORMATION, List.of(new ItemInfo(ingredient))));
    }

    // Defer translation until JEI draws the page so language changes take effect immediately.
    private record ItemInfo(ITypedIngredient<?> item) implements IJeiIngredientInfoRecipe {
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
                if (recipe.requireLit() || (i == 1 && (recipe.hasRefund() || recipe.fallback()))) {
                    slot.addRichTooltipCallback((view, tooltip) -> tooltip.add(recipe.hint()));
                }
            }
        }

        @Override public void draw(ProbabilityDisplay recipe, IRecipeSlotsView slots, GuiGraphics g, double x, double y) {
            recipe.draw(g, 0, 0, false);
        }
    }
}
