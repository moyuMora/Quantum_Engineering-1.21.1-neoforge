package com.moyumora.quantum_engineering;

import com.moyumora.quantum_engineering.client.BarrierGlassModel;
import com.moyumora.quantum_engineering.client.ProbabilityScreen;
import com.moyumora.quantum_engineering.client.SquareWellScreen;
import com.moyumora.quantum_engineering.client.SquareWellRenderer;
import com.moyumora.quantum_engineering.client.QuantumRenderer;
import com.moyumora.quantum_engineering.client.RollerRenderer;
import com.moyumora.quantum_engineering.client.WrenchRenderer;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.registry.ModMachines;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = QuantumEngineering.MODID, dist = Dist.CLIENT)
public final class QuantumEngineeringClient {
    public QuantumEngineeringClient(IEventBus bus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        bus.addListener(BarrierGlassModel::register);
        bus.addListener((RegisterMenuScreensEvent event) -> {
            event.register(ModMachines.MENU.get(), ProbabilityScreen::new);
            event.register(ModMachines.EXCITER.get(), SquareWellScreen::new);
        });
        bus.addListener((ModelEvent.RegisterAdditional event) -> event.register(RollerRenderer.DRUM));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerBlockEntityRenderer(ModBlockEntities.QUANTUM.get(), QuantumRenderer::new);
            event.registerBlockEntityRenderer(ModBlockEntities.EXCITER.get(), context -> new SquareWellRenderer());
            event.registerBlockEntityRenderer(ModBlockEntities.ROLLER.get(), context -> new RollerRenderer());
        });
        bus.addListener(QuantumEngineeringClient::registerItemRenderers);
    }

    private static void registerItemRenderers(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private WrenchRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new WrenchRenderer();
                return renderer;
            }
        }, ModItems.WRENCH.get());
    }
}
