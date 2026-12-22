package dev.ss05.halley.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ring Shard: what SA-03A Roche leaves in its craters, a piece of the torn ice world. Blue-white ice that never melts,
 * with a dark stone heart and a faint light inside; it hums quietly and sheds frost now and then. A pickaxe takes it.
 */
public final class RingShardBlock extends Block {
    public RingShardBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) == 0) {
            double x = pos.getX() + random.nextDouble();
            double y = pos.getY() + 1.02;
            double z = pos.getZ() + random.nextDouble();
            level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, (random.nextDouble() - 0.5) * 0.1, random.nextDouble() * 0.04,
                (random.nextDouble() - 0.5) * 0.1);
        }
        // a glint now and then, so that it is found among the ice it lies in (2026-12-22)
        if (random.nextInt(14) == 0) {
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.9, pos.getY() + 1.05 + random.nextDouble() * 0.3,
                pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.9, 0.0, 0.008 + random.nextDouble() * 0.012, 0.0);
        }
        if (random.nextInt(60) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS,
                0.25F, 0.35F + random.nextFloat() * 0.2F, false);
        }
    }
}
