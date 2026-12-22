package com.moyumora.quantum_engineering.network;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.state.BlockState;
import java.util.UUID;

public record Branch(UUID id, BlockState original, Fraction probability) {
    public Branch withProbability(Fraction weight) {
        return new Branch(id, original, weight);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Group", id);
        tag.put("Original", NbtUtils.writeBlockState(original));
        tag.putString("Probability", probability.toString());
        return tag;
    }

    public static Branch read(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.hasUUID("Group")) return null;
        var state = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("Original"));
        try {
            var weight = Fraction.parse(tag.getString("Probability"));
            if (state.isAir() || state.hasBlockEntity() || weight.equals(Fraction.ZERO)) return null;
            return new Branch(tag.getUUID("Group"), state, weight);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }
}
