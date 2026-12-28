package com.moyumora.quantum_engineering.item;

import com.moyumora.quantum_engineering.Config;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.AdjustableBlock;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.PortBlock;
import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import com.moyumora.quantum_engineering.block.SquareWellExciterEntity;
import com.moyumora.quantum_engineering.block.SwitchableBlock;
import com.moyumora.quantum_engineering.network.PipeNetwork;
import com.moyumora.quantum_engineering.registry.ModSounds;
import com.moyumora.quantum_engineering.well.WellLevels;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = QuantumEngineering.MODID)
public final class WrenchItem extends Item {
    public enum Mode {
        POINTER("pointer", ChatFormatting.GRAY), BREAK("break", ChatFormatting.RED),
        ROTATE("rotate", ChatFormatting.GREEN), SWITCH("switch", ChatFormatting.AQUA);

        final String key;
        final ChatFormatting color;
        Mode(String key, ChatFormatting color) {
            this.key = key;
            this.color = color;
        }

        Component label() {
            return Component.translatable("wrench.quantum_engineering." + key).withStyle(color);
        }
    }

    private static final String MODE = "quantum_engineering:mode";
    private static final DustParticleOptions WHITE = new DustParticleOptions(new Vector3f(1, 1, 1), 0.65F);
    private static final Map<Player, Long> NEXT_ACTION = new WeakHashMap<>();

    public WrenchItem(Properties properties) { super(properties); }

    public static Mode mode(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return Mode.POINTER;
        String key = data.copyTag().getString(MODE);
        return switch (key) {
            case "break" -> Mode.BREAK;
            case "rotate" -> Mode.ROTATE;
            case "switch" -> Mode.SWITCH;
            default -> Mode.POINTER;
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(mode(stack).label());
        tooltip.add(Component.translatable("wrench.quantum_engineering.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void cycle(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!(player.level() instanceof ServerLevel level) || player.isSpectator() || !player.isAlive()
                || !stack.is(ModItems.WRENCH.get())) return;
        Mode next = switch (mode(stack)) {
            case POINTER -> Mode.BREAK;
            case BREAK -> Mode.ROTATE;
            case ROTATE -> Mode.SWITCH;
            case SWITCH -> Mode.POINTER;
        };
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (next == Mode.POINTER) tag.remove(MODE);
            else tag.putString(MODE, next.key);
        });
        player.displayClientMessage(next.label(), true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.WRENCH_SWITCH.get(), SoundSource.PLAYERS, 0.8F, 1F);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        var level = context.getLevel();
        var pos = context.getClickedPos();
        Mode mode = mode(stack);
        if (mode == Mode.BREAK && !ownBlock(level, pos)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            var hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), pos, context.isInside());
            act(server, player, mode, hit);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static boolean ownBlock(Level level, BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getNamespace().equals(QuantumEngineering.MODID);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return mode(player.getMainHandItem()) == Mode.BREAK;
    }

