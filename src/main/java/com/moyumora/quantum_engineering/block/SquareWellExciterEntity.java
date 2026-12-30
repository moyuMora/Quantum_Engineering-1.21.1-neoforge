package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.client.WellVisuals;
import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.menu.SquareWellMenu;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.well.SquareWellStructure;
import com.moyumora.quantum_engineering.well.WellIndex;
import com.moyumora.quantum_engineering.well.WellLevels;
import com.moyumora.quantum_engineering.well.WellType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class SquareWellExciterEntity extends BaseContainerBlockEntity {
    public static final int TICKS = 20;
    private NonNullList<ItemStack> items = NonNullList.withSize(18, ItemStack.EMPTY);
    private final SimpleContainerData data = new SimpleContainerData(5);
    private final WellType type;
    private SquareWellStructure structure;
    private WellLevels limits = WellLevels.NONE;
    private long nextScan;
    private List<LogisticsInterfaceEntity> ports = List.of();
    private int progress;
    private Container source;
    private int slot;
    private ItemStack input = ItemStack.EMPTY;
    private List<ItemStack> results = List.of();
    private boolean dirty = true;
    private boolean working;

    public SquareWellExciterEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.EXCITER.get(), pos, state);
        type = ((SquareWellExciterBlock) state.getBlock()).type();
        data.set(4, type.ordinal());
    }

    @Override protected Component getDefaultName() { return getBlockState().getBlock().getName(); }
    @Override public int getContainerSize() { return 18; }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> value) { items = value; }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return menu(id, inventory, null);
    }

    public SquareWellMenu menu(int id, Inventory inventory, LogisticsInterfaceEntity origin) {
        return new SquareWellMenu(id, inventory, this, data, origin);
    }

    public List<LogisticsInterfaceEntity> ports() { return ports; }

    public void inventoryChanged() { dirty = true; }

    @Override public boolean canPlaceItem(int index, ItemStack stack) {
        return index < 9 && stack.getItem() instanceof QuantumObjectItem;
    }

    @Override public boolean canTakeItem(Container target, int index, ItemStack stack) { return index >= 9; }

    @Override public void setChanged() {
        dirty = true;
        super.setChanged();
    }

    public WellType type() { return type; }

    public WellLevels limits() { return limits; }

    public SquareWellStructure structure() { return structure; }

    public int progress() { return progress; }
    public boolean isWorking() { return working; }

    // Synchronize geometry and sound state. Slot contents are private to the menu.
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        if (structure != null) {
            if (structure.compact()) tag.putBoolean("Compact", true);
            if (working) tag.putBoolean("Working", true);
            var b = structure.core();
            tag.putIntArray("Well", new int[]{b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ(), structure.axes()});
        }
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        var a = tag.getIntArray("Well");
        structure = null;
        if (a.length == 7 && a[6] > 0 && a[6] <= 7) {
            var b = new BoundingBox(a[0], a[1], a[2], a[3], a[4], a[5]);
            if (b.getXSpan() <= WellLevels.MAX && b.getYSpan() <= WellLevels.MAX && b.getZSpan() <= WellLevels.MAX) {
                structure = new SquareWellStructure(b, a[6], tag.getBoolean("Compact") ? worldPosition : null);
            }
        }
        working = structure != null && tag.getBoolean("Working");
        if (level != null && level.isClientSide) WellVisuals.update(this, structure);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level.isClientSide) WellVisuals.update(this, structure);
        else {
            nextScan = 0;
            dirty = true;
        }
    }

    @Override public void onChunkUnloaded() {
        if (level != null && level.isClientSide) WellVisuals.update(this, null);
        if (level instanceof ServerLevel server) {
            WellIndex.update(server, worldPosition, structure, null);
            structure = null;
            source = null;
            progress = 0;
            ports = List.of();
        }
    }

    @Override public void setRemoved() {
        onChunkUnloaded();
        super.setRemoved();
    }

    public void rescan() {
        dirty = true;
        scan(level.getGameTime());
    }

    private void scan(long now) {
        nextScan = now + TICKS;
        var match = SquareWellStructure.largest(level, worldPosition, structure);
        var next = match == null ? null : match.structure();
        var foundPorts = match == null ? List.<LogisticsInterfaceEntity>of() : match.ports();
        if (!ports.equals(foundPorts)) {
            ports = foundPorts;
            dirty = true;
        }
        boolean changed = !Objects.equals(next, structure);
        if (changed) WellIndex.update((ServerLevel) level, worldPosition, structure, next);
        structure = next;
        var found = next == null ? WellLevels.NONE : next.limits().forType(type());
        if (!found.equals(limits)) {
            limits = found;
            data.set(0, limits.x());
            data.set(1, limits.y());
            data.set(2, limits.z());
            source = null;
            progress = 0;
            dirty = true;
        }
        boolean lit = found.dimensions() != 0;
        if (!lit) working = false;
        var state = getBlockState();
        if (state.getValue(SquareWellExciterBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(SquareWellExciterBlock.LIT, lit), Block.UPDATE_CLIENTS);
        } else if (changed) {
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private record Placement(Container target, int slot, ItemStack stack) {
        void apply() { target.setItem(slot, stack); }
    }

    // Only newly crafted stacks are routed. Reserve the entire batch before touching any inventory.
    private List<Placement> planOutputs(List<ItemStack> products) {
        if (products.isEmpty()) return null;
        var plan = new ArrayList<Placement>(products.size());
        return reserve(products, plan) ? plan : null;
    }

    private boolean reserve(List<ItemStack> products, List<Placement> plan) {
        if (plan.size() == products.size()) return true;
        var item = products.get(plan.size());
        if (ports.isEmpty()) return reserveIn(this, products, plan);
        var matches = new ArrayList<LogisticsInterfaceEntity>();
        for (var port : ports) {
            if (port.output() && !port.isRemoved() && port.filtered() && port.accepts(item)) matches.add(port);
        }
        // Try matching interfaces in random order, then ordinary buffers and finally the controller.
        while (!matches.isEmpty()) {
            int i = matches.size() == 1 ? 0 : level.random.nextInt(matches.size());
            if (reserveIn(matches.remove(i), products, plan)) return true;
        }
        for (var port : ports) {
            if (port.output() && !port.isRemoved() && !port.filtered() && reserveIn(port, products, plan)) return true;
        }
        return reserveIn(this, products, plan);
    }

    // An input can yield up to three products. Backtrack when a later product needs the last free slot.
    private boolean reserveIn(Container target, List<ItemStack> products, List<Placement> plan) {
        int start = target == this ? 9 : 0;
        int slot = -1, count = 0;
        var product = products.get(plan.size());
        for (int i = start; i < start + 9; i++) {
            var stack = target.getItem(i);
            for (var pending : plan) {
                if (pending.target == target && pending.slot == i) stack = pending.stack;
            }
            if (stack.isEmpty()) {
                if (slot < 0) slot = i;
            } else if (ItemStack.isSameItemSameComponents(stack, product)
                    && stack.getCount() < target.getMaxStackSize(stack)) {
                slot = i;
                count = stack.getCount();
                break;
            }
        }
        if (slot < 0) return false;
        plan.add(new Placement(target, slot, product.copyWithCount(count + product.getCount())));
        if (reserve(products, plan)) return true;
        plan.removeLast();
        return false;
    }

    private boolean validSource() {
        if (source instanceof LogisticsInterfaceEntity port
                && (port.isRemoved() || port.output() || !ports.contains(port))) return false;
        return source != null && ItemStack.isSameItemSameComponents(input, source.getItem(slot));
    }

    private boolean selectFrom(Container candidate) {
        for (int i = 0; i < 9; i++) {
            var stack = candidate.getItem(i);
            if (stack.isEmpty()) continue;
            var products = QuantumObjectItem.products(stack, limits, type());
            if (planOutputs(products) == null) continue;
            source = candidate;
            slot = i;
            input = stack.copyWithCount(1);
            results = products;
            return true;
        }
        return false;
    }

    private void selectInput() {
        dirty = false;
        if (validSource() && planOutputs(results) != null) return;
        source = null;
        progress = 0;
        if (selectFrom(this)) return;
        for (var port : ports) {
            if (!port.isRemoved() && !port.output() && selectFrom(port)) return;
        }
    }

    void tick() {
        long now = level.getGameTime();
        // Revalidate at completion too if an insertion started between periodic scans.
        if (now >= nextScan || progress == TICKS - 1) scan(now);
        if (structure != null && dirty) selectInput();
        // Sample before completion resets the source, so consecutive products share one sound.
        if (working != (source != null)) {
            working = source != null;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        if (source != null && ++progress == TICKS) {
            var output = planOutputs(results);
            // Shared interfaces keep the stack until a machine can commit the entire recipe.
            if (output != null && validSource() && !source.removeItem(slot, 1).isEmpty()) {
                output.forEach(Placement::apply);
                setChanged();
            }
            source = null;
            progress = 0;
            dirty = true;
        }
        data.set(3, progress);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(18, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        dirty = true;
        nextScan = 0;
        working = false;
        source = null;
        progress = 0;
    }
}
