package com.moyumora.quantum_engineering.menu;

import com.moyumora.quantum_engineering.block.ProbabilityTransferEntity;
import com.moyumora.quantum_engineering.registry.ModMachines;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class TransferMenu extends DispenserMenu {
    private final ProbabilityTransferEntity machine;
    private final ContainerData data = new SimpleContainerData(2);

    public TransferMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(9));
    }

    public TransferMenu(int id, Inventory inventory, Container storage) {
        super(id, inventory, storage);
        machine = storage instanceof ProbabilityTransferEntity transfer ? transfer : null;
        sync();
        addDataSlots(data);
    }

    @Override public MenuType<?> getType() { return ModMachines.TRANSFER.get(); }

    @Override protected Slot addSlot(Slot slot) {
        if (slots.size() >= 9) return super.addSlot(slot);
        return super.addSlot(new Slot(slot.container, slot.getContainerSlot(), slot.x, slot.y) {
            @Override public boolean mayPlace(ItemStack stack) {
                return ProbabilityTransferEntity.dimensions(stack) > 0;
            }
        });
    }

    public boolean enabled() { return data.get(0) != 0; }
    public int charge() { return data.get(1); }

    private void sync() {
        if (machine == null) return;
        data.set(0, machine.enabled() ? 1 : 0);
        data.set(1, machine.charge());
    }

    @Override public void broadcastChanges() {
        sync();
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (button != 0 || machine == null || !stillValid(player) || player.isSpectator() || !player.mayBuild()) return false;
        machine.toggle();
        broadcastChanges();
        return true;
    }
}
