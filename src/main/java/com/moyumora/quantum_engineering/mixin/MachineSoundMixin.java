package com.moyumora.quantum_engineering.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moyumora.quantum_engineering.block.MachineSilencing;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractSoundInstance.class)
abstract class MachineSoundMixin {
    @ModifyReturnValue(method = "getVolume", at = @At("RETURN"))
    private float quantumEngineering$vanillaVolume(float volume) {
        var sound = (SoundInstance) this;
        if (sound.isRelative() || (sound.getSource() != SoundSource.BLOCKS && sound.getSource() != SoundSource.RECORDS)
                || !sound.getLocation().getNamespace().equals("minecraft")) return volume;
        var mc = Minecraft.getInstance();
        if (mc.level == null || !mc.isSameThread()) return volume;
        String path = sound.getLocation().getPath();
        if (path.endsWith(".hit") || path.endsWith(".break") || path.endsWith(".place")) return volume;
        double x = sound.getX(), y = sound.getY(), z = sound.getZ();
        var pos = BlockPos.containing(x, y, z);
        boolean muted = MachineSilencing.isTaped(mc.level, pos);
        // Barrels play at the face; a double chest plays at the seam.
        if (!muted && (path.startsWith("block.barrel.") || path.startsWith("block.chest."))) {
            muted = MachineSilencing.isTaped(mc.level, BlockPos.containing(Math.nextDown(x), Math.nextDown(y), Math.nextDown(z)));
        }
        return muted ? volume * ModSounds.MUFFLED_VOLUME : volume;
    }
}
