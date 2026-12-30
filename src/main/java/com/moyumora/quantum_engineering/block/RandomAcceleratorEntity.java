package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.item.QuantumObjectItem;
import com.moyumora.quantum_engineering.menu.AcceleratorMenu;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.registry.ModParticles;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.Deque;

public final class RandomAcceleratorEntity extends ProcessingEntity {
    public static final int CAPACITY = 3;
    private final Deque<Integer> charges = new ArrayDeque<>(CAPACITY);
    private int activeLevel;

    public RandomAcceleratorEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ACCELERATOR.get(), pos, state, 9);
    }

    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new AcceleratorMenu(id, inventory, this);
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        return QuantumObjectItem.levels(stack).dimensions() > 0;
    }

    public static BlockPos target(BlockState state, BlockPos pos) {
        // Viewed from the front, the player's right is the machine's local left.
        return pos.relative(AdjustableBlock.right(state).getOpposite());
    }

    public static int ticks(int n) {
        return (400 * 99 - 380 * (n - 1)) / 99;
    }

    @Override protected BlockState displayState(BlockState state) {
        return state.setValue(RandomAcceleratorBlock.CHARGE, charge());
    }

    public int activeLevel() { return activeLevel; }
    public int charge() { return charges.size(); }
    @Override public int duration() { return activeLevel == 0 ? 0 : ticks(activeLevel); }

    private void refill() {
        int before = charge();
        for (var stack : getItems()) {
            if (charge() == CAPACITY) break;
            var levels = QuantumObjectItem.levels(stack);
            int count = levels.dimensions();
            if (count == 0) continue;
            while (!stack.isEmpty() && charge() + count <= CAPACITY) {
                charges.addLast(levels.x());
                if (levels.y() > 0) charges.addLast(levels.y());
                if (levels.z() > 0) charges.addLast(levels.z());
                stack.shrink(1);
            }
        }
        if (charge() != before) setChanged();
        inventoryChanged = false;
    }

    @Override protected boolean process(ServerLevel server) {
        if (inventoryChanged) refill();
        if (activeLevel == 0 && charges.isEmpty()) return false;
        var pos = target(getBlockState(), worldPosition);
        if (!server.hasChunkAt(pos)) return false;
        var state = server.getBlockState(pos);
        if (!state.isRandomlyTicking()) return false;
        if (activeLevel == 0) {
            activeLevel = charges.removeFirst();
            refill();
        }
        if (++progress < duration()) return true;
        progress = 0;
        activeLevel = 0;
        state.randomTick(server, pos, server.random);
        ModSounds.machine(server, worldPosition, ModSounds.ACCELERATOR.get(), 0.42F, 1F);
        server.sendParticles(ModParticles.ACCELERATION.get(), pos.getX() + 0.5, pos.getY() + 0.6,
                pos.getZ() + 0.5, 12, 0.34, 0.36, 0.34, 0.025);
        return true;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("ActiveLevel", activeLevel);
        tag.putIntArray("Charges", charges.stream().mapToInt(Integer::intValue).toArray());
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        charges.clear();
        for (int n : tag.getIntArray("Charges")) {
            if (n >= 1 && n <= 100 && charge() < CAPACITY) charges.addLast(n);
        }
        activeLevel = tag.getInt("ActiveLevel");
        if (activeLevel < 1 || activeLevel > 100 || progress >= duration()) {
            activeLevel = 0;
            progress = 0;
        }
    }
}
