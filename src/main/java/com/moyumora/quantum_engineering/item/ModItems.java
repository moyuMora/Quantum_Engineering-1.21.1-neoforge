package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.well.WellType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(QuantumEngineering.MODID);

    // The creative tab follows registration order.
    public static final DeferredItem<WrenchItem> WRENCH =
            ITEMS.registerItem("wrench", WrenchItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.PIPE);
    public static final DeferredItem<PortItem> PORT =
            ITEMS.registerItem(ModBlocks.PORT.getId().getPath(), props -> new PortItem(ModBlocks.PORT.get(), props));
    public static final DeferredItem<BlockItem> DETECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.DETECTOR);
    public static final DeferredItem<BlockItem> FRAME = ITEMS.registerSimpleBlockItem(ModBlocks.FRAME);
    public static final DeferredItem<BlockItem> PROBABILITY = ITEMS.registerSimpleBlockItem(ModBlocks.PROBABILITY);
    public static final DeferredItem<BlockItem> TRANSFER = ITEMS.registerSimpleBlockItem(ModBlocks.TRANSFER);
    public static final DeferredItem<BlockItem> REMOTE_REPEATER = ITEMS.registerSimpleBlockItem(ModBlocks.REMOTE_REPEATER);
    public static final DeferredItem<BlockItem> PULSE_GENERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.PULSE_GENERATOR);
    public static final DeferredItem<BlockItem> ROLLER = ITEMS.registerSimpleBlockItem(ModBlocks.ROLLER);
    public static final DeferredItem<BlockItem> STEPPER_MOTOR = ITEMS.registerSimpleBlockItem(ModBlocks.STEPPER_MOTOR);
    public static final DeferredItem<BlockItem> INTERFACE = ITEMS.registerSimpleBlockItem(ModBlocks.INTERFACE);
    public static final DeferredItem<BlockItem> EXCITER = ITEMS.registerSimpleBlockItem(ModBlocks.EXCITER);
    public static final DeferredItem<QuantumObjectItem> QUANTUM_OBJECT = ITEMS.registerItem("quantum_object", p -> new QuantumObjectItem(p, null));
    public static final DeferredItem<QuantumObjectItem> EXCITED = excited("excited_quantum_object", WellType.SQUARE);
    public static final DeferredItem<QuantumObjectItem> HARMONIC_EXCITED = excited("harmonic_excited_quantum_object", WellType.HARMONIC);
    public static final DeferredItem<QuantumObjectItem> ATOMIC_EXCITED = excited("atomic_excited_quantum_object", WellType.ATOMIC);
    public static final DeferredItem<BlockItem> POTENTIAL_BARRIER_WALL = ITEMS.registerSimpleBlockItem(ModBlocks.POTENTIAL_BARRIER_WALL);
    public static final DeferredItem<BlockItem> BARRIER_GLASS = ITEMS.registerSimpleBlockItem(ModBlocks.BARRIER_GLASS);

    private static DeferredItem<QuantumObjectItem> excited(String id, WellType type) {
        return ITEMS.registerItem(id, p -> new QuantumObjectItem(p, type));
    }

    static {
        ModBlocks.COLORED_GLASS.values().forEach(ITEMS::registerSimpleBlockItem);
    }
}
