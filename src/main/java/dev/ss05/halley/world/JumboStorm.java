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
    /** How long before the surge its shores are looked for. */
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
    private int fissureBlocks;
    private int stampeded;

    JumboStorm(ServerLevel level, UUID caster, Vec3 origin, long seed, double reach, JumboConfig.Tuning config) {
        this.level = level;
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
        if (this.config.fissures()) {
            this.fissures(t);
        }
        if (this.config.tideSurge()) {
            this.surge(t);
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
            animal.getNavigation().moveTo(animal.getX() + 26.0, animal.getY(), animal.getZ() + (this.level.random.nextDouble() - 0.5) * 10.0, 2.1);
            if (this.level.random.nextInt(10) == 0) {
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
                e.hurtMarked = true;
            }
            // the land at its foot: a few columns a tick torn up
            if ((t & 1) == 0) {
                for (int n = 0; n < 7 && this.twisterFlung[i] < MAX_TWISTER_FLUNG; n++) {
                    double a = this.level.random.nextDouble() * Math.PI * 2.0;
                    double rr = Math.sqrt(this.level.random.nextDouble()) * tw.radius() * 0.9;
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
        if (!(state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(BlockTags.LOGS))) {
            return;
        }
        FallingBlockEntity block = FallingBlockEntity.fall(this.level, at, state);
        block.disableDrop();
        double spin = 0.7 * strength;
        block.setDeltaMovement(-Math.sin(around) * spin + 0.3, 0.9 + 0.7 * this.level.random.nextDouble(), Math.cos(around) * spin);
        block.hurtMarked = true;
        this.twisterFlung[i]++;
    }

    // ---- The quake's fissures. -------------------------------------------------------------------------------------

    private void fissures(int t) {
        // 2026-12-04 (Adam: "i dont see fissures cracks earthquakes"): torn open right next to every player in reach as the
        // sky stops (three, round 4), and two more with the second blast
        if (t == JumboPlan.IMPACT + 2 || t == JumboPlan.JOLTS[1]) {
            for (int n = 0; n < (t == JumboPlan.IMPACT + 2 ? 3 : 2); n++) {
                this.fissuresNearPlayers(t + n * 9);
            }
        }
        // round 4 (five times as many, five times as big): cutting waits while many chunks wait to be painted, and each
        // fissure goes on from where it got to (so a busy moment only slows them, the land is never skipped)
        for (JumboWeather.Fissure f : this.fissures) {
            if (this.fissurePending.size() >= FISSURE_WAITING) {
                break;
            }
            double open = f.open(t);
            double done = this.carved[f.index()];
            if (open <= done) {
                continue;
            }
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
                    this.fissurePending.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(e.getKey().getX() >> 4, e.getKey().getZ() >> 4),
                        key -> new HashMap<>()).put(e.getKey(), e.getValue());
                }
            }
        }
        // 2026-12-04 (his logs: "Can't keep up" 2 s right after the fissures, twice): a few chunks a tick, oldest first,
        // each painted with all its cuts so far
        if (!this.fissurePending.isEmpty()) {
            long start = System.nanoTime();
            java.util.Iterator<Map<BlockPos, BlockState>> it = this.fissurePending.values().iterator();
            for (int n = 0; n < FISSURE_CHUNKS && it.hasNext() && (n == 0 || System.nanoTime() - start < FISSURE_NS); n++) {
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
            double dist = 22.0 + 26.0 * JumboWeather.hash(h, index, 2);
            double cx = player.getX() + Math.cos(a) * dist;
            double cz = player.getZ() + Math.sin(a) * dist;
            // across the way the player looks, so it runs across their view
            double dir = a + Math.PI * 0.5 + (JumboWeather.hash(h, index, 3) - 0.5) * 0.8;
            double half = (110.0 + 80.0 * JumboWeather.hash(h, index, 4)) * 0.5;
            JumboWeather.Fissure f = new JumboWeather.Fissure(cx - Math.cos(dir) * half, cz - Math.sin(dir) * half, cx + Math.cos(dir) * half,
                cz + Math.sin(dir) * half, 5.0 + 3.0 * JumboWeather.hash(h, index, 5), 18.0 + 14.0 * JumboWeather.hash(h, index, 6),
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
        int bottom = this.level.getMinBuildHeight() + 2;
        BlockState air = Blocks.AIR.defaultBlockState();
        for (double o = -hw; o <= hw; o += 0.7) {
            int x = Mth.floor(c.x + nx * o);
            int z = Mth.floor(c.z + nz * o);
            if (!this.fissureColumns.add(net.minecraft.world.level.ChunkPos.asLong(x, z))) {
                continue;
            }
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk == null) {
                this.fissureColumns.remove(net.minecraft.world.level.ChunkPos.asLong(x, z));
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
            for (int y = top; y >= low; y--) {
                at.setY(y);
                BlockState state = chunk.getBlockState(at);
                if (Protected.is(state)) {
                    break;
                }
                boolean pool = f.lava() && y <= low + 1 && edge < 0.6;
                blocks.put(at.immutable(), pool ? Blocks.LAVA.defaultBlockState() : air);
            }
        }
    }

    // ---- The tide surge onto low coasts near players. ---------------------------------------------------------------

    /**
     * The sea thrown up onto the land as the flung moon passes (2026-12-04, Adam: "the tsunamis and stuff are barely
     * visible"; and it never laid water at all: the land's height was read one block low, so nothing was ever air above
     * it). Round every player in reach: low land near open water (the sea, rivers, lakes at sea level, any side) is
     * flooded by a surge running inland from the water's edge, two blocks deep at the shore; the water has no source, so
     * it is laid again and again while the surge lasts, then runs back by itself.
     */
    private void surge(int t) {
        // (after it: on until every block of its water is taken back out)
        if (t < JumboWeather.SURGE - SURGE_LOOK || t > JumboWeather.SURGE + JumboWeather.SURGE_TICKS && this.surgeWaterLeft <= 0) {
            return;
        }
        if (t < JumboWeather.SURGE) {
            // before it: work out where the open water is round each chunk (a few chunks a tick), so the whole shore floods
            // at once when it comes
            if (t == JumboWeather.SURGE - SURGE_LOOK) {
                this.listSurgeChunks();
            }
            long start = System.nanoTime();
            for (int n = 0; n < this.surgeChunks.size() && System.nanoTime() - start < SURGE_NS; n++) {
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
        if (t == JumboWeather.SURGE) {
            this.surgeNext = 0;
        }
        if (this.surgeChunks.isEmpty()) {
            return;
        }
        // 2026-12-04 round 4 (his log: a 32 s stall after the round 3 surge's 9,550 to 30,258 flowing water blocks, each
        // spreading and draining with the game's water ticks): the water is painted in (no updates, so it neither spreads
        // nor drains by itself), running inland to its full reach over the first half of the surge, then taken back out
        // from the far end to the shore over the rest; every block it painted is remembered and only taken back if it is
        // still that water
        int since = t - JumboWeather.SURGE;
        double half = JumboWeather.SURGE_TICKS * 0.5;
        double front = since <= half ? 1.0 + since * JumboWeather.SURGE_REACH / half
            : JumboWeather.SURGE_REACH * Math.max(0.0, 1.0 - (since - half) / half);
        long start = System.nanoTime();
        BlockState flow = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1);
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        Map<BlockPos, BlockState> paint = new HashMap<>();
        boolean ending = t >= JumboWeather.SURGE + JumboWeather.SURGE_TICKS;
        if (this.surgeChunks.isEmpty()) {
            return;
        }
        for (int n = 0; n < this.surgeChunks.size() && (n < 2 || System.nanoTime() - start < SURGE_NS); n++) {
            long key = this.surgeChunks.getLong(this.surgeNext);
            this.surgeNext = (this.surgeNext + 1) % this.surgeChunks.size();
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(net.minecraft.world.level.ChunkPos.getX(key),
                net.minecraft.world.level.ChunkPos.getZ(key));
            if (chunk == null) {
                continue;
            }
            int[] near = this.seaNear(chunk);
            it.unimi.dsi.fastutil.longs.LongArrayList placed = this.surgeWater.computeIfAbsent(key, k -> new it.unimi.dsi.fastutil.longs.LongArrayList());
            // receding (or at the end): what lies further inland than the front goes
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
            if (!ending && since <= half) {
                for (int i = 0; i < 256; i++) {
                    int d = near[i] & 0xFF;
                    if (d <= 0 || d > front) {
                        continue;
                    }
                    int sea = (near[i] >> 8) - 1024;
                    int lx = i >> 4;
                    int lz = i & 15;
                    int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz);
                    if (top < sea - 3 || top > sea + 5) {
                        continue;
                    }
                    at.set(chunk.getPos().getMinBlockX() + lx, top, chunk.getPos().getMinBlockZ() + lz);
                    if (!chunk.getFluidState(at).isEmpty()) {
                        continue;
                    }
                    // three blocks deep at the water's edge, two further in, one at the far end
                    int deep = d <= 6 && top <= sea + 1 ? 3 : d <= 15 ? 2 : 1;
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
        if (t == JumboWeather.SURGE + JumboWeather.SURGE_TICKS) {
            HalleyAddon.LOG.info("SA-03B JuMBO: the tide surged onto the land near players ({} water blocks painted in and taken back, {} chunks looked at).",
                this.surgePlaced, this.surgeChunks.size());
        }
    }

    /** The chunks round every player in reach, for the surge. */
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
                    long key = net.minecraft.world.level.ChunkPos.asLong(pcx + dx, pcz + dz);
                    if (seen.add(key)) {
                        this.surgeChunks.add(key);
                    }
                }
            }
        }
        this.surgeNext = 0;
    }

    /**
     * For each column of the chunk: how far (in blocks, along x or z) the nearest open water is, up to the surge's reach
     * (low byte; 0: none), and that water's surface height (the rest, plus 1024). Open water: a water surface with air
     * over it, at least four blocks across that way (not a well or a puddle). Worked out once a chunk, before the surge
     * lays any water of its own.
     */
    private int[] seaNear(LevelChunk chunk) {
        long key = chunk.getPos().toLong();
        int[] out = this.seaNear.get(key);
        if (out != null) {
            return out;
        }
        int r = JumboWeather.SURGE_REACH + 4;
        int w = 16 + 2 * r;
        // the water's surface height in each column round the chunk, or MIN_VALUE where there is none
        int[] water = new int[w * w];
        java.util.Arrays.fill(water, Integer.MIN_VALUE);
        int bx = chunk.getPos().getMinBlockX() - r;
        int bz = chunk.getPos().getMinBlockZ() - r;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < w; j++) {
                int x = bx + i;
                int z = bz + j;
                LevelChunk c = (x >> 4) == chunk.getPos().x && (z >> 4) == chunk.getPos().z ? chunk
                    : this.level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (c == null) {
                    continue;
                }
                int top = c.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
                p.set(x, top, z);
                if (c.getFluidState(p).is(FluidTags.WATER) && c.getBlockState(p.move(0, 1, 0)).isAir()) {
                    water[i * w + j] = top;
                    any = true;
                }
            }
        }
        out = new int[256];
        if (any) {
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    if (water[(r + lx) * w + r + lz] != Integer.MIN_VALUE) {
                        continue;
                    }
                    int best = 0;
                    int level = 0;
                    for (int[] dir : dirs) {
                        for (int k = 1; k <= JumboWeather.SURGE_REACH && (best == 0 || k < best); k++) {
                            int at = (r + lx + dir[0] * k) * w + r + lz + dir[1] * k;
                            int far = (r + lx + dir[0] * (k + 3)) * w + r + lz + dir[1] * (k + 3);
                            if (water[at] != Integer.MIN_VALUE) {
                                if (water[far] != Integer.MIN_VALUE) {
                                    best = k;
                                    level = water[at];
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
