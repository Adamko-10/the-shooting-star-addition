package dev.ss05.halley.world;

import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.content.HalleyContent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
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
 *
 * <p>The frost from the mark is never listed whole (Codex C5: a big frost radius made millions of chunks at the cast):
 * passes walk out from the mark ring by ring, only loaded chunks are read, and each remembers how far out it is frosted,
 * so a chunk the frost's edge crosses gets the rest at the next jolt (C1), and the strike counts as done when a pass at
 * the full reach finds nothing left on loaded land (C3). Every Roche shares one budget a server tick (C20).
 */
final class RocheLand {
    /** Server-thread time a tick may spend here. */
    private static final long BUDGET_NS = 12_000_000L;
    /** How long a bowl gets to be cut before the land round it is done all the same (and a big one some more, {@link Job}). */
    private static final int CUT_TICKS = 60;
    /** How long it waits for its land to load, after the strike: 20 minutes. */
    private static final long LINGER = 24_000L;

    private final ServerLevel level;
    private final RochePlan plan;
    private final BlockPos spared;
    private final boolean shards;
    private final RocheRock rock;
    /** The landings the frost leaves open. */
    private final List<RochePlan.Impact> bowls;
    private final long madeAt;
    private final List<Job> jobs = new ArrayList<>();
    /** How far out from the mark each loaded chunk it reached is frosted (by ChunkPos.toLong). */
    private final Long2DoubleOpenHashMap frosted = new Long2DoubleOpenHashMap();
    private final int middleX;
    private final int middleZ;
    /** The last square ring of chunks round the mark's that holds land within the frost's full radius. */
    private final int rings;
    /** The pass under way: its ring and place in it, the reach it works to (-1: none), what it found. */
    private int walkRing;
    private int walkStep;
    private double walkReach = -1.0;
    private boolean walkWorked;
    private boolean walkSawUnloaded;
    private int walkCount;
    /** The reach of the last pass that found no loaded chunk left to frost. */
    private double cleanReach = -1.0;
    /** Chunks within the full frost (-1 until a pass at the full reach has counted them) and how many are fully frosted. */
    private int frostTotal = -1;
    private int frostFull;
    private int rest;
    private int sinceSweep;
    private double now;
    /** The budget every Roche shares this server tick (C20). */
    private static int budgetTick = Integer.MIN_VALUE;
    private static long budgetEnd;

    /** One crater's land: its chunks, once its bowl is cut. */
    private static final class Job {
        final RochePlan.Impact crater;
        @Nullable
        final Excavation carving;
        final ArrayDeque<ChunkPos> todo = new ArrayDeque<>();
        final List<ChunkPos> waiting = new ArrayList<>();
        /** Where the main crater's Ring Shards lie (x, z pairs), or the one in the middle of a small one; each goes once it is set. */
        final List<long[]> shardSpots = new ArrayList<>();
        boolean shardsLooked;
        /** The server tick by which every loaded chunk of its bowl is cut. */
        private final int cutBy;
        private final MinecraftServer server;

        Job(RochePlan.Impact crater, @Nullable Excavation carving, MinecraftServer server) {
            this.crater = crater;
            this.carving = carving;
            this.server = server;
            double across = crater.radius() / 8.0 + 2.0;
            this.cutBy = server.getTickCount() + CUT_TICKS + (int) (across * across / Math.max(1, HalleyConfig.chunksPerTick()));
        }

        /**
         * Its bowl is cut, or all of it that is loaded: one chunk that isn't held back the rim, the shards and all the frost of a mark
         * near the edge of the loaded land (2026-12-22).
         */
        boolean ready() {
            return this.carving == null || this.carving.done() || this.server.getTickCount() >= this.cutBy;
        }
    }

