package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.client.QuantumCalculatorScreen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class QuantumCalculatorItem extends Item {
    public QuantumCalculatorItem(Properties properties) {
        super(properties);
    }

    private static InteractionResult open(Level level, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide) QuantumCalculatorScreen.open();
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return new InteractionResultHolder<>(open(level, hand), player.getItemInHand(hand));
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return open(context.getLevel(), context.getHand());
    }
}
