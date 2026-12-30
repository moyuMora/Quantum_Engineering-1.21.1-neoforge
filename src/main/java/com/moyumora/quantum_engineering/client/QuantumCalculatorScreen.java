package com.moyumora.quantum_engineering.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.recipe.ProbabilityRecipe;
import com.moyumora.quantum_engineering.well.WellLevels;
import com.moyumora.quantum_engineering.well.WellType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.math.BigInteger;
import java.util.List;
import java.util.Locale;

public final class QuantumCalculatorScreen extends Screen {
    private static final int WIDTH = 312, HEIGHT = 188;
    private static final int CYAN = 0xFF67E5FF, GOLD = 0xFFFFC474, TEXT = 0xFFE6F1FA, DIM = 0xFF637587;
    private static final int EDGE = 0xFF34495E, INSET = 0xFF0A121D;
    private static final WellType[] TYPES = WellType.values();
    private final String[] fraction = {"1", "", "6"};
    private final String[] levels = {"5", "0", "0"};
    private final String[] tntFraction = {"1", "", "6"};
    private boolean tnt;
    private double probability, retention;
    private int left, top, dimensions = 1;
    private WellType source, target = WellType.SQUARE;
    private double inputEnergy, outputEnergy;
    private List<WellLevels> outputs = List.of();

    public static void open() {
        Minecraft.getInstance().setScreen(new QuantumCalculatorScreen());
    }

    private QuantumCalculatorScreen() {
        super(ModItems.QUANTUM_CALCULATOR.get().getDescription());
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.quantum_engineering.calculator." + key, args);
    }

    private static Component axis(int i) {
        return label("level", "XYZ".substring(i, i + 1));
    }

    private static int number(String value) {
        return value.isEmpty() ? 0 : Integer.parseInt(value);
    }

    private ItemStack input() {
        if (source == null) {
            int a = number(fraction[0]), b = number(fraction[2]);
            if (a <= 0 || a >= b) return ItemStack.EMPTY;
            // The crafter records the smaller of the two complementary probabilities.
            var denominator = BigInteger.valueOf(b);
            var p = new Fraction(BigInteger.valueOf(a), denominator);
            var other = new Fraction(BigInteger.valueOf(b - a), denominator);
            inputEnergy = WellLevels.maxEnergy(a <= b - a ? p : other);
            return QuantumObjectItem.fromPair(p, other);
        }
        var n = new WellLevels(number(levels[0]), number(levels[1]), number(levels[2])).forType(source);
        if (!source.valid(n)) return ItemStack.EMPTY;
        inputEnergy = source.energy(n);
        return QuantumObjectItem.excited(source, n);
    }

    private void calculate() {
        if (tnt) {
            int a = number(tntFraction[0]), b = number(tntFraction[2]);
            if (a <= 0 || a >= b) {
                probability = retention = -1;
            } else {
                probability = (double) a / b;
                retention = ProbabilityRecipe.refundChance(new Fraction(BigInteger.valueOf(a), BigInteger.valueOf(b)));
            }
            return;
        }
        inputEnergy = -1;
        int max = target.maxLevel();
        var limits = new WellLevels(max, dimensions >= 2 ? max : 0, dimensions >= 3 ? max : 0);
        outputs = QuantumObjectItem.products(input(), limits, target).stream().map(QuantumObjectItem::levels).toList();
        outputEnergy = outputs.stream().mapToDouble(target::energy).sum();
    }

    @Override protected void init() {
        // At the smallest GUI width, dock the tabs above the panel.
        boolean narrow = width < WIDTH + 28;
        left = (width - WIDTH + (narrow ? 0 : 24)) / 2;
        top = (height - HEIGHT + (narrow ? 24 : 0)) / 2;
        addRenderableWidget(new Tab(narrow ? left + 7 : left - 24, narrow ? top - 24 : top + 22, false));
        addRenderableWidget(new Tab(narrow ? left + 33 : left - 24, narrow ? top - 24 : top + 48, true));
        if (tnt) {
            addField(0);
            addField(2);
            calculate();
            return;
        }
        arrows(14, 130, 29, step -> {
            int index = Math.floorMod((source == null ? 0 : source.ordinal() + 1) + step, TYPES.length + 1);
            source = index == 0 ? null : TYPES[index - 1];
            rebuildWidgets();
        });
        arrows(168, 284, 29, step -> {
            target = TYPES[Math.floorMod(target.ordinal() + step, TYPES.length)];
            dimensions = Math.min(dimensions, target.maxDimensions());
            rebuildWidgets();
        });
        for (int i = 0; i < 3; i++) {
            if (source == null ? i != 1 : i < source.maxDimensions()) addField(i);
            int axis = i;
            var box = addRenderableWidget(new Control(168, 57 + i * 28, 61, axis(i), GOLD, () -> {
                dimensions = dimensions > axis ? axis : axis + 1;
                rebuildWidgets();
            }, i));
            box.active = i > 0 && i <= dimensions && i < target.maxDimensions();
        }
        calculate();
    }