    RocheLand(ServerLevel level, RochePlan plan, BlockPos spared, boolean shards) {
        this.level = level;
        this.plan = plan;
        this.spared = spared;
        this.shards = shards;
        this.rock = new RocheRock(plan);
        // (a piece that digs nothing where the main bowl will be has no bowl for the frost to leave out; one in water keeps its hole in the ice)
        this.bowls = plan.impacts().stream().filter(c -> c.water() || plan.digs(c)).toList();
        this.madeAt = level.getGameTime();
        ChunkPos middle = new ChunkPos(BlockPos.containing(plan.target));
        this.middleX = middle.x;
        this.middleZ = middle.z;
        this.rings = (int) Math.ceil(plan.params.frostRadius() / 16.0) + 1;
        this.frosted.defaultReturnValue(-1.0);
        if (plan.params.frostRadius() <= 0) {
            // no frost from the mark: nothing to walk
            this.cleanReach = 0.0;
            this.frostTotal = 0;
        }
    }

    /** This server tick's end for all of Roche's land work. */
    private static long deadline(ServerLevel level) {
        int tick = level.getServer().getTickCount();
        if (tick != budgetTick) {
            budgetTick = tick;
            budgetEnd = System.nanoTime() + BUDGET_NS;
        }
        return budgetEnd;
    }

