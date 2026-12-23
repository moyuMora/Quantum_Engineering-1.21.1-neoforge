package com.moyumora.quantum_engineering.network;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.PortBlock;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import java.util.*;

/** Lazy connected components. The cache never holds a strong reference to a level. */
@EventBusSubscriber(modid = QuantumEngineering.MODID)
public final class PipeNetwork {
    public record Port(BlockPos pipe, Direction face) {
        public BlockPos outside() { return pipe.relative(face); }
    }

    private static final Map<ServerLevel, Index> CACHE = new WeakHashMap<>();

    private static final class Index {
        final Map<Long, Map<BlockPos, PipeNetwork>> chunks = new HashMap<>();

        PipeNetwork get(BlockPos pos) {
            var chunk = chunks.get(ChunkPos.asLong(pos));
            return chunk == null ? null : chunk.get(pos);
        }

        void add(PipeNetwork network) {
            for (BlockPos pos : network.pipes) {
                chunks.computeIfAbsent(ChunkPos.asLong(pos), key -> new HashMap<>()).put(pos, network);
            }
        }

        void remove(PipeNetwork network) {
            if (network == null) return;
            for (BlockPos pos : network.pipes) {
                long key = ChunkPos.asLong(pos);
                var chunk = chunks.get(key);
                if (chunk != null && chunk.remove(pos, network) && chunk.isEmpty()) chunks.remove(key);
            }
        }
    }
    private final Set<BlockPos> pipes = new HashSet<>();
    private final List<Port> ports = new ArrayList<>();

    public List<Port> ports() { return Collections.unmodifiableList(ports); }

    public static PipeNetwork at(ServerLevel level, BlockPos start) {
        var index = CACHE.computeIfAbsent(level, key -> new Index());
        var cached = index.get(start);
        if (cached != null) return cached;
        PipeNetwork network = new PipeNetwork();
        Queue<BlockPos> pending = new ArrayDeque<>();
        pending.add(start.immutable());
        boolean complete = true;
        while (!pending.isEmpty()) {
            BlockPos pos = pending.remove();
            if (network.pipes.contains(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof PortBlock) {
                network.pipes.add(pos);
                for (Direction d : Direction.values()) {
                    if (PipeBlock.port(state, d)) network.ports.add(new Port(pos, d));
                }
                continue;
            }
            if (!(state.getBlock() instanceof PipeBlock)) continue;
            network.pipes.add(pos);
            for (Direction d : Direction.values()) {
                if (PipeBlock.port(state, d)) {
                    network.ports.add(new Port(pos, d));
                    continue;
                }
                if (PipeBlock.closed(state, d)) continue;
                BlockPos next = pos.relative(d);
                if (!level.hasChunkAt(next)) {
                    complete = false;
                    continue;
                }
                var neighbor = level.getBlockState(next);
                if (neighbor.getBlock() instanceof PipeBlock && !PipeBlock.port(neighbor, d.getOpposite())
                        && !PipeBlock.closed(neighbor, d.getOpposite())) {
                    pending.add(next);
                }
            }
        }
        // Never cache a component truncated by an unloaded chunk.
        if (complete) index.add(network);
        return network;
    }

    public static void invalidate(ServerLevel level, BlockPos pos) {
        var index = CACHE.get(level);
        if (index == null) return;
        index.remove(index.get(pos));
        for (Direction d : Direction.values()) index.remove(index.get(pos.relative(d)));
    }

    @SubscribeEvent
    public static void unload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            var index = CACHE.get(level);
            if (index == null) return;
            var chunk = index.chunks.remove(event.getChunk().getPos().toLong());
            if (chunk != null) new HashSet<>(chunk.values()).forEach(index::remove);
        }
    }
}
