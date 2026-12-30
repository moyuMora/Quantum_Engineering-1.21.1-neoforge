package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.registry.ModSounds;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.well.WellType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

public final class SquareWellExciterBlock extends OrientedMachineBlock implements EntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final WellType type;

    public WellType type() { return type; }

    public SquareWellExciterBlock(WellType type) {
        super(Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion().pushReaction(PushReaction.BLOCK)
                .lightLevel(s -> s.getValue(LIT) ? 5 : 0));
        this.type = type;
        registerDefaultState(defaultBlockState().setValue(ModSounds.MUFFLED, false).setValue(LIT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ModSounds.MUFFLED, LIT);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SquareWellExciterEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.EXCITER.get()) return null;
        return (world, pos, current, entity) -> ((SquareWellExciterEntity) entity).tick();
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SquareWellExciterEntity machine) {
            player.openMenu(machine);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        Containers.dropContentsOnDestroy(state, next, level, pos);
        super.onRemove(state, level, pos, next, moving);
    }
}
