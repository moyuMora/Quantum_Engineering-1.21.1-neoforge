package com.moyumora.quantum_engineering.network;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.item.WrenchItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = QuantumEngineering.MODID)
public record WrenchSwitch(InteractionHand hand) implements CustomPacketPayload {
    private static final Type<WrenchSwitch> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "wrench_switch"));
    private static final StreamCodec<RegistryFriendlyByteBuf, WrenchSwitch> CODEC = StreamCodec.of(
            (buf, packet) -> buf.writeEnum(packet.hand), buf -> new WrenchSwitch(buf.readEnum(InteractionHand.class)));

    @Override public Type<WrenchSwitch> type() { return TYPE; }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToServer(TYPE, CODEC, (packet, context) ->
                WrenchItem.cycle(context.player(), packet.hand));
    }
}
