package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.menu.HarvestMenu;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.state.BlockState;

public final class HarvestEnchanterEntity extends ProcessingEntity {
    public static final int TIME = 200;
    private Holder<Enchantment> selected;
    private ItemStack selectedTool = ItemStack.EMPTY;
    private ItemStack result = ItemStack.EMPTY;

    public HarvestEnchanterEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HARVEST.get(), pos, state, 3);
    }

    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new HarvestMenu(id, inventory, this);
    }

    @Override public int duration() { return TIME; }

    public static boolean accepts(int slot, ItemStack stack) {
        return switch (slot) {
            case 0 -> stack.has(DataComponents.MAX_DAMAGE);
            case 1 -> QuantumObjectItem.levels(stack).dimensions() > 0;
            default -> false;
        };
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return accepts(slot, stack); }

    public static int targetLevel(ItemStack fuel) {
        var levels = QuantumObjectItem.levels(fuel);
        int n = Math.max(levels.x(), Math.max(levels.y(), levels.z()));
        return n == 0 ? 0 : Math.min(10, 1 + n / 5);
    }

    public static boolean canUpgrade(ItemStack tool, Holder<Enchantment> enchantment, int target) {
        if (enchantment == null || enchantment.value().getMaxLevel() <= 1) return false;
        int existing = tool.getEnchantments().getLevel(enchantment);
        return accepts(0, tool) && existing > 0 && existing < target;
    }

    public Holder<Enchantment> selected() { return selected; }

    public boolean select(Holder<Enchantment> enchantment) {
        if (selected == enchantment || !getItem(2).isEmpty()
                || !canUpgrade(getItem(0), enchantment, targetLevel(getItem(1)))) return false;
        selected = enchantment;
        selectedTool = getItem(0).copy();
        result = ItemStack.EMPTY;
        progress = 0;
        setChanged();
        return true;
    }

    @Override public void setChanged() {
        if (selected != null && !ItemStack.matches(selectedTool, getItem(0))) {
            selected = null;
            selectedTool = ItemStack.EMPTY;
            result = ItemStack.EMPTY;
            progress = 0;
        }
        super.setChanged();
    }

    private ItemStack plan() {
        if (selected == null || !getItem(2).isEmpty()) return ItemStack.EMPTY;
        var tool = getItem(0);
        int rank = targetLevel(getItem(1));
        if (!ItemStack.matches(tool, selectedTool) || !canUpgrade(tool, selected, rank)) return ItemStack.EMPTY;
        var output = tool.copyWithCount(1);
        EnchantmentHelper.updateEnchantments(output, enchantments -> enchantments.set(selected, rank));
        return output;
    }

    @Override protected boolean process(ServerLevel server) {
        if (inventoryChanged) {
            var next = plan();
            if (next.isEmpty() || !result.isEmpty() && !ItemStack.matches(result, next)) progress = 0;
            result = next;
            inventoryChanged = false;
        }
        if (result.isEmpty()) return false;
        if (++progress < TIME) return true;
        // Revalidate before committing. Interrupted jobs never reserve or consume either input.
        var output = plan();
        progress = 0;
        if (ItemStack.matches(result, output)) {
            getItem(0).shrink(1);
            getItem(1).shrink(1);
            getItems().set(2, output);
        }
        result = ItemStack.EMPTY;
        setChanged();
        return true;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (selected != null) tag.putString("SelectedEnchantment", selected.getRegisteredName());
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        String name = tag.getString("SelectedEnchantment");
        selected = getItem(0).getEnchantments().keySet().stream()
                .filter(e -> e.getRegisteredName().equals(name)).findFirst().orElse(null);
        selectedTool = selected == null ? ItemStack.EMPTY : getItem(0).copy();
        result = ItemStack.EMPTY;
        if (selected == null || progress >= TIME) progress = 0;
    }
}
