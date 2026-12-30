package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.HarvestEnchanterEntity;
import com.moyumora.quantum_engineering.menu.HarvestMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.Comparator;
import java.util.List;

public final class HarvestScreen extends AbstractContainerScreen<HarvestMenu> {
    private static final ResourceLocation GHOST = ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "textures/gui/empty_quantum.png");

    private static final ResourceLocation ROW = row("");
    private static final ResourceLocation HOVER = row("_highlighted");
    private static final ResourceLocation DISABLED = row("_disabled");
    private static final int PANEL = 176, WIDTH = 124, X = PANEL + 8, Y = 18, VISIBLE = 7;
    private ItemStack tool = ItemStack.EMPTY;
    private List<Holder<Enchantment>> entries = List.of();
    private int first;
    private Component hint;

    public HarvestScreen(HarvestMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = PANEL + WIDTH;
    }

    private static ResourceLocation row(String suffix) {
        return ResourceLocation.withDefaultNamespace("container/enchanting_table/enchantment_slot" + suffix);
    }

    private static Component text(String name, Object... args) {
        return Component.translatable("gui.quantum_engineering.harvest." + name, args);
    }

    private void refresh() {
        var stack = menu.getSlot(0).getItem();
        if (ItemStack.matches(stack, tool)) return;
        tool = stack.copy();
        entries = tool.getEnchantments().keySet().stream()
                .sorted(Comparator.comparing(Holder::getRegisteredName)).toList();
        first = 0;
    }

    private int rowAt(double x, double y) {
        x -= leftPos + X;
        y -= topPos + Y;
        if (x < 0 || x >= 108 || y < 0 || y >= 19 * VISIBLE) return -1;
        int index = first + (int)y / 19;
        return index < entries.size() ? index : -1;
    }

    private Component disabled(Holder<Enchantment> entry) {
        if (entry.value().getMaxLevel() <= 1) return text("fixed");
        if (!menu.getSlot(1).hasItem()) return text("fuel");
        if (!HarvestEnchanterEntity.canUpgrade(tool, entry, menu.targetLevel())) return text("limit");
        if (menu.getSlot(2).hasItem()) return text("output");
        return null;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        refresh();
        int index = rowAt(x, y);
        if (index < 0 || button != 0) return super.mouseClicked(x, y, button);
        var entry = entries.get(index);
        if (!menu.selected(entry) && disabled(entry) == null && menu.getCarried().isEmpty()) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.buttonId(entry));
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
        }
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        refresh();
        if (entries.size() <= VISIBLE || x < leftPos + PANEL || x >= leftPos + imageWidth
                || y < topPos || y >= topPos + imageHeight) return super.mouseScrolled(x, y, horizontal, vertical);
        first = Math.clamp(first - (int)Math.signum(vertical), 0, entries.size() - VISIBLE);
        return true;
    }

    @Override protected void init() {
        super.init();
        titleLabelX = (PANEL - font.width(title)) / 2;
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.blit(ProbabilityScreen.BACKGROUND, x, y, 0, 0, PANEL, imageHeight);
        g.fill(x + 60, y + 15, x + 116, y + 71, 0xffc6c6c6);
        for (int i = 0; i < 3; i++) {
            var slot = menu.getSlot(i);
            g.blit(ProbabilityScreen.BACKGROUND, x + slot.x - 1, y + slot.y - 1, 61, 16, 18, 18);
            if (i == 1 && !slot.hasItem()) g.blit(GHOST, x + slot.x, y + slot.y, 0, 0, 16, 16, 16, 16);
        }
        MachineGui.arrow(g, x + 76, y + 43, menu.progress(), HarvestEnchanterEntity.TIME);
        renderChoices(g, mouseX, mouseY);
    }

    private void renderChoices(GuiGraphics g, int mouseX, int mouseY) {
        refresh();
        hint = null;
        int x = leftPos + X;
        var bg = ProbabilityScreen.BACKGROUND;
        // Use the blank upper corners of the vanilla dispenser background for the side panel.
        for (int side = 0; side < 2; side++) {
            int dx = leftPos + PANEL + side * (WIDTH / 2), u = side == 0 ? 0 : PANEL - WIDTH / 2;
            g.blit(bg, dx, topPos, u, 0, WIDTH / 2, 14);
            for (int dy = 14; dy < 158; dy += 12) g.blit(bg, dx, topPos + dy, u, 4, WIDTH / 2, 12);
            g.blit(bg, dx, topPos + 158, u, 4, WIDTH / 2, 1);
            g.blit(bg, dx, topPos + 159, u, 159, WIDTH / 2, 7);
        }
        g.drawString(font, text("title"), x, topPos + 6, 0xff404040, false);
        if (entries.isEmpty()) {
            g.drawWordWrap(font, text("empty"), x, topPos + 25, 108, 0xff646464);
            return;
        }
        int hovered = rowAt(mouseX, mouseY);
        for (int i = first; i < Math.min(first + VISIBLE, entries.size()); i++) {
            var entry = entries.get(i);
            int y = topPos + Y + (i - first) * 19;
            var reason = disabled(entry);
            boolean selected = menu.selected(entry) && reason == null;
            boolean hot = hovered == i;
            g.blitSprite(reason != null ? DISABLED : hot || selected ? HOVER : ROW, x, y, 108, 19);
            var name = Enchantment.getFullname(entry, tool.getEnchantments().getLevel(entry)).copy().withColor(
                    reason != null ? 0xb9b5a6 : selected || hot ? 0xfff5a6 : 0x352912);
            var rank = Component.translatable("enchantment.level." + menu.targetLevel());
            int space = reason == null ? 82 : 99;
            float scale = Math.min(1F, (float)space / Math.max(1, font.width(name)));
            g.pose().pushPose();
            g.pose().translate(x + 5, y + (19 - font.lineHeight * scale) / 2, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, name, 0, 0, 0xffffffff, selected || hot && reason == null);
            g.pose().popPose();
            if (reason == null) {
                g.drawString(font, rank, x + 103 - font.width(rank), y + 5, 0xff98ff63, true);
                if (selected) g.renderOutline(x, y, 108, 19, 0xffffd44d);
            }
            if (hot) hint = reason == null ? text("upgrade", rank) : reason;
        }
        if (entries.size() > VISIBLE) {
            g.drawString(font, text("scroll"), x, topPos + 153, 0xff404040, false);
            int bar = 132 * VISIBLE / entries.size();
            int dy = first * (132 - bar) / (entries.size() - VISIBLE);
            g.fill(x + 110, topPos + Y + dy, x + 113, topPos + Y + dy + bar, 0xff646464);
        }
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
        if (hint != null) g.renderTooltip(font, hint, mouseX, mouseY);
    }
}
