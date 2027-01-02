package dev.ss05.halley.world;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboConfig;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboWeather;
import dev.ss05.halley.compat.StarBridge;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The rest of JuMBO's storm on the server (2026-12-03, the rework, his picks): tornadoes that lift creatures and tear up
 * the land at their foot, fissures torn open by the quake (some with lava at the bottom), the sea surging onto low coasts
 * near players as one of JuMBO's moons is flung past, and animals stampeding east ahead of the wind front. Where and when
 * all comes from {@link JumboWeather}, as the clients draw it. Each part has its own switch in the config.
 */
final class JumboStorm {
    /** Most blocks a tornado tears up and flings over its life (2026-12-04: more, they live longer now). */
    private static final int MAX_TWISTER_FLUNG = 420;
    /** The surge's work a tick, and most water laid a tick. */
    private static final long SURGE_NS = 5_000_000L;
    // (the round 3 run: 900 a tick, timed only between chunks, went with a 2 s "Can't keep up")
    /** How long before the sea draws back its shores are looked for. */
    private static final int SURGE_LOOK = 120;
    /** The fissures' cuts are painted a few chunks a tick, each chunk's cuts together (painting relights and resends it). */
    private static final int FISSURE_CHUNKS = 6;
    /** The fissures' painting a tick, and how many chunks may wait to be painted before cutting pauses. */
    private static final long FISSURE_NS = 6_000_000L;
    private static final int FISSURE_WAITING = 40;

