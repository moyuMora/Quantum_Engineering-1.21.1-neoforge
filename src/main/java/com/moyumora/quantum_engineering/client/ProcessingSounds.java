package com.moyumora.quantum_engineering.client;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.ProcessingEntity;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.IdentityHashMap;
import java.util.Map;

@EventBusSubscriber(modid = QuantumEngineering.MODID, value = Dist.CLIENT)
public final class ProcessingSounds {
    private static final Map<ProcessingEntity, SoundInstance> LOOPS = new IdentityHashMap<>();

    private static boolean nearby(ProcessingEntity machine) {
        return machine.getBlockPos().closerToCenterThan(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(), 16);
    }

    public static void play(ProcessingEntity machine) {
        if (!nearby(machine)) return;
        var manager = Minecraft.getInstance().getSoundManager();
        var old = LOOPS.get(machine);
        if (old != null && (machine.getLevel().getGameTime() % 20 != 0 || manager.isActive(old))) return;
        var sound = new MachineLoop(machine, ModSounds.HARVEST.get(), 0.55F);
        LOOPS.put(machine, sound);
        manager.play(sound);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (LOOPS.isEmpty()) return;
        var mc = Minecraft.getInstance();
        LOOPS.entrySet().removeIf(entry -> {
            var machine = entry.getKey();
            if (!machine.isRemoved() && machine.getLevel() == mc.level
                    && machine.getBlockState().getValue(BlockStateProperties.LIT) && nearby(machine)) return false;
            mc.getSoundManager().stop(entry.getValue());
            return true;
        });
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        LOOPS.values().forEach(Minecraft.getInstance().getSoundManager()::stop);
        LOOPS.clear();
    }
}
