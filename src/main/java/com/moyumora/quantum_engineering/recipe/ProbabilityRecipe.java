package com.moyumora.quantum_engineering.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.registry.ModMachines;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public record ProbabilityRecipe(Block block, Fraction left, Fraction right, ItemStack result)
        implements Recipe<ProbabilityRecipe.Input> {
    public ProbabilityRecipe {
        if (left.equals(Fraction.ZERO) || right.equals(Fraction.ZERO) || !left.add(right).equals(Fraction.ONE)) {
            throw new IllegalArgumentException("Recipe probabilities must be positive and sum to one");
        }
    }

    public record Input(Block block, Fraction left, Fraction right) implements RecipeInput {
        @Override public int size() { return 2; }
        @Override public ItemStack getItem(int slot) {
            if (slot < 0 || slot >= size()) throw new IndexOutOfBoundsException(slot);
            return new ItemStack(block);
        }
    }

    @Override
    public boolean matches(Input input, Level level) {
        return block == input.block() && (left.equals(input.left()) && right.equals(input.right())
                || left.equals(input.right()) && right.equals(input.left()));
    }

    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) { return result.copy(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return width >= 2 && height >= 1; }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return result; }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeType<?> getType() { return ModMachines.TYPE.get(); }
    @Override public RecipeSerializer<?> getSerializer() { return ModMachines.SERIALIZER.get(); }
    @Override public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, Ingredient.of(block), Ingredient.of(block));
    }

    public static final class Serializer implements RecipeSerializer<ProbabilityRecipe> {
        private static final Codec<Fraction> WEIGHT = Codec.STRING.xmap(Fraction::parse, Fraction::toString);
        private static final MapCodec<ProbabilityRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(ProbabilityRecipe::block),
                WEIGHT.fieldOf("left").forGetter(ProbabilityRecipe::left),
                WEIGHT.fieldOf("right").forGetter(ProbabilityRecipe::right),
                ItemStack.CODEC.fieldOf("result").forGetter(ProbabilityRecipe::result)
        ).apply(i, ProbabilityRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ProbabilityRecipe> STREAM =
                ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());
        @Override public MapCodec<ProbabilityRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, ProbabilityRecipe> streamCodec() { return STREAM; }
    }
}
