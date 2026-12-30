package com.moyumora.quantum_engineering.network;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.menu.SquareWellMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** JEI drags never put an item on the server's cursor. Only the filter receives a copy. */
@EventBusSubscriber(modid = QuantumEngineering.MODID)
public record InterfaceMark(int menuId, int location, int slot, ItemStack item) implements CustomPacketPayload {
    private static final Type<InterfaceMark> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "interface_mark"));
    private static final StreamCodec<RegistryFriendlyByteBuf, InterfaceMark> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, InterfaceMark::menuId, ByteBufCodecs.VAR_INT, InterfaceMark::location,
            ByteBufCodecs.VAR_INT, InterfaceMark::slot, ItemStack.STREAM_CODEC, InterfaceMark::item, InterfaceMark::new);

    @Override public Type<InterfaceMark> type() { return TYPE; }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToServer(TYPE, CODEC, (packet, context) -> {
            var player = context.player();
            if (player.containerMenu instanceof SquareWellMenu menu && menu.containerId == packet.menuId) {
                menu.setGhost(player, packet.location, packet.slot, packet.item);
            }
        });
    }
}
