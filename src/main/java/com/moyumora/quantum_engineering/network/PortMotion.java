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
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = QuantumEngineering.MODID)
public record PortMotion(BlockPos pos, Direction face, BlockState original, boolean quantum,
                         Kind kind) implements CustomPacketPayload {
    public enum Kind { EXIT, ENTER, SLIDE }
    public static final int STEP_TICKS = 3;
    public static final Type<PortMotion> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            QuantumEngineering.MODID, "port_motion"));
    private static final StreamCodec<RegistryFriendlyByteBuf, PortMotion> CODEC = StreamCodec.of(
            (buf, motion) -> {
                buf.writeBlockPos(motion.pos);
                buf.writeEnum(motion.face);
                buf.writeVarInt(Block.getId(motion.original));
                buf.writeBoolean(motion.quantum);
                buf.writeEnum(motion.kind);
            },
            buf -> new PortMotion(buf.readBlockPos(), buf.readEnum(Direction.class),
                    Block.stateById(buf.readVarInt()), buf.readBoolean(), buf.readEnum(Kind.class)));

    static PortMotion of(PipeNetwork.Port port, Branch branch, boolean entering) {
        return new PortMotion(port.outside(), port.face(), branch.original(),
                !branch.probability().equals(Fraction.ONE), entering ? Kind.ENTER : Kind.EXIT);
    }

    static PortMotion slide(BlockPos destination, Direction move, Branch branch) {
        return new PortMotion(destination, move, branch.original(),
                !branch.probability().equals(Fraction.ONE), Kind.SLIDE);
    }

    public int duration() { return kind == Kind.SLIDE ? STEP_TICKS : 2; }

    public static float stepProgress(float t) {
        return t * t * (3 - 2 * t);
    }

    public float scale(float t) {
        return switch (kind) {
            case ENTER -> 1 - t;
            case EXIT -> t;
            case SLIDE -> 1;
        };
    }

    public Vec3 center(float t) {
        // A sliding block moves one cell. A scaling block keeps one face against its panel.
        double offset = kind == Kind.SLIDE ? stepProgress(t) - 1 : (scale(t) - 1) * 0.5;
        return pos.getCenter().relative(face, offset);
    }

    @Override
    public Type<PortMotion> type() { return TYPE; }

    public void send(ServerLevel level) {
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos), this);
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(TYPE, CODEC, (motion, context) -> PortAnimations.start(motion));
    }
}
