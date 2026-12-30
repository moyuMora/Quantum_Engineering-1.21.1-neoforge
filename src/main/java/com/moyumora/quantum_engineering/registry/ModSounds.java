package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public final class ModSounds {
    public static final BooleanProperty MUFFLED = BooleanProperty.create("muffled");
    public static final float MUFFLED_VOLUME = 0.2F;
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, QuantumEngineering.MODID);
    public static final Supplier<SoundEvent> INTERFACE_CLICK = register("interface_click");
    public static final Supplier<SoundEvent> BLOCK_PLACE = register("block_placer_place");
    public static final Supplier<SoundEvent> WELL_EXCITE = register("square_well_excite");
    public static final Supplier<SoundEvent> HARMONIC_EXCITE = register("harmonic_well_excite");
    public static final Supplier<SoundEvent> ATOMIC_EXCITE = register("atomic_well_excite");
    public static final Supplier<SoundEvent> ACCELERATOR = register("random_accelerator");
    public static final Supplier<SoundEvent> HARVEST = register("harvest_enchanter");
    public static final Supplier<SoundEvent> TRANSFER = register("probability_transfer");
    public static final Supplier<SoundEvent> PULSE_SWITCH = register("pulse_generator_switch");
    public static final Supplier<SoundEvent> REPEATER_SWITCH = register("remote_repeater_switch");
    public static final Supplier<SoundEvent> CRAFTER_CRAFT = register("crafter_craft");
    public static final Supplier<SoundEvent> WRENCH_SWITCH = register("wrench_switch");
    public static final Supplier<SoundEvent> WRENCH_BREAK = register("wrench_break");
    public static final Supplier<SoundEvent> PIPE_CONNECT = register("b36_pipe_connect");
    public static final Supplier<SoundEvent> PIPE_DISCONNECT = register("b36_pipe_disconnect");
    public static final Supplier<SoundEvent> WRENCH_ROTATE = register("wrench_rotate");
    public static final Supplier<SoundEvent> ROLLER_ROTATE = register("roller_rotate");
    public static final Supplier<SoundEvent> MOTOR_REVERSE = register("stepper_motor_reverse");
    public static final Supplier<SoundEvent> MOTOR_ROTATE = register("stepper_motor_rotate");
    public static final SoundType PIPE = glassBreak("b36_pipe_break");
    public static final SoundType PORT = glassBreak("b36_port_break");

    public static void modeClick(Level level, BlockPos pos, SoundEvent sound, boolean firstMode) {
        machine(level, pos, sound, 0.3F, firstMode ? 0.55F : 0.5F);
    }

    public static float volume(BlockState state, float base) {
        return state.getOptionalValue(MUFFLED).orElse(false) ? base * MUFFLED_VOLUME : base;
    }

    public static void machine(Level level, BlockPos pos, SoundEvent sound, float base, float pitch) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, volume(level.getBlockState(pos), base), pitch);
    }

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
