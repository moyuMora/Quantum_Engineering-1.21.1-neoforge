package com.moyumora.quantum_engineering.mixin;

import com.moyumora.quantum_engineering.block.MachineSilencing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.block.entity.SculkSensorBlockEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VibrationSystem.Listener.class)
abstract class VibrationListenerMixin {
    @Shadow @Final private VibrationSystem system;

    @Inject(method = "handleGameEvent", at = @At("HEAD"), cancellable = true)
    private void quantumEngineering$ignoreTapedMachine(ServerLevel level, Holder<GameEvent> event,
            GameEvent.Context context, Vec3 pos, CallbackInfoReturnable<Boolean> result) {
        if ((system instanceof Warden || system instanceof SculkSensorBlockEntity)
                && MachineSilencing.suppresses(level, BlockPos.containing(pos), event)) result.setReturnValue(false);
    }
}
