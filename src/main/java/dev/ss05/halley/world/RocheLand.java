package dev.ss05.halley.world;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.content.HalleyContent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

/**
 * Roche's land round its craters, chunk by chunk, once each crater's bowl is cut: the raised rim of rubble (rock and
 * packed ice), the Ring Shards in the bowls, frost round each crater out to 1.9 radii; then, after the main piece, frost
 * spreading from the mark in three jolts (snow layers on the ground, patchy and thinning out; water to ice; snow on the
 * leaves). Only loaded land is touched, never loaded for it: the rest is done as it loads ({@link RocheStrike#tickLingering}).
 * Each chunk is written in one go through the remote's carver (relit and resent once; protected blocks never written).
 */
final class RocheLand {
    /** Server-thread time a tick may spend here. */
    private static final long BUDGET_NS = 12_000_000L;
    /** How long it waits for its land to load, after the strike: 20 minutes. */
    private static final long LINGER = 24_000L;

    private final ServerLevel level;
    private final RochePlan plan;
    private final BlockPos spared;
    private final boolean shards;
    private final long madeAt;
    private final List<Job> jobs = new ArrayList<>();
    /** The frost from the mark: chunks in the order the jolts reach them. */
    private final ArrayDeque<ChunkPos> frost = new ArrayDeque<>();
    private final List<ChunkPos> frostWaiting = new ArrayList<>();
    private int sinceSweep;
    private double now;

    /** One crater's land: its chunks, once its bowl is cut. */
    private static final class Job {
        final RochePlan.Impact crater;
        @Nullable
        final Excavation carving;
        final ArrayDeque<ChunkPos> todo = new ArrayDeque<>();
        final List<ChunkPos> waiting = new ArrayList<>();
        /** Where the main crater's Ring Shards lie (x, z pairs), or the one in the middle of a small one. */
        final List<long[]> shardSpots = new ArrayList<>();

        Job(RochePlan.Impact crater, @Nullable Excavation carving) {
            this.crater = crater;
            this.carving = carving;
        }

        boolean ready() {
            return this.carving == null || this.carving.done();
        }
    }

