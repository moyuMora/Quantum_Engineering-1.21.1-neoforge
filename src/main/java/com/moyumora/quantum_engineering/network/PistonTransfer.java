package com.moyumora.quantum_engineering.network;

import com.moyumora.quantum_engineering.block.DetectorBlock;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.QuantumBlock;
import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import com.moyumora.quantum_engineering.network.PipeNetwork.Port;
import com.moyumora.quantum_engineering.mixin.PistonAccess;
import com.moyumora.quantum_engineering.mixin.ServerLevelAccess;
import net.minecraft.world.level.BlockEventData;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.*;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

/** Build the whole move before touching the level, including every occupied exit. */
public final class PistonTransfer {
    private final ServerLevel level;
    private final Map<BlockPos, Branch> sources = new LinkedHashMap<>();
    private final Map<BlockPos, Branch> targets = new LinkedHashMap<>();
    private final Set<BlockPos> destroy = new LinkedHashSet<>();
    private final Map<Set<Port>, List<Port>> inputs = new LinkedHashMap<>();
    private final Set<Port> visited = new HashSet<>();
    private final List<PortMotion> motions = new ArrayList<>();
    private final Set<BlockPos> reserved = new HashSet<>();

    private PistonTransfer(ServerLevel level) {
        this.level = level;
    }

    public static boolean push(ServerLevel level, BlockPos piston, PistonStructureResolver resolver) {
        var plan = new PistonTransfer(level);
        plan.reserved.add(piston);
        if (!plan.line(resolver)) return false;
        if (plan.inputs.isEmpty()) return plan.commit();

        // Vanilla dequeues block events sequentially. Include other powered pistons
        // entering these same networks before the first input can displace a peer.
        var queue = ((ServerLevelAccess) level).quantumEngineering$events();
        Map<BlockEventData, PistonStructureResolver> peers = new LinkedHashMap<>();
        for (var event : queue) {
            if (event.paramA() != 0 || !(event.block() instanceof PistonBaseBlock base)
                    || event.pos().equals(piston) || !level.shouldTickBlocksAt(event.pos())) continue;
            var state = level.getBlockState(event.pos());
            if (!state.is(base) || state.getValue(PistonBaseBlock.EXTENDED)) continue;
            Direction d = state.getValue(PistonBaseBlock.FACING);
            if (!((PistonAccess) base).quantumEngineering$powered(level, event.pos(), d)) continue;
            var other = new PistonStructureResolver(level, event.pos(), d, true);
            if (!other.resolve()) continue;
            for (BlockPos pos : other.getToPush()) {
                Port port = new Port(pos.relative(d), d.getOpposite());
                if (plan.inputs.keySet().stream().anyMatch(ports -> ports.contains(port))) {
                    peers.put(event, other);
                    break;
                }
            }
        }
        plan.reserved.addAll(peers.keySet().stream().map(BlockEventData::pos).toList());
        boolean accepted = peers.values().stream().allMatch(plan::line)
                && plan.routeAll(false)
                && plan.commit();
        // Successful peers now have empty head spaces and animate in their own normal events.
        // Rejected peers must not retry separately against the same unchanged inputs.
        if (!accepted) peers.keySet().forEach(queue::remove);
        return accepted;
    }

    /** Plan the whole shaft against the same snapshot. A roller may move its own load only.
     * Group simultaneous inputs by network so a rejected merge cannot jam unrelated rollers. */
    public static void roll(ServerLevel level, Map<BlockPos, Direction> loads) {
        var step = new PistonTransfer(level);
        Map<Set<Port>, PistonTransfer> transfers = new LinkedHashMap<>();
        loads.forEach((pos, move) -> {
            BlockPos next = pos.relative(move);
            if (!step.available(pos) || !step.available(next)) return;
            var state = level.getBlockState(pos);
            var target = level.getBlockState(next);
            boolean port = PipeBlock.port(target, move.getOpposite());
            if (state.isAir() || (!target.isAir() && !port)) return;
            boolean detector = state.getBlock() instanceof DetectorBlock;
            if (!PistonBaseBlock.isPushable(state, level, pos, move, detector, move)) return;
            if (detector) {
                step.destroy.add(pos);
            } else if (!port) {
                if (!step.take(pos)) return;
                var load = step.sources.get(pos);
                if (step.place(next, load)) step.motions.add(PortMotion.slide(next, move, load));
                else step.sources.remove(pos);
            } else {
                var network = PipeNetwork.at(level, next);
                var entry = new Port(next, move.getOpposite());
                if (!network.canTransfer() || !network.ports().contains(entry) || forbidden(state)) return;
                var ports = Set.copyOf(network.ports());
                var plan = transfers.computeIfAbsent(ports, ignored -> new PistonTransfer(level));
                if (!plan.take(pos)) return;
                if (forbidden(plan.sources.get(pos).original())) plan.sources.remove(pos);
                else plan.enter(ports, entry);
            }
        });
        for (var plan : transfers.values()) {
            if (plan.inputs.isEmpty() || !plan.routeAll(true)
                    || !Collections.disjoint(step.targets.keySet(), plan.targets.keySet())) continue;
            step.sources.putAll(plan.sources);
            step.targets.putAll(plan.targets);
            step.motions.addAll(plan.motions);
        }
        step.commit();
    }

