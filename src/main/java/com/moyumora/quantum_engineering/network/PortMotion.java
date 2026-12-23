package com.moyumora.quantum_engineering.network;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.client.PortAnimations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = QuantumEngineering.MODID)
public record PortMotion(BlockPos pos, Direction face, BlockState original, boolean quantum,
                         boolean entering) implements CustomPacketPayload {
    public static final Type<PortMotion> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            QuantumEngineering.MODID, "port_motion"));
    private static final StreamCodec<RegistryFriendlyByteBuf, PortMotion> CODEC = StreamCodec.of(
            (buf, motion) -> {
                buf.writeBlockPos(motion.pos);
                buf.writeEnum(motion.face);
                buf.writeVarInt(Block.getId(motion.original));
                buf.writeBoolean(motion.quantum);
                buf.writeBoolean(motion.entering);
            },
            buf -> new PortMotion(buf.readBlockPos(), buf.readEnum(Direction.class),
                    Block.stateById(buf.readVarInt()), buf.readBoolean(), buf.readBoolean()));

    static PortMotion of(PipeNetwork.Port port, Branch branch, boolean entering) {
        return new PortMotion(port.outside(), port.face(), branch.original(),
                !branch.probability().equals(Fraction.ONE), entering);
    }

    @Override
    public Type<PortMotion> type() { return TYPE; }

    public void send(ServerLevel level) {
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos), this);
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (motion, context) -> PortAnimations.start(motion));
    }
}
