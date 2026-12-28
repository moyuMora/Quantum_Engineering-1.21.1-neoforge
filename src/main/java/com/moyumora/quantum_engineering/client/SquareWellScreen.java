package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import com.moyumora.quantum_engineering.menu.SquareWellMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import java.util.ArrayList;
import java.util.List;
import com.moyumora.quantum_engineering.well.WellType;
import com.moyumora.quantum_engineering.item.ModItems;
import net.minecraft.world.item.ItemStack;
import static com.moyumora.quantum_engineering.menu.SquareWellMenu.*;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class SquareWellScreen extends AbstractContainerScreen<SquareWellMenu> {
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    private static final ResourceLocation ARROW = ResourceLocation.withDefaultNamespace("container/furnace/burn_progress");
    private static final ResourceLocation FURNACE = ResourceLocation.withDefaultNamespace("textures/gui/container/furnace.png");

    public SquareWellScreen(SquareWellMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176 + 2 * MARGIN;
        imageHeight = 166 + EXTRA;
        inventoryLabelX += MARGIN;
        inventoryLabelY += EXTRA;
    }

    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        var background = ProbabilityScreen.BACKGROUND;
        int left = leftPos + MARGIN;
        g.blit(background, left, topPos, 0, 0, 176, 7);
        for (int y = 7; y < 73 + EXTRA; y += 45) {
            int height = Math.min(45, 73 + EXTRA - y);
            g.blit(background, left, topPos + y, 0, 17, 56, height);
            g.blit(background, left + 56, topPos + y, 8, 17, 32, height);
            g.blit(background, left + 88, topPos + y, 8, 17, 32, height);
            g.blit(background, left + 120, topPos + y, 120, 17, 56, height);
        }
        g.blit(background, left, topPos + 73 + EXTRA, 0, 73, 176, 93);
        hover = null;
        for (int side = 0; side < 2; side++) controls(g, side, mouseX - leftPos, mouseY - topPos);
        for (int i = 0; i < 18; i++) {
            var slot = menu.getSlot(i);
            g.blitSprite(SLOT, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18);
        }
        int x = left + 88;
        if (menu.limit(0) == 0) {
            g.drawCenteredString(font, Component.translatable("gui.quantum_engineering.unformed"), x, topPos + 31, 0xFFCC4949);
        } else {
            for (int i = 0; i < 3; i++) {
                if (menu.limit(i) == 0) break;
                var line = Component.translatable("tooltip.quantum_engineering.level",
                        String.valueOf("XYZ".charAt(i)), menu.limit(i));
                int textWidth = font.width(line);
                float scale = Math.min(1F, 48F / textWidth);
                g.pose().pushPose();
                g.pose().translate(x, topPos + 19 + 10 * i, 0);
                g.pose().scale(scale, scale, 1F);
                g.drawString(font, line, -textWidth / 2, 0, 0xFF24614C, false);
                g.pose().popPose();
            }
        }
        g.blit(FURNACE, x - 12, topPos + 51, 79, 34, 24, 16);
        int width = menu.progress() * 24 / SquareWellExciterEntity.TICKS;
        if (width > 0) g.blitSprite(ARROW, 24, 16, 0, 0, x - 12, topPos + 51, width, 16);
    }

    private static final ResourceLocation BUTTON = ResourceLocation.withDefaultNamespace("widget/button");
    private static final ResourceLocation HOVERED = ResourceLocation.withDefaultNamespace("widget/button_highlighted");
    private static final ResourceLocation SELECTED = ResourceLocation.withDefaultNamespace("widget/button_disabled");
    private Component hover;

    private static Component text(String key, Object... args) {
        return Component.translatable("interface.quantum_engineering." + key, args);
    }

    private record Control(int x, int y, int width, int height, int action, Component label, Component tip) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + height;
        }
    }

    private List<Control> buttons(int side) {
        var buttons = new ArrayList<Control>(10);
        int tabX = side == 0 ? 3 : imageWidth - 23;
        int count = menu.count(side);
        for (int i = 0; i <= Math.min(3, count); i++) {
            var name = i == 0 ? text("main") : text(side == 0 ? "input" : "output", i);
            buttons.add(new Control(tabX, 7 + i * 21, 20, 20, i, i == 0 ? null : Component.literal("" + i), name));
        }
        if (count > 3) buttons.add(new Control(tabX, 91, 20, 20, -1, Component.literal("!"),
                text(side == 0 ? "input_limit" : "output_limit")));
        if (menu.page(side) == 0) return buttons;
        int x = MARGIN + 7 + side * 83;
        buttons.add(new Control(x, 76, 32, 16, 4, text(menu.filtered(side) ? "on" : "off"), text("filter")));
        int kind = menu.filterType(side);
        var type = kind == 0 ? null : WellType.values()[kind - 1];
        buttons.add(new Control(x + 33, 76, 46, 16, 5, text(type == null ? "raw" : type.id), text("type")));
        if (type != null) {
            for (int i = 0; i < type.maxDimensions(); i++) {
                buttons.add(new Control(x + 27 * i, 94, 25, 16, 6 + 2 * i,
                        Component.literal("XYZ".substring(i, i + 1) + menu.axis(side, i)), text("levels")));
            }
        }
        return buttons;
    }

    private static final int BLACK = 0xFF04080A;

    private void controls(GuiGraphics g, int side, int mx, int my) {
        int color = side == 0 ? 0xFF78D7FF : 0xFF74FFAA;
        int x = leftPos + MARGIN + 5 + side * 83;
        int y = topPos + 73;
        g.fill(x - 1, y - 1, x + 84, y + 41, 0xFFFFFFFF);
        g.fill(x - 1, y - 1, x + 83, y + 40, 0xFF555555);
        g.fill(x, y, x + 83, y + 40, BLACK);
        if (menu.page(side) == 0) {
            var name = text(side == 0 ? "base_input" : "base_output");
            g.drawString(font, name, x + (83 - font.width(name)) / 2, y + 16, color, false);
        }
        for (var button : buttons(side)) {
            boolean over = button.contains(mx, my);
            if (over) hover = button.tip;
            int left = leftPos + button.x, top = topPos + button.y;
            int w = button.width, h = button.height;
            boolean screen = button.action >= 4;
            int ink = color;
            if (screen) {
                g.renderOutline(left, top, w, h, color);
                if (over) {
                    g.fill(left, top, left + w, top + h, color);
                    ink = BLACK;
                }
            } else {
                boolean warning = button.action < 0;
                var sprite = warning || button.action == menu.page(side) ? SELECTED : over ? HOVERED : BUTTON;
                g.blitSprite(sprite, left, top, w, h);
                if (warning) ink = 0xFFCCCCCC;
            }
            if (button.label == null) {
                g.renderItem(new ItemStack(ModItems.EXCITER.get()), left + 2, top + 2);
                continue;
            }
            int labelWidth = font.width(button.label);
            float scale = Math.min(1F, (w - 3F) / Math.max(1, labelWidth));
            g.pose().pushPose();
            g.pose().translate(left + (int) ((w - labelWidth * scale) / 2), top + (int) ((h - 8 * scale) / 2), 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, button.label, 0, 0, ink, !screen);
            g.pose().popPose();
        }
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int mouseButton) {
        if (menu.getCarried().isEmpty() && (mouseButton == 0 || mouseButton == 1)) {
            for (int side = 0; side < 2; side++) {
                for (var button : buttons(side)) {
                    if (!button.contains(mouseX - leftPos, mouseY - topPos)) continue;
                    int action = button.action;
                    if (action < 0) return true;
                    if (action >= 6) action += (Screen.hasShiftDown() ? 6 : 0) + (mouseButton == 0 ? 1 : 0);
                    minecraft.getSoundManager().play(action < 4
                            ? SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F)
                            : SimpleSoundInstance.forUI(ModSounds.INTERFACE_CLICK.get(), 1F, 0.5F));
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, side * 32 + action);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
        if (hover != null) g.renderTooltip(font, hover, mouseX, mouseY);
    }
}
