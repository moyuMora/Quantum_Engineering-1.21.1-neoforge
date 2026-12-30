package com.moyumora.quantum_engineering.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public abstract class ProcessingEntity extends BaseContainerBlockEntity {
    private NonNullList<ItemStack> items;
    protected int progress;
    protected boolean inventoryChanged = true;

    protected ProcessingEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int size) {
        super(type, pos, state);
        items = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    @Override protected Component getDefaultName() { return getBlockState().getBlock().getName(); }
    @Override public int getContainerSize() { return items.size(); }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> value) { items = value; }
    @Override public void setChanged() {
        inventoryChanged = true;
        super.setChanged();
    }

    public int progress() { return progress; }
    public abstract int duration();
    protected abstract boolean process(ServerLevel server);

    protected BlockState displayState(BlockState state) { return state; }

    final void tick(ServerLevel server) {
        int before = progress;
        boolean working = process(server);
        if (isRemoved()) return;
        if (before != progress) server.getChunkAt(worldPosition).setUnsaved(true);
        var state = getBlockState();
        var next = displayState(state).setValue(BlockStateProperties.LIT, working);
        if (state != next) server.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("Progress", progress);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(items.size(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        progress = Math.max(0, tag.getInt("Progress"));
        inventoryChanged = true;
    }
}
