package com.moyumora.quantum_engineering.well;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.block.LogisticsInterfaceEntity;
import com.moyumora.quantum_engineering.block.LevelOneWellBlock;
import com.moyumora.quantum_engineering.block.SquareWellExciterBlock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.List;

/** Core bounds and the axes with a pair of walls. Only the selected structure owns the display. */
public record SquareWellStructure(BoundingBox core, int axes, BlockPos compactController) {
    public static final int MAX_INTERFACES = 4;

    // Keep block entities out of the geometry used for equality and client rendering.
    public record Match(SquareWellStructure structure, List<LogisticsInterfaceEntity> ports) {}
    private static final TagKey<Block> GLASS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "barrier_glass"));

    public boolean compact() { return compactController != null; }

    public BoundingBox shell() {
        if (compact()) return BoundingBox.fromCorners(core.getCenter(), compactController);
        int dx = axes & 1, dy = (axes >> 1) & 1, dz = (axes >> 2) & 1;
        return new BoundingBox(core.minX() - dx, core.minY() - dy, core.minZ() - dz,
                core.maxX() + dx, core.maxY() + dy, core.maxZ() + dz);
    }

    public WellLevels limits() {
        return WellLevels.sorted((axes & 1) != 0 ? core.getXSpan() : 0,
                (axes & 2) != 0 ? core.getYSpan() : 0, (axes & 4) != 0 ? core.getZSpan() : 0);
    }

    private record Span(int min, int max, boolean closed) {
        int size() { return max - min + 1; }
    }

    // Along a covered axis the first non-core block must be the wall. Along an open axis
    // the rim can end earlier than an adjacent strip of B36 frames. Try longer spans first.
    private static List<Span> spans(Level level, BlockPos seed, BlockPos controller, Direction.Axis axis) {
        int center = seed.get(axis);
        int offset = center - controller.get(axis);
        var cursor = new BlockPos.MutableBlockPos();
        int lo = center, hi = center;
        boolean enclosed = true;
        for (int sign : new int[]{-1, 1}) {
            if (offset == -sign) continue; // The controller itself is this end wall.
            var direction = Direction.get(sign > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE, axis);
            cursor.set(seed);
            for (int distance = 1; distance <= WellLevels.MAX; distance++) {
                cursor.move(direction);
                if (!level.hasChunkAt(cursor)) {
                    enclosed = false;
                    break;
                }
                var state = level.getBlockState(cursor);
                if (!state.is(ModBlocks.FRAME.get())) {
                    if (!state.is(ModBlocks.POTENTIAL_BARRIER_WALL.get()) && !state.is(GLASS) && !state.is(ModBlocks.INTERFACE.get())) enclosed = false;
                    break;
                }
                if (distance == WellLevels.MAX) {
                    enclosed = false;
                    break;
                }
                if (sign < 0) lo--; else hi++;
            }
        }
        var options = new ArrayList<Span>();
        if (enclosed && hi - lo < WellLevels.MAX) options.add(new Span(lo, hi, true));
        if (offset != 0) return options;

        // Each open end needs a frame on the line through the controller.
        boolean[] rims = new boolean[hi - lo + 1];
        for (int i = lo; i <= hi; i++) {
            cursor.set(controller).move(Direction.get(Direction.AxisDirection.POSITIVE, axis), i - center);
            rims[i - lo] = i == center || level.hasChunkAt(cursor)
                    && (level.getBlockState(cursor).is(ModBlocks.POTENTIAL_BARRIER_WALL.get())
                    || level.getBlockState(cursor).is(ModBlocks.INTERFACE.get()));
        }
        for (int length = Math.min(WellLevels.MAX, rims.length); length >= 1; length--) {
            for (int start = Math.max(lo, center - length + 1); start <= Math.min(center, hi - length + 1); start++) {
                int end = start + length - 1;
                if (rims[start - lo] && rims[end - lo]) options.add(new Span(start, end, false));
            }
        }
        return options;
    }

    public static Match largest(Level level, BlockPos controller, SquareWellStructure previous) {
        if (!(level.getBlockState(controller).getBlock() instanceof SquareWellExciterBlock)) return null;
        // Preserve a valid choice on ties. New neighbours can extend it but cannot invalidate it.
        var best = previous == null || previous.compact() ? null : previous.match(level, controller);
        int bestRank = best == null ? 0 : rank(previous.core.getXSpan() * previous.core.getYSpan() * previous.core.getZSpan(), previous.axes);
        if (bestRank == rank(WellLevels.MAX * WellLevels.MAX * WellLevels.MAX, 7)) return best;
        for (var seed : BlockPos.betweenClosed(controller.offset(-1, -1, -1), controller.offset(1, 1, 1))) {
            if (!level.hasChunkAt(seed) || !level.getBlockState(seed).is(ModBlocks.FRAME.get())) continue;
            var xs = spans(level, seed, controller, Direction.Axis.X);
            if (xs.isEmpty()) continue;
            var ys = spans(level, seed, controller, Direction.Axis.Y);
            if (ys.isEmpty()) continue;
            var zs = spans(level, seed, controller, Direction.Axis.Z);
            if (zs.isEmpty()) continue;
            for (var x : xs) {
                if (rank(x.size() * ys.getFirst().size() * zs.getFirst().size(), 7) <= bestRank) break;
                for (var y : ys) {
                    int area = x.size() * y.size();
                    if (rank(area * zs.getFirst().size(), 7) <= bestRank) break;
                    for (var z : zs) {
                        int volume = area * z.size();
                        if (rank(volume, 7) <= bestRank) break;
                        int axes = (x.closed ? 1 : 0) | (y.closed ? 2 : 0) | (z.closed ? 4 : 0);
                        int score = rank(volume, axes);
                        if (score <= bestRank) continue;
                        var core = new BoundingBox(x.min, y.min, z.min, x.max, y.max, z.max);
                        var candidate = new SquareWellStructure(core, axes, null);
                        var match = candidate.match(level, controller);
                        if (match != null) {
                            best = match;
                            bestRank = score;
                        }
                    }
                }
            }
        }
        if (best != null) return best;
        // A compact well is one adjacent block, never a wall or an interface of a larger well.
        for (var face : Direction.values()) {
            var pos = controller.relative(face);
            if (!level.hasChunkAt(pos) || !(level.getBlockState(pos).getBlock() instanceof LevelOneWellBlock block)) continue;
            if (level instanceof ServerLevel server && WellIndex.claimedByOther(server, pos, controller)) continue;
            var well = new SquareWellStructure(new BoundingBox(pos), (1 << block.dimensions()) - 1, controller.immutable());
            if (well.equals(previous)) return new Match(well, List.of());
            if (best == null || well.axes > best.structure.axes) best = new Match(well, List.of());
        }
        return best;
    }

    private static int rank(int volume, int axes) { return volume * 4 + Integer.bitCount(axes); }

    private Match match(Level level, BlockPos controller) {
        var s = shell();
        if (!s.isInside(controller) || core.isInside(controller)
                || !level.hasChunksAt(s.minX(), s.minZ(), s.maxX(), s.maxZ())) return null;
        var ports = new ArrayList<LogisticsInterfaceEntity>();
        for (var p : BlockPos.betweenClosed(s.minX(), s.minY(), s.minZ(), s.maxX(), s.maxY(), s.maxZ())) {
            if (p.equals(controller)) continue;
            var state = level.getBlockState(p);
            if (core.isInside(p)) {
                if (!state.is(ModBlocks.FRAME.get())) return null;
                continue;
            }
            if (state.is(ModBlocks.INTERFACE.get())) {
                if (ports.size() == MAX_INTERFACES || !(level.getBlockEntity(p) instanceof LogisticsInterfaceEntity port)
                        || port.isRemoved()) return null;
                ports.add(port);
                continue;
            }
            int boundaries = (p.getX() == s.minX() || p.getX() == s.maxX() ? 1 : 0)
                    + (p.getY() == s.minY() || p.getY() == s.maxY() ? 1 : 0)
                    + (p.getZ() == s.minZ() || p.getZ() == s.maxZ() ? 1 : 0);
            if (boundaries >= 2 ? !state.is(ModBlocks.POTENTIAL_BARRIER_WALL.get()) : !state.is(GLASS)) return null;
        }
        return new Match(this, List.copyOf(ports));
    }
}
