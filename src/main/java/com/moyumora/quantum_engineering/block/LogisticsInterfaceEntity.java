package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.registry.ModComponents;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.well.WellIndex;
import com.moyumora.quantum_engineering.well.WellLevels;
import com.moyumora.quantum_engineering.well.WellType;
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

import java.util.List;
import java.util.function.Predicate;

public final class LogisticsInterfaceEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    private static final int[] NO_SLOTS = {};
    private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
    private final InvWrapper buffer = new InvWrapper(this);
    private boolean filtered;
    private WellType type;
    private WellLevels levels = WellLevels.NONE;
    private long nextTransfer;

    public LogisticsInterfaceEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INTERFACE.get(), pos, state);
    }

    @Override protected Component getDefaultName() { return ModBlocks.EXCITER.get().getName(); }
    @Override public int getContainerSize() { return 9; }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> value) { items = value; }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        var machine = WellIndex.owner((ServerLevel) level, this);
        return machine != null && machine.canOpen(inventory.player) ? machine.menu(id, inventory, this) : null;
    }

    // External transfer is driven by the panel itself, never by a hopper on its back.
    @Override public int[] getSlotsForFace(Direction side) { return NO_SLOTS; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return stack.getItem() instanceof QuantumObjectItem; }

    public boolean output() { return getBlockState().getValue(LogisticsInterfaceBlock.OUTPUT); }
    public boolean filtered() { return filtered; }
    public WellType type() { return type; }
    public WellLevels levels() { return levels; }

    public void configure(boolean enabled, WellType type, WellLevels levels) {
        this.filtered = enabled;
        this.type = type;
        this.levels = type == null ? WellLevels.NONE : levels;
        setChanged();
    }

    public boolean accepts(ItemStack stack) {
        if (!(stack.getItem() instanceof QuantumObjectItem item)) return false;
        if (!filtered) return true;
        if (type != item.type()) return false;
        return type == null || levels.equals(WellLevels.NONE) || levels.equals(stack.get(ModComponents.levels(type)));
    }

    private static int space(IItemHandler dest, ItemStack stack) {
        return stack.getCount() - ItemHandlerHelper.insertItemStacked(dest, stack.copy(), true).getCount();
    }

    // Move up to a stack of one exact item (including its data components) in slot order.
    private boolean move(IItemHandler source, int start, IItemHandler dest, Predicate<ItemStack> allowed) {
        ItemStack chosen = ItemStack.EMPTY;
        int remaining = 64;
        for (int slot = start; slot < source.getSlots() && remaining > 0; slot++) {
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

    public void pull(long now) {
        if (now < nextTransfer) return;
        var external = outside();
        if (external != null && move(external, 0, buffer, this::accepts)) {
            nextTransfer = now + 20;
            setChanged();
        }
    }

    @Override public void setChanged() {
        super.setChanged();
        if (level instanceof ServerLevel server && !output()) WellIndex.inputChanged(server, worldPosition);
    }

    public void push(long now) {
        if (now < nextTransfer || isEmpty()) return;
        var external = outside();
        if (external != null && move(buffer, 0, external, this::accepts)) {
            nextTransfer = now + 20;
            setChanged();
        }
    }

    public static void route(ServerLevel level, IItemHandler machine, List<LogisticsInterfaceEntity> outputs) {
        if (outputs.isEmpty()) return;
        for (int i = 9; i < 18; i++) {
            var stack = machine.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            boolean priority = outputs.stream().anyMatch(port -> port.filtered && port.accepts(stack));
            var candidates = outputs.stream().filter(port -> port.filtered == priority && port.accepts(stack)
                    && space(port.buffer, stack) > 0).toList();
            if (candidates.isEmpty()) continue;
            var target = candidates.get(priority && candidates.size() > 1 ? level.random.nextInt(candidates.size()) : 0);
            var sample = stack.copyWithCount(1);
            target.move(machine, i, target.buffer, item -> ItemStack.isSameItemSameComponents(sample, item));
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putBoolean("Filtered", filtered);
        if (type != null) tag.putString("Well", type.id);
        tag.putIntArray("Filter", new int[]{levels.x(), levels.y(), levels.z()});
        tag.putLong("NextTransfer", nextTransfer);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        filtered = tag.getBoolean("Filtered");
        type = null;
        for (var value : WellType.values()) if (value.id.equals(tag.getString("Well"))) type = value;
        var f = tag.getIntArray("Filter");
        levels = type != null && f.length == 3 ? new WellLevels(f[0], f[1], f[2]) : WellLevels.NONE;
        nextTransfer = tag.getLong("NextTransfer");
    }
}
