package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.BlockPlacerBlock;
import com.moyumora.quantum_engineering.block.MachineSilencing;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.entity.SculkSensorBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class SilencingTests {
    @GameTest(template = "empty")
    public static void vanillaStorageTape(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 3, 4));
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var tape = new ItemStack(ModItems.SILENCING_TAPE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, tape);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(p.getCenter(), Direction.UP, p, false));
        int uses = 0;
        for (var block : List.of(Blocks.PISTON, Blocks.STICKY_PISTON, Blocks.FURNACE, Blocks.BLAST_FURNACE,
                Blocks.SMOKER, Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE, Blocks.CHEST, Blocks.TRAPPED_CHEST,
                Blocks.ENDER_CHEST, Blocks.BARREL, Blocks.SHULKER_BOX, Blocks.DROPPER, Blocks.DISPENSER,
                Blocks.HOPPER, Blocks.BREWING_STAND, Blocks.CRAFTER, Blocks.LECTERN, Blocks.JUKEBOX, Blocks.DECORATED_POT)) {
            w.setBlockAndUpdate(p, block.defaultBlockState());
            tape.onItemUseFirst(context);
            tape.onItemUseFirst(context);
            h.assertTrue(MachineSilencing.isTaped(w, p) && tape.getDamageValue() == ++uses, "Cannot tape " + block);
            w.removeBlock(p, false);
            w.setBlockAndUpdate(p, block.defaultBlockState());
            h.assertTrue(!MachineSilencing.isTaped(w, p), "Stale tape at " + block);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void doubleChestAndOutputEvents(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 3, 4));
        var left = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH)
                .setValue(ChestBlock.TYPE, ChestType.LEFT);
        var other = p.relative(ChestBlock.getConnectedDirection(left));
        w.setBlockAndUpdate(p, left);
        w.setBlockAndUpdate(other, left.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        MachineSilencing.apply(w, p, left);
        h.assertTrue(MachineSilencing.isTaped(w, other) && !MachineSilencing.apply(w, other, w.getBlockState(other)),
                "Second half did not share the tape");
        w.removeBlock(p, false);
        h.assertTrue(!MachineSilencing.isTaped(w, other), "Removed half left stale tape");
        var output = p.south();
        MachineSilencing.atQuietOutput(output, () -> {
            h.assertTrue(MachineSilencing.suppresses(w, output, GameEvent.BLOCK_PLACE)
                    && MachineSilencing.suppresses(w, output, GameEvent.FLUID_PLACE)
                    && !MachineSilencing.suppresses(w, output, GameEvent.STEP), "Wrong output suppression");
            return true;
        });
        h.assertTrue(!MachineSilencing.suppresses(w, output, GameEvent.BLOCK_PLACE), "Output stayed silent");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void pistonCycleKeepsTape(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 3, 4));
        for (var base : List.of(p, p.south(2))) {
            var state = (base.equals(p) ? Blocks.PISTON : Blocks.STICKY_PISTON).defaultBlockState()
                    .setValue(PistonBaseBlock.FACING, Direction.EAST);
            w.setBlockAndUpdate(base, state);
            MachineSilencing.apply(w, base, state);
            w.setBlockAndUpdate(base.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            h.runAfterDelay(5, () -> {
                h.assertTrue(w.getBlockState(base).getValue(PistonBaseBlock.EXTENDED)
                        && MachineSilencing.isTaped(w, base), "Lost tape on extension");
                w.removeBlock(base.west(), false);
            });
        }
        h.runAfterDelay(11, () -> {
            for (var base : List.of(p, p.south(2))) {
                h.assertTrue(!w.getBlockState(base).getValue(PistonBaseBlock.EXTENDED)
                        && MachineSilencing.isTaped(w, base), "Lost tape on retraction");
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void vibrationListeners(GameTestHelper h) {
        var w = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 3, 4));
        var sensor = p.west(2);
        var calibrated = p.east(2);
        var state = Blocks.PISTON.defaultBlockState();
        w.setBlockAndUpdate(p, state);
        w.setBlockAndUpdate(sensor, Blocks.SCULK_SENSOR.defaultBlockState());
        w.setBlockAndUpdate(calibrated, Blocks.CALIBRATED_SCULK_SENSOR.defaultBlockState());
        var warden = EntityType.WARDEN.create(w);
        warden.setPos(p.south(2).getCenter());
        var context = GameEvent.Context.of(state);
        for (VibrationSystem receiver : List.<VibrationSystem>of(warden,
                (SculkSensorBlockEntity) w.getBlockEntity(sensor), (SculkSensorBlockEntity) w.getBlockEntity(calibrated))) {
            var listener = new VibrationSystem.Listener(receiver);
            h.assertTrue(listener.handleGameEvent(w, GameEvent.BLOCK_ACTIVATE, context, p.getCenter()),
                    "Unmuted piston not heard by " + receiver);
            MachineSilencing.apply(w, p, state);
            for (var event : List.of(GameEvent.BLOCK_ACTIVATE, GameEvent.BLOCK_DEACTIVATE, GameEvent.CONTAINER_OPEN,
                    GameEvent.CONTAINER_CLOSE, GameEvent.BLOCK_CHANGE)) {
                h.assertTrue(!listener.handleGameEvent(w, event, context, p.getCenter()), "Leaked " + event + " to " + receiver);
            }
            h.assertTrue(listener.handleGameEvent(w, GameEvent.STEP, context, p.getCenter()), "Suppressed footsteps");
            h.assertTrue(listener.handleGameEvent(w, GameEvent.BLOCK_ACTIVATE, context, p.north().getCenter()),
                    "Suppressed adjacent machine");
            w.removeBlock(p, false);
            w.setBlockAndUpdate(p, state);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void placerMatchesDispenser(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var pos = h.absolutePos(new BlockPos(4, 2, 4));
        for (int pitch : new int[]{90, -90, 0}) {
            player.moveTo(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, 90, pitch);
            var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, new ItemStack(ModItems.BLOCK_PLACER.get()),
                    new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
            var facing = ModBlocks.BLOCK_PLACER.get().getStateForPlacement(context).getValue(BlockPlacerBlock.FACING);
            h.assertTrue(facing == Blocks.DISPENSER.getStateForPlacement(context).getValue(BlockPlacerBlock.FACING)
                    && (pitch != 90 || facing == Direction.UP), "Placer facing for pitch " + pitch);
        }
        h.succeed();
    }
}
