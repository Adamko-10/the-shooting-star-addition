package dev.ss05.halley.world;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.content.HalleyContent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The woods round Roche's craters (2026-12-22, Roche's polish, P3): green trees stood on the rims. Now, out to about 1.7 radii, they are
 * snapped, their trunks lying outward from the hit (as at Tunguska), a few pieces flying; further out the leaves are thinned. What a
 * tree is, and that nothing built is one, is JuMBO's ({@link JumboStrike}, "Trees torn apart"; that file is closed, so its tests are
 * repeated here), and stricter: a tree that touches anything built is left standing.
 */
final class RocheWoods {
    /** A tree bigger than this (in logs) is left alone: it may well be someone's build. */
    private static final int MAX_LOGS = 48;
    private static final int MAX_TREE = 520;
    /** Most pieces of trees one strike throws, and most trees heard breaking. */
    private static final int MAX_FLUNG = 160;
    private static final int MAX_CRACKS = 14;
    /** In radii: all leaves are gone and all trees down to here, trees snap out to there; past it leaves are only thinned. */
    private static final double BARE = 1.55;
    private static final double SNAPS = 1.72;
    private static final double THINNED = 1.95;

    private final ServerLevel level;
    private final RochePlan plan;
    private int flung;
    private int cracks;

    RocheWoods(ServerLevel level, RochePlan plan) {
        this.level = level;
        this.plan = plan;
    }