    RocheLand(ServerLevel level, RochePlan plan, BlockPos spared, boolean shards) {
        this.level = level;
        this.plan = plan;
        this.spared = spared;
        this.shards = shards;
        this.madeAt = level.getGameTime();
        double reach = plan.params.frostRadius() + 1.0;
        int r = (int) Math.ceil(reach / 16.0) + 1;
        ChunkPos middle = new ChunkPos(BlockPos.containing(plan.target));
        List<ChunkPos> chunks = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                ChunkPos pos = new ChunkPos(middle.x + dx, middle.z + dz);
                if (this.nearest(pos, plan.target.x, plan.target.z) <= reach) {
                    chunks.add(pos);
                }
            }
        }
        chunks.sort(Comparator.comparingDouble(pos -> this.nearest(pos, plan.target.x, plan.target.z)));
        this.frost.addAll(chunks);
    }

    /** A crater has landed: its rim, shards and frost follow once {@code carving} (its bowl) is done. */
    void add(RochePlan.Impact crater, @Nullable Excavation carving) {
        Job job = new Job(crater, carving);
        double reach = crater.radius() * 1.9 + 2.0;
        int r = (int) Math.ceil(reach / 16.0) + 1;
        ChunkPos middle = new ChunkPos(BlockPos.containing(crater.x(), 0, crater.z()));
        List<ChunkPos> chunks = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                ChunkPos pos = new ChunkPos(middle.x + dx, middle.z + dz);
                if (this.nearest(pos, crater.x(), crater.z()) <= reach) {
                    chunks.add(pos);
                }
            }
        }
        chunks.sort(Comparator.comparingDouble(pos -> this.nearest(pos, crater.x(), crater.z())));
        job.todo.addAll(chunks);
        if (this.shards) {
            if (crater.main()) {
                // five to seven at the bottom of the main crater
                int n = 5 + (int) (this.plan.noise(crater.index(), 1, 2) * 3.0F);
                for (int i = 0; i < n; i++) {
                    double a = this.plan.noise(i, 3, 4) * Math.PI * 2.0;
                    double d = crater.radius() * 0.28 * Math.sqrt(this.plan.noise(i, 5, 6));
                    job.shardSpots.add(new long[] {(long) Math.floor(crater.x() + Math.cos(a) * d), (long) Math.floor(crater.z() + Math.sin(a) * d)});
                }
            } else {
                job.shardSpots.add(new long[] {(long) Math.floor(crater.x()), (long) Math.floor(crater.z())});
            }
        }
        this.jobs.add(job);
    }

    private double nearest(ChunkPos pos, double cx, double cz) {
        double x = Math.max(pos.getMinBlockX(), Math.min(cx, pos.getMaxBlockX() + 1));
        double z = Math.max(pos.getMinBlockZ(), Math.min(cz, pos.getMaxBlockZ() + 1));
        return Math.hypot(x - cx, z - cz);
    }

    /** The work tick {@code t} of the strike allows (after the strike: {@link Double#MAX_VALUE}, everything), for up to {@link #BUDGET_NS}. */
    void tick(double t) {
        this.now = t;
        long deadline = System.nanoTime() + BUDGET_NS;
        boolean sweep = ++this.sinceSweep >= 20;
        if (sweep) {
            this.sinceSweep = 0;
        }
        for (Job job : this.jobs) {
            if (sweep && !job.waiting.isEmpty()) {
                job.todo.addAll(job.waiting);
                job.waiting.clear();
            }
            if (!job.ready()) {
                continue;
            }
            while (!job.todo.isEmpty() && System.nanoTime() < deadline) {
                ChunkPos pos = job.todo.poll();
                if (this.level.hasChunk(pos.x, pos.z)) {
                    this.crater(job, pos);
                } else {
                    job.waiting.add(pos);
                }
            }
        }
        // the frost from the mark waits for the main crater's bowl (it lies over its rim)
        Job main = this.mainJob();
        if (main == null || !main.ready() || !main.todo.isEmpty()) {
            return;
        }
        if (sweep && !this.frostWaiting.isEmpty()) {
            for (ChunkPos pos : this.frostWaiting) {
                this.frost.addFirst(pos);
            }
            this.frostWaiting.clear();
        }
        double reach = this.plan.frostReach(Math.min(t, 1.0E9));
        while (!this.frost.isEmpty() && System.nanoTime() < deadline
            && this.nearest(this.frost.peek(), this.plan.target.x, this.plan.target.z) <= reach) {
            ChunkPos pos = this.frost.poll();
            if (this.level.hasChunk(pos.x, pos.z)) {
                this.frostChunk(pos, reach);
            } else {
                this.frostWaiting.add(pos);
            }
        }
    }

    @Nullable
    private Job mainJob() {
        for (Job job : this.jobs) {
            if (job.crater.main()) {
                return job;
            }
        }
        return null;
    }

    /** Every loaded chunk is done (the others wait for their land to load). */
    boolean loadedDone() {
        for (Job job : this.jobs) {
            if (!job.ready() || !job.todo.isEmpty()) {
                return false;
            }
        }
        return this.mainJob() != null && this.frost.isEmpty();
    }

    boolean finished() {
        if (this.level.getGameTime() - this.madeAt > LINGER) {
            return true;
        }
        for (Job job : this.jobs) {
            if (!job.todo.isEmpty() || !job.waiting.isEmpty()) {
                return false;
            }
        }
        return this.frost.isEmpty() && this.frostWaiting.isEmpty();
    }

    // ---- One crater's chunk: the rim, the shards, the frost round it. --------------------------------------------

    private void crater(Job job, ChunkPos pos) {
        RochePlan.Impact c = job.crater;
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
            for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                if (Math.abs(x - this.spared.getX()) <= 2 && Math.abs(z - this.spared.getZ()) <= 2) {
                    continue;
                }
                double r = this.plan.horizontal(c, x + 0.5, z + 0.5);
                double edge = c.radius() * this.plan.edge(c, x + 0.5, z + 0.5);
                if (r >= c.radius() * 1.9 + 2.0) {
                    continue;
                }
                if (r < edge) {
                    // the bowl: cut by its carving; only the shards go here
                    continue;
                }
                double rim = this.plan.rimHeight(c, x + 0.5, z + 0.5);
                if (rim >= 0.5) {
                    this.rim(blocks, x, z, rim);
                }
                // frost round it, thinning out to 1.9 radii
                double k = (r - edge) / Math.max(1.0, c.radius() * 0.9);
                if (this.plan.noise(x, 21, z) < 0.92 * (1.0 - k)) {
                    this.frostColumn(blocks, x, z, 1 + (k < 0.3 ? 1 : 0));
                }
            }
        }
        for (long[] spot : job.shardSpots) {
            int x = (int) spot[0];
            int z = (int) spot[1];
            if (x >> 4 == pos.x && z >> 4 == pos.z) {
                int top = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                if (top > this.level.getMinBuildHeight()) {
                    blocks.put(new BlockPos(x, top, z), HalleyContent.RING_SHARD.get().defaultBlockState());
                }
            }
        }
        if (!blocks.isEmpty()) {
            StarBridge.paint(this.level, blocks);
        }
    }

    /** The rim: rubble of rock and packed ice piled {@code height} blocks over the ground. */
    private void rim(Map<BlockPos, BlockState> blocks, int x, int z, double height) {
        int ground = ProximaStrike.groundAt(this.level, x, z);
        int h = (int) Math.round(height);
        for (int i = 1; i <= h; i++) {
            BlockPos at = new BlockPos(x, ground + i, z);
            BlockState was = this.level.getBlockState(at);
            if (!was.isAir() && !was.canBeReplaced()) {
                break;
            }
            blocks.put(at, this.rubble(x, ground + i, z));
        }
    }

    private BlockState rubble(int x, int y, int z) {
        float n = this.plan.noise(x, y + 40, z);
        if (n < 0.34F) {
            return Blocks.PACKED_ICE.defaultBlockState();
        }
        if (n < 0.54F) {
            return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        }
        if (n < 0.68F) {
            return Blocks.BASALT.defaultBlockState();
        }
        if (n < 0.78F) {
            return Blocks.TUFF.defaultBlockState();
        }
        if (n < 0.88F) {
            return Blocks.GRAVEL.defaultBlockState();
        }
        return n < 0.94F ? Blocks.BLUE_ICE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState();
    }

    // ---- Frost. ----------------------------------------------------------------------------------------------------

    /** The frost from the mark in this chunk, out to {@code reach}: patchy, thinning out toward its edge. */
    private void frostChunk(ChunkPos pos, double reach) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        double f = this.plan.params.frostRadius();
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
            for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                double r = Math.hypot(x + 0.5 - this.plan.target.x, z + 0.5 - this.plan.target.z);
                if (r > reach || this.inBowl(x + 0.5, z + 0.5)) {
                    continue;
                }
                double k = r / f;
                double chance = 0.08 + 0.85 * Math.pow(Math.max(0.0, 1.0 - k), 0.6);
                // patches, not salt and pepper: a coarse noise over the fine one
                float patch = this.plan.noise(x >> 3, 31, z >> 3);
                if (this.plan.noise(x, 29, z) * 0.6F + patch * 0.4F < chance) {
                    this.frostColumn(blocks, x, z, k < 0.25 ? 2 : 1);
                }
            }
        }
        if (!blocks.isEmpty()) {
            StarBridge.paint(this.level, blocks);
        }
    }

    private boolean inBowl(double x, double z) {
        for (RochePlan.Impact c : this.plan.impacts()) {
            if (this.plan.horizontal(c, x, z) < c.radius() * this.plan.edge(c, x, z) + 0.5) {
                return true;
            }
        }
        return false;
    }

    /** One column frosted: water to ice, plants under snow, snow on the ground and on leaves. */
    private void frostColumn(Map<BlockPos, BlockState> blocks, int x, int z, int layers) {
        int top = this.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        BlockPos at = new BlockPos(x, top, z);
        BlockState state = blocks.getOrDefault(at, this.level.getBlockState(at));
        if (state.getFluidState().is(Fluids.WATER) && state.getFluidState().isSource() && state.is(Blocks.WATER)) {
            blocks.put(at, Blocks.ICE.defaultBlockState());
            return;
        }
        if (!state.getFluidState().isEmpty() || state.is(Blocks.SNOW) || state.is(BlockTags.ICE)) {
            return;
        }
        BlockState snow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers);
        if (state.canBeReplaced() && !state.isAir()) {
            // a plant: snow in its place, on the ground under it
            BlockState below = this.level.getBlockState(at.below());
            if (snow.canSurvive(this.level, at)) {
                blocks.put(at, snow);
                this.snowy(blocks, at.below(), below);
            }
            return;
        }
        BlockPos up = at.above();
        if (!this.level.getBlockState(up).isAir() || !snow.canSurvive(this.level, up)) {
            return;
        }
        blocks.put(up, snow);
        this.snowy(blocks, at, state);
    }

    /** Grass and podzol under snow show it (the game sets that on a neighbour update, which the carver skips). */
    private void snowy(Map<BlockPos, BlockState> blocks, BlockPos at, BlockState state) {
        if (state.hasProperty(SnowyDirtBlock.SNOWY) && !state.getValue(SnowyDirtBlock.SNOWY)) {
            blocks.put(at, state.setValue(SnowyDirtBlock.SNOWY, true));
        }
    }
}
