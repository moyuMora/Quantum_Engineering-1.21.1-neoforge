package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.menu.ProbabilityMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.function.BooleanSupplier;

public final class ProbabilityScreen extends AbstractContainerScreen<ProbabilityMenu> {
    static final ResourceLocation BACKGROUND =
            ResourceLocation.withDefaultNamespace("textures/gui/container/dispenser.png");
    // Only the optional JEI plugin installs this callback. No JEI classes are required here.
    static BooleanSupplier openInJei = () -> false;

    public ProbabilityScreen(ProbabilityMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
        var label = Component.translatable("gui.quantum_engineering.recipes");
        var recipes = new Button(Button.builder(label, button -> {
            if (!openInJei.getAsBoolean()) minecraft.setScreen(new ProbabilityRecipeScreen(this));
        }).bounds(leftPos + 7, topPos + 7, 18, 18)) {
            private final ItemStack icon = new ItemStack(Items.CRAFTING_TABLE);

            @Override public void renderString(GuiGraphics g, Font font, int color) {
                g.renderItem(icon, getX() + 1, getY() + 1);
            }
        };
        recipes.setTooltip(Tooltip.create(label));
        addRenderableWidget(recipes);
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        g.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }
}