    /** The trees and leaves of one chunk round crater {@code c}: what becomes of them goes into {@code blocks}. */
    void fell(RochePlan.Impact c, LevelChunk chunk, Map<BlockPos, BlockState> blocks, JumboLoad load) {
        BlockState air = Blocks.AIR.defaultBlockState();
        int bottom = this.level.getMinBuildHeight();
        // the highest log of each column under natural leaves: a tree's crown
        List<BlockPos> crowns = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++) {
            for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
                double k = this.plan.horizontal(c, x + 0.5, z + 0.5) / c.radius();
                if (k < 0.9 || k > THINNED || StarBridge.spares(this.level, x, z)) {
                    continue;
                }
                double blown = k < BARE ? 1.0 : 1.0 - 0.8 * (k - BARE) / (THINNED - BARE);
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                boolean leafy = false;
                for (int y = top; y >= Math.max(bottom, top - 48); y--) {
                    at.set(x, y, z);
                    BlockState state = chunk.getBlockState(at);
                    if (state.isAir()) {
                        continue;
                    }
                    if (state.is(BlockTags.LEAVES)) {
                        if (natural(state)) {
                            leafy = true;
                            // (in clumps: leaves gone one by one look moth-eaten)
                            if (blown >= 1.0 || this.plan.noise(x >> 1, y >> 1, (z >> 1) + 9000) < blown) {
                                blocks.put(at.immutable(), air);
                            }
                        }
                        continue;
                    }
                    if (state.is(BlockTags.LOGS)) {
                        if (leafy) {
                            crowns.add(at.immutable());
                            leafy = false;
                        }
                        continue;
                    }
                    if (RocheLand.plant(state) || state.is(Blocks.SNOW)) {
                        continue;
                    }
                    break;
                }
            }
        }
        Set<BlockPos> taken = new HashSet<>();
        for (BlockPos crown : crowns) {
            double k = this.plan.horizontal(c, crown.getX() + 0.5, crown.getZ() + 0.5) / c.radius();
            if (k > SNAPS || taken.contains(crown) || k > BARE && this.plan.noise(crown.getX(), 281, crown.getZ()) > 0.7F) {
                continue;
            }
            List<BlockPos> parts = this.tree(crown);
            if (!parts.isEmpty()) {
                taken.addAll(parts);
                this.snap(c, crown, parts, blocks, load);
            }
        }
    }

    private static boolean natural(BlockState leaves) {
        return !leaves.hasProperty(LeavesBlock.PERSISTENT) || !leaves.getValue(LeavesBlock.PERSISTENT);
    }

    /** The whole tree a crown belongs to: its logs and natural leaves joined to them, or nothing if it is too big or part of a build. */
    private List<BlockPos> tree(BlockPos crown) {
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        List<BlockPos> out = new ArrayList<>();
        open.add(crown);
        seen.add(crown);
        int logs = 0;
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            BlockState s = this.stateNow(p);
            if (s == null || built(s)) {
                return List.of();
            }
            boolean log = s.is(BlockTags.LOGS);
            if (!log && !(s.is(BlockTags.LEAVES) && natural(s)) || Protected.is(s)) {
                continue;
            }
            out.add(p);
            if (log && ++logs > MAX_LOGS || out.size() > MAX_TREE) {
                return List.of();
            }
            // logs reach their neighbours all round (branches); leaves only spread to what they touch
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (!log && Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != 1) {
                            continue;
                        }
                        BlockPos n = p.offset(dx, dy, dz);
                        if (Math.hypot(n.getX() - crown.getX(), n.getZ() - crown.getZ()) <= 8.0 && seen.add(n)) {
                            open.add(n);
                        }
                    }
                }
            }
        }
        return out;
    }

    private static boolean built(BlockState s) {
        return s.is(BlockTags.PLANKS) || s.is(BlockTags.STAIRS) || s.is(BlockTags.SLABS) || s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS)
            || s.is(BlockTags.FENCES) || s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.WALLS) || s.is(BlockTags.WOOL)
            || s.is(BlockTags.LEAVES) && !natural(s) || s.hasBlockEntity() && !s.is(BlockTags.BEEHIVES);
    }

    /** One tree down: a stump, its trunk on the ground beyond it, a few pieces flying, the rest gone. */
    private void snap(RochePlan.Impact c, BlockPos crown, List<BlockPos> parts, Map<BlockPos, BlockState> blocks, JumboLoad load) {
        List<BlockPos> logs = new ArrayList<>();
        for (BlockPos p : parts) {
            BlockState s = this.stateNow(p);
            if (s != null && s.is(BlockTags.LOGS)) {
                logs.add(p);
            }
        }
        if (logs.isEmpty()) {
            return;
        }
        logs.sort(Comparator.comparingInt(BlockPos::getY));
        BlockPos foot = logs.get(0);
        BlockState wood = this.stateNow(foot);
        int tall = logs.get(logs.size() - 1).getY() - foot.getY() + 1;
        // no stump on the rim itself: it is piled there
        boolean onRim = this.plan.ground.rimHeight(c, foot.getX() + 0.5, foot.getZ() + 0.5) >= 1.5
            || this.plan.horizontal(c, foot.getX() + 0.5, foot.getZ() + 0.5) < c.radius() * 1.1;
        int stump = onRim ? 0 : Math.min(tall - 1, 1 + (int) (this.plan.noise(foot.getX(), 283, foot.getZ()) * 2.6F));
        Set<Long> trunk = new HashSet<>();
        for (BlockPos p : logs) {
            if (p.getY() == foot.getY()) {
                trunk.add(BlockPos.asLong(p.getX(), 0, p.getZ()));
            }
        }
        double ox = foot.getX() + 0.5 - c.x();
        double oz = foot.getZ() + 0.5 - c.z();
        double o = Math.max(0.01, Math.hypot(ox, oz));
        ox /= o;
        oz /= o;
        boolean flies = this.inner(crown.getX() >> 4, crown.getZ() >> 4);
        int thrown = 0;
        for (BlockPos p : parts) {
            BlockState s = this.stateNow(p);
            if (s == null || StarBridge.spares(this.level, p.getX(), p.getZ())
                || p.getY() < foot.getY() + stump && trunk.contains(BlockPos.asLong(p.getX(), 0, p.getZ()))) {
                continue;
            }
            float n = this.plan.noise(p.getX(), p.getY(), p.getZ());
            if (flies && thrown < 5 && n < 0.12F && this.flung < MAX_FLUNG && load.canFling() && this.inner(p.getX() >> 4, p.getZ() >> 4)) {
                FallingBlockEntity block = FallingBlockEntity.fall(this.level, p, s);
                // (they are splinters: none of it stays where it comes down)
                block.disableDrop();
                double hard = 0.5 + 5.0 * n;
                block.setDeltaMovement(ox * hard, 0.35 + 4.0 * n, oz * hard);
                block.hurtMarked = true;
                load.flung(block);
                blocks.remove(p);
                thrown++;
                this.flung++;
            } else {
                blocks.put(p, Blocks.AIR.defaultBlockState());
            }
        }
        this.lay(c, foot, wood, Math.min(9, tall - stump), Math.abs(ox) > Math.abs(oz) ? Direction.fromAxisAndDirection(Direction.Axis.X, sign(ox))
            : Direction.fromAxisAndDirection(Direction.Axis.Z, sign(oz)), blocks);
        if (this.cracks < MAX_CRACKS && this.plan.noise(crown.getX(), 285, crown.getZ()) < (this.plan.ground.stepped(c) ? 0.6F : 0.25F)) {
            this.cracks++;
            this.level.playSound(null, crown, HalleyContent.JUMBO_TREECRACK.get(), SoundSource.BLOCKS, 1.6F,
                0.85F + this.plan.noise(crown.getX(), 287, crown.getZ()) * 0.3F);
            this.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, wood), crown.getX() + 0.5, crown.getY() + 0.5, crown.getZ() + 0.5,
                24, 1.0, 1.4, 1.0, 0.2);
        }
    }

    private static Direction.AxisDirection sign(double x) {
        return x < 0.0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE;
    }

    /** The snapped trunk, on the ground beyond its stump, as far as the ground there is about level and free. */
    private void lay(RochePlan.Impact c, BlockPos foot, BlockState wood, int length, Direction way, Map<BlockPos, BlockState> blocks) {
        if (length < 3) {
            return;
        }
        BlockState lying = wood.hasProperty(RotatedPillarBlock.AXIS) ? wood.setValue(RotatedPillarBlock.AXIS, way.getAxis()) : wood;
        int y = Integer.MIN_VALUE;
        for (int i = 0; i < length; i++) {
            int x = foot.getX() + way.getStepX() * (2 + i);
            int z = foot.getZ() + way.getStepZ() * (2 + i);
            if (this.stateNow(new BlockPos(x, foot.getY(), z)) == null || StarBridge.spares(this.level, x, z)) {
                return;
            }
            // on the rim as it will be, if it reaches there
            int on = ProximaStrike.groundAt(this.level, x, z) + (int) Math.round(this.plan.ground.rimHeight(c, x + 0.5, z + 0.5)) + 1;
            if (y == Integer.MIN_VALUE) {
                y = on;
            }
            if (on > y || on < y - 1) {
                return;
            }
            BlockPos at = new BlockPos(x, y, z);
            BlockState was = blocks.getOrDefault(at, this.level.getBlockState(at));
            if (!was.isAir() && !RocheLand.plant(was) && !was.is(Blocks.SNOW)) {
                return;
            }
            blocks.put(at, lying);
        }
    }

    @Nullable
    private BlockState stateNow(BlockPos p) {
        LevelChunk chunk = this.level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(p);
    }

    /** Whether the four chunks round this one are loaded (a block that starts to fall updates its neighbours, which loads them on the spot). */
    private boolean inner(int cx, int cz) {
        ServerChunkCache cache = this.level.getChunkSource();
        return cache.getChunkNow(cx + 1, cz) != null && cache.getChunkNow(cx - 1, cz) != null && cache.getChunkNow(cx, cz + 1) != null
            && cache.getChunkNow(cx, cz - 1) != null;
    }
}
