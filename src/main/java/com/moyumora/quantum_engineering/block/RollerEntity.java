package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.network.PortMotion;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

// The shaft is mechanically stateless. Only the client needs an interpolation start time.
public final class RollerEntity extends BlockEntity {
    private long start;
    private int sign;

    public RollerEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ROLLER.get(), pos, state);
    }

    public void spin(long tick, int direction) {
        start = tick;
        sign = direction;
    }

    public float angle(long tick, float partialTick) {
        long elapsed = tick - start;
        if (sign == 0 || elapsed < 0 || elapsed >= PortMotion.STEP_TICKS) return 0;
        return sign * 90 * PortMotion.stepProgress((elapsed + partialTick) / PortMotion.STEP_TICKS);
    }
}
