package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.block.MachineSilencing;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

public final class SilencingTapeItem extends Item {
    public SilencingTapeItem(Properties properties) {
        super(properties);
    }

    @Override public int getEnchantmentValue() { return 1; }

    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var player = context.getPlayer();
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if (player == null || !player.mayBuild() || !MachineSilencing.supports(level, pos, state)) return InteractionResult.PASS;
        if (!level.isClientSide && MachineSilencing.apply(level, pos, state)) {
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
