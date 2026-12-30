package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.menu.SquareWellMenu;
import com.moyumora.quantum_engineering.registry.ModSounds;
import com.moyumora.quantum_engineering.network.InterfaceMark;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.moyumora.quantum_engineering.menu.SquareWellMenu.*;
import static com.moyumora.quantum_engineering.well.SquareWellStructure.MAX_INTERFACES;

public final class SquareWellScreen extends AbstractContainerScreen<SquareWellMenu> {
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    private static final ResourceLocation BUTTON = ResourceLocation.withDefaultNamespace("widget/button");
    private static final ResourceLocation HOVERED = ResourceLocation.withDefaultNamespace("widget/button_highlighted");
    private static final ResourceLocation SELECTED = ResourceLocation.withDefaultNamespace("widget/button_disabled");
    private static final ResourceLocation INPUT = panel("");
    private static final ResourceLocation OUTPUT = panel("_output");
    private static final int RIGHT = MARGIN + 176, WIDTH = 70;
    private static final int INK = 0xFF404040;
    private static final int GRID_X = RIGHT + 8, GRID_Y = 45;
    private static boolean expanded;
    private ItemStack hoveredMark = ItemStack.EMPTY;
    private Component hover;

    public SquareWellScreen(SquareWellMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176 + 2 * MARGIN;
        imageHeight = 166;
    }