    @SubscribeEvent
    public static void leftClick(LeftClickBlock event) {
        Player player = event.getEntity();
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.WRENCH.get())) return;
        // Only vanilla mining on foreign blocks uses attack packets, driven by held use.
        if (mode(stack) != Mode.BREAK || ownBlock(player.level(), event.getPos())) event.setCanceled(true);
    }

    private static void act(ServerLevel server, Player player, Mode mode, BlockHitResult hit) {
        var pos = hit.getBlockPos();
        if (player.isSpectator() || !player.canInteractWithBlock(pos, 1.0)
                || !server.mayInteract(player, pos) || !server.getWorldBorder().isWithinBounds(pos)) return;
        if (mode != Mode.POINTER && !player.mayBuild()) return;
        long now = server.getGameTime();
        if (now < NEXT_ACTION.getOrDefault(player, 0L)) return;
        NEXT_ACTION.put(player, now + (mode == Mode.BREAK ? 2 : 4));
        BlockState state = server.getBlockState(pos);
        Direction side = PipeBlock.hitSide(state, pos, hit);
        switch (mode) {
            case POINTER -> point(server, player, hit);
            case BREAK -> {
                if (PipeBlock.hitsPanel(state, pos, hit, side) && removePanel(server, pos, state, side, player)) {
                    if (server.getBlockState(pos) == state) return;
                    // A face change skips the normal break event for nearby players.
                    server.playSound(player, pos, ModSounds.PORT.getBreakSound(), SoundSource.BLOCKS,
                            1F, ModSounds.PORT.getPitch() * 0.8F);
                } else if (!(player instanceof ServerPlayer owner) || !owner.gameMode.destroyBlock(pos)
                        || server.getBlockState(pos) == state) {
                    return;
                }
                player.playNotifySound(ModSounds.WRENCH_BREAK.get(), SoundSource.BLOCKS, 0.85F, 1F);
            }
            case ROTATE -> {
                if (!(state.getBlock() instanceof AdjustableBlock machine)) return;
                var next = machine.turnWithWrench(state, hit.getDirection());
                if (next != state && server.setBlockAndUpdate(pos, next)) {
                    server.playSound(null, pos, ModSounds.WRENCH_ROTATE.get(), SoundSource.BLOCKS, 0.8F, 1F);
                }
            }
            case SWITCH -> {
                if (state.getBlock() instanceof SwitchableBlock machine) {
                    machine.switchMode(server, pos, state);
                } else if (PipeBlock.toggle(server, pos, side)) {
                    boolean open = !PipeBlock.closed(server.getBlockState(pos), side);
                    server.playSound(null, pos, (open ? ModSounds.PIPE_CONNECT : ModSounds.PIPE_DISCONNECT).get(),
                            SoundSource.BLOCKS, 0.6F, 1F);
                    player.displayClientMessage(Component.translatable("wrench.quantum_engineering."
                            + (open ? "connected" : "disconnected")), true);
                }
            }
        }
    }

    // The last independent panel goes through normal block breaking, including protection and loot.
    private static boolean removePanel(ServerLevel level, BlockPos pos, BlockState state, Direction side, Player player) {
        BlockState next;
        if (state.getBlock() instanceof PortBlock) {
            next = state.setValue(PortBlock.face(side), false);
            if (next.getShape(level, pos).isEmpty()) return false;
        } else {
            next = state.setValue(PipeBlock.FACES.get(side), PipeBlock.connection(level.getBlockState(pos.relative(side)), side));
        }
        if (level.setBlockAndUpdate(pos, next) && !player.isCreative()) {
            player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.PORT.get()));
        }
        return true;
    }

    private static void point(ServerLevel level, Player player, BlockHitResult hit) {
        Vec3 start = player.getEyePosition().add(player.getLookAngle().scale(0.35)).add(0, -0.25, 0);
        Vec3 end = hit.getLocation();
        int count = Math.clamp((int) (start.distanceTo(end) * 10), 2, 64);
        for (int i = 0; i <= count; i++) {
            Vec3 point = start.lerp(end, i / (double) count);
            level.sendParticles(WHITE, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
        var pos = hit.getBlockPos();
        var block = level.getBlockState(pos).getBlock();
        if (block instanceof PortBlock) {
            player.displayClientMessage(Component.translatable("message.quantum_engineering.no_pipe"), true);
        } else if (block instanceof PipeBlock) {
            var network = PipeNetwork.at(level, pos);
            var message = Component.translatable("message.quantum_engineering.ports",
                    network.portCount(), Config.MAX_PORTS_PER_NETWORK.getAsInt());
            if (network.overLimit()) message.withStyle(ChatFormatting.RED);
            player.displayClientMessage(message, true);
        } else if (level.getBlockEntity(pos) instanceof SquareWellExciterEntity machine) {
            player.displayClientMessage(wellInfo(machine.limits()), true);
        } else if (level.getBlockEntity(pos) instanceof QuantumBlockEntity entity && entity.branch() != null) {
            var branch = entity.branch();
            player.displayClientMessage(Component.translatable("message.quantum_engineering.probability",
                    branch.original().getBlock().getName(), branch.probability().toString()), true);
        }
    }

    private static Component wellInfo(WellLevels limits) {
        var message = Component.translatable("tooltip.quantum_engineering.square_well").withStyle(ChatFormatting.AQUA);
        if (limits.dimensions() == 0) {
            return message.append("  ").append(Component.translatable("gui.quantum_engineering.unformed").withStyle(ChatFormatting.RED));
        }
        int[] values = {limits.x(), limits.y(), limits.z()};
        for (int i = 0; i < limits.dimensions(); i++) {
            message.append("  ").append(Component.translatable("tooltip.quantum_engineering.level",
                    String.valueOf("XYZ".charAt(i)), values[i]).withStyle(ChatFormatting.WHITE));
        }
        return message;
    }
}
