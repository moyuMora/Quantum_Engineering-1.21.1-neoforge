package com.moyumora.quantum_engineering.well;

import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import com.moyumora.quantum_engineering.block.LogisticsInterfaceEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Index only formed bounds. A well covers at most four chunks, even for a 10³ core. */
public final class WellIndex {
    private static final Map<ServerLevel, WellIndex> LEVELS = new WeakHashMap<>();
    private final Map<Long, Map<BlockPos, BoundingBox>> chunks = new HashMap<>();

    public static void update(ServerLevel level, BlockPos controller, SquareWellStructure old, SquareWellStructure next) {
        if (old == null && next == null) return;
        var index = LEVELS.computeIfAbsent(level, ignored -> new WellIndex());
        if (old != null) index.track(controller, old.shell(), false);
        if (next != null) index.track(controller, next.shell(), true);
    }

    private void track(BlockPos controller, BoundingBox bounds, boolean add) {
        for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
            for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) {
                long key = ChunkPos.asLong(x, z);
                if (add) {
                    chunks.computeIfAbsent(key, ignored -> new HashMap<>()).put(controller, bounds);
                } else {
                    var entries = chunks.get(key);
                    if (entries != null && entries.remove(controller) != null && entries.isEmpty()) chunks.remove(key);
                }
            }
        }
    }

    private static List<SquareWellExciterEntity> controllers(ServerLevel level, BlockPos pos) {
        var index = LEVELS.get(level);
        if (index == null) return List.of();
        var entries = index.chunks.get(ChunkPos.asLong(pos));
        if (entries == null) return List.of();
        return entries.entrySet().stream().filter(e -> e.getValue().isInside(pos))
                .map(Map.Entry::getKey).sorted().filter(level::hasChunkAt)
                .map(level::getBlockEntity).filter(SquareWellExciterEntity.class::isInstance)
                .map(SquareWellExciterEntity.class::cast).toList();
    }

    static boolean claimedByOther(ServerLevel level, BlockPos pos, BlockPos controller) {
        for (var machine : controllers(level, pos)) {
            var well = machine.structure();
            if (well != null && well.compact() && !controller.equals(machine.getBlockPos()) && !machine.isRemoved()) return true;
        }
        return false;
    }

    public static SquareWellExciterEntity owner(ServerLevel level, LogisticsInterfaceEntity port) {
        for (var machine : controllers(level, port.getBlockPos())) {
            if (machine.ports().contains(port)) return machine;
        }
        return null;
    }

    public static void inventoryChanged(ServerLevel level, BlockPos pos) {
        for (var machine : controllers(level, pos)) machine.inventoryChanged();
    }

    public static void rescan(ServerLevel level, BlockPos pos) {
        // Rescans mutate this index. Snapshot every affected controller for shared walls.
        for (var machine : controllers(level, pos)) machine.rescan();
    }
}
