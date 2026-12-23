package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(QuantumEngineering.MODID);

    public static final DeferredItem<BlockItem> PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.PIPE);
    public static final DeferredItem<PortItem> PORT =
            ITEMS.register("b36_port", () -> new PortItem(ModBlocks.PORT.get(), new Item.Properties()));
    public static final DeferredItem<WrenchItem> WRENCH =
            ITEMS.register("wrench", () -> new WrenchItem(new Item.Properties().stacksTo(1)));

    static {
        ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "block_36"), PIPE.getId());
        ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "block_36_port"), PORT.getId());
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
