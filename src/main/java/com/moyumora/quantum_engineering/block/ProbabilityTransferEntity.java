package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.menu.TransferMenu;
import com.moyumora.quantum_engineering.network.Quantization;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import static com.moyumora.quantum_engineering.block.ProbabilityTransferBlock.*;

public final class ProbabilityTransferEntity extends BaseContainerBlockEntity {
    private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);

    public ProbabilityTransferEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRANSFER.get(), pos, state);
    }

    @Override protected Component getDefaultName() { return getBlockState().getBlock().getName(); }
    @Override public int getContainerSize() { return items.size(); }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> value) { items = value; }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new TransferMenu(id, inventory, this);
    }

    public static int dimensions(ItemStack stack) {
        return QuantumObjectItem.levels(stack).dimensions();
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return dimensions(stack) > 0; }

    @Override public void setItem(int slot, ItemStack stack) {
        if (stack.isEmpty() || canPlaceItem(slot, stack)) super.setItem(slot, stack);
    }

    public boolean enabled() { return getBlockState().getValue(QUANTIZING); }
    public int charge() { return getBlockState().getValue(CHARGE); }

    public void toggle() {
        if (level instanceof ServerLevel server) {
            server.setBlock(worldPosition, getBlockState().cycle(QUANTIZING), Block.UPDATE_CLIENTS);
            refill();
        }
    }

    @Override public void setChanged() {
        super.setChanged();
        // Never shrink stacks inside a menu or hopper insertion.
        if (level instanceof ServerLevel server && !isRemoved() && enabled() && charge() < CAPACITY) {
            server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    void refill() {
        if (!(level instanceof ServerLevel server) || !enabled() || charge() == CAPACITY) return;
        int stored = charge();
        for (var stack : items) {
            int cost = dimensions(stack);
            if (cost == 0 || stored + cost > CAPACITY) continue;
            int count = Math.min(stack.getCount(), (CAPACITY - stored) / cost);
            stack.shrink(count);
            stored += count * cost;
            if (stored == CAPACITY) break;
        }
        if (stored != charge()) {
            server.setBlock(worldPosition, getBlockState().setValue(CHARGE, stored), Block.UPDATE_CLIENTS);
            super.setChanged();
        }
    }

    boolean quantize(ServerLevel server, BlockPos source, BlockPos target) {
        if (!enabled()) return false;
        refill();
        if (charge() == 0 || !Quantization.split(server, source, target)) return false;
        if (!isRemoved()) {
            server.setBlock(worldPosition, getBlockState().setValue(CHARGE, charge() - 1), Block.UPDATE_CLIENTS);
            refill();
        }
        return true;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
    }
}
