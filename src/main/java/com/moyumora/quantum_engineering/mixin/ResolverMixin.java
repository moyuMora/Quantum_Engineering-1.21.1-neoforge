package com.moyumora.quantum_engineering.mixin;

import com.moyumora.quantum_engineering.block.PipeBlock;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import java.util.List;

@Mixin(PistonStructureResolver.class)
abstract class ResolverMixin {
    @Shadow @Final private Direction pushDirection;
    @Shadow @Final private List<BlockPos> toPush;

    // Only terminate a moving line. A piston facing the pipe directly still cannot push the pipe.
    @Redirect(method = "addBlockLine", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState quantumEngineering$endAtPort(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Direction face = pushDirection.getOpposite();
        return state.getBlock() instanceof PipeBlock && PipeBlock.port(state, face) && toPush.contains(pos.relative(face))
                ? Blocks.AIR.defaultBlockState() : state;
    }
}