    private boolean fractionMode() {
        return tnt || source == null;
    }

    private int row(int i) {
        return fractionMode() ? 65 + 20 * i : 57 + 28 * i;
    }

    private void addField(int i) {
        var values = tnt ? tntFraction : source == null ? fraction : levels;
        int min = fractionMode() || i == 0 ? 1 : 0;
        int max = fractionMode() ? 9_999_999 : source.maxLevel();
        int y = row(i);
        var field = new EditBox(font, left + 78, top + y + 5, 48, 12, fieldName(i)) {
            @Override protected boolean clicked(double mx, double my) {
                // Include the padding of the custom frame around the borderless text.
                return mx >= getX() - 8 && mx < getX() + 50 && my >= getY() - 5 && my < getY() + 13;
            }
        };
        field.setBordered(false);
        field.setTextShadow(false);
        field.setTextColor(TEXT);
        field.setMaxLength(fractionMode() ? 7 : 3);
        field.setFilter(s -> s.matches("[0-9]*"));
        field.setValue(values[i]);
        field.setResponder(s -> {
            values[i] = s;
            calculate();
        });
        addRenderableWidget(field);
        arrows(54, 130, y, step -> field.setValue(Integer.toString(Math.clamp(number(values[i]) + step, min, max))));
    }

    private Component fieldName(int i) {
        return fractionMode() ? label(i == 0 ? "numerator" : "denominator") : axis(i);
    }

