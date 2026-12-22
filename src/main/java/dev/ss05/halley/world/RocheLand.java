package dev.ss05.halley.world;

import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.RocheGround;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.content.HalleyContent;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Roche's land round its craters, chunk by chunk, once each crater's bowl is cut: the trees round it snapped ({@link RocheWoods}), the
 * raised rim of dark rock with ice lying on it, rays of ice and snow over the grass round the heavy ones, frost out to 1.9 radii, the
 * Ring Shards, and in the main one Roche's heart ({@link RocheHeart}); then the frost from the mark, running out over the land in three
 * surges ({@link RocheGround#frostReach}; snow in drifts, thinning out, water to ice). Only loaded land is touched, never loaded for it:
 * the rest is done as it loads ({@link RocheStrike#tickLingering}). Each chunk is written in one go through the remote's carver (relit
 * and resent once; protected blocks never written), and none where another mod's shield keeps the strikes off.
 *
 * <p>The frost is never listed whole (Codex C5: a big frost radius made millions of chunks at the cast): passes walk out from the mark
 * ring by ring, as the Proxima CME's scorch does ({@link ProximaCmeLand}; 2026-12-22), and each chunk is written once, when the front the
 * clients draw has passed right over it, so that the white shows up behind the front and not in squares ahead of it.
 *
 * <p>Every Roche shares one budget a server tick (C20), and since 2026-12-22 it is JuMBO's ({@link JumboLoad}): the bowls are cut out of
 * it too, and it shrinks while the rest of the server is slow.
 */
final class RocheLand {
    /** How long a bowl gets to be cut before the land round it is done all the same (and a big one some more, {@link Job}). */
    private static final int CUT_TICKS = 60;
    /** How long it waits for its land to load, after the strike: 20 minutes. */
    private static final long LINGER = 24_000L;
    /** The land round a crater is worked on this many of its radii out. */
    private static final double ROUND = 1.9;

    private final ServerLevel level;
    private final RochePlan plan;
    private final RocheGround ground;
    private final RocheRock rock;
    private final RocheWoods woods;
    private final boolean shards;
    private final long madeAt;
    private final List<Job> jobs = new ArrayList<>();
    /** The main crater's, once it has landed. */
    @Nullable
    private Job main;
    /** The landings the frost leaves open. */
    private final List<RochePlan.Impact> bowls;

    private final int middleX;
    private final int middleZ;
    /** The last square ring of chunks round the mark's that holds land within the frost's full radius. */
    private final int rings;
    /** Chunks the frost has been laid in. */
    private final LongOpenHashSet frosted = new LongOpenHashSet();
    /** The frost's pass under way: its ring, its place in it, the reach it works to (below 0: none), what it found. */
    private int ring;
    private int step;
    private double reach = -1.0;
    private boolean worked;
    private boolean sawUnloaded;
    private boolean sawWaiting;
    /** The reach of the last pass that found nothing left to do on loaded land, and whether all of it was loaded. */
    private double clean = -1.0;
    private boolean whole;
    private int rest;
    private int sinceSweep;
    /** How far from the mark any of its land is made. */
    private final double extent;

    /** The budget every Roche shares this server tick (C20). */
    private static JumboLoad load = new JumboLoad();
    private static int loadTick = Integer.MIN_VALUE;

    /** One crater's land: its chunks, once its bowl is cut. */
    private static final class Job {
        final RochePlan.Impact crater;
        @Nullable
        final Excavation carving;
        final ArrayDeque<ChunkPos> todo = new ArrayDeque<>();
        final List<ChunkPos> waiting = new ArrayList<>();
        /** The chunks of the two lists above, for the frost, which comes after the rim. */
        final LongOpenHashSet open = new LongOpenHashSet();
        /** Where a small crater's Ring Shards go (x, z, how high the spike under it is); each goes from the list once it is set. */
        final List<int[]> shardSpots = new ArrayList<>();
        /** Whether Roche's heart is still to be set down (the main crater only). */
        boolean heart;
        boolean looked;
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

        boolean cut() {
            return this.carving == null || this.carving.done();
        }

        /**
         * Its bowl is cut, or all of it that is loaded: one chunk that isn't held back the rim, the shards and all the frost of a mark
         * near the edge of the loaded land (2026-12-22).
         */
        boolean ready() {
            return this.cut() || this.server.getTickCount() >= this.cutBy;
        }
    }

    RocheLand(ServerLevel level, RochePlan plan, boolean shards) {
        this.level = level;
        this.plan = plan;
        this.ground = plan.ground;
        this.shards = shards;
        this.rock = new RocheRock(plan);
        this.woods = new RocheWoods(level, plan);
        // (a piece that digs nothing where the main bowl will be has no bowl for the frost to leave out; one in water keeps its hole in the ice)
        this.bowls = plan.impacts().stream().filter(c -> c.water() || plan.digs(c)).toList();
        this.madeAt = level.getGameTime();
        ChunkPos middle = ChunkPos.containing(BlockPos.containing(plan.target));
        this.middleX = middle.x();
        this.middleZ = middle.z();
        this.rings = (int) Math.ceil(plan.params.frostRadius() / 16.0) + 1;
        this.extent = RocheFooting.reach(plan);
    }

    /** What Roche may spend on the world this server tick: begun by the first to ask, shared by all of them. */
    static JumboLoad load(ServerLevel level) {
        int tick = level.getServer().getTickCount();
        if (tick != loadTick) {
            if (tick != loadTick + 1) {
                // none ran for a while: its own share of the server's ticks, as it remembers it, is long out of date
                load = new JumboLoad();
            }
            loadTick = tick;
            load.begin(level.getServer());
        }
        return load;
    }

    /** The server stops: the budget remembers the blocks it threw, and through them the whole world. */
    static void forget() {
        load = new JumboLoad();
        loadTick = Integer.MIN_VALUE;
    }

    /** A crater has landed: the land round it follows once {@code carving} (its bowl) is cut. */
    void add(RochePlan.Impact crater, @Nullable Excavation carving) {
        if (this.jobs.isEmpty()) {
            RocheFooting.remember(this.level, this.plan);
        }
        Job job = new Job(crater, carving, this.level.getServer());
        double reach = crater.radius() * this.round(crater) + 2.0;
        int r = (int) Math.ceil(reach / 16.0) + 1;
        ChunkPos middle = ChunkPos.containing(BlockPos.containing(crater.x(), 0, crater.z()));
        List<ChunkPos> chunks = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                ChunkPos pos = new ChunkPos(middle.x() + dx, middle.z() + dz);
                if (nearest(pos.x(), pos.z(), crater.x(), crater.z()) <= reach) {
                    chunks.add(pos);
                    job.open.add(pos.pack());
                }
            }
        }
        chunks.sort(Comparator.comparingDouble(pos -> nearest(pos.x(), pos.z(), crater.x(), crater.z())));
        job.todo.addAll(chunks);
        if (crater.main()) {
            job.heart = true;
            this.main = job;
        } else if (this.shards) {
            this.spots(job);
        }
        this.jobs.add(job);
    }

    /** One Ring Shard in a small bowl, now and then away from its middle; in a heavy one two, on spikes, at the foot of its peak. */
    private void spots(Job job) {
        RochePlan.Impact c = job.crater;
        int n = this.plan.heavy(c) ? 2 : 1;
        for (int i = 0; i < n; i++) {
            double a = (this.plan.noise(c.index(), 3 + i, 271) * 0.7 + i * 0.5) * Math.PI * 2.0;
            double out = n > 1 ? 0.26 + 0.1 * this.plan.noise(c.index(), i, 273)
                : this.plan.noise(c.index(), i, 275) < 0.4F ? 0.15 + 0.25 * this.plan.noise(c.index(), i, 273) : 0.0;
            job.shardSpots.add(new int[] {Mth.floor(c.x() + Math.cos(a) * out * c.radius()), Mth.floor(c.z() + Math.sin(a) * out * c.radius()),
                n > 1 ? 3 - i : 1});
        }
    }

    /** How many of its radii out the land round a crater is worked on: the rays of a heavy one reach further. (The main one's go with the frost.) */
    private double round(RochePlan.Impact c) {
        return this.ground.stepped(c) && !c.main() ? RocheGround.RAYS : ROUND;
    }

    private static double nearest(int cx, int cz, double px, double pz) {
        double x = Math.max(cx * 16, Math.min(px, cx * 16 + 16));
        double z = Math.max(cz * 16, Math.min(pz, cz * 16 + 16));
        return Math.hypot(x - px, z - pz);
    }

    private static double farthest(int cx, int cz, double px, double pz) {
        double x = Math.max(Math.abs(cx * 16 - px), Math.abs(cx * 16 + 16 - px));
        double z = Math.max(Math.abs(cz * 16 - pz), Math.abs(cz * 16 + 16 - pz));
        return Math.hypot(x, z);
    }

    /** The work tick {@code t} of the strike allows (after the strike: {@link Double#MAX_VALUE}, everything), while the tick's budget lasts. */
    void tick(double t) {
        JumboLoad budget = load(this.level);
        boolean sweep = ++this.sinceSweep >= 20;
        if (sweep) {
            this.sinceSweep = 0;
        }
        // the main crater first, then the frost that runs out from it (both are watched), then what is left of the small ones
        if (this.main != null) {
            this.round(this.main, sweep, budget.deadline());
            if (this.main.ready()) {
                this.walk(this.ground.frostReach(Math.min(t, 1.0E9)), budget.until(0.7));
            }
        }
        for (Job job : this.jobs) {
            if (job != this.main) {
                this.round(job, sweep, budget.deadline());
            }
        }
        if (!this.jobs.isEmpty()) {
            RocheFooting.sweep(this.level, this.plan, this.extent);
        }
        budget.end();
    }

    /** Whether the main bowl is still being cut (with one of its chunks not loaded: for as long as the others take). */
    boolean cutting() {
        return this.main != null && !this.main.ready();
    }

    /** The land round one crater, as far as it goes before {@code deadline}. */
    private void round(Job job, boolean sweep, long deadline) {
        if (sweep && !job.waiting.isEmpty()) {
            job.todo.addAll(job.waiting);
            job.waiting.clear();
        }
        if (!job.ready()) {
            return;
        }
        if (sweep || !job.looked) {
            job.looked = true;
            if (job.heart && RocheHeart.place(this.level, this.plan, this.rock, this.shards, job.cut())) {
                job.heart = false;
            }
            this.shards(job);
        }
        List<ChunkPos> held = null;
        while (!job.todo.isEmpty() && System.nanoTime() < deadline) {
            ChunkPos pos = job.todo.poll();
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(pos.x(), pos.z());
            if (chunk == null) {
                job.waiting.add(pos);
            } else if (RocheFooting.waits(this.level, chunk, (x, z) -> this.rimTop(job.crater, x, z))) {
                (held = held == null ? new ArrayList<>() : held).add(pos);
            } else {
                this.crater(job.crater, chunk);
                job.open.remove(pos.pack());
            }
        }
        if (held != null) {
            // first again next tick
            held.forEach(job.todo::addFirst);
        }
    }

    /** How high this crater's rim will be in a column (its top's upper side); below the world where it raises nothing. */
    private double rimTop(RochePlan.Impact c, int x, int z) {
        double rim = this.ground.rimHeight(c, x + 0.5, z + 0.5);
        if (rim < 0.5 || StarBridge.spares(this.level, x, z)) {
            return Double.NEGATIVE_INFINITY;
        }
        List<RochePlan.Impact> others = this.near(new ChunkPos(x >> 4, z >> 4));
        others.remove(c);
        return this.inBowl(others, x + 0.5, z + 0.5) ? Double.NEGATIVE_INFINITY
            : ProximaStrike.groundAt(this.level, x, z) + 1 + (int) Math.round(rim);
    }

    /**
     * Frosts the loaded chunks the front has passed right over ({@code front} blocks out), once each. The passes are the Proxima CME's
     * ({@link ProximaCmeLand#tick}): ring by ring of chunks out from the mark.
     */
    private void walk(double front, long deadline) {
        if (front <= 0.0) {
            return;
        }
        double full = this.plan.params.frostRadius();
        double cx = this.plan.target.x;
        double cz = this.plan.target.z;
        // at its edge it stops: there everything under it is past
        double to = front >= full ? Double.MAX_VALUE : front;
        // the clock is read after every chunk frosted (real work) and every 32 skipped ones (cheap)
        int cheap = 0;
        while (cheap != 0 || System.nanoTime() < deadline) {
            cheap = cheap + 1 & 31;
            if (this.reach < 0.0) {
                // a new pass: at once when the frost has run on, else once a second while land waits to load
                if (to <= this.clean && (this.whole && this.clean == Double.MAX_VALUE || --this.rest > 0)) {
                    return;
                }
                this.reach = to;
                this.ring = 0;
                this.step = 0;
                this.worked = false;
                this.sawUnloaded = false;
                this.sawWaiting = false;
            }
            if (this.ring > this.rings || (this.ring - 1) * 16 > this.reach) {
                if (!this.worked) {
                    this.clean = this.reach;
                    this.whole = !this.sawUnloaded && !this.sawWaiting;
                }
                this.reach = -1.0;
                this.rest = 20;
                return;
            }
            int d = this.ring;
            int side = d == 0 ? 0 : this.step / (2 * d);
            int off = d == 0 ? 0 : this.step % (2 * d);
            int x = this.middleX + (side == 0 ? -d + off : side == 1 ? d : side == 2 ? d - off : -d);
            int z = this.middleZ + (side == 0 ? -d : side == 1 ? -d + off : side == 2 ? d : d - off);
            if (++this.step >= Math.max(1, 8 * d)) {
                this.step = 0;
                this.ring++;
            }
            long key = ChunkPos.pack(x, z);
            if (nearest(x, z, cx, cz) > full || this.frosted.contains(key)) {
                continue;
            }
            // (it lies over the main crater's rim, so that chunk's rim comes first)
            if (farthest(x, z, cx, cz) > this.reach || this.main != null && this.main.open.contains(key)) {
                this.sawWaiting = true;
                continue;
            }
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) {
                this.sawUnloaded = true;
                continue;
            }
            this.frostChunk(chunk);
            this.frosted.add(key);
            this.worked = true;
            cheap = 0;
        }
    }

    /** Every loaded chunk is done (the others wait for their land to load). */
    boolean loadedDone() {
        for (Job job : this.jobs) {
            if (!job.ready() || !job.todo.isEmpty()) {
                return false;
            }
        }
        return this.main != null && this.clean == Double.MAX_VALUE;
    }

    boolean finished() {
        if (this.level.getGameTime() - this.madeAt > LINGER) {
            return true;
        }
        for (Job job : this.jobs) {
            if (!job.todo.isEmpty() || !job.waiting.isEmpty() || !job.shardSpots.isEmpty() || job.heart) {
                return false;
            }
        }
        return this.clean == Double.MAX_VALUE && this.whole;
    }

    // ---- One crater's chunk: the trees, the rim, the rays, the frost round it. --------------------------------------

    private void crater(RochePlan.Impact c, LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        this.woods.fell(c, chunk, blocks, load);
        double out = c.radius() * this.round(c) + 2.0;
        // the other bowls that reach into this chunk stay open: no rim, ray or snow of this crater on their floors
        List<RochePlan.Impact> others = this.near(pos);
        others.remove(c);
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
            for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                double r = this.plan.horizontal(c, x + 0.5, z + 0.5);
                if (r >= out) {
                    continue;
                }
                double edge = c.radius() * this.ground.edge(c, x + 0.5, z + 0.5);
                // the bowl: cut by its carving
                if (r < edge && (r < edge * 0.9 || this.ground.bowlDepth(c, x + 0.5, z + 0.5) >= 0.5) || StarBridge.spares(this.level, x, z)) {
                    continue;
                }
                if (!others.isEmpty() && this.inBowl(others, x + 0.5, z + 0.5)) {
                    continue;
                }
                double rim = this.ground.rimHeight(c, x + 0.5, z + 0.5);
                if (rim >= 0.5) {
                    this.rim(blocks, x, z, rim);
                } else {
                    this.ray(c, blocks, x, z);
                }
                // frost round it: whole at the rim, then in drifts, out to 1.9 radii
                double k = Math.max(0.0, r - edge) / Math.max(1.0, c.radius() * 0.9);
                double drift = this.drift(x, z);
                double deep = drift - RocheGround.smooth(k * 0.95) * 0.85;
                if (k < 1.0 && deep > 0.0) {
                    this.frostColumn(blocks, x, z, drift, k < 0.3 && deep > 0.35 ? 2 : 1);
                }
            }
        }
        if (!blocks.isEmpty()) {
            RocheFooting.paint(this.level, blocks);
        }
    }

    /** Sets the Ring Shards whose bowl is cut where they go (looked for again every second until it is, or the bowl is done). */
    private void shards(Job job) {
        if (job.shardSpots.isEmpty()) {
            return;
        }
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        job.shardSpots.removeIf(spot -> {
            if (!RocheHeart.loaded(this.level, spot[0], spot[1], 2)) {
                return false;
            }
            BlockPos top = new BlockPos(spot[0], ProximaStrike.groundAt(this.level, spot[0], spot[1]), spot[1]);
            if (!RocheRock.isFloor(this.level.getBlockState(top)) || StarBridge.spares(this.level, spot[0], spot[1])) {
                // not cut yet; or cut and something protected stands there: then none
                return job.cut();
            }
            RocheHeart.spike(this.level, blocks, top, spot[2]);
            return true;
        });
        if (!blocks.isEmpty()) {
            RocheFooting.paint(this.level, blocks);
        }
    }

    /** The rim: rock with ice lying on it, piled {@code height} blocks over the ground. */
    private void rim(Map<BlockPos, BlockState> blocks, int x, int z, double height) {
        int land = ProximaStrike.groundAt(this.level, x, z);
        int h = (int) Math.round(height);
        for (int i = 1; i <= h; i++) {
            BlockPos at = new BlockPos(x, land + i, z);
            BlockState was = this.now(blocks, at);
            if (!was.isAir() && !was.canBeReplaced()) {
                break;
            }
            blocks.put(at, this.rock.rim(x, z, h - i));
        }
    }

    /** A ray of what was thrown out of a heavy crater, across this column's open ground (as Halley's, {@link HalleyStrike}). */
    private void ray(RochePlan.Impact c, Map<BlockPos, BlockState> blocks, int x, int z) {
        double ray = this.ground.ray(c, x + 0.5, z + 0.5);
        if (ray <= 0.0 || this.plan.noise(x, 243, z) > 0.55 + 0.45 * ray) {
            return;
        }
        int land = ProximaStrike.groundAt(this.level, x, z);
        BlockPos at = new BlockPos(x, land, z);
        BlockPos up = at.above();
        BlockState over = this.now(blocks, up);
        if (!ProximaCmeLand.natural(this.now(blocks, at)) || !over.isAir() && !plant(over) && !over.is(Blocks.SNOW)) {
            return;
        }
        if (!over.isAir()) {
            blocks.put(up, Blocks.AIR.defaultBlockState());
            if (plant(this.now(blocks, up.above()))) {
                blocks.put(up.above(), Blocks.AIR.defaultBlockState());
            }
        }
        blocks.put(at, this.rock.thrown(c, x, z));
    }

    // ---- Frost. ----------------------------------------------------------------------------------------------------

    /** The frost from the mark in this chunk: whole near it, then in drifts, one to four layers deep, thinner and thinner toward its edge. */
    private void frostChunk(LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        double f = this.plan.params.frostRadius();
        double tx = this.plan.target.x;
        double tz = this.plan.target.z;
        // only the bowls that reach into this chunk are asked about each of its columns
        List<RochePlan.Impact> here = this.near(pos);
        RochePlan.Impact mark = this.plan.main();
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
            for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                double r = Math.hypot(x + 0.5 - tx, z + 0.5 - tz);
                if (r > f || this.inBowl(here, x + 0.5, z + 0.5) || StarBridge.spares(this.level, x, z)) {
                    continue;
                }
                if (r > mark.radius() * ROUND + 2.0) {
                    this.ray(mark, blocks, x, z);
                }
                double drift = this.drift(x, z);
                double deep = drift - 0.78 * RocheGround.smooth((r / f - 0.35) / 0.8);
                if (deep > 0.0) {
                    this.frostColumn(blocks, x, z, drift, Mth.clamp(1 + (int) ((deep - 0.15) * 5.0), 1, 4));
                }
            }
        }
        if (!blocks.isEmpty()) {
            RocheFooting.paint(this.level, blocks);
        }
    }

    /** How deep the snow drifts here, 0 to 1: long drifts with ripples on them, and a slightly ragged edge. */
    private double drift(int x, int z) {
        return 0.08 + 0.66 * this.ground.field(x, z, 15.0, 251) + 0.26 * this.ground.field(x, z, 5.0, 253) + (this.plan.noise(x, 29, z) - 0.5) * 0.08;
    }

    /** The bowls that reach into this chunk. */
    private List<RochePlan.Impact> near(ChunkPos pos) {
        List<RochePlan.Impact> here = new ArrayList<>();
        for (RochePlan.Impact c : this.bowls) {
            if (nearest(pos.x(), pos.z(), c.x(), c.z()) < c.radius() * 1.09 + 0.5) {
                here.add(c);
            }
        }
        return here;
    }

    private boolean inBowl(List<RochePlan.Impact> here, double x, double z) {
        for (RochePlan.Impact c : here) {
            // the plain distance first: the edge is an arctangent and two sines, for each of up to 61 craters a column
            double r = this.plan.horizontal(c, x, z);
            if (r < c.radius() * 1.09 + 0.5 && r < c.radius() * this.ground.edge(c, x, z) + 0.5) {
                return true;
            }
        }
        return false;
    }

    /** What is at this spot once {@code blocks} is written. */
    private BlockState now(Map<BlockPos, BlockState> blocks, BlockPos at) {
        BlockState state = blocks.get(at);
        return state != null ? state : this.level.getBlockState(at);
    }

    /** (26.3 has no tag for the tall flowers alone, and its FLOWERS counts cherry and azalea leaves too.) */
    private static boolean tallFlower(BlockState state) {
        return state.is(Blocks.SUNFLOWER) || state.is(Blocks.LILAC) || state.is(Blocks.PEONY) || state.is(Blocks.ROSE_BUSH) || state.is(Blocks.PITCHER_PLANT);
    }

    static boolean plant(BlockState state) {
        return state.getFluidState().isEmpty() && !state.isAir() && !state.is(Blocks.SNOW)
            && (state.canBeReplaced() || state.is(BlockTags.SMALL_FLOWERS) || tallFlower(state));
    }

    /** One column frosted: water to ice, plants under snow, snow on the ground, on leaves and on what was just piled there. */
    private void frostColumn(Map<BlockPos, BlockState> blocks, int x, int z, double drift, int layers) {
        // the top as it will be: over a rim or a fallen trunk still to be written, under a tree about to go
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, this.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
        for (int i = 0; i < 24 && !this.now(blocks, at).isAir(); i++) {
            at.move(Direction.UP);
        }
        at.move(Direction.DOWN);
        for (int i = 0; i < 48 && at.getY() > this.level.getMinY() && this.now(blocks, at).isAir(); i++) {
            at.move(Direction.DOWN);
        }
        // plants go: snow in their place
        while (at.getY() > this.level.getMinY() && plant(this.now(blocks, at))) {
            blocks.put(at.immutable(), Blocks.AIR.defaultBlockState());
            at.move(Direction.DOWN);
        }
        BlockPos top = at.immutable();
        BlockState state = this.now(blocks, top);
        if (state.is(Blocks.WATER) && state.getFluidState().isSource()) {
            blocks.put(top, Blocks.ICE.defaultBlockState());
            return;
        }
        if (state.is(Blocks.SNOW)) {
            if (state.getValue(SnowLayerBlock.LAYERS) < layers) {
                blocks.put(top, state.setValue(SnowLayerBlock.LAYERS, layers));
            }
            return;
        }
        if (RocheRock.isDark(state) && drift < 0.6) {
            return;
        }
        if (!state.getFluidState().isEmpty() || state.is(BlockTags.CANNOT_SUPPORT_SNOW_LAYER) || state.is(HalleyContent.RING_SHARD)
            || !Block.isFaceFull(state.getCollisionShape(this.level, top), Direction.UP) || top.getY() + 1 > this.level.getMaxY()) {
            return;
        }
        blocks.put(top.above(), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers));
        // grass and podzol under snow show it (the game sets that on a neighbour update, which the carver skips)
        if (state.hasProperty(BlockStateProperties.SNOWY) && !state.getValue(BlockStateProperties.SNOWY)) {
            blocks.put(top, state.setValue(BlockStateProperties.SNOWY, true));
        }
    }
}
