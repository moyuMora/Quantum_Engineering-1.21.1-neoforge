package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.registry.ModMachines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The built-in browser and JEI use the same synced recipes and layout. */
public record ProbabilityDisplay(ResourceLocation id, ItemStack input, ItemStack output,
                                 String left, String right, boolean fallback, boolean refund) {
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    private static final ResourceLocation CRAFTING =
            ResourceLocation.withDefaultNamespace("textures/gui/container/crafting_table.png");
    public static final int WIDTH = 148, HEIGHT = 36, ITEM_Y = 15;
    public static int itemX(int index) { return 12 + 54 * index; }
    public ItemStack item(int index) { return index == 1 ? output : input; }

    public static List<ProbabilityDisplay> all() {
        var level = Minecraft.getInstance().level;
        if (level == null) return List.of();
        var displays = new ArrayList<ProbabilityDisplay>();
        for (var holder : level.getRecipeManager().getAllRecipesFor(ModMachines.TYPE.get())) {
            var r = holder.value();
            displays.add(new ProbabilityDisplay(holder.id(), new ItemStack(r.block()), r.result().copy(),
                    r.variable() ? "p" : r.left().toString(), r.variable() ? "1-p" : r.right().toString(), false, r.refund() != net.minecraft.world.item.Items.AIR));
        }
        displays.sort(Comparator.comparing(ProbabilityDisplay::id));
        // This example explains the catch-all rule, but is never registered as a matching recipe.
        var half = Fraction.ONE.divide(2).toString();
        displays.add(new ProbabilityDisplay(ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "fallback"),
                new ItemStack(Blocks.STONE), new ItemStack(ModItems.QUANTUM_OBJECT.get()), half, half, true, false));
        return displays;
    }

    public void draw(GuiGraphics g, int x, int y, boolean drawItems) {
        var font = Minecraft.getInstance().font;
        for (int i = 0; i < 3; i++) {
            int sx = x + itemX(i), sy = y + ITEM_Y;
            g.blitSprite(SLOT, sx - 1, sy - 1, 18, 18);
            if (drawItems) {
                g.renderItem(item(i), sx, sy);
                g.renderItemDecorations(font, item(i), sx, sy);
            }
            if (i == 1) continue;
            String fraction = i == 0 ? left : right;
            g.drawString(font, fraction, sx + 8 - font.width(fraction) / 2, y + 2, 0xFF404040, false);
        }
        if (refund) {
            String bonus = "+ TNT?";
            g.drawString(font, bonus, x + (WIDTH - font.width(bonus)) / 2, y + 2, 0xFF404040, false);
        }
        if (fallback) {
            var caption = Component.translatable("gui.quantum_engineering.default");
            g.drawString(font, caption, x + (WIDTH - font.width(caption)) / 2, y + 2, 0xFF404040, false);
        }
        // A half-turn keeps the right arrow front-facing when the GUI culls back faces.
        g.blit(CRAFTING, x + 36, y + ITEM_Y, 90, 35, 22, 15);
        g.pose().pushPose();
        g.pose().translate(x + WIDTH - 36, y + ITEM_Y + 15, 0);
        g.pose().scale(-1, -1, 1);
        g.blit(CRAFTING, 0, 0, 90, 35, 22, 15);
        g.pose().popPose();
    }
}