    private static boolean forbidden(BlockState state) {
        return state.is(Blocks.SLIME_BLOCK) || state.is(Blocks.HONEY_BLOCK);
    }

    private boolean take(BlockPos pos) {
        if (sources.size() >= PistonStructureResolver.MAX_PUSH_DEPTH
                || reserved.contains(pos) || sources.containsKey(pos) || destroy.contains(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return false;
        Branch value;
        if (state.getBlock() instanceof QuantumBlock) {
            if (!(level.getBlockEntity(pos) instanceof QuantumBlockEntity entity)) return false;
            value = entity.branch();
            if (value == null || !QuantumData.get(level).valid(level, pos, value)) return false;
        } else {
            if (state.hasBlockEntity()) return false;
            value = new Branch(UUID.randomUUID(), state, Fraction.ONE);
        }
        sources.put(pos, value);
        return true;
    }

    private boolean place(BlockPos pos, Branch value) {
        return !reserved.contains(pos) && !level.isOutsideBuildHeight(pos)
                && level.getWorldBorder().isWithinBounds(pos) && targets.putIfAbsent(pos, value) == null;
    }

    // Each wave contains only networks reached by real blocks from the previous wave.
    // Mark all current networks before processing exits, including sibling branches.
    private boolean routeAll(boolean emptyExitsOnly) {
        while (!inputs.isEmpty()) {
            var wave = new LinkedHashMap<>(inputs);
            inputs.clear();
            for (var network : wave.keySet()) visited.addAll(network);
            for (var entry : wave.entrySet()) {
                if (!route(entry.getKey(), entry.getValue(), emptyExitsOnly)) return false;
            }
        }
        return true;
    }

    private void enter(Set<Port> ports, Port entry) {
        inputs.computeIfAbsent(ports, ignored -> new ArrayList<>()).add(entry);
        motions.add(PortMotion.of(entry, sources.get(entry.outside()), true));
    }

    private boolean line(PistonStructureResolver resolver) {
        Direction move = resolver.getPushDirection();
        for (BlockPos pos : resolver.getToDestroy()) {
            if (reserved.contains(pos) || sources.containsKey(pos) || !destroy.add(pos)) return false;
        }
        for (BlockPos pos : resolver.getToPush()) {
            if (!take(pos)) return false;
            BlockPos next = pos.relative(move);
            if (PipeBlock.port(level.getBlockState(next), move.getOpposite())) {
                Port entry = new Port(next, move.getOpposite());
                if (visited.contains(entry) || forbidden(sources.get(pos).original())) return false;
                var network = PipeNetwork.at(level, next);
                if (!network.canTransfer()) return false;
                var ports = Set.copyOf(network.ports());
                if (!ports.contains(entry)) return false;
                enter(ports, entry);
            } else if (!place(next, sources.get(pos))) return false;
        }
        return true;
    }

    private Branch merge(List<Port> entries) {
        Branch first = sources.get(entries.getFirst().outside());
        Fraction sum = Fraction.ZERO;
        for (Port port : entries) {
            Branch value = sources.get(port.outside());
            if (!first.id().equals(value.id())) return null;
            sum = sum.add(value.probability());
        }
        return first.withProbability(sum);
    }

    private boolean available(BlockPos pos) {
        return level.hasChunkAt(pos) && !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos);
    }

    private boolean route(Set<Port> network, List<Port> entries, boolean emptyExitsOnly) {
        Branch merged = merge(entries);
        if (merged == null) return false;
        List<Port> exits = new ArrayList<>();
        for (Port port : network) {
            BlockPos outside = port.outside();
            if (entries.contains(port) || !available(outside)) continue;
            BlockState state = level.getBlockState(outside);
            // Adjacent panels cannot forward a block without a real output space.
            if (PipeBlock.port(state, port.face().getOpposite())) continue;
            if (!state.isAir()) {
                if (emptyExitsOnly) continue;
                boolean crush = state.getBlock() instanceof DetectorBlock || state.is(ModBlocks.FRAME.get());
                if (!PistonBaseBlock.isPushable(state, level, outside, port.face(), crush, port.face())) continue;
                var chain = new PistonStructureResolver(level, port.pipe(), port.face(), true);
                if (!chain.resolve()) {
                    if (chain.getToPush().size() >= PistonStructureResolver.MAX_PUSH_DEPTH) return false;
                    continue;
                }
                if (!line(chain)) return false;
            }
            exits.add(port);
        }
        if (exits.isEmpty() || entries.size() > 1 && exits.size() != 1) return false;
        Branch copy = merged.withProbability(merged.probability().divide(exits.size()));
        for (Port exit : exits) {
            if (!place(exit.outside(), copy)) return false;
            motions.add(PortMotion.of(exit, copy, false));
        }
        return true;
    }

    public static boolean pull(ServerLevel level, BlockPos pipe, Direction face) {
        Port destination = new Port(pipe, face);
        if (!PipeBlock.port(level.getBlockState(pipe), face) || !level.isEmptyBlock(destination.outside())) return false;
        var network = PipeNetwork.at(level, pipe);
        if (!network.canTransfer()) return false;
        var plan = new PistonTransfer(level);
        List<Port> entries = new ArrayList<>();
        for (Port port : network.ports()) {
            BlockPos pos = port.outside();
            if (destination.equals(port) || !plan.available(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !PistonBaseBlock.isPushable(state, level, pos, port.face().getOpposite(),
                    false, port.face())) continue;
            if (forbidden(state) || !plan.take(pos)) return false;
            entries.add(port);
        }
        if (entries.isEmpty()) return false;
        Branch merged = plan.merge(entries);
        if (merged == null || !plan.place(destination.outside(), merged)) return false;
        for (Port entry : entries) plan.motions.add(PortMotion.of(entry, plan.sources.get(entry.outside()), true));
        plan.motions.add(PortMotion.of(destination, merged, false));
        return plan.commit();
    }

    private boolean commit() {
        // The limit applies to the pre-move set, including each existing branch once.
        for (BlockPos pos : targets.keySet()) {
            if (!sources.containsKey(pos) && !destroy.contains(pos) && !level.isEmptyBlock(pos)) return false;
        }
        Map<BlockPos, BlockState> before = new LinkedHashMap<>();
        for (var positions : List.of(sources.keySet(), destroy, targets.keySet())) {
            for (BlockPos pos : positions) before.put(pos, level.getBlockState(pos));
        }
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_MOVE_BY_PISTON;
        for (BlockPos pos : destroy) {
            if (before.get(pos).getBlock() instanceof DetectorBlock) {
                DetectorBlock.dropWhenPushed(level, pos, level.random);
            } else {
                Block.dropResources(before.get(pos), level, pos, level.getBlockEntity(pos));
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
        }
        for (BlockPos pos : sources.keySet()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
        }
        targets.forEach((pos, branch) -> {
            if (branch.probability().equals(Fraction.ONE)) {
                level.setBlock(pos, branch.original(), flags);
            } else {
                level.setBlock(pos, ModBlocks.QUANTUM.get().defaultBlockState(), flags);
                QuantumData.get(level).put(pos, branch);
                ((QuantumBlockEntity) level.getBlockEntity(pos)).initialize(branch);
            }
        });
        motions.forEach(motion -> motion.send(level));
        // Deliver shape and redstone updates only when all branch metadata is in place.
        before.forEach((pos, old) -> level.markAndNotifyBlock(pos, level.getChunkAt(pos), old, level.getBlockState(pos),
                Block.UPDATE_ALL | Block.UPDATE_MOVE_BY_PISTON, Block.UPDATE_LIMIT));
        return true;
    }
}
