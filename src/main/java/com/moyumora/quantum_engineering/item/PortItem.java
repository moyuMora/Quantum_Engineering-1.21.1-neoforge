package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.block.PipeBlock;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

public final class PortItem extends Item {
    public PortItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var face = context.getClickedFace();
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PipeBlock) || PipeBlock.port(state, face)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (!level.setBlockAndUpdate(pos, state.setValue(PipeBlock.FACES.get(face), PipeBlock.Face.PORT))) {
                return InteractionResult.FAIL;
            }
            context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