    private void arrows(int back, int next, int y, java.util.function.IntConsumer change) {
        int color = back < WIDTH / 2 ? CYAN : GOLD;
        addRenderableWidget(new Control(back, y, 14, Component.literal("<"), color, () -> change.accept(-1), -1));
        addRenderableWidget(new Control(next, y, 14, Component.literal(">"), color, () -> change.accept(1), -1));
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_E || minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key, scan))) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float tick) {
        renderTransparentBackground(g);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.fill(2, 3, WIDTH + 2, HEIGHT + 3, 0x88000000);
        panel(g, 0, 0, WIDTH, HEIGHT, 0xFF506377, 0xFF0E1825);
        g.renderItem(ModItems.QUANTUM_CALCULATOR.toStack(), 8, 4);
        g.drawString(font, title, 27, 8, TEXT, false);
        Component from = label("input"), to = label("output");
        int divider = WIDTH - 20 - font.width(to);
        g.drawString(font, from, divider - 9 - font.width(from), 8, CYAN, false);
        g.drawString(font, ">", divider - 2, 8, DIM, false);
        g.drawString(font, to, divider + 9, 8, GOLD, false);
        if (tnt) {
            drawTnt(g);
        } else {
            energyColumn(g, 7, source, CYAN, true);
            energyColumn(g, 161, target, GOLD, false);
            drawLevels(g);
        }
        for (int i = 0; i < 3; i++) {
            int y = row(i);
            if (fractionMode() && i == 1) {
                g.fill(54, y + 9, 144, y + 10, CYAN);
            } else {
                boolean enabled = fractionMode() || i < source.maxDimensions();
                g.drawString(font, fieldName(i), 14, y + 5, enabled ? TEXT : DIM, false);
                if (enabled) panel(g, 70, y, 58, 18, EDGE, INSET);
                else center(g, Component.literal("-"), 99, y + 5, DIM);
            }
        }
        g.pose().popPose();
    }

    private void drawLevels(GuiGraphics g) {
        for (int i = 0; i < 3; i++) {
            int line = 57 + i * 28;
            panel(g, 241, line, 57, 18, EDGE, INSET);
            int color = i < dimensions ? GOLD : DIM;
            if (outputs.isEmpty() || i >= dimensions) {
                center(g, Component.literal(i < dimensions ? "-" : "0"), 269, line + 5, color);
            } else {
                for (int j = 0; j < outputs.size(); j++) {
                    var n = outputs.get(j);
                    int value = i == 0 ? n.x() : i == 1 ? n.y() : n.z();
                    int x = 241 + 57 * (2 * j + 1) / (2 * outputs.size());
                    if (j > 0) g.vLine(241 + 57 * j / outputs.size(), line + 3, line + 14, EDGE);
                    center(g, Component.literal(String.valueOf(value)), x, line + 5, color);
                }
            }
        }
        g.fill(234, 56, 235, 132, EDGE);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float tick) {
        super.render(g, mouseX, mouseY, tick);
        int x = mouseX - left - 241, y = mouseY - top - 57;
        if (!tnt && outputs.size() > 1 && x >= 0 && x < 57 && y >= 0 && y < dimensions * 28 && y % 28 < 18) {
            int index = x * outputs.size() / 57;
            g.renderTooltip(font, label("origin", "XYZ".substring(index, index + 1),
                    String.format(Locale.ROOT, "%.2f", target.energy(outputs.get(index)))), mouseX, mouseY);
        }
    }

    private void column(GuiGraphics g, int x, Component heading, int color, Component caption, Component value, boolean valid) {
        panel(g, x, 22, 144, 158, EDGE, 0xFF182535);
        g.fill(x + 1, 22, x + 143, 23, color);
        center(g, heading, x + 72, 34, color);
        g.fill(x + 7, 50, x + 137, 51, EDGE);
        panel(g, x + 6, 140, 132, 34, EDGE, INSET);
        g.drawString(font, caption, x + 12, 145, TEXT, false);
        g.drawString(font, value, x + 132 - font.width(value), 160, valid ? color : 0xFFFF8585, false);
    }

    private void energyColumn(GuiGraphics g, int x, WellType type, int color, boolean input) {
        var value = inputEnergy < 0 ? label("invalid") : !input && outputs.isEmpty() ? label("none")
                : Component.literal(String.format(Locale.ROOT, "%.2f eV", input ? inputEnergy : outputEnergy));
        column(g, x, label(type == null ? "ground" : type.id), color, label(input && type == null ? "max" : "total"),
                value, inputEnergy >= 0);
    }

    private static Component percent(double p) {
        if (p < 0) return label("invalid");
        if (p > 0 && p < 0.000001) return Component.literal("< 0.0001%");
        if (p < 1 && p > 0.999999) return Component.literal("> 99.9999%");
        return Component.literal(String.format(Locale.ROOT, "%.4f%%", 100 * p));
    }

    private void drawTnt(GuiGraphics g) {
        column(g, 7, label("probability"), CYAN, Component.literal("p"), percent(probability), probability >= 0);
        column(g, 161, label("tnt"), GOLD, label("chance"), percent(retention), retention >= 0);
        g.pose().pushPose();
        g.pose().translate(180, 64, 0);
        g.pose().scale(2, 2, 1);
        g.renderItem(Items.TNT.getDefaultInstance(), 0, 0);
        g.renderItem(ModItems.PARADOX_TNT.toStack(), 37, 0);
        g.pose().popPose();
        g.fill(218, 75, 248, 77, CYAN);
        g.fill(218, 85, 248, 87, GOLD);
        for (int i = 0; i < 5; i++) {
            g.fill(246 - i, 75 - i, 248 - i, 77 + i, CYAN);
            g.fill(218 + i, 85 - i, 220 + i, 87 + i, GOLD);
        }
        panel(g, 175, 114, 116, 10, EDGE, INSET);
        if (retention > 0) g.fill(177, 116, 177 + (int) Math.round(112 * retention), 122, GOLD);
        for (int i = 1; i < 8; i++) g.fill(176 + 14 * i, 116, 177 + 14 * i, 122, INSET);
    }

    private void center(GuiGraphics g, Component text, int x, int y, int color) {
        g.drawString(font, text, x - font.width(text) / 2, y, color, false);
    }

    private static void panel(GuiGraphics g, int x, int y, int w, int h, int edge, int fill) {
        g.fill(x, y, x + w, y + h, edge);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    private final class Tab extends Button {
        private final boolean explosives;

        Tab(int x, int y, boolean explosives) {
            super(x, y, 24, 24, label(explosives ? "tnt" : "energy"), b -> {
                if (tnt != explosives) {
                    tnt = explosives;
                    rebuildWidgets();
                }
            }, DEFAULT_NARRATION);
            this.explosives = explosives;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
            int x = getX(), y = getY();
            boolean selected = tnt == explosives;
            int color = explosives ? GOLD : CYAN;
            panel(g, x, y, 24, 24, selected || isHoveredOrFocused() ? color : EDGE,
                    selected ? 0xFF22354A : INSET);
            if (explosives) {
                g.renderItem(Items.TNT.getDefaultInstance(), x + 4, y + 4);
            } else {
                int last = 0;
                for (int i = 0; i <= 16; i++) {
                    int wave = (int) Math.round(5 * Math.sin(i * Math.PI / 8));
                    g.fill(x + 4 + i, y + 11 - Math.max(last, wave), x + 5 + i, y + 13 - Math.min(last, wave), color);
                    last = wave;
                }
            }
        }
    }

    private final class Control extends Button {
        private final int color, axis;

        Control(int x, int y, int width, Component message, int color, Runnable action, int axis) {
            super(left + x, top + y, width, 18, message, b -> action.run(), DEFAULT_NARRATION);
            this.color = color;
            this.axis = axis;
        }

        @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
            int x = getX(), y = getY();
            boolean hover = active && isHoveredOrFocused();
            if (axis < 0) {
                panel(g, x, y, width, height, hover ? color : EDGE, hover ? color : 0xFF22354A);
                center(g, getMessage(), x + width / 2, y + 5, hover ? INSET : color);
            } else {
                boolean selected = axis < dimensions;
                panel(g, x, y + 3, 12, 12, hover || selected ? color : DIM, INSET);
                if (selected) {
                    for (int i = 0; i < 7; i++) {
                        int dy = 10 - Math.abs(i - 2);
                        g.fill(x + 3 + i, y + dy, x + 4 + i, y + dy + 2, color);
                    }
                }
                g.drawString(font, getMessage(), x + 17, y + 5, hover ? color : active || selected ? TEXT : DIM, false);
            }
        }
    }
}
