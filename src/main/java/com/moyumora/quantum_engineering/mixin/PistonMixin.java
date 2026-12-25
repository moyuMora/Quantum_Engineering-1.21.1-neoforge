package com.moyumora.quantum_engineering.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moyumora.quantum_engineering.block.*;
import com.moyumora.quantum_engineering.network.PistonTransfer;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonBaseBlock.class)
abstract class PistonMixin {
    // Vanilla rolls block loot before calling onDestroyedByPushReaction.
    @WrapOperation(method = "moveBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/piston/PistonBaseBlock;dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
    private void quantumEngineering$crush(BlockState state, LevelAccessor level, BlockPos pos, BlockEntity entity,
                                          Operation<Void> original) {
        if (state.getBlock() instanceof DetectorBlock && level instanceof ServerLevel server) {
            DetectorBlock.dropWhenPushed(server, pos, server.random);
        } else {
            original.call(state, level, pos, entity);
        }
    }

    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private static void quantumEngineering$allowBranch(BlockState state, Level level, BlockPos pos, Direction move,
            boolean destroy, Direction facing, CallbackInfoReturnable<Boolean> result) {
        if (state.getBlock() instanceof QuantumBlock) {
            BlockPos target = pos.relative(move);
            result.setReturnValue(!level.isOutsideBuildHeight(target) && level.getWorldBorder().isWithinBounds(target));
        }
    }

    @Redirect(method = "moveBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z"))
    private boolean quantumEngineering$move(PistonStructureResolver resolver, Level level, BlockPos piston,
                                            Direction facing, boolean extending) {
        if (!resolver.resolve()) return false;
        Direction move = resolver.getPushDirection();
        if (resolver.getToPush().stream().noneMatch(p -> level.getBlockState(p).getBlock() instanceof QuantumBlock
                || PipeBlock.port(level.getBlockState(p.relative(move)), move.getOpposite()))) return true;
        if (level instanceof ServerLevel server && !PistonTransfer.push(server, piston, resolver)) return false;
        // Leave the animated piston head, sound and redstone event to vanilla.
        resolver.getToPush().clear();
        resolver.getToDestroy().clear();
        return true;
    }

    @Inject(method = "triggerEvent", at = @At("RETURN"))
    private void quantumEngineering$pull(BlockState state, Level level, BlockPos pos, int id, int param,
                                          CallbackInfoReturnable<Boolean> result) {
        if (id == 1 && result.getReturnValueZ() && state.is(Blocks.STICKY_PISTON) && level instanceof ServerLevel server) {
            Direction facing = state.getValue(PistonBaseBlock.FACING);
            BlockPos pipe = pos.relative(facing, 2);
            if (PipeBlock.port(level.getBlockState(pipe), facing.getOpposite())) {
                PistonTransfer.pull(server, pipe, facing.getOpposite());
            }
        }
    }
}
