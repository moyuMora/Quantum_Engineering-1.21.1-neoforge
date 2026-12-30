package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.menu.SquareWellMenu;
import com.moyumora.quantum_engineering.well.WellIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import java.util.function.Predicate;

public final class LogisticsInterfaceEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    private static final int[] NO_SLOTS = {};
    private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
    private final InvWrapper buffer = new InvWrapper(this);
    private final NonNullList<ItemStack> marks = NonNullList.withSize(9, ItemStack.EMPTY);
    private boolean matchNbt;
    private long nextTransfer;

    public LogisticsInterfaceEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INTERFACE.get(), pos, state);
    }

    @Override protected Component getDefaultName() { return getBlockState().getBlock().getName(); }
    @Override public int getContainerSize() { return 9; }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> value) { items = value; }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        var machine = WellIndex.owner((ServerLevel) level, this);
        if (machine == null) return new SquareWellMenu(id, inventory, this);
        return machine.canOpen(inventory.player) ? machine.menu(id, inventory, this) : null;
    }

    public boolean hasController() {
        return level instanceof ServerLevel server && WellIndex.owner(server, this) != null;
    }

    // External transfer is driven by the panel itself, never by a hopper on its back.
    @Override public int[] getSlotsForFace(Direction side) { return NO_SLOTS; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return stack.getItem() instanceof QuantumObjectItem; }

    public boolean output() { return getBlockState().getValue(LogisticsInterfaceBlock.OUTPUT); }
    public boolean filtered() {
        for (var mark : marks) if (!mark.isEmpty()) return true;
        return false;
    }

    public boolean matchNbt() { return matchNbt; }
    public void setMatchNbt(boolean exact) {
        matchNbt = exact;
        setChanged();
    }

    public ItemStack mark(int slot) { return marks.get(slot); }
    public void setMark(int slot, ItemStack stack) {
        marks.set(slot, stack.copyWithCount(1));
        setChanged();
    }

    public boolean accepts(ItemStack stack) {
        if (!(stack.getItem() instanceof QuantumObjectItem)) return false;
        boolean empty = true;
        for (var mark : marks) {
            if (mark.isEmpty()) continue;
            empty = false;
            if (matchNbt ? ItemStack.isSameItemSameComponents(mark, stack) : ItemStack.isSameItem(mark, stack)) return true;
        }
        return empty;
    }

    private static int space(IItemHandler dest, ItemStack stack) {
        return stack.getCount() - ItemHandlerHelper.insertItemStacked(dest, stack.copy(), true).getCount();
    }

    // Move up to a stack of one exact item (including its data components) in slot order.
    private boolean move(IItemHandler source, IItemHandler dest, Predicate<ItemStack> allowed) {
        ItemStack chosen = ItemStack.EMPTY;
        int remaining = 64;
        for (int slot = 0; slot < source.getSlots() && remaining > 0; slot++) {
            var stored = source.getStackInSlot(slot);
            if (stored.isEmpty() || !allowed.test(stored)
                    || !chosen.isEmpty() && !ItemStack.isSameItemSameComponents(chosen, stored)) continue;
            var sample = source.extractItem(slot, remaining, true);
            if (sample.isEmpty() || !ItemStack.isSameItemSameComponents(stored, sample)) continue;
            int count = space(dest, sample);
            if (count <= 0) continue;
            var taken = source.extractItem(slot, count, false);
            if (taken.isEmpty()) continue;
            chosen = taken.copyWithCount(1);
            remaining -= taken.getCount();
            var extra = ItemHandlerHelper.insertItemStacked(dest, taken, false);
            if (!extra.isEmpty()) {
                // A modded destination may change its answer between simulation and insertion.
                var rest = source.insertItem(slot, extra, false);
                if (!rest.isEmpty()) Block.popResource(level, worldPosition, rest);
                break;
            }
        }
        return remaining < 64;
    }

    private IItemHandler outside() {
        var face = getBlockState().getValue(LogisticsInterfaceBlock.FACING);
        var pos = worldPosition.relative(face);
        if (!level.hasChunkAt(pos) || level.getBlockEntity(pos) instanceof LogisticsInterfaceEntity) return null;
        return level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face.getOpposite());
    }

    // One physical interface owns one cooldown, regardless of how many wells use it.
    public void transfer(long now) {
        if (now < nextTransfer) return;
        boolean exporting = output();
        if (exporting && isEmpty()) return;
        var external = outside();
        if (external == null) return;
        boolean moved = exporting ? move(buffer, external, stack -> true) : move(external, buffer, this::accepts);
        if (moved) {
            nextTransfer = now + 20;
            setChanged();
        }
    }

    @Override public void setChanged() {
        super.setChanged();
        if (level instanceof ServerLevel server) WellIndex.inventoryChanged(server, worldPosition);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        var whitelist = new CompoundTag();
        ContainerHelper.saveAllItems(whitelist, marks, registries);
        tag.put("Whitelist", whitelist);
        tag.putBoolean("MatchNBT", matchNbt);
        tag.putLong("NextTransfer", nextTransfer);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        marks.clear();
        ContainerHelper.loadAllItems(tag.getCompound("Whitelist"), marks, registries);
        matchNbt = tag.getBoolean("MatchNBT");
        nextTransfer = tag.getLong("NextTransfer");
    }
}