    private static ResourceLocation panel(String suffix) {
        return ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID,
                "textures/block/universal_logistics_interface" + suffix + ".png");
    }

    private static Component text(String key) {
        return Component.translatable("interface.quantum_engineering." + key);
    }

    private void center(GuiGraphics g, Component label, int x, int y, int color) {
        g.drawString(font, label, x - font.width(label) / 2, y, color, false);
    }

    private static Component tabName(int location) {
        return text(location == 0 ? "main" : location > 0 ? "input" : "output");
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        center(g, menu.selection() == 0 ? ModItems.exciter(menu.type()).getDescription() : tabName(menu.selection()), MARGIN + 88, 5, INK);
        g.drawString(font, playerInventoryTitle, MARGIN + 8, 73, INK, false);
    }

    Rect2i markArea(int i) {
        return new Rect2i(leftPos + GRID_X + i % 3 * 18, topPos + GRID_Y + i / 3 * 18, 18, 18);
    }

    void dragMark(int location, int slot, ItemStack item) {
        if (open() && location == menu.selection() && !item.isEmpty()) {
            PacketDistributor.sendToServer(new InterfaceMark(menu.containerId, location, slot, item.copyWithCount(1)));
        }
    }

    boolean open() { return expanded && menu.selection() != 0; }

    List<Rect2i> filterArea() {
        return open() ? List.of(new Rect2i(leftPos + RIGHT, topPos + 25, WIDTH, 82)) : List.of();
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        hover = null;
        hoveredMark = ItemStack.EMPTY;
        var bg = ProbabilityScreen.BACKGROUND;
        int left = leftPos + MARGIN;
        if (menu.selection() != 0) {
            g.blit(bg, left, topPos, 0, 0, 176, 166);
        } else {
            g.blit(bg, left, topPos, 0, 0, 176, 16);
            // Cover the dispenser's center grid with blank background.
            g.blit(bg, left, topPos + 16, 0, 16, 56, 56);
            g.blit(bg, left + 56, topPos + 16, 8, 16, 32, 56);
            g.blit(bg, left + 88, topPos + 16, 8, 16, 32, 56);
            g.blit(bg, left + 120, topPos + 16, 120, 16, 56, 56);
            g.blit(bg, left, topPos + 72, 0, 72, 176, 94);
            for (int i = 0; i < 18; i++) {
                var slot = menu.getSlot(i);
                g.blitSprite(SLOT, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18);
            }
            int x = left + 88;
            if (menu.limit(0) == 0) {
                center(g, Component.translatable("gui.quantum_engineering.unformed"), x, topPos + 30, 0xFFA33A32);
            }
            for (int i = 0; i < 3 && menu.limit(i) > 0; i++) {
                center(g, Component.translatable("tooltip.quantum_engineering.level",
                        String.valueOf("XYZ".charAt(i)), menu.limit(i)), x, topPos + 18 + 10 * i, 0xFF185747);
            }
            MachineGui.arrow(g, x - 12, topPos + 51, menu.progress(), SquareWellExciterEntity.TICKS);
        }
        controls(g, mouseX - leftPos, mouseY - topPos);
    }

    private static final int PAPER = -1, NONE = -2;

    private int controlAt(double x, double y) {
        if (!menu.standalone() && x >= 3 && x < MARGIN) {
            if (y >= 3 && y < 23) return SELECT;
            if (y >= 25 && y < 25 + 20 * MAX_INTERFACES) {
                int location = menu.tab((int) (y - 25) / 20);
                if (location != 0) return SELECT + Math.abs(location);
            }
        }
        if (menu.selection() != 0 && x >= RIGHT && x < RIGHT + 20 && y >= 3 && y < 23) return PAPER;
        if (open()) {
            if (x >= RIGHT + 41 && x < RIGHT + 65 && y >= 29 && y < 43) return NBT;
            if (x >= GRID_X && x < GRID_X + 54 && y >= GRID_Y && y < GRID_Y + 54)
                return MARK + (int) (x - GRID_X) / 18 + 3 * ((int) (y - GRID_Y) / 18);
        }
        return NONE;
    }

    private void controls(GuiGraphics g, int mx, int my) {
        int over = controlAt(mx, my);
        int x = leftPos + 3;
        if (!menu.standalone()) {
            if (over == SELECT) hover = tabName(0);
            g.blitSprite(menu.selection() == 0 ? SELECTED : over == SELECT ? HOVERED : BUTTON, x, topPos + 3, 20, 20);
            g.renderItem(new ItemStack(ModItems.exciter(menu.type())), x + 2, topPos + 5);
        }
        for (int i = 0; i < MAX_INTERFACES; i++) {
            int location = menu.tab(i);
            if (location == 0) break;
            int y = topPos + 25 + i * 20;
            boolean hot = over == SELECT + Math.abs(location);
            boolean active = menu.selection() == location;
            if (hot) hover = tabName(location);
            g.blitSprite(active ? SELECTED : hot ? HOVERED : BUTTON, x, y, 20, 20);
            g.blit(location > 0 ? INPUT : OUTPUT, x + 2, y + 2, 16, 16, 6, 6, 20, 20, 32, 32);
            if (active) g.renderOutline(x, y, 20, 20, location > 0 ? 0xFF74DFFF : 0xFF74FFAA);
        }
        if (menu.selection() == 0) return;
        x = leftPos + RIGHT;
        g.blitSprite(expanded ? SELECTED : over == PAPER ? HOVERED : BUTTON, x, topPos + 3, 20, 20);
        g.renderItem(new ItemStack(Items.PAPER), x + 2, topPos + 5);
        if (over == PAPER) hover = text("filter");
        if (!expanded) return;
        var bg = ProbabilityScreen.BACKGROUND;
        int y = topPos + 25;
        // Retain vanilla's bevels without copying any of the dispenser inventory.
        for (int dx : new int[]{0, 35}) {
            int u = dx == 0 ? 0 : 141;
            g.blit(bg, x + dx, y, u, 0, 35, 75);
            g.blit(bg, x + dx, y + 75, u, 159, 35, 7);
        }
        var label = text("filter");
        float scale = Math.min(1F, 32F / font.width(label));
        g.pose().pushPose();
        g.pose().translate(x + 6, y + 11 - 4 * scale, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, label, 0, 0, INK, false);
        g.pose().popPose();
        g.blitSprite(over == NBT ? HOVERED : menu.matchNbt() ? SELECTED : BUTTON, x + 41, y + 4, 24, 14);
        g.drawCenteredString(font, "NBT", x + 53, y + 7, menu.matchNbt() ? 0xFF9AFFA4 : -1);
        if (over == NBT) hover = text(menu.matchNbt() ? "ignore_nbt" : "match_nbt");
        for (int i = 0; i < 9; i++) {
            var area = markArea(i);
            int sx = area.getX(), sy = area.getY();
            g.blitSprite(SLOT, sx, sy, 18, 18);
            var mark = menu.mark(i);
            if (!mark.isEmpty()) g.renderItem(mark, sx + 1, sy + 1);
            if (over == MARK + i) {
                hoveredMark = mark;
                g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 200, 0x80FFFFFF);
            }
        }
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        int action = controlAt(x - leftPos, y - topPos);
        if (action == NONE || button > 1) return super.mouseClicked(x, y, button);
        if (!menu.getCarried().isEmpty() && action >= SELECT) return true;
        boolean screen = action >= NBT && action < SELECT;
        minecraft.getSoundManager().play(screen
                ? SimpleSoundInstance.forUI(ModSounds.INTERFACE_CLICK.get(), 1F, 0.5F)
                : SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
        if (action == PAPER) expanded = !expanded;
        else minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
        return true;
    }

    @Override protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        if (open() && x >= left + RIGHT && x < left + RIGHT + WIDTH && y >= top + 25 && y < top + 107) return false;
        return super.hasClickedOutside(x, y, left, top, button);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
        if (!hoveredMark.isEmpty() && menu.getCarried().isEmpty()) g.renderTooltip(font, hoveredMark, mouseX, mouseY);
        if (hover != null) g.renderTooltip(font, hover, mouseX, mouseY);
    }
}
