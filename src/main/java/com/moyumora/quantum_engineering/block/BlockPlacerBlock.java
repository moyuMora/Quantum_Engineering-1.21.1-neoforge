package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

@EventBusSubscriber(modid = QuantumEngineering.MODID)
public final class BlockPlacerBlock extends TriggeredMachineBlock {
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockPlacerEntity(pos, state);
    }

    @Override protected void activate(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(level.getBlockEntity(pos) instanceof BlockPlacerEntity inventory)) return;
        var facing = state.getValue(FACING);
        var target = pos.relative(facing);
        if (!level.isInWorldBounds(target) || !level.getWorldBorder().isWithinBounds(target)
                || !level.hasChunkAt(target)) return;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) continue;
            var context = new DirectionalPlaceContext(level, target, facing, stack, facing) {
                @Override public Direction getNearestLookingDirection() { return facing; }
            };
            if (!context.canPlace()) continue;
            // BlockItem handles survival checks, components, sound and consumption.
            var result = state.getValue(ModSounds.MUFFLED)
                    ? MachineSilencing.atQuietOutput(target, () -> item.place(context)) : item.place(context);
            if (result.consumesAction()) {
                inventory.setChanged();
                ModSounds.machine(level, pos, ModSounds.BLOCK_PLACE.get(), 1F, 1F);
                level.levelEvent(2000, pos, facing.get3DDataValue());
                return;
            }
        }
    }

    // Vanilla emits the placement sound at the new block, not at the machine.
    @SubscribeEvent public static void quietPlacement(PlayLevelSoundEvent.AtPosition event) {
        if (event.getSource() == SoundSource.BLOCKS && MachineSilencing.quietAt(BlockPos.containing(event.getPosition()))) {
            event.setNewVolume(event.getNewVolume() * ModSounds.MUFFLED_VOLUME);
        }
    }
}
