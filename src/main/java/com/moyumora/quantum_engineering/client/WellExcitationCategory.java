package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.registry.ModComponents;
import com.moyumora.quantum_engineering.well.WellLevels;
import com.moyumora.quantum_engineering.well.WellType;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.List;

record WellExcitationCategory(IDrawable icon) implements IRecipeCategory<WellExcitationCategory.Example> {
    static final RecipeType<Example> TYPE = new RecipeType<>(
            ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "well_excitation"), Example.class);
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    private static final ResourceLocation CRAFTING = ResourceLocation.withDefaultNamespace("textures/gui/container/crafting_table.png");
    private static final int SLOT_Y = 13;
    private static final WellLevels LIMIT = new WellLevels(WellLevels.MAX, 0, 0);
    private static final Fraction PROBABILITY = Fraction.ONE.divide(16);

    record Example(WellType type, ItemStack input, ItemStack output) {
        static Example of(WellType type) {
            var input = new ItemStack(ModItems.QUANTUM_OBJECT.get());
            input.set(ModComponents.PROBABILITY.get(), PROBABILITY);
            var output = QuantumObjectItem.products(input, LIMIT, type).getFirst();
            return new Example(type, input, output);
        }
    }

    static List<Example> examples() {
        return Arrays.stream(WellType.values()).map(Example::of).toList();
    }

    @Override public RecipeType<Example> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("gui.quantum_engineering.well_excitation"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return 156; }
    @Override public int getHeight() { return 42; }
    @Override public ResourceLocation getRegistryName(Example recipe) {
        return TYPE.getUid().withSuffix("/" + recipe.type.id);
    }

    private static int slotX(int slot) { return 16 + 54 * slot; }

    @Override public void setRecipe(IRecipeLayoutBuilder builder, Example recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT).setPosition(slotX(0), SLOT_Y).addItemStack(recipe.input);
        builder.addSlot(RecipeIngredientRole.CATALYST).setPosition(slotX(1), SLOT_Y)
                .addItemStack(new ItemStack(ModItems.exciter(recipe.type)))
                .addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable("gui.quantum_engineering.excitation_hint")));
        builder.addSlot(RecipeIngredientRole.OUTPUT).setPosition(slotX(2), SLOT_Y).addItemStack(recipe.output);
    }

    @Override public void draw(Example recipe, IRecipeSlotsView slots, GuiGraphics g, double x, double y) {
        var font = Minecraft.getInstance().font;
        var name = ModItems.exciter(recipe.type).getDescription();
        g.drawString(font, name, (getWidth() - font.width(name)) / 2, 1, 0xFF404040, false);
        for (int i = 0; i < 3; i++) {
            int center = slotX(i) + 8;
            g.blitSprite(SLOT, center - 9, SLOT_Y - 1, 18, 18);
            if (i < 2) g.blit(CRAFTING, center + 16, SLOT_Y, 90, 35, 22, 15);
            var label = switch (i) {
                case 0 -> Component.literal("p=" + PROBABILITY);
                case 1 -> Component.translatable("gui.quantum_engineering.well_limit", LIMIT.x());
                default -> Component.literal("X=" + recipe.output.get(ModComponents.levels(recipe.type)).x());
            };
            g.drawString(font, label, center - font.width(label) / 2, 33, 0xFF404040, false);
        }
    }
}
