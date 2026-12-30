package com.moyumora.quantum_engineering.menu;

import com.moyumora.quantum_engineering.block.RandomAcceleratorEntity;
import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.registry.ModMachines;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class AcceleratorMenu extends DispenserMenu {
    private final RandomAcceleratorEntity machine;
    private final ContainerData data = new SimpleContainerData(3);

    public AcceleratorMenu(int id, Inventory inventory) { this(id, inventory, new SimpleContainer(9)); }

    public AcceleratorMenu(int id, Inventory inventory, Container storage) {
        super(id, inventory, storage);
        machine = storage instanceof RandomAcceleratorEntity accelerator ? accelerator : null;
        sync();
        addDataSlots(data);
    }

    @Override public MenuType<?> getType() { return ModMachines.ACCELERATOR.get(); }

    @Override protected Slot addSlot(Slot slot) {
        if (slots.size() >= 9) return super.addSlot(slot);
        return super.addSlot(new Slot(slot.container, slot.getContainerSlot(), 8 + slots.size() % 3 * 18, slot.y) {
            @Override public boolean mayPlace(ItemStack stack) {
                return QuantumObjectItem.levels(stack).dimensions() > 0;
            }
        });
    }

    private void sync() {
        if (machine == null) return;
        data.set(0, machine.charge());
        data.set(1, machine.progress());
        data.set(2, machine.duration());
    }

    @Override public void broadcastChanges() {
        sync();
        super.broadcastChanges();
    }

    public int charge() { return data.get(0); }
    public int progress() { return data.get(1); }
    public int duration() { return data.get(2); }
}
