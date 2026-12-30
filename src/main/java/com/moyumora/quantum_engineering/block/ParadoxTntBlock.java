package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import javax.annotation.Nullable;

@EventBusSubscriber(modid = QuantumEngineering.MODID)
public final class ParadoxTntBlock extends TntBlock {
    public ParadoxTntBlock() {
        super(Properties.ofFullCopy(Blocks.TNT).mapColor(MapColor.COLOR_GRAY));
    }

    @Override public void onCaughtFire(BlockState state, Level level, BlockPos pos, @Nullable Direction face,
                                       @Nullable LivingEntity igniter) {
        if (level instanceof ServerLevel server) prime(server, pos, igniter, false);
    }

    @Override public void wasExploded(Level level, BlockPos pos, Explosion explosion) {
        if (level instanceof ServerLevel server) prime(server, pos, explosion.getIndirectSourceEntity(), true);
    }

    private void prime(ServerLevel level, BlockPos pos, @Nullable LivingEntity owner, boolean chain) {
        var tnt = new PrimedTnt(level, pos.getX() + .5, pos.getY(), pos.getZ() + .5, owner);
        // The vanilla entity syncs and saves this state, including while its fuse is burning.
        tnt.setBlockState(defaultBlockState());
        if (chain) {
            int fuse = tnt.getFuse();
            tnt.setFuse(level.random.nextInt(fuse / 4) + fuse / 8);
        }
        if (level.addFreshEntity(tnt) && !chain) {
            level.playSound(null, tnt.getX(), tnt.getY(), tnt.getZ(), SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1, 1);
            level.gameEvent(owner, GameEvent.PRIME_FUSE, pos);
        }
    }

    @SubscribeEvent public static void onDetonate(ExplosionEvent.Detonate event) {
        var explosion = event.getExplosion();
        if (event.getLevel() instanceof ServerLevel level && explosion.getDirectSourceEntity() instanceof PrimedTnt tnt
                && tnt.getBlockState().is(ModBlocks.PARADOX_TNT.get()) && tnt.getRandom().nextInt(100) == 0) {
            popResource(level, BlockPos.containing(explosion.center()), new ItemStack(ModItems.FRAME.get()));
        }
    }
}
