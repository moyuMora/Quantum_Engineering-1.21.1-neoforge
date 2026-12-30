package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.registry.ModSounds;
import com.moyumora.quantum_engineering.well.WellIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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

public final class LogisticsInterfaceBlock extends OrientedMachineBlock implements EntityBlock, SwitchableBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty OUTPUT = BooleanProperty.create("output");

    public LogisticsInterfaceBlock() {
        super(Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(ModSounds.MUFFLED, false).setValue(OUTPUT, false).setValue(LIT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ModSounds.MUFFLED, OUTPUT, LIT);
    }

    @Override public void switchMode(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.setBlockAndUpdate(pos, state.cycle(OUTPUT))) {
            WellIndex.inventoryChanged(level, pos);
            ModSounds.machine(level, pos, ModSounds.WRENCH_SWITCH.get(), 0.65F, 1F);
        }
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LogisticsInterfaceEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.INTERFACE.get()) return null;
        return (world, pos, current, entity) -> ((LogisticsInterfaceEntity) entity).transfer(world.getGameTime());
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof LogisticsInterfaceEntity port && !level.isClientSide) player.openMenu(port);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        Containers.dropContentsOnDestroy(state, next, level, pos);
        super.onRemove(state, level, pos, next, moving);
    }
}
