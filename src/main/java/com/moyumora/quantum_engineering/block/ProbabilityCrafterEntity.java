package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.menu.ProbabilityMenu;
import com.moyumora.quantum_engineering.network.Branch;
import com.moyumora.quantum_engineering.network.QuantumData;
import com.moyumora.quantum_engineering.recipe.ProbabilityRecipe;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.registry.ModMachines;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ProbabilityCrafterEntity extends BaseContainerBlockEntity {
    private record Pending(BlockPos pos, UUID group, long due) {}
    private final List<Pending> pending = new ArrayList<>();
    private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);

    public ProbabilityCrafterEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PROBABILITY.get(), pos, state);
    }

    @Override protected Component getDefaultName() { return getBlockState().getBlock().getName(); }
    @Override public int getContainerSize() { return 9; }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> value) { items = value; }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new ProbabilityMenu(id, inventory, this);
    }

    private static Branch branch(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof QuantumBlockEntity entity ? entity.branch() : null;
    }

    void activate(ServerLevel level) {
        BlockPos left = ProbabilityCrafterBlock.input(getBlockState(), worldPosition, true);
        BlockPos right = ProbabilityCrafterBlock.input(getBlockState(), worldPosition, false);
        Branch a = branch(level, left), b = branch(level, right);
        if (a != null && b != null && craft(level, left, right, a, b)) return;

        // The left collapse may already have resolved the right. Do not observe a replacement.
        QuantumData.observeInPlace(level, left);
        if (b != null && b.equals(branch(level, right))) {
            pending.add(new Pending(right, b.id(), level.getGameTime() + 2));
            level.scheduleTick(worldPosition, getBlockState().getBlock(), 2);
            setChanged();
        }
    }

    private boolean craft(ServerLevel level, BlockPos left, BlockPos right, Branch a, Branch b) {
        var input = new ProbabilityRecipe.Input(a.original(), a.probability(), b.probability());
        var recipe = level.getRecipeManager().getRecipeFor(ModMachines.TYPE.get(), input, level);
        boolean equal = input.left().equals(input.right());
        // Observe normally if an equal pair cannot be returned in item form.
        if (recipe.isEmpty() && equal && input.state().getBlock().asItem() == Items.AIR) return false;
        if (!QuantumData.get(level).consumePair(level, left, right, a, b)) return false;

        var result = recipe.map(r -> r.value().assemble(input, level.registryAccess()))
                .orElseGet(() -> equal ? input.getItem(0) : QuantumObjectItem.fromPair(input.left(), input.right()));
        store(level, left, right, result);
        var refund = recipe.map(r -> r.value().refund()).orElse(Items.AIR);
        if (refund != Items.AIR && level.random.nextDouble() < ProbabilityRecipe.refundChance(input.left())) {
            store(level, left, right, new ItemStack(refund));
        }
        ModSounds.machine(level, worldPosition, ModSounds.CRAFTER_CRAFT.get(), 0.65F, 1F);
        return true;
    }

    private void store(ServerLevel level, BlockPos left, BlockPos right, ItemStack result) {
        var remainder = HopperBlockEntity.addItem(null, this, result, null);
        if (remainder.isEmpty()) return;
        var center = (level.random.nextBoolean() ? left : right).getCenter();
        var drop = new ItemEntity(level, center.x, center.y, center.z, remainder, 0, 0, 0);
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
    }

    void finishObservations(ServerLevel level) {
        long now = level.getGameTime();
        while (!pending.isEmpty() && pending.getFirst().due <= now) {
            var next = pending.removeFirst();
            setChanged();
            Branch current = branch(level, next.pos);
            if (current != null && next.group.equals(current.id())) QuantumData.observeInPlace(level, next.pos);
        }
        if (!pending.isEmpty()) {
            level.scheduleTick(worldPosition, getBlockState().getBlock(), (int) (pending.getFirst().due - now));
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        ListTag list = new ListTag();
        for (var entry : pending) {
            CompoundTag row = new CompoundTag();
            row.putLong("Pos", entry.pos.asLong());
            row.putUUID("Group", entry.group);
            row.putLong("Due", entry.due);
            list.add(row);
        }
        if (!list.isEmpty()) tag.put("Pending", list);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        pending.clear();
        for (Tag element : tag.getList("Pending", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag) element;
            BlockPos pos = BlockPos.of(row.getLong("Pos"));
            if (row.hasUUID("Group") && pos.distManhattan(worldPosition) == 1) {
                pending.add(new Pending(pos, row.getUUID("Group"), row.getLong("Due")));
            }
        }
    }
}
