package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.menu.AcceleratorMenu;
import com.moyumora.quantum_engineering.QuantumEngineering;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class AcceleratorScreen extends AbstractContainerScreen<AcceleratorMenu> {
    private static final ResourceLocation BOOST = ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID,
            "textures/gui/accelerate.png");

    public AcceleratorScreen(AcceleratorMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        g.blit(ProbabilityScreen.BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        g.fill(leftPos + 60, topPos + 15, leftPos + 116, topPos + 71, 0xffc6c6c6);
        g.blit(ProbabilityScreen.BACKGROUND, leftPos + 7, topPos + 16, 61, 16, 54, 54);
        MachineGui.arrow(g, leftPos + 75, topPos + 35, menu.progress(), menu.duration());
        g.blit(BOOST, leftPos + 112, topPos + 29, 0, 0, 24, 28, 24, 28);
        MachineGui.charge(g, leftPos, topPos, menu.charge(), true);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }
}
