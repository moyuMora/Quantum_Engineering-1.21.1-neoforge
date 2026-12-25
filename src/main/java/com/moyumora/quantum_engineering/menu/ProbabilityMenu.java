package com.moyumora.quantum_engineering.menu;

import com.moyumora.quantum_engineering.registry.ModMachines;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.MenuType;

/** Reuse vanilla 3x3 slot positions, shift-click handling and validity checks. */
public final class ProbabilityMenu extends DispenserMenu {
    public ProbabilityMenu(int id, Inventory inventory) { super(id, inventory); }
    public ProbabilityMenu(int id, Inventory inventory, Container storage) { super(id, inventory, storage); }
    @Override public MenuType<?> getType() { return ModMachines.MENU.get(); }
}
