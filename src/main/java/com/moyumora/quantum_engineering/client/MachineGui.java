package com.moyumora.quantum_engineering.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

final class MachineGui {
    private static final ResourceLocation FURNACE = ResourceLocation.withDefaultNamespace("textures/gui/container/furnace.png");
    private static final ResourceLocation ARROW = ResourceLocation.withDefaultNamespace("container/furnace/burn_progress");

    static void arrow(GuiGraphics g, int x, int y, int progress, int total) {
        g.blit(FURNACE, x, y, 79, 34, 24, 16);
        if (total <= 0) return;
        int width = progress * 24 / total;
        if (width > 0) g.blitSprite(ARROW, 24, 16, 0, 0, x, y, width, 16);
    }

    static void charge(GuiGraphics g, int left, int top, int count, boolean yellow) {
        int x = left + 158;
        for (int i = 0; i < 3; i++) {
            int y = top + 52 - 18 * i;
            // Same inset and one-pixel bevel as a vanilla inventory slot.
            g.fill(x, y, x + 10, y + 18, 0xff373737);
            g.fill(x + 1, y + 1, x + 10, y + 18, 0xffffffff);
            g.fill(x + 1, y + 1, x + 9, y + 17, 0xff8b8b8b);
            if (i >= count) continue;
            g.fill(x + 1, y + 1, x + 9, y + 17, yellow ? 0xffb57814 : 0xff175394);
            g.fill(x + 1, y + 1, x + 8, y + 16, yellow ? 0xffffcc37 : 0xff3299f4);
            g.fill(x + 1, y + 1, x + 3, y + 16, yellow ? 0xffffeb78 : 0xff65c5ff);
            g.fill(x + 1, y + 1, x + 8, y + 3, yellow ? 0xfffff4ac : 0xffb0e6ff);
        }
    }
}