    private final ServerLevel level;
    private final UUID caster;
    private final Vec3 origin;
    private final long seed;
    private final double reach;
    private final JumboConfig.Tuning config;
    private final List<JumboWeather.Fissure> fissures;
    /** How far each fissure is cut (by index: its own fissures and those torn open next to players). */
    private final double[] carved = new double[256];
    /** Fissures torn open next to players so far (their index is 100 and up). */
    private int nearFissures;
    /** Whether the cracks next to players have opened as the sky stops, and with the second blast. */
    private boolean stopCracks;
    private boolean blastCracks;
    private final int[] twisterFlung = new int[JumboWeather.TWISTERS];
    private final LongArrayList surgeChunks = new LongArrayList();
    /** The water the surge painted in each chunk (positions), and how many such blocks are still in the world. */
    private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<it.unimi.dsi.fastutil.longs.LongArrayList> surgeWater =
        new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    private int surgeWaterLeft;
    /** Each surge chunk's columns: how far the open water is from each (0: none within reach), worked out once. */
    private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]> seaNear = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    /** The fissures' blocks cut since they were last painted, and the columns already cut (each is cut once). */
    private final java.util.LinkedHashMap<Long, Map<BlockPos, BlockState>> fissurePending = new java.util.LinkedHashMap<>();
    private boolean fissuresLogged;
    private final LongOpenHashSet fissureColumns = new LongOpenHashSet();
    private int surgeNext;
    private int surgePlaced;
    /** The sea bed bared near each shore (positions of the water taken away, per chunk), and the columns already bared. */
    private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<LongArrayList> drained = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<java.util.BitSet> drainedColumns = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    private int drainedLeft;
    private int drainedTotal;
    /** How many chunks were looked at for the sea, whether they were listed and cut down to the coast, and logged. */
    private int surgeLooked;
    private boolean surgeListed;
    private boolean surgeCoast;
    private boolean surgeLogged;
    /** The tick's shared budget (JumboStrike's), and the flung blocks falling. */
    private final JumboLoad load;
    private int fissureBlocks;
    private int stampeded;

    JumboStorm(ServerLevel level, UUID caster, Vec3 origin, long seed, double reach, JumboConfig.Tuning config, JumboLoad load) {
        this.level = level;
        this.load = load;
        this.caster = caster;
        this.origin = origin;
        this.seed = seed;
        this.reach = reach;
        this.config = config;
        this.fissures = new java.util.ArrayList<>(JumboWeather.fissures(seed, origin));
    }

    /** Once a server tick, at plan tick {@code t}; {@code running}: before the lock; {@code windy}: before it passes. */
    void tick(int t, boolean running, boolean windy) {
        if (this.reach <= 0.0) {
            return;
        }
        if (running && this.config.stampede()) {
            this.stampede(t);
        }
        // 2026-12-04: the tornadoes live on with the wind past the freeze
        if (windy && this.config.tornadoes()) {
            this.twisters(t);
        }
        // (round 5: the sea first, its edge has to keep up with the crest the clients draw; the fissures' painting after it)
        if (this.config.tideSurge()) {
            this.surge(t);
        }
        if (this.config.fissures()) {
            this.fissures(t);
        }
    }

    // ---- Animals stampeding east ahead of the front. ----------------------------------------------------------------

    private void stampede(int t) {
        // (round 4: every second, at most 80 animals, only near players: each one's path is worked out there and then)
        if (t % 20 != 0 || t < JumboPlan.LURCH - 40 || t > JumboPlan.LOCK) {
            return;
        }
        double front = this.origin.x + JumboPlan.front(t);
        AABB box = new AABB(this.origin.x - this.reach, this.origin.y - 64.0, this.origin.z - this.reach, this.origin.x + this.reach,
            this.origin.y + 96.0, this.origin.z + this.reach);
        int n = 0;
        for (Animal animal : this.level.getEntitiesOfClass(Animal.class, box)) {
            if (n >= 80 || this.level.getNearestPlayer(animal, 128.0) == null
                || Math.hypot(animal.getX() - this.origin.x, animal.getZ() - this.origin.z) > this.reach
                || animal.getX() < front + 6.0 || animal.isLeashed() || animal.isVehicle()) {
                continue;
            }
            n++;
            animal.getNavigation().moveTo(animal.getX() + 26.0, animal.getY(), animal.getZ() + (this.level.getRandom().nextDouble() - 0.5) * 10.0, 2.1);
            if (this.level.getRandom().nextInt(10) == 0) {
                animal.playAmbientSound();
            }
        }
        if (t == JumboPlan.IMPACT) {
            this.stampeded = n;
            HalleyAddon.LOG.info("SA-03B JuMBO: {} animals stampeding east ahead of the front.", n);
        }
    }

    // ---- Tornadoes. --------------------------------------------------------------------------------------------------

    private void twisters(int t) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        for (int i = 0; i < JumboWeather.TWISTERS; i++) {
            JumboWeather.Twister tw = JumboWeather.twister(this.seed, this.origin, i, t);
            if (tw == null || Math.hypot(tw.x() - this.origin.x, tw.z() - this.origin.z) > this.reach + 40.0) {
                continue;
            }
            int bx = Mth.floor(tw.x());
            int bz = Mth.floor(tw.z());
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
            if (chunk == null) {
                continue;
            }
            int ground = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, bx & 15, bz & 15);
            double r = tw.radius() * 2.6;
            AABB box = new AABB(tw.x() - r, ground - 6.0, tw.z() - r, tw.x() + r, ground + 60.0, tw.z() + r);
            for (Entity e : this.level.getEntities((Entity) null, box,
                e -> e instanceof LivingEntity || e instanceof ItemEntity || e instanceof FallingBlockEntity)) {
                if (e instanceof Player player && (player.isCreative() || player.isSpectator() || player.getUUID().equals(this.caster))) {
                    continue;
                }
                double dx = e.getX() - tw.x();
                double dz = e.getZ() - tw.z();
                double d = Math.hypot(dx, dz) + 0.01;
                if (d > r) {
                    continue;
                }
                double k = tw.strength() * (1.0 - d / r);
                Vec3 v = e.getDeltaMovement();
                // pulled in, swung round (anticlockwise seen from above) and lifted, until it is flung out high up
                double in = -0.07 * k;
                double spin = 0.3 * k;
                double up = e.getY() - ground < 28.0 ? 0.12 * k : -0.03;
                double vx = Mth.clamp(v.x + dx / d * in - dz / d * spin * 0.45, -1.4, 1.4);
                double vz = Mth.clamp(v.z + dz / d * in + dx / d * spin * 0.45, -1.4, 1.4);
                double vy = Math.min(0.85, v.y + up);
                e.setDeltaMovement(vx, vy, vz);
                e.syncVelocity = true;
            }
            // the land at its foot: a few columns a tick torn up (2026-12-18, Fable, round 5: 8, were 7, for the wider foot;
            // MAX_TWISTER_FLUNG and the shared falling cap hold the total)
            if ((t & 1) == 0) {
                for (int n = 0; n < 8 && this.twisterFlung[i] < MAX_TWISTER_FLUNG; n++) {
                    double a = this.level.getRandom().nextDouble() * Math.PI * 2.0;
                    double rr = Math.sqrt(this.level.getRandom().nextDouble()) * tw.radius() * 0.9;
                    this.tear(i, Mth.floor(tw.x() + Math.cos(a) * rr), Mth.floor(tw.z() + Math.sin(a) * rr), a, tw.strength(), blocks);
                }
            }
        }
        if (!blocks.isEmpty()) {
            StarBridge.paint(this.level, blocks);
        }
    }

    private void tear(int i, int x, int z, double around, double strength, Map<BlockPos, BlockState> blocks) {
        LevelChunk chunk = this.level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        net.minecraft.server.level.ServerChunkCache cache = this.level.getChunkSource();
        // (never at the loaded land's edge: a falling block updates its neighbours, which loads the next chunk on the spot)
        if (chunk == null || cache.getChunkNow((x >> 4) + 1, z >> 4) == null || cache.getChunkNow((x >> 4) - 1, z >> 4) == null
            || cache.getChunkNow(x >> 4, (z >> 4) + 1) == null || cache.getChunkNow(x >> 4, (z >> 4) - 1) == null) {
            return;
        }
        // (a chunk's height is its top block's own y: 2026-12-04, it was read one block too low, under the top)
        BlockPos at = new BlockPos(x, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15), z);
        BlockState state = chunk.getBlockState(at);
        if (state.isAir() || !state.getFluidState().isEmpty() || Protected.is(state)) {
            return;
        }
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)
            || state.is(Blocks.SNOW) || state.is(BlockTags.CROPS)) {
            blocks.put(at, Blocks.AIR.defaultBlockState());
            return;
        }
        if (!(state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(BlockTags.LOGS))) {
            return;
        }
        if (!this.load.canFling()) {
            blocks.put(at, Blocks.AIR.defaultBlockState());
            return;
        }
        FallingBlockEntity block = FallingBlockEntity.fall(this.level, at, state);
        this.load.flung(block);
        block.disableDrop();
        double spin = 0.7 * strength;
        block.setDeltaMovement(-Math.sin(around) * spin + 0.3, 0.9 + 0.7 * this.level.getRandom().nextDouble(), Math.cos(around) * spin);
        block.syncVelocity = true;
        this.twisterFlung[i]++;
    }

    // ---- The quake's fissures. -------------------------------------------------------------------------------------

    private void fissures(int t) {
        // 2026-12-04 (Adam: "i dont see fissures cracks earthquakes"): torn open right next to every player in reach as the
        // sky stops (three, round 4), and two more with the second blast
        // 2026-12-16 (Fable, J2): all five with the second blast when the config's jumbo_split_beat is on
        // 2026-12-18 (Fable, round 5; Adam: "make the cracks in the ground larger but less frequent"): one as the sky stops
        // and one with the second blast (both with the second blast with the split beat), bigger (fissuresNearPlayers)
        boolean split = this.config.splitBeat();
        // (once each: a faster speed slider steps over a given tick, a slower one stays on it for several)
        boolean stop = !split && !this.stopCracks && t >= JumboPlan.IMPACT + 2;
        boolean blast = !this.blastCracks && t >= JumboPlan.JOLTS[1];
        this.stopCracks |= stop;
        this.blastCracks |= blast;
        if (stop || blast) {
            for (int n = 0; n < (split ? 2 : 1); n++) {
                this.fissuresNearPlayers(t + n * 9);
            }
        }
        // round 4 (five times as many, five times as big): cutting waits while many chunks wait to be painted, and each
        // fissure goes on from where it got to (so a busy moment only slows them, the land is never skipped)
        // 2026-12-18 (Fable, round 5): the cutting (reading the columns) also stops when the tick's shared budget is spent,
        // after at least one fissure has moved on, so a busy tick can't be made longer by it. A fissure left this tick goes
        // on next tick from where it got to (its carved mark is only moved when it is cut), so no land is skipped.
        int cutNow = 0;
        for (JumboWeather.Fissure f : this.fissures) {
            if (this.fissurePending.size() >= FISSURE_WAITING || cutNow > 0 && !this.load.left()) {
                break;
            }
            double open = f.open(t);
            double done = this.carved[f.index()];
            if (open <= done) {
                continue;
            }
            cutNow++;
            this.carved[f.index()] = open;
            Vec3 mid = f.at(0.5);
            if (Math.hypot(mid.x - this.origin.x, mid.z - this.origin.z) > this.reach) {
                continue;
            }
            int steps = (int) Math.ceil(f.length() * 1.5);
            for (int s = 0; s <= steps; s++) {
                double k = (double) s / steps;
                double fromMid = Math.abs(k - 0.5) * 2.0;
                if (fromMid > open || done > 0.0 && fromMid <= done) {
                    continue;
                }
                Map<BlockPos, BlockState> cuts = new HashMap<>();
                this.cut(f, k, cuts);
                for (Map.Entry<BlockPos, BlockState> e : cuts.entrySet()) {
                    this.fissurePending.computeIfAbsent(net.minecraft.world.level.ChunkPos.pack(e.getKey().getX() >> 4, e.getKey().getZ() >> 4),
                        key -> new HashMap<>()).put(e.getKey(), e.getValue());
                }
            }
        }
        // 2026-12-04 (his logs: "Can't keep up" 2 s right after the fissures, twice): a few chunks a tick, oldest first,
        // each painted with all its cuts so far
        if (!this.fissurePending.isEmpty()) {
            long start = System.nanoTime();
            java.util.Iterator<Map<BlockPos, BlockState>> it = this.fissurePending.values().iterator();
            // (round 5: only while the tick's shared budget lasts; his round 4 log had 4.85 s of lag as they finished)
            long until = Math.min(start + FISSURE_NS, this.load.deadline());
            for (int n = 0; n < FISSURE_CHUNKS && it.hasNext() && System.nanoTime() < until; n++) {
                Map<BlockPos, BlockState> paint = it.next();
                it.remove();
                this.fissureBlocks += paint.size();
                StarBridge.paint(this.level, paint);
            }
        }
        int lastOpens = 0;
        for (JumboWeather.Fissure f : this.fissures) {
            lastOpens = Math.max(lastOpens, f.opens());
        }
        if (!this.fissuresLogged && t > lastOpens + JumboWeather.FISSURE_OPENS && this.fissurePending.isEmpty()) {
            this.fissuresLogged = true;
            HalleyAddon.LOG.info("SA-03B JuMBO: the quake's fissures cut {} blocks ({} of them torn open next to players).", this.fissureBlocks,
                this.nearFissures);
        }
    }

    /** A fissure 20 to 40 blocks from each player in reach, across their way, told to every client to draw it running. */
    private void fissuresNearPlayers(int t) {
        for (ServerPlayer player : this.level.players()) {
            if (this.nearFissures >= 150 || Math.hypot(player.getX() - this.origin.x, player.getZ() - this.origin.z) > this.reach + 64.0) {
                continue;
            }
            int index = 100 + this.nearFissures++;
            long h = this.seed ^ index * 0x9E3779B97F4A7C15L;
            double a = Math.toRadians(player.getYRot() + 90.0) + (JumboWeather.hash(h, index, 1) - 0.5) * 1.6;
            // (round 5: 26 to 52 out, were 22 to 48, so its wider lip doesn't open under the player's feet)
            double dist = 26.0 + 26.0 * JumboWeather.hash(h, index, 2);
            double cx = player.getX() + Math.cos(a) * dist;
            double cz = player.getZ() + Math.sin(a) * dist;
            // across the way the player looks, so it runs across their view
            double dir = a + Math.PI * 0.5 + (JumboWeather.hash(h, index, 3) - 0.5) * 0.8;
            // 2026-12-18 (Fable, round 5): 150 to 240 long, 8 to 12 wide each side, 24 to 40 deep (were 110 to 190, 5 to 8,
            // 18 to 32), like the bigger cracks out on the land
            double half = (150.0 + 90.0 * JumboWeather.hash(h, index, 4)) * 0.5;
            JumboWeather.Fissure f = new JumboWeather.Fissure(cx - Math.cos(dir) * half, cz - Math.sin(dir) * half, cx + Math.cos(dir) * half,
                cz + Math.sin(dir) * half, 8.0 + 4.0 * JumboWeather.hash(h, index, 5), 24.0 + 16.0 * JumboWeather.hash(h, index, 6),
                JumboWeather.hash(h, index, 7) < 0.4, t + 6, index);
            this.fissures.add(f);
            StarBridge.jumboFissure(this.level, f);
        }
    }

    /**
     * The fissure's cross-section at {@code k}: a V-shaped cut, lava pooled at the bottom of the deep middle of some. Each
     * column is cut once (the next step along would otherwise cut again from the first cut's floor). Never under water.
     */
    private void cut(JumboWeather.Fissure f, double k, Map<BlockPos, BlockState> blocks) {
        Vec3 c = f.at(k);
        double hw = Math.max(0.6, f.halfWidth(k));
        double len = f.length();
        double nx = -(f.z1() - f.z0()) / len;
        double nz = (f.x1() - f.x0()) / len;
        double depth = f.depth() * (0.35 + 0.65 * Math.sqrt(Math.max(0.0, Math.sin(Math.PI * k))));
        int bottom = this.level.getMinY() + 2;
        BlockState air = Blocks.AIR.defaultBlockState();
        for (double o = -hw; o <= hw; o += 0.7) {
            int x = Mth.floor(c.x + nx * o);
            int z = Mth.floor(c.z + nz * o);
            if (!this.fissureColumns.add(net.minecraft.world.level.ChunkPos.pack(x, z))) {
                continue;
            }
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk == null) {
                this.fissureColumns.remove(net.minecraft.world.level.ChunkPos.pack(x, z));
                continue;
            }
            // the bed the sea has drawn back from: the water comes back over it
            java.util.BitSet bared = this.drainedColumns.get(net.minecraft.world.level.ChunkPos.pack(x >> 4, z >> 4));
            if (bared != null && bared.get((x & 15) << 4 | z & 15)) {
                continue;
            }
            // the ground's top (a chunk's height is its top block's own y: until 2026-12-04 this read one block too low,
            // so every fissure kept a lid of grass over it and was hardly seen)
            int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, top, z);
            if (!chunk.getFluidState(at).isEmpty() || !chunk.getFluidState(at.above()).isEmpty()) {
                continue;
            }
            // grass, flowers or snow standing on it go with it
            for (int up = 1; up <= 2; up++) {
                at.setY(top + up);
                BlockState over = chunk.getBlockState(at);
                if (!over.isAir() && over.getFluidState().isEmpty() && !Protected.is(over) && !over.is(BlockTags.LOGS)) {
                    blocks.put(at.immutable(), air);
                }
            }
            double edge = Math.abs(o) / hw;
            int d = (int) Math.round(depth * (1.0 - 0.6 * edge * edge));
            int low = Math.max(bottom, top - d);
            boolean whole = true;
            for (int y = top; y >= low; y--) {
                at.setY(y);
                BlockState state = chunk.getBlockState(at);
                // (nor through water or lava in the ground: what is over it goes, no further)
                if (Protected.is(state) || !state.getFluidState().isEmpty()) {
                    whole = false;
                    break;
                }
                boolean pool = f.lava() && y <= low + 1 && edge < 0.6;
                blocks.put(at.immutable(), pool ? Blocks.LAVA.defaultBlockState() : air);
            }
            // 2026-12-08 round 5 (Adam: "the fissures arent cool enough make them less vanilla"): the cut's floor scorched, dark
            // basalt and blackstone flecked with glowing magma (more of it down the middle, most in the ones with lava)
            if (whole && low - 1 > bottom) {
                at.setY(low - 1);
                BlockState floor = chunk.getBlockState(at);
                if (!floor.isAir() && floor.getFluidState().isEmpty() && !floor.hasBlockEntity() && !Protected.is(floor)) {
                    double n = JumboWeather.hash(this.seed, x * 31 + z * 17, low);
                    double magma = (f.lava() ? 0.45 : 0.16) * (1.0 - 0.7 * edge);
                    blocks.put(at.immutable(), (n < magma ? Blocks.MAGMA_BLOCK : n < magma + 0.35 ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState());
                }
            }
        }
    }

    // ---- The sea, thrown off its shores near players. --------------------------------------------------------------

    /** Marks a water column in {@link #seaNear}'s table (land columns have no mark). */
    private static final int WET = 1 << 30;
    /** In the table of the water round a chunk: land (no open water there), and not loaded. */
    private static final int LAND = Integer.MIN_VALUE;
    private static final int UNLOADED = Integer.MIN_VALUE + 1;

    /**
     * The sea near every player in reach (2026-12-08 round 5, Adam: "still nothing happening with the water, also make it
     * happen sooner"; round 4 laid a single sheet of water on the land 40 s after the cast, inside the dust storm's haze).
     * Now, as the sky stops: the water near every shore (the sea, rivers, lakes) draws back, up to four blocks lower right
     * at the shore and less further out, so the bed shows; a crest comes in from far out (drawn by the clients) and as it
     * passes the water comes back over the bared bed, then floods the low land up to {@link JumboWeather#SURGE_REACH}
     * inland, three blocks deep at the shore; it is held there, then runs back to the shore. All of it painted (no water
     * ticks: it neither spreads nor drains by itself) and every block remembered, so it is all put back exactly, also if
     * the server stops ({@link #putBack}). Where the sea's edge is comes from {@link JumboWeather#seaFront}, as on the
     * clients.
     */
    private void surge(int t) {
        boolean busy = this.surgeWaterLeft > 0 || this.drainedLeft > 0;
        if (t < JumboWeather.DRAWBACK - SURGE_LOOK || t >= JumboWeather.SURGE_END && !busy) {
            if (t >= JumboWeather.SURGE_END && !this.surgeLogged && !this.surgeChunks.isEmpty()) {
                this.surgeLogged = true;
                HalleyAddon.LOG.info("SA-03B JuMBO: the sea drew back from the shores near players ({} water blocks bared) and came back over the land ({} flood blocks painted in and taken back; {} chunks on the coast of {} looked at).",
                    this.drainedTotal, this.surgePlaced, this.surgeChunks.size(), this.surgeLooked);
            }
            return;
        }
        if (t < JumboWeather.DRAWBACK) {
            // before it: work out where the open water is round each chunk (a few chunks a tick), so every shore goes at once
            // (once: at a faster speed slider the plan's ticks can step over a given tick)
            if (!this.surgeListed) {
                this.surgeListed = true;
                this.listSurgeChunks();
            }
            long until = Math.min(System.nanoTime() + SURGE_NS, this.load.deadline());
            for (int n = 0; n < this.surgeChunks.size() && (n == 0 || System.nanoTime() < until); n++) {
                long key = this.surgeChunks.getLong(this.surgeNext);
                this.surgeNext = (this.surgeNext + 1) % this.surgeChunks.size();
                if (!this.seaNear.containsKey(key)) {
                    LevelChunk chunk = this.level.getChunkSource().getChunkNow(net.minecraft.world.level.ChunkPos.getX(key),
                        net.minecraft.world.level.ChunkPos.getZ(key));
                    if (chunk != null) {
                        this.seaNear(chunk);
                    }
                }
            }
            return;
        }
        if (!this.surgeCoast) {
            this.surgeCoast = true;
            // only the chunks with a shore in them are worked on from now (each is then seen far more often)
            this.surgeLooked = Math.max(1, this.surgeChunks.size());
            LongArrayList coast = new LongArrayList();
            for (int i = 0; i < this.surgeChunks.size(); i++) {
                long key = this.surgeChunks.getLong(i);
                int[] near = this.seaNear.get(key);
                if (near == null || any(near)) {
                    coast.add(key);
                }
            }
            this.surgeChunks.clear();
            this.surgeChunks.addAll(coast);
            this.surgeNext = 0;
        }
        if (this.surgeChunks.isEmpty()) {
            return;
        }
        double front = JumboWeather.seaFront(t);
        boolean ending = t >= JumboWeather.SURGE_END;
        boolean drawing = t < JumboWeather.SURGE && !ending;
        boolean flooding = t < JumboWeather.SURGE_BACK && !ending;
        BlockState flow = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1);
        BlockState sea = Blocks.WATER.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        Map<BlockPos, BlockState> paint = new HashMap<>();
        // (at least two chunks a tick: the sea's edge has to keep up with the crest the clients draw)
        long until = Math.min(System.nanoTime() + SURGE_NS, this.load.deadline());
        for (int n = 0; n < this.surgeChunks.size() && (n < 2 || System.nanoTime() < until); n++) {
            long key = this.surgeChunks.getLong(this.surgeNext);
            this.surgeNext = (this.surgeNext + 1) % this.surgeChunks.size();
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(net.minecraft.world.level.ChunkPos.getX(key),
                net.minecraft.world.level.ChunkPos.getZ(key));
            if (chunk == null) {
                continue;
            }
            int[] near = this.seaNear(chunk);
            int minX = chunk.getPos().getMinBlockX();
            int minZ = chunk.getPos().getMinBlockZ();
            // the bed bared, then covered again as the crest comes in
            LongArrayList bared = this.drained.get(key);
            if (bared != null) {
                for (int i = bared.size() - 1; i >= 0; i--) {
                    long packed = bared.getLong(i);
                    at.set(BlockPos.getX(packed), BlockPos.getY(packed), BlockPos.getZ(packed));
                    int sd = near[(at.getX() & 15) << 4 | at.getZ() & 15] & 0xFF;
                    if (!ending && front <= -sd) {
                        continue;
                    }
                    if (chunk.getBlockState(at).isAir()) {
                        paint.put(at.immutable(), sea);
                    }
                    bared.removeLong(i);
                    this.drainedLeft--;
                }
            }
            if (drawing) {
                java.util.BitSet done = this.drainedColumns.computeIfAbsent(key, k -> new java.util.BitSet(256));
                for (int i = 0; i < 256; i++) {
                    int v = near[i];
                    if ((v & WET) == 0 || done.get(i)) {
                        continue;
                    }
                    int sd = v & 0xFF;
                    if (sd <= 0 || front > -sd) {
                        continue;
                    }
                    done.set(i);
                    int surface = (v >> 8 & 0x3FFF) - 1024;
                    // lowest right at the shore, less and less further out
                    int drop = sd <= 3 ? 4 : sd <= 7 ? 3 : sd <= 11 ? 2 : 1;
                    at.set(minX + (i >> 4), surface, minZ + (i & 15));
                    // (where the water is hardly deeper than that, all of it goes: the bed itself shows, as on a beach; the
                    // test run's lake only stepped down in terraces)
                    int depth = 0;
                    while (depth <= drop + 1 && chunk.getBlockState(at.setY(surface - depth)) == sea) {
                        depth++;
                    }
                    if (depth <= drop + 1) {
                        drop = depth;
                    }
                    for (int k = 0; k < drop; k++) {
                        at.setY(surface - k);
                        if (chunk.getBlockState(at) != sea) {
                            break;
                        }
                        paint.put(at.immutable(), air);
                        if (bared == null) {
                            bared = new LongArrayList();
                            this.drained.put(key, bared);
                        }
                        bared.add(at.asLong());
                        this.drainedLeft++;
                        this.drainedTotal++;
                    }
                }
            }
            // the flood on the land: what lies further inland than the sea's edge goes (as it runs back, or at the end)
            it.unimi.dsi.fastutil.longs.LongArrayList placed = this.surgeWater.computeIfAbsent(key, k -> new it.unimi.dsi.fastutil.longs.LongArrayList());
            for (int i = placed.size() - 1; i >= 0; i--) {
                long packed = placed.getLong(i);
                at.set(BlockPos.getX(packed), BlockPos.getY(packed), BlockPos.getZ(packed));
                int d = near[(at.getX() & 15) << 4 | at.getZ() & 15] & 0xFF;
                if (!ending && d <= front) {
                    continue;
                }
                if (chunk.getBlockState(at) == flow) {
                    paint.put(at.immutable(), air);
                }
                placed.removeLong(i);
                this.surgeWaterLeft--;
            }
            if (flooding && front > 0.0) {
                for (int i = 0; i < 256; i++) {
                    int v = near[i];
                    int d = v & 0xFF;
                    if ((v & WET) != 0 || d <= 0 || d > front) {
                        continue;
                    }
                    int level = (v >> 8 & 0x3FFF) - 1024;
                    int lx = i >> 4;
                    int lz = i & 15;
                    int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz);
                    if (top < level - 3 || top > level + 6) {
                        continue;
                    }
                    at.set(minX + lx, top, minZ + lz);
                    if (!chunk.getFluidState(at).isEmpty()) {
                        continue;
                    }
                    // three blocks deep near the water's edge, two further in, one at the far end
                    int deep = d <= 8 && top <= level + 1 ? 3 : d <= 20 ? 2 : 1;
                    for (int up = 1; up <= deep; up++) {
                        at.setY(top + up);
                        BlockState there = chunk.getBlockState(at);
                        if (!there.getFluidState().isEmpty() || !there.canBeReplaced() || Protected.is(there)) {
                            break;
                        }
                        paint.put(at.immutable(), flow);
                        placed.add(at.asLong());
                        this.surgePlaced++;
                        this.surgeWaterLeft++;
                    }
                }
            }
        }
        if (!paint.isEmpty()) {
            StarBridge.paint(this.level, paint);
        }
    }

    private static boolean any(int[] near) {
        for (int v : near) {
            if (v != 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Everything the sea did put back at once: the bared bed under water again, the flood taken off the land (the server is
     * stopping, or JuMBO ended before the sea was done).
     */
    void putBack() {
        BlockState flow = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1);
        BlockState sea = Blocks.WATER.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        Map<BlockPos, BlockState> paint = new HashMap<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry<LongArrayList> e : this.drained.long2ObjectEntrySet()) {
            if (e.getValue().isEmpty()) {
                continue;
            }
            // (land that has unloaded since is loaded for it: nothing else would ever put the sea back there)
            LevelChunk chunk = this.level.getChunk(net.minecraft.world.level.ChunkPos.getX(e.getLongKey()),
                net.minecraft.world.level.ChunkPos.getZ(e.getLongKey()));
            for (long packed : e.getValue()) {
                at.set(BlockPos.getX(packed), BlockPos.getY(packed), BlockPos.getZ(packed));
                if (chunk.getBlockState(at).isAir()) {
                    paint.put(at.immutable(), sea);
                }
            }
        }
        for (it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry<LongArrayList> e : this.surgeWater.long2ObjectEntrySet()) {
            if (e.getValue().isEmpty()) {
                continue;
            }
            // (land that has unloaded since is loaded for it: nothing else would ever put the sea back there)
            LevelChunk chunk = this.level.getChunk(net.minecraft.world.level.ChunkPos.getX(e.getLongKey()),
                net.minecraft.world.level.ChunkPos.getZ(e.getLongKey()));
            for (long packed : e.getValue()) {
                at.set(BlockPos.getX(packed), BlockPos.getY(packed), BlockPos.getZ(packed));
                if (chunk.getBlockState(at) == flow) {
                    paint.put(at.immutable(), air);
                }
            }
        }
        this.drained.clear();
        this.surgeWater.clear();
        this.drainedLeft = 0;
        this.surgeWaterLeft = 0;
        if (!paint.isEmpty()) {
            StarBridge.paint(this.level, paint);
            HalleyAddon.LOG.info("SA-03B JuMBO: the sea put back as it was ({} blocks).", paint.size());
        }
    }

    /** The chunks round every player in reach, for the sea. */
    private void listSurgeChunks() {
        LongOpenHashSet seen = new LongOpenHashSet();
        for (ServerPlayer player : this.level.players()) {
            if (Math.hypot(player.getX() - this.origin.x, player.getZ() - this.origin.z) > this.reach + 64.0) {
                continue;
            }
            int pcx = Mth.floor(player.getX()) >> 4;
            int pcz = Mth.floor(player.getZ()) >> 4;
            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    long key = net.minecraft.world.level.ChunkPos.pack(pcx + dx, pcz + dz);
                    if (seen.add(key)) {
                        this.surgeChunks.add(key);
                    }
                }
            }
        }
        this.surgeNext = 0;
    }

    /**
     * For each column of the chunk, worked out once before the sea moves. Land: how far (in blocks, along x or z) the
     * nearest open water is, up to the flood's reach (low byte; 0: none), and that water's surface height (the next bits,
     * plus 1024). Water (marked {@link #WET}): how far the nearest land is, up to {@link JumboWeather#DRAW} (0: none), and
     * its own surface height. Open water: a water surface with air over it; for the flood, at least four blocks across that
     * way (not a well or a puddle).
     */
    private int[] seaNear(LevelChunk chunk) {
        long key = chunk.getPos().pack();
        int[] out = this.seaNear.get(key);
        if (out != null) {
            return out;
        }
        int r = JumboWeather.SURGE_REACH + 4;
        int w = 16 + 2 * r;
        // the water's surface height in each column round the chunk, LAND where there is none, UNLOADED where unknown
        int[] water = new int[w * w];
        java.util.Arrays.fill(water, UNLOADED);
        int bx = chunk.getPos().getMinBlockX() - r;
        int bz = chunk.getPos().getMinBlockZ() - r;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean any = false;
        boolean dry = false;
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < w; j++) {
                int x = bx + i;
                int z = bz + j;
                LevelChunk c = (x >> 4) == chunk.getPos().x() && (z >> 4) == chunk.getPos().z() ? chunk
                    : this.level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (c == null) {
                    continue;
                }
                int top = c.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
                p.set(x, top, z);
                if (c.getFluidState(p).is(FluidTags.WATER) && c.getBlockState(p.move(0, 1, 0)).isAir()) {
                    water[i * w + j] = top;
                    any = true;
                } else {
                    water[i * w + j] = LAND;
                    dry = true;
                }
            }
        }
        out = new int[256];
        if (any && dry) {
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    int here = water[(r + lx) * w + r + lz];
                    if (here == UNLOADED) {
                        continue;
                    }
                    int best = 0;
                    int level = 0;
                    if (here != LAND) {
                        // water: how far the shore is
                        for (int[] dir : dirs) {
                            for (int k = 1; k <= JumboWeather.DRAW && (best == 0 || k < best); k++) {
                                int there = water[(r + lx + dir[0] * k) * w + r + lz + dir[1] * k];
                                if (there == UNLOADED) {
                                    break;
                                }
                                if (there == LAND) {
                                    best = k;
                                    break;
                                }
                            }
                        }
                        out[lx * 16 + lz] = best == 0 ? 0 : WET | (here + 1024) << 8 | best;
                        continue;
                    }
                    for (int[] dir : dirs) {
                        for (int k = 1; k <= JumboWeather.SURGE_REACH && (best == 0 || k < best); k++) {
                            int at = water[(r + lx + dir[0] * k) * w + r + lz + dir[1] * k];
                            if (at == UNLOADED) {
                                break;
                            }
                            if (at != LAND) {
                                int far = water[(r + lx + dir[0] * (k + 3)) * w + r + lz + dir[1] * (k + 3)];
                                if (far != LAND && far != UNLOADED) {
                                    best = k;
                                    level = at;
                                }
                                break;
                            }
                        }
                    }
                    out[lx * 16 + lz] = best == 0 ? 0 : (level + 1024) << 8 | best;
                }
            }
        }
        this.seaNear.put(key, out);
        return out;
    }
}
