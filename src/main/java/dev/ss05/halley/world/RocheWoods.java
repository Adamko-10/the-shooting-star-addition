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
import org.jspecify.annotations.Nullable;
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
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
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
    /** A tree's leaves are those this many steps from its own logs, through leaves (the game's own let go at seven, most grow within four). */
    private static final int LEAF_STEPS = 5;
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
        int bottom = this.level.getMinY();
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
        // (done with: logs of trees felled already, and of those too big or built on, which would be searched anew for each of their crowns)
        Set<BlockPos> taken = new HashSet<>();
        for (BlockPos crown : crowns) {
            double k = this.plan.horizontal(c, crown.getX() + 0.5, crown.getZ() + 0.5) / c.radius();
            if (k > SNAPS || taken.contains(crown) || k > BARE && this.plan.noise(crown.getX(), 281, crown.getZ()) > 0.7F) {
                continue;
            }
            List<BlockPos> parts = this.tree(crown, taken);
            if (!parts.isEmpty()) {
                taken.addAll(parts);
                this.snap(c, crown, parts, blocks, load);
            }
        }
        this.hanging(blocks);
    }

    /**
     * What lay on or hung from the leaves and logs that go, goes with them: snow, vines, bee nests, cocoa, propagules. Nothing written here
     * updates its neighbours, so all of it would stay in the air (as {@link JumboStrike} clears the snow off its trees).
     */
    private void hanging(Map<BlockPos, BlockState> blocks) {
        ArrayDeque<BlockPos> gone = new ArrayDeque<>();
        blocks.forEach((p, s) -> {
            if (s.isAir()) {
                gone.add(p);
            }
        });
        while (!gone.isEmpty()) {
            BlockPos p = gone.poll();
            for (Direction way : Direction.values()) {
                BlockPos at = p.relative(way);
                BlockState s = this.soon(blocks, at);
                if (s != null && !s.isAir() && this.falls(blocks, at, s, way) && !Protected.is(s) && !StarBridge.spares(this.level, at.getX(), at.getZ())) {
                    blocks.put(at, Blocks.AIR.defaultBlockState());
                    gone.add(at);
                }
            }
        }
    }

    /** Whether {@code s} at {@code at} was held by its neighbour that is gone now ({@code way}: from that one to it). */
    private boolean falls(Map<BlockPos, BlockState> blocks, BlockPos at, BlockState s, Direction way) {
        if (s.is(Blocks.SNOW)) {
            return way == Direction.UP;
        }
        // (and the pale garden's hanging moss, which the main version's Minecraft doesn't have)
        if (s.is(Blocks.MANGROVE_PROPAGULE) || s.is(Blocks.PALE_HANGING_MOSS)) {
            return way == Direction.DOWN;
        }
        if (s.is(Blocks.COCOA)) {
            return s.getValue(CocoaBlock.FACING) == way.getOpposite();
        }
        if (s.is(Blocks.BEE_NEST)) {
            for (Direction side : Direction.values()) {
                BlockState by = this.soon(blocks, at.relative(side));
                if (by == null || by.is(BlockTags.LOGS)) {
                    return false;
                }
            }
            return true;
        }
        if (s.is(Blocks.VINE)) {
            BlockState over = this.soon(blocks, at.above());
            if (over == null || over.is(Blocks.VINE)) {
                return false;
            }
            for (Direction side : Direction.values()) {
                if (side != Direction.DOWN && s.getValue(VineBlock.getPropertyForFace(side))) {
                    BlockState by = this.soon(blocks, at.relative(side));
                    if (by == null || !by.isAir() && !by.is(Blocks.VINE)) {
                        return false;
                    }
                }
            }
            return true;
        }
        return false;
    }

    /** What is at this spot once {@code blocks} is written; null where the land isn't loaded. */
    @Nullable
    private BlockState soon(Map<BlockPos, BlockState> blocks, BlockPos p) {
        BlockState s = blocks.get(p);
        return s != null ? s : this.stateNow(p);
    }

    private static boolean natural(BlockState leaves) {
        return !leaves.hasProperty(LeavesBlock.PERSISTENT) || !leaves.getValue(LeavesBlock.PERSISTENT);
    }

    /**
     * The whole tree a crown belongs to: its logs, then the natural leaves near them; or nothing if it is too big or part of a build (then
     * its logs go into {@code done}). Never from a leaf on into another log: in a wood all crowns touch, and it was one tree with its
     * neighbours, too big to fell (2026-12-22). Each of those falls by its own crown.
     */
    private List<BlockPos> tree(BlockPos crown, Set<BlockPos> done) {
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        List<BlockPos> logs = new ArrayList<>();
        open.add(crown);
        seen.add(crown);
        boolean fells = true;
        // the logs reach their neighbours all round (branches)
        while (!open.isEmpty() && logs.size() <= MAX_LOGS) {
            BlockPos p = open.poll();
            BlockState s = this.stateNow(p);
            if (s == null || built(s)) {
                fells = false;
                continue;
            }
            if (!s.is(BlockTags.LOGS) || Protected.is(s)) {
                continue;
            }
            logs.add(p);
            for (BlockPos n : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                if (Math.hypot(n.getX() - crown.getX(), n.getZ() - crown.getZ()) <= 8.0 && !seen.contains(n)) {
                    BlockPos next = n.immutable();
                    seen.add(next);
                    open.add(next);
                }
            }
        }
        if (!fells || logs.size() > MAX_LOGS) {
            done.addAll(logs);
            return List.of();
        }
        // then its leaves, which only spread to what they touch, a step further out each round
        List<BlockPos> out = new ArrayList<>(logs);
        List<BlockPos> edge = logs;
        Set<BlockPos> asked = new HashSet<>(logs);
        for (int step = 0; step < LEAF_STEPS && !edge.isEmpty(); step++) {
            List<BlockPos> next = new ArrayList<>();
            for (BlockPos p : edge) {
                for (Direction way : Direction.values()) {
                    BlockPos n = p.relative(way);
                    if (Math.hypot(n.getX() - crown.getX(), n.getZ() - crown.getZ()) > 8.0 || !asked.add(n)) {
                        continue;
                    }
                    BlockState s = this.stateNow(n);
                    if (s == null || built(s) || out.size() >= MAX_TREE) {
                        done.addAll(logs);
                        return List.of();
                    }
                    if (s.is(BlockTags.LEAVES) && natural(s) && !Protected.is(s)) {
                        out.add(n);
                        next.add(n);
                    }
                }
            }
            edge = next;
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
                block.syncVelocity = true;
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
            this.level.playSound(null, crown, HalleyContent.JUMBO_TREECRACK, SoundSource.BLOCKS, 1.6F,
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
