package com.moyumora.quantum_engineering.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moyumora.quantum_engineering.block.MachineSilencing;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DispenserBlock.class)
abstract class DispenserMixin {
    @WrapOperation(method = "dispenseFrom", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/dispenser/DispenseItemBehavior;dispense(Lnet/minecraft/core/dispenser/BlockSource;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack quantumEngineering$quietOutput(DispenseItemBehavior behavior, BlockSource source,
                                                       ItemStack stack, Operation<ItemStack> operation) {
        if (!MachineSilencing.isTaped(source.level(), source.pos())) return operation.call(behavior, source, stack);
        var target = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
        return MachineSilencing.atQuietOutput(target, () -> operation.call(behavior, source, stack));
    }
}
