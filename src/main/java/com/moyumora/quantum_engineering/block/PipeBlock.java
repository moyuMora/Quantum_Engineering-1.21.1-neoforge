package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.network.PipeNetwork;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class PipeBlock extends Block {
    public enum Face implements StringRepresentable {
        NONE, LINK, PORT;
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
        super(Properties.of().strength(1.5F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK));
        BlockState state = stateDefinition.any();
        for (var face : FACES.values()) state = state.setValue(face, Face.NONE);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        FACES.values().forEach(builder::add);
    }

    public static boolean port(BlockState state, Direction d) {
        return state.getBlock() instanceof PipeBlock && state.getValue(FACES.get(d)) == Face.PORT;
    }

    private static Face connection(BlockState neighbor, Direction d) {
        return neighbor.getBlock() instanceof PipeBlock && !port(neighbor, d.getOpposite()) ? Face.LINK : Face.NONE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction d : Direction.values()) {
            var neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(d));
            state = state.setValue(FACES.get(d), connection(neighbor, d));
        }
        return state;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction d, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos other) {
        return port(state, d) ? state : state.setValue(FACES.get(d), connection(neighbor, d));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter view, BlockPos pos, CollisionContext context) {
        return SHAPES.computeIfAbsent(state, key -> {
            VoxelShape shape = box(6, 6, 6, 10, 10, 10);
            for (Direction d : Direction.values()) {
                if (key.getValue(FACES.get(d)) != Face.NONE) shape = Shapes.or(shape, ARMS.get(d));
                if (port(key, d)) shape = Shapes.or(shape, PANELS.get(d));
            }
            return shape;
        });
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(ModItems.WRENCH.get()) && player.mayBuild()) {
            var local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
            for (Direction d : Direction.values()) {
                if (port(state, d) && PANELS.get(d).bounds().inflate(0.001).contains(local)) {
                    Face replacement = connection(level.getBlockState(pos.relative(d)), d);
                    if (!level.isClientSide && level.setBlockAndUpdate(pos, state.setValue(FACES.get(d), replacement))
                            && !player.isCreative()) {
                        player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.PORT.get()));
                    }
                    return ItemInteractionResult.sidedSuccess(level.isClientSide);
                }
            }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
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
