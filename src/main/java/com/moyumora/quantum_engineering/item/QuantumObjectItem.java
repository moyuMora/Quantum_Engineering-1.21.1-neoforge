package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.registry.ModComponents;
import com.moyumora.quantum_engineering.well.WellLevels;
import com.moyumora.quantum_engineering.well.WellType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class QuantumObjectItem extends Item {
    private final WellType type;

    public QuantumObjectItem(Properties properties, WellType type) {
        super(properties);
        this.type = type;
    }

    public WellType type() { return type; }

    public static WellLevels levels(ItemStack stack) {
        if (!(stack.getItem() instanceof QuantumObjectItem item) || item.type == null) return WellLevels.NONE;
        var levels = stack.get(ModComponents.levels(item.type));
        return levels != null && item.type.valid(levels) ? levels : WellLevels.NONE;
    }

    public static ItemStack fromPair(Fraction a, Fraction b) {
        var stack = new ItemStack(ModItems.QUANTUM_OBJECT.get());
        // The crafter has already verified that the two probabilities sum to one.
        stack.set(ModComponents.PROBABILITY.get(), a.numerator().shiftLeft(1).compareTo(a.denominator()) <= 0 ? a : b);
        return stack;
    }

    public static List<ItemStack> products(ItemStack input, WellLevels limits) {
        return products(input, limits, WellType.SQUARE);
    }

    public static List<ItemStack> products(ItemStack input, WellLevels limits, WellType target) {
        if (!(input.getItem() instanceof QuantumObjectItem item)) return List.of();
        if (item.type == null) {
            var p = input.get(ModComponents.PROBABILITY.get());
            if (p == null) return List.of();
            double energy = WellLevels.maxEnergy(p);
            if (energy == 0) return List.of();
            var output = excited(target, limits.fit(target, energy));
            return output.isEmpty() ? List.of() : List.of(output);
        }

        var levels = levels(input);
        if (levels.dimensions() == 0) return List.of();
        var outputs = new ArrayList<ItemStack>(levels.dimensions());
        for (int n : new int[]{levels.x(), levels.y(), levels.z()}) {
            if (n == 0) break;
            var output = excited(target, limits.fit(target, item.type.energy(n)));
            if (output.isEmpty()) return List.of();
            outputs.add(output);
        }
        return outputs;
    }

    public static ItemStack excited(WellType type, WellLevels levels) {
        if (levels.dimensions() == 0) return ItemStack.EMPTY;
        var output = new ItemStack(switch (type) {
            case SQUARE -> ModItems.EXCITED.get();
            case HARMONIC -> ModItems.HARMONIC_EXCITED.get();
            case ATOMIC -> ModItems.ATOMIC_EXCITED.get();
        });
        output.set(ModComponents.levels(type), levels);
        return output;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (type == null) {
            var p = stack.get(ModComponents.PROBABILITY.get());
            if (p == null) return;
            tooltip.add(Component.translatable("tooltip.quantum_engineering.probability", p.toString()).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.quantum_engineering.max_energy",
                    String.format(Locale.ROOT, "%.2f", WellLevels.maxEnergy(p))).withStyle(ChatFormatting.GRAY));
            return;
        }
        var levels = stack.get(ModComponents.levels(type));
        if (levels == null) return;
        tooltip.add(Component.translatable("tooltip.quantum_engineering." + type.id).withStyle(ChatFormatting.AQUA));
        level(tooltip, "x", levels.x());
        level(tooltip, "y", levels.y());
        level(tooltip, "z", levels.z());
        tooltip.add(Component.translatable("tooltip.quantum_engineering.energy",
                String.format(Locale.ROOT, "%.2f", type.energy(levels))).withStyle(ChatFormatting.GOLD));
    }

    private static void level(List<Component> lines, String axis, int n) {
        if (n > 0) lines.add(Component.translatable("tooltip.quantum_engineering.level", axis, n).withStyle(ChatFormatting.GRAY));
    }
}
