package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.well.WellType;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(QuantumEngineering.MODID);

    // The creative tab follows registration order.
    public static final DeferredItem<WrenchItem> WRENCH =
            ITEMS.registerItem("wrench", WrenchItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<SilencingTapeItem> SILENCING_TAPE =
            ITEMS.registerItem("silencing_tape", SilencingTapeItem::new, new Item.Properties().durability(128));
    public static final DeferredItem<QuantumCalculatorItem> QUANTUM_CALCULATOR =
            ITEMS.registerItem("quantum_calculator", QuantumCalculatorItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.PIPE);
    public static final DeferredItem<PortItem> PORT =
            ITEMS.registerItem(ModBlocks.PORT.getId().getPath(), props -> new PortItem(ModBlocks.PORT.get(), props));
    public static final DeferredItem<BlockItem> PARADOX_TNT = ITEMS.registerSimpleBlockItem(ModBlocks.PARADOX_TNT);
    public static final DeferredItem<BlockItem> FRAME = ITEMS.registerItem(ModBlocks.FRAME.getId().getPath(),
            props -> new BlockItem(ModBlocks.FRAME.get(), props.fireResistant()) {
                @Override public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
                    return !source.is(DamageTypeTags.IS_EXPLOSION);
                }
            });
    public static final DeferredItem<Item> TRANSITION_CORE = ITEMS.registerSimpleItem("transition_core");
    public static final DeferredItem<BlockItem> CRYOGENIC_METAL_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.CRYOGENIC_METAL_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_CRYOGENIC_METAL_ORE = ITEMS.registerSimpleBlockItem(ModBlocks.DEEPSLATE_CRYOGENIC_METAL_ORE);
    public static final DeferredItem<Item> RAW_CRYOGENIC_METAL = ITEMS.registerSimpleItem("raw_cryogenic_metal");
    public static final DeferredItem<Item> CRYOGENIC_METAL_INGOT = ITEMS.registerSimpleItem("cryogenic_metal_ingot");
    public static final DeferredItem<BlockItem> CRYOGENIC_METAL_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.CRYOGENIC_METAL_BLOCK);
    public static final DeferredItem<BlockItem> PROBABILITY = ITEMS.registerSimpleBlockItem(ModBlocks.PROBABILITY);
    public static final DeferredItem<BlockItem> TRANSFER = ITEMS.registerSimpleBlockItem(ModBlocks.TRANSFER);
    public static final DeferredItem<BlockItem> ACCELERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.ACCELERATOR);
    public static final DeferredItem<BlockItem> BLOCK_PLACER = ITEMS.registerSimpleBlockItem(ModBlocks.BLOCK_PLACER);
    public static final DeferredItem<BlockItem> HARVEST = ITEMS.registerSimpleBlockItem(ModBlocks.HARVEST);
    public static final DeferredItem<BlockItem> REMOTE_REPEATER = ITEMS.registerSimpleBlockItem(ModBlocks.REMOTE_REPEATER);
    public static final DeferredItem<BlockItem> PULSE_GENERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.PULSE_GENERATOR);
    public static final DeferredItem<BlockItem> ROLLER = ITEMS.registerSimpleBlockItem(ModBlocks.ROLLER);
    public static final DeferredItem<BlockItem> STEPPER_MOTOR = ITEMS.registerSimpleBlockItem(ModBlocks.STEPPER_MOTOR);
    public static final DeferredItem<BlockItem> INTERFACE = ITEMS.registerSimpleBlockItem(ModBlocks.INTERFACE);
    public static final DeferredItem<BlockItem> EXCITER = ITEMS.registerSimpleBlockItem(ModBlocks.EXCITER);
    public static final DeferredItem<BlockItem> HARMONIC_EXCITER = ITEMS.registerSimpleBlockItem(ModBlocks.HARMONIC_EXCITER);
    public static final DeferredItem<BlockItem> ATOMIC_EXCITER = ITEMS.registerSimpleBlockItem(ModBlocks.ATOMIC_EXCITER);
    public static final DeferredItem<BlockItem> WELL_1D = ITEMS.registerSimpleBlockItem(ModBlocks.WELL_1D);
    public static final DeferredItem<BlockItem> WELL_2D = ITEMS.registerSimpleBlockItem(ModBlocks.WELL_2D);
    public static final DeferredItem<BlockItem> WELL_3D = ITEMS.registerSimpleBlockItem(ModBlocks.WELL_3D);

    public static BlockItem exciter(WellType type) {
        return switch (type) {
            case SQUARE -> EXCITER.get();
            case HARMONIC -> HARMONIC_EXCITER.get();
            case ATOMIC -> ATOMIC_EXCITER.get();
        };
    }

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
