package com.moyumora.quantum_engineering.menu;

import com.moyumora.quantum_engineering.block.LogisticsInterfaceEntity;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.registry.ModMachines;
import com.moyumora.quantum_engineering.well.WellType;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

import static com.moyumora.quantum_engineering.well.SquareWellStructure.MAX_INTERFACES;

public final class SquareWellMenu extends AbstractContainerMenu {
    public static final int MARGIN = 23;
    public static final int SELECT = 32, NBT = 0, MARK = 1;
    private final Container storage, anchor;
    private final Container previews = new SimpleContainer(9);
    private final ContainerData data;
    private final SimpleContainerData tabs = new SimpleContainerData(MAX_INTERFACES + 2);
    private LogisticsInterfaceEntity selected;

    public SquareWellMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(18), new SimpleContainerData(5), null);
    }

    public SquareWellMenu(int id, Inventory inventory, LogisticsInterfaceEntity port) {
        this(id, inventory, port, new SimpleContainerData(5), port);
    }

    public SquareWellMenu(int id, Inventory inventory, Container storage, ContainerData data, LogisticsInterfaceEntity origin) {
        super(ModMachines.EXCITER.get(), id);
        checkContainerSize(storage, storage instanceof LogisticsInterfaceEntity ? 9 : 18);
        checkContainerDataCount(data, 5);
        this.storage = storage;
        this.anchor = origin == null ? storage : origin;
        this.data = data;
        this.selected = origin;
        refresh();
        addDataSlots(data);
        addDataSlots(tabs);
        for (int i = 0; i < 18; i++) addSlot(gridSlot(i));
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, MARGIN + 8 + i % 9 * 18, 84 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, MARGIN + 8 + i * 18, 142));
    }

    // A shell spans at most 12 blocks. Three signed five-bit offsets fit a menu short.
    // Zero denotes the controller. The sign of the packed value indicates input or output.
    private static int location(SquareWellExciterEntity machine, LogisticsInterfaceEntity port) {
        var delta = port.getBlockPos().subtract(machine.getBlockPos());
        int offset = (delta.getX() & 31) << 10 | (delta.getY() & 31) << 5 | (delta.getZ() & 31);
        return port.output() ? -offset : offset;
    }

    public int tab(int index) { return tabs.get(index); }
    public int selection() { return tabs.get(MAX_INTERFACES); }
    public boolean standalone() { return selection() != 0 && tab(0) == 0; }
    private boolean output() { return selected != null ? selected.output() : selection() < 0; }
    private boolean canInsert() { return !output() || standalone(); }
    public boolean matchNbt() { return tabs.get(MAX_INTERFACES + 1) != 0; }
    public ItemStack mark(int slot) { return selection() == 0 ? ItemStack.EMPTY : getSlot(9 + slot).getItem(); }
    public int limit(int index) { return data.get(index); }
    public WellType type() { return WellType.values()[data.get(4)]; }
    public int progress() { return data.get(3); }

    private Slot gridSlot(int i) {
        // The client keeps one mirror of the 18 network slots, including the inactive half.
        Container target = selected == null ? storage : i < 9 ? selected : previews;
        int x = MARGIN + (selection() != 0 ? 62 : i < 9 ? 9 : 115) + i % 3 * 18;
        return new Slot(target, selected == null ? i : i % 9, x, 17 + (i % 9 / 3) * 18) {
            @Override public boolean isActive() { return selection() == 0 || i < 9; }
            @Override public boolean mayPickup(Player player) { return isActive(); }
            @Override public boolean mayPlace(ItemStack stack) {
                return i < 9 && canInsert() && stack.getItem() instanceof QuantumObjectItem;
            }
        };
    }

    private void layout() {
        for (int i = 0; i < 18; i++) {
            var slot = gridSlot(i);
            slot.index = i;
            slots.set(i, slot);
        }
    }

    @Override public void setData(int id, int value) {
        boolean main = selection() == 0;
        super.setData(id, value);
        if (main != (selection() == 0)) layout();
    }

    private void select(LogisticsInterfaceEntity port) {
        if (selected == port) return;
        selected = port;
        refresh();
        layout();
    }

    private void refresh() {
        if (storage instanceof SquareWellExciterEntity machine) {
            var ports = machine.ports();
            for (int i = 0; i < MAX_INTERFACES; i++) {
                tabs.set(i, i < ports.size() ? location(machine, ports.get(i)) : 0);
            }
            tabs.set(MAX_INTERFACES, selected == null ? 0 : location(machine, selected));
        } else if (storage instanceof LogisticsInterfaceEntity port) {
            // No controller tabs. Only the sign matters for this single inventory.
            tabs.set(MAX_INTERFACES, port.output() ? -1 : 1);
        } else return;
        tabs.set(MAX_INTERFACES + 1, selected != null && selected.matchNbt() ? 1 : 0);
        // Reuse the inactive output half for read-only previews, never the real interface inventory.
        if (selected != null) {
            for (int i = 0; i < 9; i++) {
                var mark = selected.mark(i);
                if (!ItemStack.matches(mark, previews.getItem(i))) previews.setItem(i, mark.copy());
            }
        }
    }

    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int action) {
        if (action < 0) return false;
        if (action >= SELECT) {
            if (!(storage instanceof SquareWellExciterEntity machine) || !getCarried().isEmpty()) return false;
            if (action == SELECT) {
                select(null);
                return true;
            }
            for (var port : machine.ports()) {
                if (Math.abs(location(machine, port)) == action - SELECT && !port.isRemoved()) {
                    select(port);
                    return true;
                }
            }
            return false;
        }
        if (!player.mayBuild() || selected == null || selected.isRemoved()) return false;
        if (storage instanceof SquareWellExciterEntity machine && !machine.ports().contains(selected)) return false;
        if (action == NBT) selected.setMatchNbt(!selected.matchNbt());
        else if (action >= MARK && action < MARK + 9) {
            int slot = action - MARK;
            selected.setMark(slot, selected.mark(slot).isEmpty() ? getCarried() : ItemStack.EMPTY);
        } else return false;
        refresh();
        return true;
    }

    public void setGhost(Player player, int expectedLocation, int slot, ItemStack item) {
        if (!player.mayBuild() || player.isSpectator() || !stillValid(player) || slot < 0 || slot >= 9) return;
        refresh();
        if (selected == null || selection() != expectedLocation || item.isEmpty()) return;
        selected.setMark(slot, item);
        broadcastChanges();
    }

    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (selection() != 0 && slot >= 9 && slot < 18) return;
        super.clicked(slot, button, type, player);
    }

    @Override public boolean stillValid(Player player) {
        if (!anchor.stillValid(player)) return false;
        if (storage instanceof LogisticsInterfaceEntity port) return !port.hasController();
        if (storage instanceof SquareWellExciterEntity machine) {
            if (machine.isRemoved() || selected != null && !machine.ports().contains(selected)) return false;
            if (anchor instanceof LogisticsInterfaceEntity port && !machine.ports().contains(port)) return false;
        }
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        var slot = slots.get(index);
        if (!slot.isActive() || !slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var copy = stack.copy();
        if (index < 18) {
            if (!moveItemStackTo(stack, 18, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!canInsert() || !moveItemStackTo(stack, 0, 9, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return copy;
    }
}
