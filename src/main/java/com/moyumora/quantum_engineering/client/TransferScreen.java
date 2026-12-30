package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.menu.TransferMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class TransferScreen extends AbstractContainerScreen<TransferMenu> {
    private static final Component ENABLE = Component.translatable("gui.quantum_engineering.enable_quantization");
    private static final Component DISABLE = Component.translatable("gui.quantum_engineering.disable_quantization");
    private Button toggle;

    public TransferScreen(TransferMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    Rect2i tabArea() { return new Rect2i(leftPos - 20, topPos + 3, 20, 20); }

    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
        var area = tabArea();
        toggle = addRenderableWidget(new Button(Button.builder(Component.empty(), button ->
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0)).bounds(area.getX(), area.getY(), area.getWidth(), area.getHeight())) {
            private final ItemStack icon = new ItemStack(Items.STONE);

            @Override public void renderString(GuiGraphics g, Font font, int color) {
                int x = getX(), y = getY();
                if (menu.enabled()) g.renderOutline(x, y, 20, 20, 0xff72cdff);
                g.pose().pushPose();
                g.pose().translate(x + 2, y + 2, 0);
                g.pose().scale(0.625F, 0.625F, 1);
                g.renderItem(icon, 0, 0);
                g.pose().popPose();
                int tint = menu.enabled() ? 0xff155aa8 : 0xff424242;
                g.fill(x + 4, y + 12, x + 10, y + 14, tint);
                for (int i = 0; i < 3; i++) g.fill(x + 7 + i, y + 10 + i, x + 8 + i, y + 16 - i, tint);
                g.renderOutline(x + 10, y + 10, 8, 8, 0xff374350);
                g.pose().pushPose();
                g.pose().translate(x + 11, y + 11, 0);
                g.pose().scale(0.375F, 0.375F, 1);
                g.renderItem(icon, 0, 0);
                g.pose().popPose();
            }
        });
        updateLabel();
    }

    private void updateLabel() {
        var label = menu.enabled() ? DISABLE : ENABLE;
        if (toggle.getMessage() == label) return;
        toggle.setMessage(label);
        toggle.setTooltip(Tooltip.create(label));
    }

    @Override protected void containerTick() { updateLabel(); }

    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        g.blit(ProbabilityScreen.BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        MachineGui.charge(g, leftPos, topPos, menu.charge(), false);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }
}
