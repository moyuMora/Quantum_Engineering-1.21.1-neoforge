package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.network.PipeNetwork;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class PipeBlock extends Block {
    public enum Face implements StringRepresentable {
        NONE, LINK, PORT, CLOSED;
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final Map<Direction, EnumProperty<Face>> FACES = new EnumMap<>(Direction.class);
    private static final Map<BlockState, VoxelShape> SHAPES = new ConcurrentHashMap<>();
    private static final Map<Direction, VoxelShape> PANELS = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> ARMS = new EnumMap<>(Direction.class);
    static {
        for (Direction d : Direction.values()) {
            FACES.put(d, EnumProperty.create(d.getName(), Face.class));
            PANELS.put(d, segment(d, 14, 16, 2));
            ARMS.put(d, segment(d, 10, 16, 6));
        }
    }

    private static VoxelShape segment(Direction d, int start, int end, int inset) {
        int[] lo = {inset, inset, inset}, hi = {16 - inset, 16 - inset, 16 - inset};
        int axis = d.getAxis().ordinal();
        boolean positive = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        lo[axis] = positive ? start : 16 - end;
        hi[axis] = positive ? end : 16 - start;
        return box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
    }

    public PipeBlock() {
        super(Properties.of().strength(1.5F).sound(ModSounds.PIPE).noOcclusion().pushReaction(PushReaction.BLOCK));
        BlockState state = stateDefinition.any();
        for (var face : FACES.values()) state = state.setValue(face, Face.NONE);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        FACES.values().forEach(builder::add);
    }

    public static boolean port(BlockState state, Direction d) {
        if (state.getBlock() instanceof PortBlock) return state.getValue(PortBlock.face(d));
        return state.getBlock() instanceof PipeBlock && state.getValue(FACES.get(d)) == Face.PORT;
    }

    public static boolean closed(BlockState state, Direction d) {
        return state.getBlock() instanceof PipeBlock && state.getValue(FACES.get(d)) == Face.CLOSED;
    }

    public static Face connection(BlockState neighbor, Direction d) {
        return neighbor.getBlock() instanceof PipeBlock && !port(neighbor, d.getOpposite())
                && !closed(neighbor, d.getOpposite()) ? Face.LINK : Face.NONE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var pos = context.getClickedPos();
        var level = context.getLevel();
        var existing = level.getBlockState(pos);
        BlockState state = defaultBlockState();
        for (Direction d : Direction.values()) {
            var side = port(existing, d) ? Face.PORT : connection(level.getBlockState(pos.relative(d)), d);
            state = state.setValue(FACES.get(d), side);
        }
        return state;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction d, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos other) {
        return port(state, d) || closed(state, d) ? state : state.setValue(FACES.get(d), connection(neighbor, d));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter view, BlockPos pos, CollisionContext context) {
        // A manually closed side has no visual or physical arm. Share shapes with NONE.
        for (var property : FACES.values()) {
            if (state.getValue(property) == Face.CLOSED) state = state.setValue(property, Face.NONE);
        }
        return SHAPES.computeIfAbsent(state, key -> {
            VoxelShape shape = box(6, 6, 6, 10, 10, 10);
            for (Direction d : Direction.values()) {
                if (key.getValue(FACES.get(d)) == Face.LINK || port(key, d)) shape = Shapes.or(shape, ARMS.get(d));
                if (port(key, d)) shape = Shapes.or(shape, PANELS.get(d));
            }
            return shape;
        });
    }

    static VoxelShape panel(Direction d) { return PANELS.get(d); }

    public static boolean hitsPanel(BlockState state, BlockPos pos, BlockHitResult hit, Direction d) {
        return port(state, d) && panel(d).bounds().inflate(0.001)
                .contains(hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
    }

    private static Direction hitPanel(BlockState state, BlockPos pos, BlockHitResult hit) {
        for (Direction d : Direction.values()) {
            if (hitsPanel(state, pos, hit, d)) return d;
        }
        return null;
    }

    private static BlockState panelsOnly(BlockState state) {
        var panels = ModBlocks.PORT.get().defaultBlockState();
        for (Direction d : Direction.values()) panels = panels.setValue(PortBlock.face(d), port(state, d));
        return panels;
    }

    /** Resolve the component for F3 and pick-block (also used by Jade), without changing the level. */
    public static BlockState targetedState(BlockState state, HitResult target) {
        if (state.getBlock() instanceof PipeBlock && target instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK && hitPanel(state, hit.getBlockPos(), hit) != null) {
            return panelsOnly(state);
        }
        return state;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(targetedState(state, target).getBlock());
    }

    public static Direction hitSide(BlockState state, BlockPos pos, BlockHitResult hit) {
        var panel = hitPanel(state, pos, hit);
        if (panel != null) return panel;
        var point = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        if (state.getBlock() instanceof PipeBlock) {
            for (Direction d : Direction.values()) {
                if (state.getValue(FACES.get(d)) == Face.LINK && ARMS.get(d).bounds().inflate(0.001).contains(point)) return d;
            }
        }
        return hit.getDirection();
    }

    public static boolean toggle(Level level, BlockPos pos, Direction d) {
        var state = level.getBlockState(pos);
        var other = pos.relative(d);
        var neighbor = level.getBlockState(other);
        Direction reverse = d.getOpposite();
        if (!(state.getBlock() instanceof PipeBlock) || !(neighbor.getBlock() instanceof PipeBlock)
                || port(state, d) || port(neighbor, reverse)) return false;
        if (closed(state, d) || closed(neighbor, reverse)) {
            level.setBlockAndUpdate(pos, state.setValue(FACES.get(d), Face.LINK));
            level.setBlockAndUpdate(other, neighbor.setValue(FACES.get(reverse), Face.LINK));
        } else {
            level.setBlockAndUpdate(pos, state.setValue(FACES.get(d), Face.CLOSED));
        }
        return true;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean harvest, FluidState fluid) {
        if (player.getMainHandItem().is(ModItems.WRENCH.get())) {
            for (Direction d : Direction.values()) {
                if (port(state, d)) return level.setBlockAndUpdate(pos, panelsOnly(state));
            }
        }
        return super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid);
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state,
                              BlockEntity entity, ItemStack tool) {
        // The retained panels are still in the world. Run the ordinary loot table for a bare pipe.
        super.playerDestroy(level, player, pos, tool.is(ModItems.WRENCH.get()) ? defaultBlockState() : state,
                entity, tool);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (level instanceof ServerLevel server) PipeNetwork.invalidate(server, pos);
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (level instanceof ServerLevel server && !old.is(this)) PipeNetwork.invalidate(server, pos);
    }
}
