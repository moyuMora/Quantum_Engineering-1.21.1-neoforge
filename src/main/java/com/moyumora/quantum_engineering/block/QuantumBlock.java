package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.network.QuantumData;
import com.moyumora.quantum_engineering.item.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public final class QuantumBlock extends Block implements EntityBlock {
    public QuantumBlock() {
        super(Properties.of().noCollission().noOcclusion().strength(0.6F).noLootTable());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new QuantumBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.WRENCH.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof QuantumBlockEntity entity
                && entity.branch() != null) {
            var branch = entity.branch();
            player.displayClientMessage(Component.translatable("message.quantum_engineering.probability",
                    branch.original().getBlock().getName(), branch.probability().toString()), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean harvest, FluidState fluid) {
        QuantumData.observe(level, pos);
        return super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid);
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        QuantumData.observe(level, pos);
        super.onBlockExploded(state, level, pos, explosion);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        // Silent replacements lose their probability. Never roll a reward from setBlock or /clone.
        if (level instanceof ServerLevel server && !next.is(this)
                && level.getBlockEntity(pos) instanceof QuantumBlockEntity entity && entity.branch() != null) {
            QuantumData.get(server).remove(pos, entity.branch());
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
