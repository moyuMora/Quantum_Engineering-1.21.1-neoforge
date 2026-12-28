package com.moyumora.quantum_engineering.menu;

import com.moyumora.quantum_engineering.block.LogisticsInterfaceEntity;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.well.WellLevels;
import com.moyumora.quantum_engineering.well.WellType;
import com.moyumora.quantum_engineering.registry.ModMachines;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class SquareWellMenu extends AbstractContainerMenu {
    public static final int MARGIN = 23, EXTRA = 44;
    private final Container storage;
    private final Container anchor;
    private final ContainerData data;
    private final SimpleContainerData tabs = new SimpleContainerData(14);
    private final LogisticsInterfaceEntity[] selected = new LogisticsInterfaceEntity[2];

    public SquareWellMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(18), new SimpleContainerData(4), null);
    }

    public SquareWellMenu(int id, Inventory inventory, Container storage, ContainerData data, LogisticsInterfaceEntity origin) {
        super(ModMachines.EXCITER.get(), id);
        checkContainerSize(storage, 18);
        checkContainerDataCount(data, 4);
        this.storage = storage;
        this.anchor = origin == null ? storage : origin;
        this.data = data;
        addDataSlots(data);
        addDataSlots(tabs);
        for (int i = 0; i < 18; i++) addSlot(gridSlot(i));
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, MARGIN + 8 + i % 9 * 18, EXTRA + 84 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, MARGIN + 8 + i * 18, EXTRA + 142));
        if (origin != null) select(origin.output() ? 1 : 0, origin);
        refresh();
    }

    private Slot gridSlot(int i) {
        var port = selected[i / 9];
        int x = MARGIN + (i < 9 ? 9 : 115) + i % 3 * 18;
        int y = 17 + (i % 9 / 3) * 18;
        return new Slot(port == null ? storage : port, port == null ? i : i % 9, x, y) {
            @Override public boolean mayPlace(ItemStack stack) {
                return i < 9 && stack.getItem() instanceof QuantumObjectItem;
            }
        };
    }

    private void select(int side, LogisticsInterfaceEntity port) {
        if (selected[side] == port) return;
        selected[side] = port;
        // Keep all 54 network slot indices stable when changing one of the two grids.
        for (int i = side * 9; i < side * 9 + 9; i++) {
            var slot = gridSlot(i);
            slot.index = i;
            slots.set(i, slot);
        }
    }

    private void refresh() {
        if (!(storage instanceof SquareWellExciterEntity machine)) return;
        for (int side = 0; side < 2; side++) {
            var ports = machine.ports(side == 1);
            int offset = side * 7;
            var port = selected[side];
            int index = ports.indexOf(port);
            if (index < 0 || index >= 3 || port.isRemoved()) {
                select(side, null);
                port = null;
            }
            tabs.set(offset, ports.size());
            tabs.set(offset + 1, port == null ? 0 : index + 1);
            tabs.set(offset + 2, port != null && port.filtered() ? 1 : 0);
            tabs.set(offset + 3, port == null || port.type() == null ? 0 : port.type().ordinal() + 1);
            var levels = port == null ? WellLevels.NONE : port.levels();
            tabs.set(offset + 4, levels.x());
            tabs.set(offset + 5, levels.y());
            tabs.set(offset + 6, levels.z());
        }
    }

    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    public int count(int side) { return tabs.get(side * 7); }
    public int page(int side) { return tabs.get(side * 7 + 1); }
    public boolean filtered(int side) { return tabs.get(side * 7 + 2) != 0; }
    public int filterType(int side) { return tabs.get(side * 7 + 3); }
    public int axis(int side, int axis) { return tabs.get(side * 7 + 4 + axis); }
    public int limit(int index) { return data.get(index); }
    public int progress() { return data.get(3); }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (!(storage instanceof SquareWellExciterEntity machine) || !player.mayBuild()
                || button < 0 || button >= 64 || !getCarried().isEmpty()) return false;
        int side = button / 32, action = button % 32;
        var ports = machine.ports(side == 1);
        if (action <= 3) {
            if (action > ports.size()) return false;
            select(side, action == 0 ? null : ports.get(action - 1));
        } else {
            var port = selected[side];
            if (port == null || !ports.contains(port) || port.isRemoved()) return false;
            var type = port.type();
            if (action == 4) port.configure(!port.filtered(), type, port.levels());
            else if (action == 5) {
                var types = WellType.values();
                int next = type == null ? 0 : type.ordinal() + 1;
                port.configure(port.filtered(), next == types.length ? null : types[next], WellLevels.NONE);
            } else {
                if (type == null || action >= 18) return false;
                int axis = (action - 6) % 6 / 2;
                if (axis >= type.maxDimensions()) return false;
                var f = port.levels();
                int[] levels = {f.x(), f.y(), f.z()};
                int step = (action % 2 == 0 ? -1 : 1) * (action >= 12 ? 10 : 1);
                levels[axis] = Math.clamp(levels[axis] + step, 0, type.maxLevel());
                port.configure(port.filtered(), type, new WellLevels(levels[0], levels[1], levels[2]));
            }
        }
        refresh();
        return true;
    }

    @Override public boolean stillValid(Player player) {
        if (!anchor.stillValid(player)) return false;
        if (storage instanceof SquareWellExciterEntity machine) {
            if (machine.isRemoved()) return false;
            if (anchor instanceof LogisticsInterfaceEntity port && !machine.ports(port.output()).contains(port)) return false;
            for (var port : selected) {
                if (port != null && (port.isRemoved() || !machine.ports(port.output()).contains(port))) return false;
            }
        }
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        var slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var copy = stack.copy();
        if (index < 18) {
            if (!moveItemStackTo(stack, 18, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 0, 9, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return copy;
    }
}
