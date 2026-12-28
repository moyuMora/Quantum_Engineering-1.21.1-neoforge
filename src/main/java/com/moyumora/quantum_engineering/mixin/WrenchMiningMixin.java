package com.moyumora.quantum_engineering.mixin;

import com.moyumora.quantum_engineering.client.WrenchInput;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Minecraft.class)
abstract class WrenchMiningMixin {
    // Let vanilla handle mining progress, harvest checks and cancellation on non-mod blocks.
    @ModifyArg(method = "handleKeybinds", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;continueAttack(Z)V"), index = 0)
    private boolean quantumEngineering$holdToMine(boolean attacking) {
        return attacking || WrenchInput.holdToMine((Minecraft) (Object) this);
    }
}
