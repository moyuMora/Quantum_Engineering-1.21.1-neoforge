package com.moyumora.quantum_engineering.mixin;

import com.moyumora.quantum_engineering.network.QuantumData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class LevelMixin {
    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",
            at = @At("HEAD"))
    private void quantumEngineering$destroy(BlockPos pos, boolean drop, Entity source, int depth,
                                            CallbackInfoReturnable<Boolean> result) {
        QuantumData.observe((Level) (Object) this, pos);
    }
}
