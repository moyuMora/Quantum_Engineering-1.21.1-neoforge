package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.PortBlock;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

public final class PortItem extends BlockItem {
    public PortItem(Block block, Properties properties) { super(block, properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var face = context.getClickedFace();
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PipeBlock || state.getBlock() instanceof PortBlock)
                || context.isSecondaryUseActive() || PipeBlock.port(state, face)) return super.useOn(context);
        var mounted = state.getBlock() instanceof PortBlock ? state.setValue(PortBlock.face(face), true)
                : state.setValue(PipeBlock.FACES.get(face), PipeBlock.Face.PORT);
        if (!level.isClientSide) {
            if (!level.setBlockAndUpdate(pos, mounted)) {
                return InteractionResult.FAIL;
            }
            context.getItemInHand().consume(1, context.getPlayer());
            var sound = getBlock().defaultBlockState().getSoundType(level, pos, context.getPlayer());
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS,
                    (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
