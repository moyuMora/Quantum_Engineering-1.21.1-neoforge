package com.moyumora.quantum_engineering.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.well.WellLevels;
import com.moyumora.quantum_engineering.well.WellType;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class ModComponents {
    public static final DeferredRegister.DataComponents TYPES =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, QuantumEngineering.MODID);
    public static final Supplier<DataComponentType<Fraction>> PROBABILITY = TYPES.registerComponentType("probability",
            builder -> builder.persistent(Codec.STRING.comapFlatMap(ModComponents::probability, Fraction::toString)));
    private static final Map<WellType, Supplier<DataComponentType<WellLevels>>> BY_TYPE =
            new EnumMap<>(WellType.class);

    static {
        for (var type : WellType.values()) {
            BY_TYPE.put(type, TYPES.registerComponentType(type.id + "_levels", builder -> builder.persistent(type.codec())));
        }
    }

    public static DataComponentType<WellLevels> levels(WellType type) {
        return BY_TYPE.get(type).get();
    }

    private static DataResult<Fraction> probability(String text) {
        try {
            Fraction p = Fraction.parse(text);
            if (p.numerator().signum() > 0 && p.numerator().shiftLeft(1).compareTo(p.denominator()) <= 0) {
                return DataResult.success(p);
            }
        } catch (IllegalArgumentException ignored) {
            // Report malformed command or save data through the codec.
        }
        return DataResult.error(() -> "Expected a fraction in (0, 1/2]");
    }

    public static void defaults(ModifyDefaultComponentsEvent event) {
        event.modify(ModItems.QUANTUM_OBJECT.get(), patch -> patch.set(PROBABILITY.get(), Fraction.ONE.divide(2)));
        for (var item : List.of(ModItems.EXCITED, ModItems.HARMONIC_EXCITED, ModItems.ATOMIC_EXCITED)) {
            event.modify(item.get(), patch -> patch.set(levels(item.get().type()), new WellLevels(5, 0, 0)));
        }
    }
}
