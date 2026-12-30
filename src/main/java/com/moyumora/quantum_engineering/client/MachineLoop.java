package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Update the gain in place so applying tape never restarts the loop. */
final class MachineLoop extends AbstractTickableSoundInstance {
    private final BlockEntity machine;
    private final float base;

    MachineLoop(BlockEntity machine, SoundEvent sound, float base) {
        super(sound, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.machine = machine;
        this.base = base;
        var center = machine.getBlockPos().getCenter();
        x = center.x;
        y = center.y;
        z = center.z;
        looping = true;
        tick();
    }

    @Override public void tick() {
        volume = ModSounds.volume(machine.getBlockState(), base);
    }
}