    /** A crater has landed: its rim, shards and frost follow once {@code carving} (its bowl) is done. */
    void add(RochePlan.Impact crater, @Nullable Excavation carving) {
        Job job = new Job(crater, carving, this.level.getServer());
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

    private double farthest(ChunkPos pos, double cx, double cz) {
        double x = Math.max(Math.abs(pos.getMinBlockX() - cx), Math.abs(pos.getMaxBlockX() + 1 - cx));
        double z = Math.max(Math.abs(pos.getMinBlockZ() - cz), Math.abs(pos.getMaxBlockZ() + 1 - cz));
        return Math.hypot(x, z);
    }

    /** The work tick {@code t} of the strike allows (after the strike: {@link Double#MAX_VALUE}, everything), for up to {@link #BUDGET_NS}. */
    void tick(double t) {
        this.now = t;
        long deadline = deadline(this.level);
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
            if (sweep || !job.shardsLooked) {
                job.shardsLooked = true;
                this.shards(job);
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
        this.walk(this.plan.ground.frostReach(Math.min(t, 1.0E9)), deadline);
    }

    /** The frost's passes, ring by ring out from the mark, up to {@code reach}, until {@code deadline}. */
    private void walk(double reach, long deadline) {
        if (reach <= 0.0) {
            return;
        }
        double full = this.plan.params.frostRadius();
        double cx = this.plan.target.x;
        double cz = this.plan.target.z;
        if (this.walkReach < 0.0) {
            // a new pass: at once when the frost has reached further, else every second while land waits to load
            boolean further = reach > this.cleanReach;
            if (!further && (this.frostTotal >= 0 && this.frostFull >= this.frostTotal || --this.rest > 0)) {
                return;
            }
            this.walkReach = reach;
            this.walkRing = 0;
            this.walkStep = 0;
            this.walkWorked = false;
            this.walkSawUnloaded = false;
            this.walkCount = 0;
        }
        int lastRing = Math.min(this.rings, (int) Math.ceil(this.walkReach / 16.0) + 1);
        // the clock is read after every chunk frosted (real work) and every 32 skipped ones (cheap)
        int cheap = 0;
        while (cheap != 0 || System.nanoTime() < deadline) {
            cheap = (cheap + 1) & 31;
            if (this.walkRing > lastRing) {
                // the pass is over
                if (!this.walkWorked) {
                    this.cleanReach = Math.max(this.cleanReach, this.walkReach);
                }
                if (this.walkReach >= full && this.frostTotal < 0) {
                    this.frostTotal = this.walkCount;
                }
                this.walkReach = -1.0;
                this.rest = 20;
                return;
            }
            int d = this.walkRing;
            int side = d == 0 ? 0 : this.walkStep / (2 * d);
            int off = d == 0 ? 0 : this.walkStep % (2 * d);
            int dx = side == 0 ? -d + off : side == 1 ? d : side == 2 ? d - off : -d;
            int dz = side == 0 ? -d : side == 1 ? -d + off : side == 2 ? d : d - off;
            if (++this.walkStep >= Math.max(1, 8 * d)) {
                this.walkStep = 0;
                this.walkRing++;
            }
            ChunkPos pos = new ChunkPos(this.middleX + dx, this.middleZ + dz);
            if (this.nearest(pos, cx, cz) > this.walkReach) {
                continue;
            }
            this.walkCount++;
            long key = pos.toLong();
            double done = this.frosted.get(key);
            double whole = Math.min(full, this.farthest(pos, cx, cz));
            if (done >= this.walkReach || done >= whole) {
                continue;
            }
            if (!this.level.hasChunk(pos.x, pos.z)) {
                this.walkSawUnloaded = true;
                continue;
            }
            this.frostChunk(pos, done, this.walkReach);
            cheap = 0;
            this.frosted.put(key, this.walkReach);
            this.walkWorked = true;
            if (this.walkReach >= whole) {
                this.frostFull++;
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
        return this.mainJob() != null && this.cleanReach >= this.plan.params.frostRadius();
    }

    boolean finished() {
        if (this.level.getGameTime() - this.madeAt > LINGER) {
            return true;
        }
        for (Job job : this.jobs) {
            if (!job.todo.isEmpty() || !job.waiting.isEmpty() || !job.shardSpots.isEmpty()) {
                return false;
            }
        }
        return this.frostTotal >= 0 && this.frostFull >= this.frostTotal;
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
                double edge = c.radius() * this.plan.ground.edge(c, x + 0.5, z + 0.5);
                if (r >= c.radius() * 1.9 + 2.0) {
                    continue;
                }
                if (r < edge) {
                    // the bowl: cut by its carving; only the shards go here
                    continue;
                }
                double rim = this.plan.ground.rimHeight(c, x + 0.5, z + 0.5);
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
        if (!blocks.isEmpty()) {
            StarBridge.paint(this.level, blocks);
        }
    }

    /** Sets the Ring Shards whose bowl is cut where they lie (looked for again every second until it is, or the bowl is done). */
    private void shards(Job job) {
        if (job.shardSpots.isEmpty()) {
            return;
        }
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        job.shardSpots.removeIf(spot -> {
            int x = (int) spot[0];
            int z = (int) spot[1];
            if (!this.level.hasChunk(x >> 4, z >> 4)) {
                return false;
            }
            BlockPos top = new BlockPos(x, this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
            if (!RocheRock.isFloor(this.level.getBlockState(top))) {
                // not cut yet; or cut and something protected stands there: then none
                return job.carving == null || job.carving.done();
            }
            blocks.put(top, HalleyContent.RING_SHARD.get().defaultBlockState());
            return true;
        });
        if (!blocks.isEmpty()) {
            StarBridge.paint(this.level, blocks);
        }
    }

    /** The rim: rock with ice lying on it, piled {@code height} blocks over the ground. */
    private void rim(Map<BlockPos, BlockState> blocks, int x, int z, double height) {
        int ground = ProximaStrike.groundAt(this.level, x, z);
        int h = (int) Math.round(height);
        for (int i = 1; i <= h; i++) {
            BlockPos at = new BlockPos(x, ground + i, z);
            BlockState was = this.level.getBlockState(at);
            if (!was.isAir() && !was.canBeReplaced()) {
                break;
            }
            blocks.put(at, this.rock.rim(x, z, h - i));
        }
    }

    // ---- Frost. ----------------------------------------------------------------------------------------------------

    /** The frost from the mark in this chunk, from {@code from} out to {@code reach}: patchy, thinning out toward its edge. */
    private void frostChunk(ChunkPos pos, double from, double reach) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        double f = this.plan.params.frostRadius();
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
            for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                double r = Math.hypot(x + 0.5 - this.plan.target.x, z + 0.5 - this.plan.target.z);
                if (r > reach || r <= from || this.inBowl(x + 0.5, z + 0.5)) {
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
        for (RochePlan.Impact c : this.bowls) {
            // the plain distance first: the edge is an arctangent and two sines, for each of up to 61 craters a column
            double r = this.plan.horizontal(c, x, z);
            if (r < c.radius() * 1.09 + 0.5 && r < c.radius() * this.plan.ground.edge(c, x, z) + 0.5) {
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
        // (nor over a rim just piled on this column: its lowest block turned to snow, and the rest hung over it)
        if (!blocks.getOrDefault(up, this.level.getBlockState(up)).isAir() || !snow.canSurvive(this.level, up)) {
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
