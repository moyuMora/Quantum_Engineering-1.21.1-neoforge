package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.Config;
import com.moyumora.quantum_engineering.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class DetectorBlock extends Block {
    // Vanilla TNT uses GRASS. Keep the detector's metal step, hit and fall sounds.
    private static final SoundType SOUNDS = new SoundType(
            SoundType.GRASS.getVolume(), SoundType.GRASS.getPitch(),
            SoundType.GRASS.getBreakSound(), SoundType.METAL.getStepSound(),
            SoundType.GRASS.getPlaceSound(), SoundType.METAL.getHitSound(), SoundType.METAL.getFallSound());

    public DetectorBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.5F).sound(SOUNDS)
                .pushReaction(PushReaction.DESTROY));
    }

    /** Replaces the ordinary loot roll only when a piston actually destroys the detector. */
    public static void dropWhenPushed(ServerLevel level, BlockPos pos, RandomSource random) {
        if (Config.DETECTOR_TNT_ENABLED.getAsBoolean() && random.nextInt(100) == 0) {
            Blocks.TNT.defaultBlockState().onCaughtFire(level, pos, null, null);
        } else {
            popResource(level, pos, new ItemStack(ModItems.FRAME.get()));
        }
    }
}
