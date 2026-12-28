package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.item.WrenchItem;
import com.moyumora.quantum_engineering.network.WrenchSwitch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = QuantumEngineering.MODID, value = Dist.CLIENT)
public final class WrenchInput {
    private static boolean switching, miningPress;

    private static boolean mining(Minecraft mc) {
        var stack = mc.player.getMainHandItem();
        return stack.is(ModItems.WRENCH.get()) && WrenchItem.mode(stack) == WrenchItem.Mode.BREAK
                && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && !WrenchItem.ownBlock(mc.level, hit.getBlockPos());
    }

    public static boolean holdToMine(Minecraft mc) {
        return mc.options.keyUse.isDown() && mc.player != null && !switching && !Screen.hasAltDown() && mc.screen == null
                && mc.mouseHandler.isMouseGrabbed() && !mc.player.isHandsBusy() && mining(mc);
    }

    @SubscribeEvent public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem()) {
            handleUse(event, Screen.hasAltDown());
        } else if (event.isAttack()) {
            var mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.getMainHandItem().is(ModItems.WRENCH.get())
                    && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK && !holdToMine(mc)) {
                event.setCanceled(true);
                event.setSwingHand(false);
            }
        }
    }

    static void handleUse(InputEvent.InteractionKeyMappingTriggered event, boolean alt) {
        var player = Minecraft.getInstance().player;
        if (player == null || !player.getItemInHand(event.getHand()).is(ModItems.WRENCH.get())) return;
        if (!switching && !alt) {
            var mc = Minecraft.getInstance();
            // Finishing a slow dig must not instantly dismantle the machine behind it.
            if (miningPress || event.getHand() == InteractionHand.MAIN_HAND && mining(mc)) {
                miningPress = true;
                event.setCanceled(true);
                event.setSwingHand(false);
            }
            return;
        }
        // Consume the entire press before vanilla can open a menu or act in the new mode.
        event.setCanceled(true);
        event.setSwingHand(false);
        if (!switching) PacketDistributor.sendToServer(new WrenchSwitch(event.getHand()));
        switching = true;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Minecraft.getInstance().options.keyUse.isDown()) {
            switching = false;
            miningPress = false;
        }
    }
}
