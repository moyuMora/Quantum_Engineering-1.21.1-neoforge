package com.moyumora.quantum_engineering.network;

import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.saveddata.SavedData;
import java.math.BigInteger;
import java.util.*;

/** Independent of block entity NBT so copied or missing branches cannot mint a block. */
public final class QuantumData extends SavedData {
    private final Map<UUID, Map<BlockPos, Branch>> groups = new HashMap<>();

    public static QuantumData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(QuantumData::new, QuantumData::load),
                "quantum_engineering_branches");
    }

    void register(ServerLevel level, BlockPos pos, Branch branch) {
        put(pos, branch);
        ((QuantumBlockEntity) level.getBlockEntity(pos)).initialize(branch);
    }

    public void put(BlockPos pos, Branch branch) {
        groups.computeIfAbsent(branch.id(), id -> new LinkedHashMap<>()).put(pos.immutable(), branch);
        setDirty();
    }

    public void remove(BlockPos pos, Branch branch) {
        var group = groups.get(branch.id());
        if (group != null && group.remove(pos, branch)) {
            if (group.isEmpty()) groups.remove(branch.id());
            setDirty();
        }
    }

    public boolean valid(ServerLevel level, BlockPos pos, Branch branch) {
        var group = groups.get(branch.id());
        if (group == null || !branch.equals(group.get(pos))) return false;
        Fraction sum = Fraction.ZERO;
        for (var entry : group.entrySet()) {
            Branch expected = entry.getValue();
            if (expected.original() != branch.original()
                    || !(level.getBlockEntity(entry.getKey()) instanceof QuantumBlockEntity entity)
                    || !expected.equals(entity.branch())) return false;
            sum = sum.add(expected.probability());
        }
        return sum.equals(Fraction.ONE);
    }

    public boolean transferHalf(ServerLevel level, BlockPos from, BlockPos to) {
        if (from.equals(to) || !(level.getBlockEntity(from) instanceof QuantumBlockEntity source)
                || !(level.getBlockEntity(to) instanceof QuantumBlockEntity target)) return false;
        Branch a = source.branch(), b = target.branch();
        if (a == null || b == null || !a.id().equals(b.id()) || !valid(level, from, a)
                || !b.equals(groups.get(a.id()).get(to))) return false;
        var half = a.probability().divide(2);
        var reduced = a.withProbability(half);
        var increased = b.withProbability(b.probability().add(half));
        put(from, reduced);
        put(to, increased);
        source.initialize(reduced);
        target.initialize(increased);
        return true;
    }

    public static void observe(Level world, BlockPos pos) {
        if (world instanceof ServerLevel level) collapse(level, pos, true);
    }

    public static void observeInPlace(ServerLevel level, BlockPos pos) {
        collapse(level, pos, false);
    }

    private static void collapse(ServerLevel level, BlockPos pos, boolean breaking) {
        if (!(level.getBlockEntity(pos) instanceof QuantumBlockEntity entity)) return;
        Branch branch = entity.branch();
        QuantumData data = get(level);
        var group = branch == null ? null : data.groups.get(branch.id());
        if (group == null || !group.containsKey(pos)) {
            // An unregistered copy cannot claim the real group's result.
            if (!breaking) level.removeBlock(pos, false);
            return;
        }
        BlockPos winner = data.valid(level, pos, branch) ? choose(level, group) : null;
        data.groups.remove(branch.id());
        data.setDirty();
        // A destruction caller removes its own position. In-place observations resolve every site.
        for (BlockPos other : group.keySet()) {
            if ((!breaking || !other.equals(pos)) && level.getBlockEntity(other) instanceof QuantumBlockEntity be
                    && be.branch() != null && be.branch().id().equals(branch.id())) {
                level.setBlockAndUpdate(other, other.equals(winner) ? branch.original() : Blocks.AIR.defaultBlockState());
            }
        }
        if (breaking && pos.equals(winner)) {
            ItemStack drop = new ItemStack(branch.original().getBlock());
            if (drop.isEmpty()) Block.dropResources(branch.original(), level, pos, null);
            else Block.popResource(level, pos, drop);
        }
    }

    /** Only a complete registered pair may be spent. Unlink it before either block sends updates. */
    public boolean consumePair(ServerLevel level, BlockPos left, BlockPos right, Branch a, Branch b) {
        if (left.equals(right) || !a.id().equals(b.id()) || a.original() != b.original()
                || !a.probability().add(b.probability()).equals(Fraction.ONE)) return false;
        var group = groups.get(a.id());
        if (group == null || group.size() != 2 || !b.equals(group.get(right)) || !valid(level, left, a)) return false;
        groups.remove(a.id());
        setDirty();
        var positions = List.of(left, right);
        var quantum = level.getBlockState(left);
        var air = Blocks.AIR.defaultBlockState();
        for (BlockPos pos : positions) level.setBlock(pos, air, Block.UPDATE_KNOWN_SHAPE);
        for (BlockPos pos : positions) {
            level.levelEvent(2001, pos, Block.getId(a.original()));
            level.markAndNotifyBlock(pos, level.getChunkAt(pos), quantum, air, Block.UPDATE_ALL, Block.UPDATE_LIMIT);
        }
        return true;
    }

    // Uniform integer in [0, lcm), including for weights below floating-point precision.
    private static BlockPos choose(ServerLevel level, Map<BlockPos, Branch> group) {
        BigInteger total = BigInteger.ONE;
        for (Branch b : group.values()) {
            BigInteger d = b.probability().denominator();
            total = total.divide(total.gcd(d)).multiply(d);
        }
        int bits = total.bitLength();
        BigInteger draw;
        do {
            draw = BigInteger.ZERO;
            for (int n = bits; n > 0; n -= 30) {
                int width = Math.min(n, 30);
                draw = draw.shiftLeft(width).add(BigInteger.valueOf(level.random.nextInt(1 << width)));
            }
        } while (draw.compareTo(total) >= 0);
        for (var entry : group.entrySet()) {
            Fraction p = entry.getValue().probability();
            draw = draw.subtract(total.divide(p.denominator()).multiply(p.numerator()));
            if (draw.signum() < 0) return entry.getKey();
        }
        throw new IllegalStateException("Invalid quantum probability sum");
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        groups.values().forEach(group -> group.forEach((pos, branch) -> {
            CompoundTag entry = branch.save();
            entry.putLong("Pos", pos.asLong());
            entries.add(entry);
        }));
        tag.put("Branches", entries);
        return tag;
    }

    public static QuantumData load(CompoundTag tag, HolderLookup.Provider registries) {
        QuantumData data = new QuantumData();
        for (Tag value : tag.getList("Branches", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) value;
            Branch branch = Branch.read(entry, registries);
            if (branch != null) data.put(BlockPos.of(entry.getLong("Pos")), branch);
        }
        data.setDirty(false);
        return data;
    }
}
