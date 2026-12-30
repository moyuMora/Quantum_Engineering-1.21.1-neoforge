package com.moyumora.quantum_engineering.gametest;

import com.mojang.authlib.GameProfile;
import com.moyumora.quantum_engineering.Config;
import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.block.PortBlock;
import com.moyumora.quantum_engineering.block.ProbabilityTransferBlock;
import com.moyumora.quantum_engineering.block.PulseGeneratorBlock;
import com.moyumora.quantum_engineering.block.QuantumBlockEntity;
import com.moyumora.quantum_engineering.block.RemoteRepeaterBlock;
import com.moyumora.quantum_engineering.block.StepperMotorBlock;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.item.WrenchItem;
import com.moyumora.quantum_engineering.network.*;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.neoforged.neoforge.gametest.*;

import java.util.UUID;
import java.util.function.Consumer;

import static net.minecraft.core.Direction.*;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class PipeTests {
    private static void rightClick(Player player) {
        var hit = (BlockHitResult) player.pick(player.blockInteractionRange(), 1, false);
        player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    @GameTest(template = "empty")
    public static void rotationCooldown(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(4, 3, 4));
        var motor = ModBlocks.STEPPER_MOTOR.get().defaultBlockState().setValue(StepperMotorBlock.FACING, NORTH);
        level.setBlockAndUpdate(pos, motor);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
        WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
        player.moveTo(pos.getX() + .5, pos.getY() - 1.12, pos.getZ() - 2, 0, 0);
        rightClick(player);
        h.assertTrue(level.getBlockState(pos) == motor, "Turned around the motor shaft");
        player.moveTo(pos.getX() + .5, pos.getY() + 1.1, pos.getZ() + .5, 0, 90);
        rightClick(player);
        var turned = motor.setValue(StepperMotorBlock.FACING, WEST);
        h.assertTrue(level.getBlockState(pos) == turned, "Axial no-op blocked the next valid turn");
        rightClick(player);
        h.assertTrue(level.getBlockState(pos) == turned, "Successful turn ignored cooldown");
        h.runAfterDelay(5, () -> {
            rightClick(player);
            h.assertTrue(level.getBlockState(pos) == motor.setValue(StepperMotorBlock.FACING, SOUTH),
                    "Could not turn again after cooldown");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void switchMachines(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 3, 4));
        level.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
        for (var block : java.util.List.of(ModBlocks.PULSE_GENERATOR.get(), ModBlocks.REMOTE_REPEATER.get(),
                ModBlocks.STEPPER_MOTOR.get(), ModBlocks.TRANSFER.get())) {
            var state = block.defaultBlockState();
            level.setBlockAndUpdate(p, state);
            var player = h.makeMockPlayer(GameType.SURVIVAL);
            var wrench = new ItemStack(ModItems.WRENCH.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
            for (int i = 0; i < 3; i++) WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
            player.moveTo(p.getX() + .2, p.getY() + 1.1, p.getZ() + .5, 0, 90);
            rightClick(player);
            var expected = state.is(ModBlocks.TRANSFER.get()) ? state.cycle(ProbabilityTransferBlock.REVERSED)
                    : state.is(ModBlocks.PULSE_GENERATOR.get()) ? state.cycle(PulseGeneratorBlock.AUTOMATIC)
                    : state.is(ModBlocks.REMOTE_REPEATER.get()) ? state.cycle(RemoteRepeaterBlock.SIDE_INPUT)
                    : state.cycle(StepperMotorBlock.CLOCKWISE);
            h.assertTrue(level.getBlockState(p) == expected, "Switch failed away from torch on " + block);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void registryNames(GameTestHelper h) {
        var pipe = ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "b36_pipe");
        var port = pipe.withPath("b36_port");
        h.assertTrue(pipe.equals(BuiltInRegistries.BLOCK.getKey(ModBlocks.PIPE.get())), "Pipe block ID");
        h.assertTrue(pipe.equals(BuiltInRegistries.ITEM.getKey(ModBlocks.PIPE.get().asItem())), "Pipe item ID");
        h.assertTrue(port.equals(BuiltInRegistries.BLOCK.getKey(ModBlocks.PORT.get())), "Port block ID");
        h.assertTrue(port.equals(BuiltInRegistries.ITEM.getKey(ModItems.PORT.get())), "Port item ID");
        h.succeed();
    }

    private static BlockState pipe(Direction... faces) {
        var state = ModBlocks.PIPE.get().defaultBlockState();
        for (Direction d : faces) state = state.setValue(PipeBlock.FACES.get(d), PipeBlock.Face.PORT);
        return state;
    }

    private static void power(ServerLevel level, BlockPos pos, Direction d) {
        level.setBlockAndUpdate(pos, Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, d));
        level.setBlockAndUpdate(pos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
    }

    private static BlockPos setup(GameTestHelper h, Block input) {
        ServerLevel level = h.getLevel();
        BlockPos p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, pipe(WEST, NORTH, SOUTH));
        level.setBlockAndUpdate(p.west(), input.defaultBlockState());
        power(level, p.west(2), EAST);
        return p;
    }

    @GameTest(template = "empty")
    public static void simultaneousMerge(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.GOLD_BLOCK);
        h.runAfterDelay(6, () -> {
            level.setBlockAndUpdate(p, pipe(EAST, NORTH, SOUTH));
            power(level, p.north(2), SOUTH);
            power(level, p.south(2), NORTH);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.GOLD_BLOCK), "Two pistons failed to merge");
            h.assertTrue(level.getBlockState(p.north()).is(Blocks.PISTON_HEAD)
                    && level.getBlockState(p.south()).is(Blocks.PISTON_HEAD), "Both pistons must extend");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void simultaneousConflict(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.GOLD_BLOCK);
        level.setBlockAndUpdate(p.north(), Blocks.GOLD_BLOCK.defaultBlockState());
        power(level, p.north(2), SOUTH);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.north()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK)
                    && level.isEmptyBlock(p.south()), "Unrelated equal blocks must not merge");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void simultaneousExtraExit(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.GOLD_BLOCK);
        h.runAfterDelay(6, () -> {
            level.setBlockAndUpdate(p, pipe(EAST, UP, NORTH, SOUTH));
            power(level, p.north(2), SOUTH);
            power(level, p.south(2), NORTH);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(branch(h, p.north()).equals(branch(h, p.south()))
                    && level.isEmptyBlock(p.east()) && level.isEmptyBlock(p.above()), "Multiple exits must block merge");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void splitAgain(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.DIAMOND_BLOCK);
        var q = p.north().east();
        h.runAfterDelay(6, () -> {
            level.setBlockAndUpdate(q, pipe(WEST, UP, EAST));
            power(level, p.north().west(), EAST);
        });
        h.runAfterDelay(12, () -> {
            var quarter = branch(h, q.east());
            h.assertTrue(quarter.probability().equals(Fraction.ONE.divide(4))
                    && quarter.equals(branch(h, q.above()))
                    && QuantumData.get(level).valid(level, q.east(), quarter), "Bad recursive split");
            level.removeBlock(p.north().west().below(), false);
        });
        h.runAfterDelay(18, () -> {
            h.assertTrue(branch(h, p.north()).equals(branch(h, p.south())), "Expected two halves");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void portMountSound(GameTestHelper h) {
        var level = h.getLevel();
        var local = new BlockPos(4, 2, 4);
        var p = h.absolutePos(local);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PORT.get(), 4));
        var sounds = new java.util.ArrayList<BlockPos>();
        Consumer<PlayLevelSoundEvent.AtPosition> listen = event -> {
            if (event.getLevel() == level && event.getSound().value() == ModSounds.PORT.getPlaceSound()) {
                sounds.add(BlockPos.containing(event.getPosition()));
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listen);
        try {
            level.setBlockAndUpdate(p, pipe());
            var hit = new BlockHitResult(p.getCenter().relative(UP, .125), UP, p, false);
            h.useBlock(local, player, hit);
            h.assertTrue(sounds.size() == 1 && sounds.getFirst().equals(p), "Expected one mount sound at the pipe");
            level.setBlockAndUpdate(p.above(), Blocks.STONE.defaultBlockState());
            h.useBlock(local, player, hit);
            h.assertTrue(sounds.size() == 1, "Occupied face played mount sound");
            level.setBlockAndUpdate(p, ModBlocks.PORT.get().defaultBlockState());
            h.useBlock(local, player, hit);
            h.assertTrue(sounds.size() == 2 && PipeBlock.port(level.getBlockState(p), UP), "Extra panel sound");
            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
            level.removeBlock(p.above(), false);
            h.useBlock(local, player, hit);
            h.assertTrue(sounds.size() == 3 && sounds.getLast().equals(p.above()) && level.getBlockState(p.above()).is(ModBlocks.PORT.get()),
                    "Standalone placement must only use the normal block sound");
        } finally {
            NeoForge.EVENT_BUS.unregister(listen);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void installAndRemove(GameTestHelper h) {
        var level = h.getLevel();
        var local = new BlockPos(4, 2, 4);
        var p = h.absolutePos(local);
        level.setBlockAndUpdate(p, pipe());
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PORT.get(), 6));
        for (Direction d : Direction.values()) {
            var hit = new BlockHitResult(p.getCenter().relative(d, 0.125), d, p, false);
            h.useBlock(local, player, hit);
            h.assertTrue(PipeBlock.port(level.getBlockState(p), d), "Failed mounting " + d);
        }
        h.assertTrue(player.getMainHandItem().isEmpty(), "Port consumption");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        player.moveTo(p.getX() + .5, p.getY() + 1.1, p.getZ() + .5, 0, 90);
        var wrench = player.getMainHandItem();
        wrench.use(level, player, InteractionHand.MAIN_HAND);
        h.assertTrue(WrenchItem.mode(wrench) == WrenchItem.Mode.POINTER, "Ordinary use cycled the mode");
        NeoForge.EVENT_BUS.post(new LeftClickBlock(player, p, UP, LeftClickBlock.Action.START));
        h.assertTrue(PipeNetwork.at(level, p).ports().size() == 6, "Pointer broke panel");
        WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
        h.assertTrue(WrenchItem.mode(wrench) == WrenchItem.Mode.BREAK, "Break mode");
        h.runAfterDelay(6, () -> {
            NeoForge.EVENT_BUS.post(new LeftClickBlock(player, p, UP, LeftClickBlock.Action.START));
            h.assertTrue(PipeNetwork.at(level, p).ports().size() == 6, "Left click removed a panel in break mode");
            rightClick(player);
            h.assertTrue(PipeNetwork.at(level, p).ports().size() == 5 && !PipeBlock.port(level.getBlockState(p), UP),
                    "Wrong wrench target");
            player.moveTo(p.getX() + 2, p.getY() - 1.12, p.getZ() + .5, 90, 0);
            rightClick(player);
            h.assertTrue(PipeBlock.port(level.getBlockState(p), EAST), "Cooldown failed");
            WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
            h.assertTrue(WrenchItem.mode(wrench) == WrenchItem.Mode.ROTATE, "Rotate mode");
            WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
            h.assertTrue(WrenchItem.mode(wrench) == WrenchItem.Mode.SWITCH, "Switch mode");
            WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
            h.assertTrue(WrenchItem.mode(wrench) == WrenchItem.Mode.POINTER, "Cycle modes");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void wrenchBreakTargets(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        for (var mode : java.util.List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "wrench_target"));
            player.setGameMode(mode);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
            WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
            player.moveTo(p.getX() + .5, p.getY() + 1.1, p.getZ() + .5, 0, 90);
            for (var block : java.util.List.of(Blocks.STONE, Blocks.GLASS, Blocks.TNT)) {
                level.setBlockAndUpdate(p, block.defaultBlockState());
                var attack = NeoForge.EVENT_BUS.post(new LeftClickBlock(player, p, UP, LeftClickBlock.Action.START));
                h.assertTrue(attack.isCanceled() && !player.gameMode.destroyBlock(p), "Vanilla mining allowed " + block);
                rightClick(player);
                rightClick(player);
                h.assertTrue(level.getBlockState(p).is(block), "Wrench broke " + block + " in " + mode);
            }
            level.setBlockAndUpdate(p, pipe());
            rightClick(player);
            h.assertTrue(level.isEmptyBlock(p), "Wrench failed to break a mod block in " + mode);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void wrenchBreakInterval(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, pipe(UP));
        var next = p.east(2);
        level.setBlockAndUpdate(next, pipe(UP));
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
        player.moveTo(p.getX() + .5, p.getY() + 1.1, p.getZ() + .5, 0, 90);
        rightClick(player);
        h.assertTrue(!PipeBlock.port(level.getBlockState(p), UP), "First break failed");
        player.moveTo(next.getX() + .5, next.getY() + 1.1, next.getZ() + .5, 0, 90);
        h.runAfterDelay(1, () -> {
            rightClick(player);
            h.assertTrue(PipeBlock.port(level.getBlockState(next), UP), "Broke a second panel after only one tick");
        });
        h.runAfterDelay(2, () -> {
            rightClick(player);
            h.assertTrue(level.getBlockState(next) == pipe(), "Expected the second break after two ticks");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void wrenchKeepsPanels(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, pipe(WEST, EAST, DOWN));
        level.setBlockAndUpdate(p.north(), pipe(NORTH));
        h.assertTrue(PipeNetwork.at(level, p).ports().size() == 4, "Initial network");
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "pipe_wrench"));
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
        player.moveTo(p.getX() + .5, p.getY() + 1.1, p.getZ() + .5, 0, 90);
        rightClick(player);
        var result = level.getBlockState(p);
        h.assertTrue(result.is(ModBlocks.PORT.get()), "Pipe was not converted to a panel block");
        for (Direction d : Direction.values()) {
            h.assertTrue(PipeBlock.port(result, d) == (d == WEST || d == EAST || d == DOWN), "Wrong panel on " + d);
        }
        h.assertTrue(PipeNetwork.at(level, p).ports().isEmpty()
                && PipeNetwork.at(level, p.north()).ports().size() == 1, "Stale network after pipe removal");
        checkDrops(h, p, 0);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void ordinaryMiningDropsPanels(GameTestHelper h) {
        var level = h.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "pipe_miner"));
        player.setGameMode(GameType.SURVIVAL);
        for (int i = 0; i < 2; i++) {
            var p = h.absolutePos(new BlockPos(4 + i * 5, 2, 4));
            level.setBlockAndUpdate(p, pipe(EAST, UP, DOWN));
            player.setItemInHand(InteractionHand.MAIN_HAND, i == 0 ? ItemStack.EMPTY : new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(player.gameMode.destroyBlock(p) && level.isEmptyBlock(p), "Mining left panels behind");
            checkDrops(h, p, 3);
        }
        h.succeed();
    }

    private static void checkDrops(GameTestHelper h, BlockPos pos, int panels) {
        var stacks = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1))
                .stream().map(ItemEntity::getItem).toList();
        int pipes = stacks.stream().filter(s -> s.is(ModItems.PIPE.get())).mapToInt(ItemStack::getCount).sum();
        int ports = stacks.stream().filter(s -> s.is(ModItems.PORT.get())).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(pipes == 1 && ports == panels, "Unexpected drops: " + pipes + " pipes, " + ports + " panels");
    }

    @GameTest(template = "empty")
    public static void chainPushLimit(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(3, 2, 3));
        for (int count : new int[]{10, 11}) {
            var first = p.south((count - 10) * 3);
            var second = first.east(2);
            level.setBlockAndUpdate(first, pipe(WEST, EAST));
            level.setBlockAndUpdate(second, pipe(WEST, EAST));
            level.setBlockAndUpdate(first.west(), Blocks.GOLD_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(first.east(), Blocks.IRON_BLOCK.defaultBlockState());
            for (int i = 1; i <= count; i++) level.setBlockAndUpdate(second.east(i), Blocks.STONE.defaultBlockState());
            power(level, first.west(2), EAST);
        }
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(p.east(3)).is(Blocks.IRON_BLOCK)
                    && level.getBlockState(p.east(13)).is(Blocks.STONE), "12 across networks should pass");
            var blocked = p.south(3);
            h.assertTrue(level.getBlockState(blocked.west()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(blocked.east()).is(Blocks.IRON_BLOCK)
                    && level.isEmptyBlock(blocked.east(14)), "13 across networks must fail atomically");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sameNetworkReentry(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, pipe(WEST, EAST, UP));
        level.setBlockAndUpdate(p.east(2), pipe(WEST));
        for (int i = 0; i < 3; i++) level.setBlockAndUpdate(p.south().east(i), pipe());
        level.setBlockAndUpdate(p.west(), Blocks.GOLD_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(), Blocks.IRON_BLOCK.defaultBlockState());
        power(level, p.west(2), EAST);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.isEmptyBlock(p.above()) && level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(p.east()).is(Blocks.IRON_BLOCK), "Same-network entry leaked a branch");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void chainedNetworks(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        for (int x : new int[]{0, 2, 5}) level.setBlockAndUpdate(p.east(x), pipe(WEST, EAST));
        level.setBlockAndUpdate(p.west(), Blocks.GOLD_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(), Blocks.DIAMOND_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(3), Blocks.IRON_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(4), Blocks.STONE.defaultBlockState());
        power(level, p.west(2), EAST);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(p.east(3)).is(Blocks.DIAMOND_BLOCK)
                    && level.getBlockState(p.east(4)).is(Blocks.IRON_BLOCK)
                    && level.getBlockState(p.east(6)).is(Blocks.STONE), "Three-network push changed order");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void adjacentAndEmptyGap(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        for (int gap = 0; gap <= 1; gap++) {
            var a = p.south(3 * gap);
            var b = a.east(1 + gap);
            level.setBlockAndUpdate(a, pipe(WEST, EAST));
            level.setBlockAndUpdate(b, pipe(WEST, EAST));
            level.setBlockAndUpdate(a.west(), Blocks.GOLD_BLOCK.defaultBlockState());
            h.assertTrue(PipeNetwork.at(level, a).ports().size() == 2, "Adjacent panels merged networks");
            power(level, a.west(2), EAST);
        }
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK) && level.isEmptyBlock(p.east(2)),
                    "Touching panels illegally forwarded a block");
            h.assertTrue(level.getBlockState(p.south(3).east()).is(Blocks.GOLD_BLOCK)
                    && level.isEmptyBlock(p.south(3).east(3)), "Empty output gap was skipped");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void rejectReentry(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        // A -> B -> A, returning through a different pipe of the original component.
        level.setBlockAndUpdate(p, pipe(WEST, EAST));
        level.setBlockAndUpdate(p.south(), pipe());
        level.setBlockAndUpdate(p.south(2), pipe(EAST));
        level.setBlockAndUpdate(p.east(2), pipe(WEST));
        level.setBlockAndUpdate(p.east(2).south(), pipe());
        level.setBlockAndUpdate(p.east(2).south(2), pipe(WEST));
        level.setBlockAndUpdate(p.west(), Blocks.GOLD_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p.east().south(2), Blocks.IRON_BLOCK.defaultBlockState());
        power(level, p.west(2), EAST);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK)
                    && level.getBlockState(p.east()).is(Blocks.STONE)
                    && level.getBlockState(p.east().south(2)).is(Blocks.IRON_BLOCK), "Cyclic push partly applied");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void installPipeFromAdjacentBlock(GameTestHelper h) {
        var level = h.getLevel();
        var local = new BlockPos(4, 2, 4);
        var p = h.absolutePos(local);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        level.setBlockAndUpdate(p, ModBlocks.PORT.get().defaultBlockState().setValue(PortBlock.face(SOUTH), true));
        level.setBlockAndUpdate(p.west(), pipe(WEST));
        level.setBlockAndUpdate(p.east(), pipe().setValue(PipeBlock.FACES.get(WEST), PipeBlock.Face.CLOSED));
        h.assertTrue(PipeNetwork.at(level, p).ports().isEmpty(), "Standalone panels joined an adjacent pipe");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PIPE.get(), 2));
        h.useBlock(local.west(), player, new BlockHitResult(p.west().getCenter().relative(EAST, .125), EAST, p.west(), false));
        var state = level.getBlockState(p);
        h.assertTrue(state.is(ModBlocks.PIPE.get()), "Cannot install pipe between two panels from adjacent pipe");
        h.assertTrue(PipeBlock.port(state, NORTH) && PipeBlock.port(state, SOUTH), "Lost a panel");
        h.assertTrue(state.getValue(PipeBlock.FACES.get(WEST)) == PipeBlock.Face.LINK
                && state.getValue(PipeBlock.FACES.get(EAST)) == PipeBlock.Face.NONE, "Incorrect neighbor links");
        h.assertTrue(PipeNetwork.at(level, p).ports().size() == 3, "Stale standalone network");
        h.assertTrue(player.getMainHandItem().getCount() == 1, "Expected one consumed pipe");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void installPipeInEveryPanelLayout(GameTestHelper h) {
        var level = h.getLevel();
        var local = new BlockPos(4, 2, 4);
        var p = h.absolutePos(local);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        for (int mask = 1; mask < 64; mask++) {
            var panels = ModBlocks.PORT.get().defaultBlockState();
            for (Direction d : Direction.values()) {
                panels = panels.setValue(PortBlock.face(d), (mask & (1 << d.ordinal())) != 0);
            }
            level.setBlockAndUpdate(p, panels);
            h.assertTrue(!PipeNetwork.at(level, p).canTransfer(), "Active without a pipe, mask " + mask);
            var face = Direction.values()[Integer.numberOfTrailingZeros(mask)];
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PIPE.get()));
            h.useBlock(local, player, new BlockHitResult(p.getCenter().relative(face, .5), face, p, false));
            var placed = level.getBlockState(p);
            h.assertTrue(placed.is(ModBlocks.PIPE.get()) && player.getMainHandItem().isEmpty(), "Placement mask " + mask);
            for (Direction d : Direction.values()) {
                h.assertTrue(PipeBlock.port(placed, d) == PipeBlock.port(panels, d), "Changed " + d + " mask " + mask);
            }
            h.assertTrue(PipeNetwork.at(level, p).ports().size() == Integer.bitCount(mask), "Count mask " + mask);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void pickPanelOrPipe(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        var player = h.makeMockPlayer(GameType.CREATIVE);
        for (Direction face : Direction.values()) {
            var side = face.getAxis() == Direction.Axis.Y ? EAST : UP;
            var state = pipe(face, face.getOpposite());
            level.setBlockAndUpdate(p, state);
            var front = new BlockHitResult(p.getCenter().relative(face, .5), face, p, false);
            var back = new BlockHitResult(p.getCenter().relative(face, .375).relative(side, .25), face.getOpposite(), p, false);
            var arm = new BlockHitResult(p.getCenter().relative(face, .25).relative(side, .125), side, p, false);
            var core = new BlockHitResult(p.getCenter().relative(side, .125), side, p, false);
            for (var hit : java.util.List.of(front, back, arm, core)) {
                var expected = hit == front || hit == back ? ModItems.PORT.get() : ModItems.PIPE.get();
                h.assertTrue(state.getCloneItemStack(hit, level, p, player).is(expected), "Wrong pick for " + hit);
                var debug = PipeBlock.targetedState(state, hit);
                h.assertTrue(debug.getBlock().asItem() == expected, "F3 disagrees with pick result for " + hit);
                if (debug.is(ModBlocks.PORT.get())) {
                    for (Direction d : Direction.values()) {
                        h.assertTrue(debug.getValue(PortBlock.face(d)) == PipeBlock.port(state, d), "Wrong F3 face " + d);
                    }
                } else h.assertTrue(debug == state, "F3 changed pipe properties");
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void sneakPlaceBesidePanels(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "pipe_builder"));
        player.setGameMode(GameType.CREATIVE);
        player.setShiftKeyDown(true);
        var panels = ModBlocks.PORT.get().defaultBlockState().setValue(PortBlock.face(SOUTH), true);
        level.setBlockAndUpdate(p, panels);
        level.setBlockAndUpdate(p.south(), panels);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PIPE.get()));
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(p.getCenter().relative(SOUTH, .5), SOUTH, p, false));
        h.assertTrue(level.getBlockState(p) == panels && level.getBlockState(p.south()) == pipe(NORTH, SOUTH),
                "Sneaking must install in the adjacent panel cell");
        h.assertTrue(player.getMainHandItem().getCount() == 1, "Consumed creative pipe");
        h.succeed();
    }

    // Five faces on the first pipe, four on the middle pipe, five on the last.
    private static void fullNetwork(ServerLevel level, BlockPos p) {
        level.setBlockAndUpdate(p, pipe(WEST, UP, DOWN, NORTH, SOUTH));
        level.setBlockAndUpdate(p.east(), pipe(UP, DOWN, NORTH, SOUTH));
        level.setBlockAndUpdate(p.east(2), pipe(EAST, UP, DOWN, NORTH, SOUTH));
    }

    @GameTest(template = "empty")
    public static void networkPortLimit(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        fullNetwork(level, p);
        level.setBlockAndUpdate(p.west(), Blocks.GOLD_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(3), Blocks.OBSIDIAN.defaultBlockState());
        var piston = p.west(2);
        level.setBlockAndUpdate(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, EAST));
        int previous = Config.MAX_PORTS_PER_NETWORK.getAsInt();
        try {
            Config.MAX_PORTS_PER_NETWORK.set(13);
            var network = PipeNetwork.at(level, p);
            h.assertTrue(network.portCount() == 14 && network.overLimit(), "Blocked port must still count");
            var resolver = new PistonStructureResolver(level, piston, EAST, true);
            h.assertTrue(resolver.resolve() && !PistonTransfer.push(level, piston, resolver), "Accepted 14/13");
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK) && level.isEmptyBlock(p.above()), "Partial push");
            Config.MAX_PORTS_PER_NETWORK.set(14);
            h.assertTrue(!network.overLimit(), "Cached network ignored config change");
            Config.MAX_PORTS_PER_NETWORK.set(13);
            level.setBlockAndUpdate(p.east(2), pipe(UP, DOWN, NORTH, SOUTH));
            h.assertTrue(PipeNetwork.at(level, p).portCount() == 13 && PistonTransfer.push(level, piston, resolver),
                    "13/13 did not resume after removing one panel");
            h.assertTrue(branch(h, p.above()).probability().equals(Fraction.ONE.divide(12)), "Missing exit at limit");
            level.setBlockAndUpdate(p.east(2), pipe(EAST, UP, DOWN, NORTH, SOUTH));
            h.assertTrue(!PistonTransfer.pull(level, p, WEST) && level.isEmptyBlock(p.west()), "Pulled through 14/13");
            h.assertTrue(branch(h, p.above()).probability().equals(Fraction.ONE.divide(12)), "Changed blocked branch");
            level.setBlockAndUpdate(p.east(2), pipe(UP, DOWN, NORTH, SOUTH));
            h.assertTrue(PistonTransfer.pull(level, p, WEST) && level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK),
                    "Failed to merge after restoring 13/13");
        } finally {
            Config.MAX_PORTS_PER_NETWORK.set(previous);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void chainedNetworkPortLimit(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, pipe(WEST, EAST));
        level.setBlockAndUpdate(p.west(), Blocks.GOLD_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(), Blocks.IRON_BLOCK.defaultBlockState());
        fullNetwork(level, p.east(2));
        power(level, p.west(2), EAST);
        h.runAfterDelay(6, () -> {
            if (Config.MAX_PORTS_PER_NETWORK.getAsInt() < 14) {
                h.assertTrue(level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK)
                        && level.getBlockState(p.east()).is(Blocks.IRON_BLOCK)
                        && !level.getBlockState(p.west(2)).getValue(PistonBaseBlock.EXTENDED)
                        && level.isEmptyBlock(p.east(2).above()), "Partial move into oversized downstream network");
            } else {
                h.assertTrue(level.getBlockState(p.east()).is(Blocks.GOLD_BLOCK), "Raised limit ignored");
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void pointerWellLevels(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "well_pointer")) {
            Component message;
            @Override public void displayClientMessage(Component text, boolean actionBar) {
                if (actionBar) message = text;
            }
        };
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        player.moveTo(p.getX() + .5, p.getY() + 1.1, p.getZ() + .5, 0, 90);
        level.setBlockAndUpdate(p, ModBlocks.EXCITER.get().defaultBlockState());
        level.setBlockAndUpdate(p.east(), ModBlocks.FRAME.get().defaultBlockState());
        level.setBlockAndUpdate(p.east(2), ModBlocks.FRAME.get().defaultBlockState());
        level.setBlockAndUpdate(p.east(3), ModBlocks.POTENTIAL_BARRIER_WALL.get().defaultBlockState());
        h.runAfterDelay(3, () -> {
            NeoForge.EVENT_BUS.post(new LeftClickBlock(player, p, UP, LeftClickBlock.Action.START));
            h.assertTrue(player.message == null, "Pointer triggered on attack");
            rightClick(player);
            h.assertTrue(player.message != null && player.message.getString().contains("X")
                    && player.message.getString().contains("2") && player.message.getSiblings().size() == 2,
                    "Missing level information or inactive axes shown");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void pointerPortCount(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        fullNetwork(level, p);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "pipe_pointer")) {
            Component message;
            @Override
            public void displayClientMessage(Component text, boolean actionBar) {
                if (actionBar) message = text;
            }
        };
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        player.moveTo(p.getX() + .5, p.getY() + 1.1, p.getZ() + .5, 0, 90);
        rightClick(player);
        int max = Config.MAX_PORTS_PER_NETWORK.getAsInt();
        h.assertTrue(player.message != null && player.message.getString().contains("14/" + max), "Missing port count");
        h.assertTrue(TextColor.fromLegacyFormat(ChatFormatting.RED).equals(player.message.getStyle().getColor())
                == (14 > max), "Wrong warning color");
        level.setBlockAndUpdate(p, ModBlocks.PORT.get().defaultBlockState().setValue(PortBlock.face(UP), true));
        h.runAfterDelay(5, () -> {
            rightClick(player);
            h.assertTrue(Component.translatable("message.quantum_engineering.no_pipe").equals(player.message),
                    "Standalone panels should prompt for a pipe");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void standalonePanels(GameTestHelper h) {
        var level = h.getLevel();
        var support = new BlockPos(4, 2, 4);
        var first = h.absolutePos(support);
        var p = first.east();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PORT.get(), 2));
        level.setBlockAndUpdate(first, Blocks.STONE.defaultBlockState());
        h.useBlock(support, player, new BlockHitResult(first.getCenter().relative(EAST, .5), EAST, first, false));
        level.removeBlock(first, false);
        h.assertTrue(level.getBlockState(p).getBlock() instanceof PortBlock
                && PipeBlock.port(level.getBlockState(p), WEST), "Missing independent panel");
        h.useBlock(support.east(), player, new BlockHitResult(p.getCenter().relative(WEST, .375), EAST, p, false));
        h.assertTrue(PipeBlock.port(level.getBlockState(p), EAST) && PipeNetwork.at(level, p).ports().isEmpty(),
                "Standalone panels must not form a network");
        level.setBlockAndUpdate(first, Blocks.IRON_BLOCK.defaultBlockState());
        power(level, first.west(), EAST);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(first).is(Blocks.IRON_BLOCK) && level.isEmptyBlock(p.east())
                    && !level.getBlockState(first.west()).getValue(PistonBaseBlock.EXTENDED), "Bare panels accepted input");
            h.assertTrue(!PistonTransfer.pull(level, p, EAST), "Bare panels allowed a pull");
            level.removeBlock(first.west().below(), false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PIPE.get()));
            h.useBlock(support.east(), player, new BlockHitResult(p.getCenter().relative(WEST, .375), EAST, p, false));
            h.assertTrue(level.getBlockState(p).is(ModBlocks.PIPE.get())
                    && PipeNetwork.at(level, p).ports().size() == 2, "Lost panels on upgrade");
            level.setBlockAndUpdate(first.west().below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.IRON_BLOCK), "No transfer after installing a pipe");
            level.removeBlock(first.west().below(), false);
        });
        h.runAfterDelay(18, () -> {
            h.assertTrue(level.getBlockState(first).is(Blocks.IRON_BLOCK) && level.isEmptyBlock(p.east()),
                    "No pull after installing a pipe");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void wrenchAdjustmentSounds(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 3, 4));
        level.setBlockAndUpdate(p, pipe());
        level.setBlockAndUpdate(p.east(), pipe().setValue(PipeBlock.FACES.get(WEST), PipeBlock.Face.LINK));
        var sounds = new java.util.ArrayList<SoundEvent>();
        Consumer<PlayLevelSoundEvent.AtPosition> listen = event -> {
            if (event.getLevel() == level && BlockPos.containing(event.getPosition()).equals(p)) {
                sounds.add(event.getSound().value());
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listen);
        try {
            // Use a fresh player for each action, then click twice to test the cooldown.
            for (int step = 0; step < 4; step++) {
                var player = h.makeMockPlayer(GameType.SURVIVAL);
                var wrench = new ItemStack(ModItems.WRENCH.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
                WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
                WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
                if (step != 2) WrenchItem.cycle(player, InteractionHand.MAIN_HAND);
                if (step == 2) level.setBlockAndUpdate(p, ModBlocks.PROBABILITY.get().defaultBlockState());
                if (step == 3) level.setBlockAndUpdate(p, pipe()); // No upper neighbor.
                if (step == 1) {
                    player.moveTo(p.getX() + .94, p.getY() + .5 - player.getEyeHeight(), p.getZ() + .5, 90, 0);
                    player.setYHeadRot(90);
                } else {
                    player.moveTo(p.getX() + (step == 0 ? .85 : .5), p.getY() + 1.1, p.getZ() + .5, 0, 90);
                }
                for (int click = 0; click < 2; click++) {
                    rightClick(player);
                }
            }
            h.assertTrue(sounds.equals(java.util.List.of(ModSounds.PIPE_DISCONNECT.get(), ModSounds.PIPE_CONNECT.get(),
                    ModSounds.WRENCH_ROTATE.get())), "Expected one sound per successful adjustment");
        } finally {
            NeoForge.EVENT_BUS.unregister(listen);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void adjustLink(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, pipe(WEST));
        level.setBlockAndUpdate(p.east(), pipe(EAST));
        h.assertTrue(PipeNetwork.at(level, p).ports().size() == 2, "Initial network");
        h.assertTrue(PipeBlock.toggle(level, p, EAST), "Disconnect");
        h.assertTrue(PipeNetwork.at(level, p.east()).ports().size() == 1
                && PipeNetwork.at(level, p).ports().size() == 1, "Disconnected graph still reachable");
        h.assertTrue(PipeBlock.toggle(level, p.east(), WEST)
                && PipeNetwork.at(level, p).ports().size() == 2, "Reconnect from reverse side");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void playerBreak(GameTestHelper h) {
        observe(h, false);
    }

    @GameTest(template = "empty")
    public static void explosionBreak(GameTestHelper h) {
        observe(h, true);
    }

    private static void observe(GameTestHelper h, boolean blast) {
        var level = h.getLevel();
        var p = setup(h, Blocks.DIAMOND_BLOCK);
        h.runAfterDelay(6, () -> {
            var pos = p.north();
            var state = level.getBlockState(pos);
            h.assertTrue(state.getCollisionShape(level, pos).isEmpty(), "Quantum collision");
            if (blast) {
                var explosion = new Explosion(level, null, pos.getX(), pos.getY(), pos.getZ(), 1, false,
                        Explosion.BlockInteraction.DESTROY);
                state.onExplosionHit(level, pos, explosion, (drop, at) -> Block.popResource(level, at, drop));
            } else {
                state.onDestroyedByPlayer(level, pos, h.makeMockPlayer(GameType.SURVIVAL), true, level.getFluidState(pos));
            }
            int drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                    item -> item.getItem().is(Blocks.DIAMOND_BLOCK.asItem())).size();
            int restored = level.getBlockState(p.south()).is(Blocks.DIAMOND_BLOCK) ? 1 : 0;
            h.assertTrue(drops + restored == 1 && level.isEmptyBlock(pos)
                    && !level.getBlockState(p.south()).is(ModBlocks.QUANTUM.get()), "Invalid observation result");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void partialMerge(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.DIAMOND_BLOCK);
        level.setBlockAndUpdate(p, pipe(WEST, NORTH, SOUTH, EAST));
        h.runAfterDelay(6, () -> {
            h.assertTrue(branch(h, p.east()).probability().equals(Fraction.ONE.divide(3)), "Expected a third");
            power(level, p.east().below(), UP);
        });
        h.runAfterDelay(12, () -> level.removeBlock(p.west(2).below(), false));
        h.runAfterDelay(18, () -> {
            var merged = branch(h, p.west());
            var other = branch(h, p.east().above());
            h.assertTrue(merged.probability().equals(Fraction.parse("2/3"))
                    && other.probability().equals(Fraction.parse("1/3"))
                    && QuantumData.get(level).valid(level, p.west(), merged), "Partial merge lost probability");
            level.destroyBlock(p.west(), true);
            int drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(p.west()).inflate(1),
                    item -> item.getItem().is(Blocks.DIAMOND_BLOCK.asItem())).size();
            int restored = level.getBlockState(p.east().above()).is(Blocks.DIAMOND_BLOCK) ? 1 : 0;
            h.assertTrue(drops + restored == 1, "Unequal weights must still yield one result");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void noExit(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.STONE);
        level.setBlockAndUpdate(p.north(), Blocks.OBSIDIAN.defaultBlockState());
        level.setBlockAndUpdate(p.south(), Blocks.BEDROCK.defaultBlockState());
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.STONE)
                    && !level.getBlockState(p.west(2)).getValue(PistonBaseBlock.EXTENDED), "Input lost without exits");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void mixedPull(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.IRON_BLOCK);
        h.runAfterDelay(6, () -> {
            level.setBlockAndUpdate(p, pipe(WEST, NORTH, SOUTH, EAST));
            level.setBlockAndUpdate(p.east(), Blocks.IRON_BLOCK.defaultBlockState());
            level.removeBlock(p.west(2).below(), false);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.IRON_BLOCK) && level.isEmptyBlock(p.west())
                    && branch(h, p.north()).equals(branch(h, p.south())), "Mixed inputs must not pull");
            h.succeed();
        });
    }

    private static Branch branch(GameTestHelper h, BlockPos pos) {
        h.assertTrue(h.getLevel().getBlockEntity(pos) instanceof QuantumBlockEntity, "Missing branch " + pos);
        return ((QuantumBlockEntity) h.getLevel().getBlockEntity(pos)).branch();
    }

    @GameTest(template = "empty")
    public static void splitSavePull(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos p = setup(h, Blocks.GOLD_BLOCK);
        h.runAfterDelay(6, () -> {
            Branch north = branch(h, p.north());
            h.assertTrue(north.equals(branch(h, p.south())) && north.probability().equals(Fraction.ONE.divide(2)), "Bad split");
            var tag = QuantumData.get(level).save(new CompoundTag(), level.registryAccess());
            h.assertTrue(QuantumData.load(tag, level.registryAccess()).valid(level, p.north(), north), "Save roundtrip");
            level.removeBlock(p.west(2).below(), false);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.GOLD_BLOCK), "Failed to merge");
            h.assertTrue(level.isEmptyBlock(p.north()) && level.isEmptyBlock(p.south()), "Leftover branch");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void blockedPortAndSinglePull(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.STONE);
        level.setBlockAndUpdate(p.north(), Blocks.OBSIDIAN.defaultBlockState());
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.south()).is(Blocks.STONE), "One exit must produce original");
            level.removeBlock(p.west(2).below(), false);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.STONE) && level.isEmptyBlock(p.south()), "Single pull");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void moveThenObserve(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.DIAMOND_BLOCK);
        h.runAfterDelay(6, () -> power(level, p.north().west(), EAST));
        h.runAfterDelay(12, () -> {
            var next = p.north().east();
            var value = branch(h, next);
            h.assertTrue(QuantumData.get(level).valid(level, next, value), "Lost position after piston push");
            level.destroyBlock(next, true);
            int drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(next).inflate(1),
                    item -> item.getItem().is(Blocks.DIAMOND_BLOCK.asItem())).size();
            int restored = level.getBlockState(p.south()).is(Blocks.DIAMOND_BLOCK) ? 1 : 0;
            h.assertTrue(drops + restored == 1 && level.isEmptyBlock(next)
                    && !level.getBlockState(p.south()).is(ModBlocks.QUANTUM.get()), "Observation must yield exactly one block");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void missingBranch(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.EMERALD_BLOCK);
        h.runAfterDelay(6, () -> {
            level.setBlockAndUpdate(p.north(), Blocks.AIR.defaultBlockState());
            h.assertTrue(!QuantumData.get(level).valid(level, p.south(), branch(h, p.south())), "Accepted illegal removal");
            level.destroyBlock(p.south(), true);
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(2)).isEmpty()
                    && level.isEmptyBlock(p.north()) && level.isEmptyBlock(p.south()), "Illegal reward");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void topology(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p.west(), pipe(WEST));
        level.setBlockAndUpdate(p.east(), pipe(EAST));
        h.assertTrue(PipeNetwork.at(level, p.west()).ports().size() == 1, "Disconnected");
        level.setBlockAndUpdate(p, pipe());
        h.assertTrue(PipeNetwork.at(level, p.west()).ports().size() == 2, "Merge");
        level.setBlockAndUpdate(p, pipe(UP));
        h.assertTrue(PipeNetwork.at(level, p.east()).ports().size() == 3, "Attach port");
        level.removeBlock(p, false);
        h.assertTrue(PipeNetwork.at(level, p.east()).ports().size() == 1, "Split");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void refuseStickyInputs(GameTestHelper h) {
        var level = h.getLevel();
        var p = setup(h, Blocks.HONEY_BLOCK);
        var q = p.east(6);
        level.setBlockAndUpdate(q, pipe(WEST, EAST));
        level.setBlockAndUpdate(q.west(), Blocks.SLIME_BLOCK.defaultBlockState());
        power(level, q.west(2), EAST);
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.west()).is(Blocks.HONEY_BLOCK)
                    && level.getBlockState(q.west()).is(Blocks.SLIME_BLOCK), "Sticky block passed port");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void pushLimit(GameTestHelper h) {
        var level = h.getLevel();
        for (int count : new int[]{11, 12}) {
            var p = h.absolutePos(new BlockPos(4, 2, count == 11 ? 2 : 6));
            level.setBlockAndUpdate(p, pipe(WEST, EAST));
            level.setBlockAndUpdate(p.west(), Blocks.IRON_BLOCK.defaultBlockState());
            for (int i = 1; i <= count; i++) level.setBlockAndUpdate(p.east(i), Blocks.STONE.defaultBlockState());
            power(level, p.west(2), EAST);
        }
        h.runAfterDelay(6, () -> {
            var p = h.absolutePos(new BlockPos(4, 2, 2));
            h.assertTrue(level.getBlockState(p.east()).is(Blocks.IRON_BLOCK)
                    && level.getBlockState(p.east(12)).is(Blocks.STONE), "12 must move");
            h.assertTrue(level.getBlockState(p.south(4).west()).is(Blocks.IRON_BLOCK)
                    && level.isEmptyBlock(p.south(4).east(13)), "13 must not move");
            h.succeed();
        });
    }
}
