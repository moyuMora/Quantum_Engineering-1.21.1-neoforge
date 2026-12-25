package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.registry.ModBlocks;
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
    public static final DeferredItem<Item> FRAME = ITEMS.registerSimpleItem("b36_frame");
    public static final DeferredItem<BlockItem> PROBABILITY = ITEMS.registerSimpleBlockItem(ModBlocks.PROBABILITY);
    public static final DeferredItem<Item> QUANTUM_OBJECT = ITEMS.registerSimpleItem("quantum_object");
    public static final DeferredItem<BlockItem> BARRIER_FRAME = ITEMS.registerSimpleBlockItem(ModBlocks.BARRIER_FRAME);
    public static final DeferredItem<BlockItem> BARRIER_GLASS = ITEMS.registerSimpleBlockItem(ModBlocks.BARRIER_GLASS);

    static {
        ModBlocks.COLORED_GLASS.values().forEach(ITEMS::registerSimpleBlockItem);
    }
}
