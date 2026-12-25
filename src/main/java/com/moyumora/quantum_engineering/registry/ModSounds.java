package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, QuantumEngineering.MODID);
    public static final Supplier<SoundEvent> OBSERVER_CRAFT = register("observer_craft");
    public static final Supplier<SoundEvent> WRENCH_SWITCH = register("wrench_switch");
    public static final Supplier<SoundEvent> WRENCH_BREAK = register("wrench_break");
    public static final Supplier<SoundEvent> PIPE_CONNECT = register("b36_pipe_connect");
    public static final Supplier<SoundEvent> PIPE_DISCONNECT = register("b36_pipe_disconnect");
    public static final Supplier<SoundEvent> OBSERVER_ROTATE = register("observer_rotate");
    public static final Supplier<SoundEvent> PORT_MOUNT = register("b36_port_mount");
    public static final SoundType PIPE = glassBreak("b36_pipe_break");
    public static final SoundType PORT = glassBreak("b36_port_break");

    private static Supplier<SoundEvent> register(String name) {
        return SOUNDS.register(name, SoundEvent::createVariableRangeEvent);
    }

    private static SoundType glassBreak(String name) {
        // Keep metal's 1.5 pitch for other actions. The glass events compensate by 2/3 in sounds.json.
        var metal = SoundType.METAL;
        return new DeferredSoundType(metal.getVolume(), metal.getPitch(), register(name),
                metal::getStepSound, metal::getPlaceSound, metal::getHitSound, metal::getFallSound);
    }
}
