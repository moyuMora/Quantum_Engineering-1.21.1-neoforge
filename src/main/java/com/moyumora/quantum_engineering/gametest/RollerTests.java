package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.*;
import com.moyumora.quantum_engineering.network.Fraction;
import com.moyumora.quantum_engineering.network.PistonTransfer;
import com.moyumora.quantum_engineering.network.PortMotion;
import com.moyumora.quantum_engineering.registry.ModSounds;
import com.moyumora.quantum_engineering.network.QuantumData;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RedstoneSide;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.*;
import java.util.function.Consumer;
import static net.minecraft.core.Direction.*;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class RollerTests {
    private static BlockState roller() { return ModBlocks.ROLLER.get().defaultBlockState(); }
    private static BlockState motor(Direction shaft) {
        return ModBlocks.STEPPER_MOTOR.get().defaultBlockState().setValue(StepperMotorBlock.FACING, shaft);
    }

    @GameTest(template = "empty")
    public static void rollerMatchesPiston(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 4, 5));
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var seen = EnumSet.noneOf(Direction.class);
        for (var face : values()) {
            var hit = new BlockHitResult(p.getCenter().relative(face, .5), face, p, false);
            for (var support : List.of(Blocks.STONE.defaultBlockState(), motor(face), Blocks.SHORT_GRASS.defaultBlockState())) {
                level.setBlockAndUpdate(p, support);
                if (support.is(Blocks.SHORT_GRASS)) level.setBlockAndUpdate(p.relative(face.getOpposite()), roller());
                for (int yaw = 0; yaw < 360; yaw += 15) {
                    player.setYRot(yaw);
                    player.setYHeadRot(yaw);
                    for (int pitch : new int[]{-90, -60, -46, -45, -44, -36, -35, 0, 35, 36, 44, 45, 46, 60, 90}) {
                        player.setXRot(pitch);
                        var ctx = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ROLLER.get()), hit);
                        var piston = Blocks.PISTON.getStateForPlacement(ctx).getValue(PistonBaseBlock.FACING);
                        var placed = ModBlocks.ROLLER.get().getStateForPlacement(ctx);
                        for (var machine : java.util.List.of(ModBlocks.EXCITER.get(), ModBlocks.INTERFACE.get(),
                                ModBlocks.PROBABILITY.get(), ModBlocks.TRANSFER.get())) {
                            var state = machine.getStateForPlacement(ctx);
                            h.assertTrue(state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING)
                                    == ctx.getHorizontalDirection().getOpposite(), "Machine tilted on placement");
                        }
                        seen.add(piston);
                        h.assertTrue(RollerBlock.axle(placed) == piston, "Mismatch " + face + " " + yaw + "/" + pitch);
                        h.assertTrue(placed.getValue(RollerBlock.FACING).getAxis() != piston.getAxis(), "Parallel contact");
                    }
                }
                if (support.is(Blocks.SHORT_GRASS)) level.removeBlock(p.relative(face.getOpposite()), false);
            }
        }
        h.assertTrue(seen.size() == 6, "Did not test all piston directions");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void shaftPlacementAndWrench(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 4, 5));
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        for (var shaft : values()) {
            var engine = motor(shaft);
            for (var face : values()) {
                var next = ModBlocks.STEPPER_MOTOR.get().turnWithWrench(engine, face);
                h.assertTrue((next == engine) == (face.getAxis() == shaft.getAxis()), "Axial wrench rotation");
                h.assertTrue(ModBlocks.STEPPER_MOTOR.get().turnWithWrench(next, face.getOpposite()) == engine, "Motor reverse turn");
            }
            var hit = new BlockHitResult(p.getCenter().relative(shaft, .5), shaft, p, false);
            for (var contact : values()) {
                if (shaft.getAxis() == contact.getAxis()) continue;
                var wheel = RollerBlock.orient(roller(), contact, shaft);
                h.assertTrue(net.minecraft.world.level.block.Block.isShapeFullBlock(wheel.getCollisionShape(level, p)),
                        "Roller collision must fill its cell for " + wheel);
                level.setBlockAndUpdate(p, wheel);
                for (var face : values()) {
                    var next = ModBlocks.ROLLER.get().turnWithWrench(wheel, face);
                    h.assertTrue(next != wheel && ModBlocks.ROLLER.get().turnWithWrench(next, face.getOpposite()) == wheel,
                            "Roller reverse turn " + wheel + " " + face);
                }
                var ctx = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.ROLLER.get()), hit);
                h.assertTrue(ModBlocks.ROLLER.get().getStateForPlacement(ctx) == wheel, "Roller lost orientation");
                var motorCtx = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.STEPPER_MOTOR.get()), hit);
                h.assertTrue(ModBlocks.STEPPER_MOTOR.get().getStateForPlacement(motorCtx) == motor(shaft.getOpposite()),
                        "Motor shaft not facing roller");
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void rollerDirections(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 4, 5));
        for (var shaft : values()) {
            var wheel = p.relative(shaft);
            level.setBlockAndUpdate(p, motor(shaft));
            for (var face : values()) {
                if (face.getAxis() == shaft.getAxis()) continue;
                level.setBlockAndUpdate(wheel, RollerBlock.orient(roller(), face, shaft));
                var load = wheel.relative(face);
                var displacement = face.getNormal().cross(shaft.getNormal());
                for (boolean cw : new boolean[]{true, false}) {
                    level.setBlockAndUpdate(load, Blocks.GOLD_BLOCK.defaultBlockState());
                    var engine = motor(shaft).setValue(StepperMotorBlock.CLOCKWISE, cw);
                    level.setBlockAndUpdate(p, engine);
                    engine.triggerEvent(level, p, shaft.get3DDataValue(), cw ? 1 : 0);
                    var target = cw ? load.offset(displacement) : load.subtract(displacement);
                    h.assertTrue(level.isEmptyBlock(load) && level.getBlockState(target).is(Blocks.GOLD_BLOCK),
                            "Wrong step " + shaft + "/" + face + "/" + cw);
                    level.removeBlock(target, false);
                }
            }
            level.removeBlock(wheel, false);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void shaftLimitGapAndRisingEdge(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(2, 2, 4));
        level.setBlockAndUpdate(p, motor(EAST));
        for (int i = 1; i <= 13; i++) {
            level.setBlockAndUpdate(p.east(i), roller());
            level.setBlockAndUpdate(p.east(i).above(), Blocks.GOLD_BLOCK.defaultBlockState());
        }
        level.setBlockAndUpdate(p.east(2).above().north(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p.east(3).above(), Blocks.OBSIDIAN.defaultBlockState());
        level.setBlockAndUpdate(p.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        h.runAfterDelay(3, () -> {
            for (int i = 1; i <= 13; i++) {
                var load = p.east(i).above();
                boolean blocked = i == 2 || i == 3 || i == 13;
                h.assertTrue(level.isEmptyBlock(load) != blocked, "Wrong roller limit / blockage at " + i);
                if (!blocked) h.assertTrue(level.getBlockState(load.north()).is(Blocks.GOLD_BLOCK), "Lost load");
            }
            h.assertTrue(level.getBlockState(p.east(2).above().north()).is(Blocks.STONE), "Pushed two blocks");
            level.setBlockAndUpdate(p.east().above(), Blocks.IRON_BLOCK.defaultBlockState());
            level.removeBlock(p.east().above().north(), false);
            level.setBlockAndUpdate(p.west(), Blocks.STONE.defaultBlockState());
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(level.getBlockState(p.east().above()).is(Blocks.IRON_BLOCK), "Retriggered while powered");
            level.removeBlock(p.below(), false);
            level.removeBlock(p.east(2), false);
            level.setBlockAndUpdate(p.east(4).above(), Blocks.IRON_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(p, level.getBlockState(p).cycle(StepperMotorBlock.CLOCKWISE));
            level.setBlockAndUpdate(p.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        h.runAfterDelay(9, () -> {
            h.assertTrue(level.getBlockState(p.east().above().south()).is(Blocks.IRON_BLOCK), "Missed reversing step");
            h.assertTrue(level.getBlockState(p.east(4).above()).is(Blocks.IRON_BLOCK), "Powered through gap");
            level.removeBlock(p.below(), false);
            level.setBlockAndUpdate(p.east(2), roller().cycle(RollerBlock.ROTATED));
            level.setBlockAndUpdate(p.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue(level.getBlockState(p.east(4).above()).is(Blocks.IRON_BLOCK), "Powered through crossed shaft");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void rollerQuantumSplitAndMerge(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 3, 5));
        var pipe = ModBlocks.PIPE.get().defaultBlockState();
        for (var side : List.of(SOUTH, EAST, WEST, UP)) pipe = pipe.setValue(PipeBlock.FACES.get(side), PipeBlock.Face.PORT);
        level.setBlockAndUpdate(p, pipe);
        level.setBlockAndUpdate(p.south(), Blocks.GOLD_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.above(), Blocks.STONE.defaultBlockState());
        var motor = p.south().below().west();
        level.setBlockAndUpdate(motor.east(), roller());
        level.setBlockAndUpdate(motor, motor(EAST));
        level.setBlockAndUpdate(motor.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        h.runAfterDelay(3, () -> {
            h.assertTrue(level.isEmptyBlock(p.south()) && level.getBlockState(p.above()).is(Blocks.STONE)
                    && level.isEmptyBlock(p.above(2)), "Occupied exit pushed");
            for (var at : List.of(p.west(), p.east())) {
                h.assertTrue(level.getBlockEntity(at) instanceof QuantumBlockEntity entity
                        && entity.branch().probability().equals(Fraction.ONE.divide(2))
                        && QuantumData.get(level).valid(level, at, entity.branch()), "Missing half at " + at);
            }
            PistonTransfer.roll(level, Map.of(p.west(), WEST));
            var branch = ((QuantumBlockEntity)level.getBlockEntity(p.west(2))).branch();
            h.assertTrue(QuantumData.get(level).valid(level, p.west(2), branch), "Stale position after roller motion");
            PistonTransfer.roll(level, Map.of(p.west(2), EAST));
            PistonTransfer.roll(level, Map.of(p.west(), EAST, p.east(), WEST));
            h.assertTrue(level.getBlockState(p.south()).is(Blocks.GOLD_BLOCK) && level.isEmptyBlock(p.east())
                    && level.isEmptyBlock(p.west()), "Failed simultaneous merge");
            level.setBlockAndUpdate(p.west(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(p.east(), Blocks.STONE.defaultBlockState());
            PistonTransfer.roll(level, Map.of(p.south(), NORTH));
            h.assertTrue(level.getBlockState(p.south()).is(Blocks.GOLD_BLOCK), "Lost load at blocked network");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void motorRedstoneDust(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 5));
        level.setBlockAndUpdate(p, motor(EAST));
        level.setBlockAndUpdate(p.east(), roller());
        level.setBlockAndUpdate(p.east().above(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p.south().below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p.south(2).below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p.south(), Blocks.REDSTONE_WIRE.defaultBlockState());
        level.setBlockAndUpdate(p.south(2), ModBlocks.PULSE_GENERATOR.get().defaultBlockState());
        h.runAfterDelay(11, () -> {
            h.assertTrue(level.getBlockState(p.south()).getValue(RedStoneWireBlock.NORTH) == RedstoneSide.SIDE, "Dust disconnected");
            h.assertTrue(level.getBlockState(p).getValue(StepperMotorBlock.POWERED), "Pulse not received");
            h.assertTrue(level.getBlockState(p.east().above().north()).is(Blocks.STONE), "Missed step");
        });
        h.runAfterDelay(14, () -> {
            h.assertTrue(!level.getBlockState(p).getValue(StepperMotorBlock.POWERED), "Motor failed to reset");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void rollerMotionAndAudio(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 3, 5));
        for (var face : values()) {
            var slide = new PortMotion(p, face, Blocks.STONE.defaultBlockState(), false, PortMotion.Kind.SLIDE);
            h.assertTrue(slide.center(0).equals(p.relative(face.getOpposite()).getCenter())
                    && slide.center(1).equals(p.getCenter()) && slide.scale(.5F) == 1
                    && slide.center(.5F).equals(p.getCenter().relative(face, -.5)), "Wrong translation " + face);
            for (var kind : List.of(PortMotion.Kind.ENTER, PortMotion.Kind.EXIT)) {
                var port = new PortMotion(p, face, Blocks.STONE.defaultBlockState(), true, kind);
                h.assertTrue(port.scale(0) == (kind == PortMotion.Kind.ENTER ? 1 : 0)
                        && port.duration() == 2 && port.scale(.5F) == .5F
                        && port.center(.5F).equals(p.getCenter().relative(face, -.25)), "Port lost scaling");
            }
        }
        level.setBlockAndUpdate(p, motor(EAST));
        level.setBlockAndUpdate(p.east(), roller());
        level.setBlockAndUpdate(p.east(2), roller());
        level.setBlockAndUpdate(p.east(4), roller());
        var sounds = new ArrayList<BlockPos>();
        Consumer<PlayLevelSoundEvent.AtPosition> listen = event -> {
            var pos = BlockPos.containing(event.getPosition());
            if (event.getLevel() == level && event.getSound().value() ==
                    (pos.equals(p) ? ModSounds.MOTOR_ROTATE : ModSounds.ROLLER_ROTATE).get()) sounds.add(pos);
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listen);
        try {
            level.getBlockState(p).triggerEvent(level, p, EAST.get3DDataValue(), 1);
            h.assertTrue(sounds.equals(List.of(p, p.east(), p.east(2))), "Unexpected drive sounds " + sounds);
        } finally {
            NeoForge.EVENT_BUS.unregister(listen);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void modeClickPitch(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 5));
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var clicks = new ArrayList<Float>();
        Consumer<PlayLevelSoundEvent.AtPosition> listen = event -> {
            if (event.getLevel() == level && BlockPos.containing(event.getPosition()).equals(p)
                    && (event.getSound().value() == ModSounds.MOTOR_REVERSE.get()
                    || event.getSound().value() == ModSounds.PULSE_SWITCH.get())) clicks.add(event.getOriginalPitch());
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listen);
        try {
            level.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(p, motor(EAST));
            var hit = new BlockHitResult(p.getCenter(), UP, p, false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            level.getBlockState(p).useWithoutItem(level, player, hit);
            h.assertTrue(level.getBlockState(p).getValue(StepperMotorBlock.CLOCKWISE), "Changed direction with held item");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            for (int i = 0; i < 2; i++) level.getBlockState(p).useWithoutItem(level, player, hit);
            level.setBlockAndUpdate(p, ModBlocks.PULSE_GENERATOR.get().defaultBlockState());
            for (int i = 0; i < 2; i++) level.getBlockState(p).useWithoutItem(level, player,
                    new BlockHitResult(p.getCenter().relative(NORTH, 5/16.0), UP, p, false));
            level.getBlockState(p).useWithoutItem(level, player,
                    new BlockHitResult(p.getCenter().add(-3/16.0,0,4/16.0), UP, p, false));
            h.assertTrue(level.getBlockState(p).getValue(PulseGeneratorBlock.DELAY) == 2, "Delay did not change");
            h.assertTrue(clicks.equals(List.of(.5F, .55F, .5F, .55F)), "Unexpected mode or delay clicks " + clicks);
        } finally {
            NeoForge.EVENT_BUS.unregister(listen);
        }
        h.succeed();
    }
}
