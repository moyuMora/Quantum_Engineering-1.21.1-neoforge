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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.math.BigDecimal;
import java.math.MathContext;

public record ProbabilityRecipe(Block block, Fraction left, Fraction right, ItemStack result, Item refund, boolean requireLit)
        implements Recipe<ProbabilityRecipe.Input> {
    public ProbabilityRecipe {
        if (requireLit && !block.defaultBlockState().hasProperty(BlockStateProperties.LIT)) {
            throw new IllegalArgumentException("require_lit needs a block with a lit property");
        }
        if (!(left.equals(Fraction.ZERO) && right.equals(Fraction.ZERO)) && (left.equals(Fraction.ZERO)
                || right.equals(Fraction.ZERO) || !left.add(right).equals(Fraction.ONE))) {
            throw new IllegalArgumentException("Recipe probabilities must be positive and sum to one");
        }
    }

    public boolean variable() { return left.equals(Fraction.ZERO); }

    public static double refundChance(Fraction weight) {
        var smaller = weight.numerator().min(weight.denominator().subtract(weight.numerator()));
        double p = new BigDecimal(smaller).divide(new BigDecimal(weight.denominator()),
                MathContext.DECIMAL64).doubleValue();
        return 1 - Math.sqrt(4 * p * (1 - p));
    }

    public record Input(BlockState state, Fraction left, Fraction right) implements RecipeInput {
        @Override public int size() { return 2; }
        @Override public ItemStack getItem(int slot) {
            if (slot < 0 || slot >= size()) throw new IndexOutOfBoundsException(slot);
            return new ItemStack(state.getBlock());
        }
    }

    @Override
    public boolean matches(Input input, Level level) {
        if (!input.state().is(block) || requireLit && !input.state().getValue(BlockStateProperties.LIT)) return false;
        if (variable()) return !input.left().equals(Fraction.ZERO) && !input.right().equals(Fraction.ZERO)
                && input.left().add(input.right()).equals(Fraction.ONE);
        return left.equals(input.left()) && right.equals(input.right())
                || left.equals(input.right()) && right.equals(input.left());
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
        private static Codec<Fraction> weight(String variable) {
            return Codec.STRING.xmap(s -> {
                if (s.equals(variable)) return Fraction.ZERO;
                var weight = Fraction.parse(s);
                if (weight.equals(Fraction.ZERO)) throw new IllegalArgumentException("Zero probability");
                return weight;
            }, f -> f.equals(Fraction.ZERO) ? variable : f.toString());
        }
        private static final MapCodec<ProbabilityRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(ProbabilityRecipe::block),
                weight("p").fieldOf("left").forGetter(ProbabilityRecipe::left),
                weight("1-p").fieldOf("right").forGetter(ProbabilityRecipe::right),
                ItemStack.CODEC.fieldOf("result").forGetter(ProbabilityRecipe::result),
                BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("refund", Items.AIR).forGetter(ProbabilityRecipe::refund),
                Codec.BOOL.optionalFieldOf("require_lit", false).forGetter(ProbabilityRecipe::requireLit)
        ).apply(i, ProbabilityRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ProbabilityRecipe> STREAM =
                ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());
        @Override public MapCodec<ProbabilityRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, ProbabilityRecipe> streamCodec() { return STREAM; }
    }
}
