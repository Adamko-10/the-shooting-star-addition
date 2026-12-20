package dev.ss05.halley.world;

import dev.ss05.halley.JumboPass;
import dev.ss05.halley.JumboWeather;
import dev.ss05.halley.compat.StarBridge;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> The ring of torn, burnt ground JuMBO's push leaves round whoever pushed it (2026-12-16, task L1,
 * Adam's pick "A scorched ring on the ground"). Painted once, at the push, so it costs one tick of a few hundred blocks.
 * Only natural ground is burnt (earth, sand, gravel, stone and the plants on it), never anything built, and only in chunks
 * that are loaded (getChunkNow: round 4's rule, nothing here may load a chunk).
 */
final class JumboScorch {
    private JumboScorch() {
    }

    static int ring(ServerLevel level, Vec3 at, long seed) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        int out = Mth.ceil(JumboPass.SCORCH + JumboPass.SCORCH_HALF) + 2;
        int cx = Mth.floor(at.x);
        int cz = Mth.floor(at.z);
        double land = land(level, at);
        for (int dx = -out; dx <= out; dx++) {
            for (int dz = -out; dz <= out; dz++) {
                double r = Math.hypot(dx, dz);
                int x = cx + dx;
                int z = cz + dz;
                // ragged: its edge wanders in and out, and it breaks off here and there
                double wander = 1.6 * (JumboWeather.hash(seed, Mth.floor(Math.atan2(dz, dx) * 6.0), 71) - 0.5);
                double off = Math.abs(r - JumboPass.SCORCH - wander) / JumboPass.SCORCH_HALF;
                double n = JumboWeather.hash(seed, x * 31 + z * 17, 72);
                if (off > 1.0 || n > 1.25 - 0.7 * off) {
                    continue;
                }
                LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                // (nor where another mod's shield keeps the strikes off)
                if (chunk == null || StarBridge.spares(level, x, z)) {
                    continue;
                }
                // (a chunk's height is the top block's own y: round 2's lesson)
                int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(top - land) > 8.0) {
                    continue;
                }
                BlockPos ground = new BlockPos(x, top, z);
                BlockState state = chunk.getBlockState(ground);
                if (!state.getFluidState().isEmpty() || !burns(state)) {
                    continue;
                }
                // what grows on it is gone, but never something built that stands there
                BlockState over = chunk.getBlockState(ground.above());
                if (!over.isAir()) {
                    if (!over.canBeReplaced() && !over.is(BlockTags.FLOWERS)) {
                        continue;
                    }
                    blocks.put(ground.above(), Blocks.AIR.defaultBlockState());
                    // tall grass and the tall flowers are two blocks high, and painting tells no neighbour
                    BlockState tip = chunk.getBlockState(ground.above(2));
                    if (over.getBlock() instanceof DoublePlantBlock && tip.is(over.getBlock())) {
                        blocks.put(ground.above(2), Blocks.AIR.defaultBlockState());
                    }
                }
                boolean deep = off < 0.55 && n < 0.5 && dry(level, ground);
                BlockPos floor = deep ? ground.below() : ground;
                if (deep) {
                    if (!burns(chunk.getBlockState(floor))) {
                        continue;
                    }
                    blocks.put(ground, Blocks.AIR.defaultBlockState());
                }
                double m = JumboWeather.hash(seed, x * 13 + z * 57, 73);
                blocks.put(floor, (m < 0.07 ? Blocks.MAGMA_BLOCK : off > 0.75 ? Blocks.COARSE_DIRT
                    : m < 0.5 ? Blocks.BLACKSTONE : m < 0.8 ? Blocks.BASALT : Blocks.COARSE_DIRT).defaultBlockState());
            }
        }
        if (!blocks.isEmpty()) {
            StarBridge.paint(level, blocks);
        }
        return blocks.size();
    }

    /** The land's own level where the ring goes, the middle one of its heights (whoever pushes may stand in a crack). */
    private static double land(ServerLevel level, Vec3 at) {
        List<Integer> heights = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            int x = Mth.floor(at.x + Math.cos(Math.PI * i / 12.0) * JumboPass.SCORCH);
            int z = Mth.floor(at.z + Math.sin(Math.PI * i / 12.0) * JumboPass.SCORCH);
            LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk != null) {
                heights.add(chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
            }
        }
        heights.sort(null);
        return heights.isEmpty() ? at.y : heights.get(heights.size() / 2);
    }

    /** No water or lava beside it (or land not loaded, which might hold some): a pit there would fill. */
    private static boolean dry(ServerLevel level, BlockPos ground) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = ground.relative(side);
            LevelChunk chunk = level.getChunkSource().getChunkNow(next.getX() >> 4, next.getZ() >> 4);
            if (chunk == null || !chunk.getBlockState(next).getFluidState().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Natural ground (the storm's own list is JumboStrike.ground's; this adds stone, which the blasts may have bared). */
    private static boolean burns(BlockState state) {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)
            || state.is(Blocks.GRAVEL) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.SNOW_BLOCK);
    }
}
