package com.moyumora.quantum_engineering.menu;

import com.moyumora.quantum_engineering.block.HarvestEnchanterEntity;
import com.moyumora.quantum_engineering.registry.ModMachines;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class HarvestMenu extends AbstractContainerMenu {
    private final Container storage;
    private final IdMap<Holder<Enchantment>> enchantments;
    private final DataSlot selection = DataSlot.standalone();
    private final DataSlot progress = DataSlot.standalone();

    public HarvestMenu(int id, Inventory inventory) { this(id, inventory, new SimpleContainer(3)); }

    public HarvestMenu(int id, Inventory inventory, Container storage) {
        super(ModMachines.HARVEST.get(), id);
        this.storage = storage;
        this.enchantments = inventory.player.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT).asHolderIdMap();
        for (int i = 0; i < 3; i++) {
            addSlot(new Slot(storage, i, 44 + 36 * i, i == 1 ? 18 : 43) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return HarvestEnchanterEntity.accepts(getContainerSlot(), stack);
                }
            });
        }
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, 8 + i % 9 * 18, 84 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 8 + i * 18, 142));
        sync();
        addDataSlot(progress);
        addDataSlot(selection);
    }

    private void sync() {
        if (!(storage instanceof HarvestEnchanterEntity machine)) return;
        progress.set(machine.progress());
        selection.set(machine.selected() == null ? 0 : buttonId(machine.selected()) + 1);
    }

    public int buttonId(Holder<Enchantment> enchantment) { return enchantments.getId(enchantment); }
    public boolean selected(Holder<Enchantment> enchantment) { return selection.get() == buttonId(enchantment) + 1; }
    public int targetLevel() { return HarvestEnchanterEntity.targetLevel(getSlot(1).getItem()); }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (!(storage instanceof HarvestEnchanterEntity machine) || !stillValid(player)
                || !player.mayBuild() || player.isSpectator() || id < 0 || id >= enchantments.size()) return false;
        if (!machine.select(enchantments.byId(id))) return false;
        broadcastChanges();
        return true;
    }

    @Override public void broadcastChanges() {
        sync();
        super.broadcastChanges();
    }

    public int progress() { return progress.get(); }

    @Override public boolean stillValid(Player player) { return storage.stillValid(player); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        var slot = getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var before = stack.copy();
        if (index < 3 ? !moveItemStackTo(stack, 3, slots.size(), true)
                : !moveItemStackTo(stack, 0, 2, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }
}
