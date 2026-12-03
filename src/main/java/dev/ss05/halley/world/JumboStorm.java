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
    /** Most blocks a tornado tears up and flings over its life. */
    private static final int MAX_TWISTER_FLUNG = 240;
    /** The surge's work a tick. */
    private static final long SURGE_NS = 4_000_000L;

    private final ServerLevel level;
    private final UUID caster;
    private final Vec3 origin;
    private final long seed;
    private final double reach;
    private final JumboConfig.Tuning config;
    private final List<JumboWeather.Fissure> fissures;
    private final double[] carved;
    private final int[] twisterFlung = new int[JumboWeather.TWISTERS];
    private final LongArrayList surgeChunks = new LongArrayList();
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
        this.fissures = JumboWeather.fissures(seed, origin);
        this.carved = new double[this.fissures.size()];
    }

    /** Once a server tick, at plan tick {@code t}; {@code running}: before the lock. */
    void tick(int t, boolean running) {
        if (this.reach <= 0.0) {
            return;
        }
        if (running && this.config.stampede()) {
            this.stampede(t);
        }
        if (running && this.config.tornadoes()) {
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
        if (t % 10 != 0 || t < JumboPlan.LURCH - 40 || t > JumboPlan.LOCK) {
            return;
        }
        double front = this.origin.x + JumboPlan.front(t);
        AABB box = new AABB(this.origin.x - this.reach, this.origin.y - 64.0, this.origin.z - this.reach, this.origin.x + this.reach,
            this.origin.y + 96.0, this.origin.z + this.reach);
        int n = 0;
        for (Animal animal : this.level.getEntitiesOfClass(Animal.class, box)) {
            if (n >= 300 || Math.hypot(animal.getX() - this.origin.x, animal.getZ() - this.origin.z) > this.reach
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
                for (int n = 0; n < 5 && this.twisterFlung[i] < MAX_TWISTER_FLUNG; n++) {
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
        if (chunk == null) {
            return;
        }
        BlockPos at = new BlockPos(x, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15) - 1, z);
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
        Map<BlockPos, BlockState> blocks = null;
        for (JumboWeather.Fissure f : this.fissures) {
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
            if (blocks == null) {
                blocks = new HashMap<>();
            }
            int steps = (int) Math.ceil(f.length() * 1.5);
            for (int s = 0; s <= steps; s++) {
                double k = (double) s / steps;
                double fromMid = Math.abs(k - 0.5) * 2.0;
                if (fromMid > open || done > 0.0 && fromMid <= done) {
                    continue;
                }
                this.cut(f, k, blocks);
            }
        }
        if (blocks != null && !blocks.isEmpty()) {
            this.fissureBlocks += blocks.size();
            StarBridge.paint(this.level, blocks);
        }
        if (t == JumboPlan.JOLTS[JumboPlan.JOLTS.length - 1] + 3 + JumboWeather.FISSURE_OPENS) {
            HalleyAddon.LOG.info("SA-03B JuMBO: the quake's fissures cut {} blocks.", this.fissureBlocks);
        }
    }

    /** The fissure's cross-section at {@code k}: a V-shaped cut, lava pooled at the bottom of the deep middle of some. */
    private void cut(JumboWeather.Fissure f, double k, Map<BlockPos, BlockState> blocks) {
        Vec3 c = f.at(k);
        double hw = Math.max(0.6, f.halfWidth(k));
        double len = f.length();
        double nx = -(f.z1() - f.z0()) / len;
        double nz = (f.x1() - f.x0()) / len;
        double depth = f.depth() * (0.35 + 0.65 * Math.sqrt(Math.max(0.0, Math.sin(Math.PI * k))));
        int bottom = this.level.getMinBuildHeight() + 2;
        for (double o = -hw; o <= hw; o += 0.7) {
            int x = Mth.floor(c.x + nx * o);
            int z = Mth.floor(c.z + nz * o);
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk == null) {
                continue;
            }
            int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15) - 1;
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, top, z);
            if (!chunk.getFluidState(at).isEmpty()) {
                continue;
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
                boolean pool = f.lava() && y == low && edge < 0.6;
                blocks.put(at.immutable(), pool ? Blocks.LAVA.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
        }
    }

    // ---- The tide surge onto low coasts near players. ---------------------------------------------------------------

    private void surge(int t) {
        if (t < JumboWeather.SURGE || t > JumboWeather.SURGE + JumboWeather.SURGE_TICKS) {
            return;
        }
        if (t == JumboWeather.SURGE) {
            // the land round every player in reach (only there would anyone see it)
            LongOpenHashSet seen = new LongOpenHashSet();
            for (ServerPlayer player : this.level.players()) {
                if (Math.hypot(player.getX() - this.origin.x, player.getZ() - this.origin.z) > this.reach + 64.0) {
                    continue;
                }
                int pcx = Mth.floor(player.getX()) >> 4;
                int pcz = Mth.floor(player.getZ()) >> 4;
                for (int dx = -5; dx <= 5; dx++) {
                    for (int dz = -5; dz <= 5; dz++) {
                        long key = net.minecraft.world.level.ChunkPos.asLong(pcx + dx, pcz + dz);
                        if (seen.add(key)) {
                            this.surgeChunks.add(key);
                        }
                    }
                }
            }
            this.surgeNext = 0;
        }
        if (this.surgeChunks.isEmpty()) {
            return;
        }
        // round and round the list for the whole surge: flowing water with no source runs back by itself, so it is laid
        // again and again while the sea is pushed up, then drains away
        long start = System.nanoTime();
        int sea = this.level.getSeaLevel();
        BlockState flow = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1);
        for (int n = 0; n < this.surgeChunks.size() && System.nanoTime() - start < SURGE_NS; n++) {
            long key = this.surgeChunks.getLong(this.surgeNext);
            this.surgeNext = (this.surgeNext + 1) % this.surgeChunks.size();
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(net.minecraft.world.level.ChunkPos.getX(key),
                net.minecraft.world.level.ChunkPos.getZ(key));
            if (chunk == null) {
                continue;
            }
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz) - 1;
                    if (top < sea - 2 || top > sea + 2) {
                        continue;
                    }
                    int x = chunk.getPos().getMinBlockX() + lx;
                    int z = chunk.getPos().getMinBlockZ() + lz;
                    at.set(x, top, z);
                    if (!chunk.getFluidState(at).isEmpty() || !this.level.getBlockState(at.above()).isAir()) {
                        continue;
                    }
                    if (!this.seaWest(x, z, sea)) {
                        continue;
                    }
                    this.level.setBlock(at.above().immutable(), flow, 3);
                    this.surgePlaced++;
                }
            }
        }
        if (t == JumboWeather.SURGE + JumboWeather.SURGE_TICKS) {
            HalleyAddon.LOG.info("SA-03B JuMBO: the tide surged onto the coasts near players ({} times water was laid).", this.surgePlaced);
        }
    }

    /** Whether there is open sea within six blocks to the west (the surge comes from there, pushed east). */
    private boolean seaWest(int x, int z, int sea) {
        for (int dx = 1; dx <= 6; dx++) {
            BlockPos p = new BlockPos(x - dx, sea - 1, z);
            if (!this.level.isLoaded(p)) {
                return false;
            }
            if (this.level.getFluidState(p).is(FluidTags.WATER) && this.level.getFluidState(p.above()).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
