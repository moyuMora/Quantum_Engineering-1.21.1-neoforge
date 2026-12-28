package com.moyumora.quantum_engineering.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.List;

/** Standalone browser for clients without JEI. The server container stays open behind it. */
final class ProbabilityRecipeScreen extends Screen {
    private static final int WIDTH = 176, HEIGHT = 164, ROWS = 3;
    private final ProbabilityScreen parent;
    private final List<ProbabilityDisplay> recipes = ProbabilityDisplay.all();
    private final int pages = Math.ceilDiv(recipes.size(), ROWS);
    private int left, top, page;

    ProbabilityRecipeScreen(ProbabilityScreen parent) {
        super(parent.getTitle());
        this.parent = parent;
    }

    @Override protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        addRenderableWidget(new ImageButton(left + WIDTH - 20, top + 5, 14, 14,
                sprites("widget/cross_button"), b -> onClose(), CommonComponents.GUI_BACK));
        if (pages > 1) {
            addRenderableWidget(new ImageButton(left + 12, top + 139, 12, 17,
                    sprites("recipe_book/page_backward"), b -> step(-1), Component.translatable("spectatorMenu.previous_page")));
            addRenderableWidget(new ImageButton(left + WIDTH - 24, top + 139, 12, 17,
                    sprites("recipe_book/page_forward"), b -> step(1), Component.translatable("spectatorMenu.next_page")));
        }
    }

    private static WidgetSprites sprites(String name) {
        return new WidgetSprites(ResourceLocation.withDefaultNamespace(name),
                ResourceLocation.withDefaultNamespace(name + "_highlighted"));
    }

    private void step(int direction) {
        if (pages > 1) page = Math.floorMod(page + direction, pages);
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical == 0) return false;
        step(vertical < 0 ? 1 : -1);
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key, scan))) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public void onClose() {
        minecraft.setScreen(minecraft.player != null && minecraft.player.containerMenu == parent.getMenu() ? parent : null);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(g);
        // Tile only the empty portions of the vanilla container, retaining its textured borders.
        var texture = ProbabilityScreen.BACKGROUND;
        g.blit(texture, left, top, 0, 0, WIDTH, 7);
        for (int y = top + 7; y < top + HEIGHT - 7; y += 50) {
            g.blit(texture, left, y, 0, 17, 56, 50);
            g.blit(texture, left + 56, y, 8, 17, 32, 50);
            g.blit(texture, left + 88, y, 8, 17, 32, 50);
            g.blit(texture, left + 120, y, 120, 17, 56, 50);
        }
        g.blit(texture, left, top + HEIGHT - 7, 0, 159, WIDTH, 7);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.drawString(font, title, left + (WIDTH - font.width(title)) / 2, top + 8, 0xFF404040, false);
        String counter = (page + 1) + " / " + pages;
        g.drawString(font, counter, left + (WIDTH - font.width(counter)) / 2, top + 144, 0xFF404040, false);
        for (int row = 0; row < ROWS && page * ROWS + row < recipes.size(); row++) {
            var recipe = recipes.get(page * ROWS + row);
            int x = left + (WIDTH - ProbabilityDisplay.WIDTH) / 2;
            int y = top + 21 + row * 40;
            recipe.draw(g, x, y, true);
            if (mouseY < y || mouseY >= y + ProbabilityDisplay.HEIGHT) continue;
            if (mouseY < y + ProbabilityDisplay.ITEM_Y && mouseX >= x && mouseX < x + ProbabilityDisplay.WIDTH) {
                var note = Component.translatable("gui.quantum_engineering." + (recipe.fallback() ? "fallback" : recipe.refund() ? "refund" : "swap"));
                g.renderTooltip(font, note, mouseX, mouseY);
            }
            for (int i = 0; i < 3; i++) {
                int sx = x + ProbabilityDisplay.itemX(i), sy = y + ProbabilityDisplay.ITEM_Y;
                if (mouseX >= sx && mouseX < sx + 16 && mouseY >= sy && mouseY < sy + 16) {
                    g.renderTooltip(font, recipe.item(i), mouseX, mouseY);
                }
            }
        }
    }
}
