package dev.ss05.halley.world;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboConfig;
import dev.ss05.halley.JumboPass;
import dev.ss05.halley.compat.StarBridge;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The wave coming back round after REPEL, on the server (2026-12-18, Fable, round 5; Adam: "make the shockwave that goes
 * around actually be visible going around which is just a much very much more scaled down version of the one where jumbo
 * arrives and make it a smaller thign but blocks and stuff is still thrown"). Where and when it is comes from
 * {@link JumboPass#echoX}: from the west past the spot where L was pressed, at the arrival's speed, for four seconds; the
 * clients draw its wall from the same numbers (client/jumbo/JumboPush), so nothing new is sent.
 *
 * <p>As its front crosses each chunk of its band (|z - spot| up to {@link JumboPass#ECHO_HALF}), a few of the chunk's
 * columns are looked at: plants, snow and crops on top go; loose ground (the dirt, sand and gravel families) and leaves on
 * top are thrown east now and then as falling blocks, only in inner chunks (all four neighbours loaded: a falling block
 * updates its neighbours) and while the strike's falling cap allows, at most {@link #MAX_FLUNG} in all; everything else is
 * painted (no neighbour updates). Creatures, items, boats and minecarts out in the open in the 16-block band round its front
 * are pushed east once, lightly; players too, the one who pressed L as well (survival and adventure only).
 *
 * <p>Server rule: blocks are read only through {@code getChunkNow} (a chunk not loaded is skipped, never loaded), at most
 * {@link #CHUNKS} chunks a tick within the strike's shared budget ({@link JumboLoad}), and only for the 80 ticks it runs.
 * About a twentieth of one blast's walk: 2 bands of 13 chunks a second, 24 columns each.
 */
final class JumboEcho {
    /** Most blocks it throws as falling blocks in all (a small thing: the arrival's blasts throw 650 a blast). */
    private static final int MAX_FLUNG = 160;
    /** Most chunks worked a tick. */
    private static final int CHUNKS = 6;
    /** Columns looked at in each chunk its front crosses. */
    private static final int COLUMNS = 24;
    /** The share of the tick's budget it may use (the walk and the storm come first). */
    private static final double SHARE = 0.6;

    private final ServerLevel level;
    private final Vec3 spot;
    private final JumboConfig.Tuning config;
    private final JumboLoad load;
    /** The chunks its front has crossed, still to be worked (nearest the front last). */
    private final LongArrayFIFOQueue waiting = new LongArrayFIFOQueue();
    /** The last chunk column (x) its front was listed to. */
    private int listedTo = Integer.MIN_VALUE;
    private final IntOpenHashSet pushed = new IntOpenHashSet();
    private int flung;
    private int cleared;
    private int moved;
    private int skipped;
    /** For the log line: loose ground or leaves found on top, and chunks at the loaded land's edge (nothing thrown there). */
    private int loose;
    private int edge;
    private boolean logged;

    JumboEcho(ServerLevel level, Vec3 spot, JumboConfig.Tuning config, JumboLoad load) {
        this.level = level;
        this.spot = spot;
        this.config = config;
        this.load = load;
    }

    /** Once a server tick while JuMBO passes after a push, {@code since}: world ticks since L was pressed. */
    void tick(long since) {
        if (since > JumboPass.ECHO_TO + 20 && !this.logged) {
            this.logged = true;
            HalleyAddon.LOG.info("SA-03B JuMBO: the wave came back round over {}, {}: {} blocks cleared, {} thrown of {} loose tops, {} things pushed ({} chunks not loaded or left, {} at the edge).",
                Mth.floor(this.spot.x), Mth.floor(this.spot.z), this.cleared, this.flung, this.loose, this.moved, this.skipped + this.waiting.size(), this.edge);
            this.waiting.clear();
        }
        if (!JumboPass.echoing(since)) {
            return;
        }
        double front = JumboPass.echoX(this.spot.x, since);
        if (this.config.stripPlants()) {
            this.list(Mth.floor(front) >> 4);
            this.work();
        }
        this.push(front);
    }

    // ---- The ground. -------------------------------------------------------------------------------------------------

    /** Lists the chunks of every column its front has reached since the last tick (west to east). */
    private void list(int toColumn) {
        if (this.listedTo == Integer.MIN_VALUE) {
            this.listedTo = toColumn - 1;
        }
        int z0 = Mth.floor(this.spot.z - JumboPass.ECHO_HALF) >> 4;
        int z1 = Mth.floor(this.spot.z + JumboPass.ECHO_HALF) >> 4;
        for (int cx = this.listedTo + 1; cx <= toColumn; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                this.waiting.enqueue(ChunkPos.asLong(cx, cz));
            }
        }
        this.listedTo = Math.max(this.listedTo, toColumn);
    }

    private void work() {
        int n = 0;
        // (at least one chunk a tick while anything of the budget is left, so it keeps up with its front on a slow server)
        while (n < CHUNKS && !this.waiting.isEmpty() && (System.nanoTime() < this.load.until(SHARE) || n == 0 && this.load.left())) {
            long key = this.waiting.dequeueLong();
            n++;
            int cx = ChunkPos.getX(key);
            int cz = ChunkPos.getZ(key);
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) {
                this.skipped++;
                continue;
            }
            this.chunk(chunk, cx, cz);
        }
    }

    private void chunk(LevelChunk chunk, int cx, int cz) {
        boolean inner = this.inner(cx, cz);
        if (!inner) {
            this.edge++;
        }
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < COLUMNS; i++) {
            int lx = this.level.random.nextInt(16);
            int lz = this.level.random.nextInt(16);
            int x = (cx << 4) + lx;
            int z = (cz << 4) + lz;
            if (Math.abs(z - this.spot.z) > JumboPass.ECHO_HALF) {
                continue;
            }
            // (a chunk's height is the top block's own y: the round 2 lesson)
            int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz);
            at.set(x, top, z);
            BlockState state = chunk.getBlockState(at);
            if (state.isAir() || !state.getFluidState().isEmpty() || Protected.is(state) || state.hasBlockEntity()) {
                continue;
            }
            if (plant(state)) {
                blocks.put(at.immutable(), air);
                // a tall plant goes whole (painting only its top half would leave the lower half standing alone)
                if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
                    BlockPos below = at.below();
                    if (chunk.getBlockState(below).getBlock() == state.getBlock()) {
                        blocks.put(below, air);
                    }
                }
                this.cleared++;
                continue;
            }
            boolean leaf = state.is(BlockTags.LEAVES) && (!state.hasProperty(LeavesBlock.PERSISTENT) || !state.getValue(LeavesBlock.PERSISTENT));
            boolean loose = state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL);
            if (!leaf && !loose) {
                continue;
            }
            this.loose++;
            double roll = this.level.random.nextDouble();
            // 2026-12-19 (Fable, after the first run: "0 thrown"): not held to the strike's cap on falling blocks (JumboLoad.canFling). That
            // cap can stay full for good after the arrival's blasts (blocks thrown into chunks that are loaded but no longer ticking never
            // land, so they are never taken off its list), and the wave then threw nothing. Its own MAX_FLUNG (160 in all) is its limit.
            if (roll < 0.15 && inner && this.flung < MAX_FLUNG) {
                this.fling(at.immutable(), state);
            } else if (leaf && roll < 0.4) {
                // the rest of the leaves torn off are just gone (as the blasts' are)
                blocks.put(at.immutable(), air);
                this.cleared++;
            }
        }
        if (!blocks.isEmpty()) {
            StarBridge.paint(this.level, blocks);
        }
    }

    private void fling(BlockPos at, BlockState state) {
        FallingBlockEntity block = FallingBlockEntity.fall(this.level, at, state);
        this.load.flung(block);
        block.disableDrop();
        // east with the wave, lower and slower than the arrival's blasts throw (1.5 to 3.2 east, 0.5 to 1.25 up)
        block.setDeltaMovement(1.0 + 0.6 * this.level.random.nextDouble(), 0.45 + 0.35 * this.level.random.nextDouble(),
            (this.level.random.nextDouble() - 0.5) * 0.3);
        block.hurtMarked = true;
        this.flung++;
    }

    /** Whether the four chunks round this one are loaded (as JumboStrike.inner). */
    private boolean inner(int cx, int cz) {
        ServerChunkCache cache = this.level.getChunkSource();
        return cache.getChunkNow(cx + 1, cz) != null && cache.getChunkNow(cx - 1, cz) != null && cache.getChunkNow(cx, cz + 1) != null
            && cache.getChunkNow(cx, cz - 1) != null;
    }

    private static boolean plant(BlockState state) {
        return state.is(BlockTags.FLOWERS) || state.is(BlockTags.SMALL_FLOWERS) || state.is(BlockTags.TALL_FLOWERS) || state.is(BlockTags.CROPS)
            || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)
            || state.is(Blocks.DEAD_BUSH) || state.is(Blocks.SNOW) || state.getBlock() instanceof DoublePlantBlock;
    }

    // ---- Things pushed as it passes. ---------------------------------------------------------------------------------

    private void push(double front) {
        boolean anyone = false;
        for (ServerPlayer player : this.level.players()) {
            if (Math.abs(player.getX() - this.spot.x) < 280.0 + 128.0 && Math.abs(player.getZ() - this.spot.z) < JumboPass.ECHO_HALF + 128.0) {
                anyone = true;
                break;
            }
        }
        if (!anyone) {
            return;
        }
        AABB band = new AABB(front - 8.0, this.spot.y - 64.0, this.spot.z - JumboPass.ECHO_HALF, front + 8.0, this.spot.y + 128.0,
            this.spot.z + JumboPass.ECHO_HALF);
        for (Entity e : this.level.getEntities((Entity) null, band,
            e -> e instanceof Player || e instanceof Mob || e instanceof ItemEntity || e instanceof Boat || e instanceof AbstractMinecart)) {
            if (this.pushed.contains(e.getId())) {
                continue;
            }
            if (e instanceof Player player && (player.isCreative() || player.isSpectator())) {
                continue;
            }
            // only out in the open (the entity's own chunk is loaded: it is in it)
            if (!this.level.canSeeSky(BlockPos.containing(e.getX(), e.getEyeY(), e.getZ()))) {
                continue;
            }
            this.pushed.add(e.getId());
            if (e instanceof Player) {
                // lightly: about the arrival's gust push, once (the one who pressed L too, Adam's "Yes, lightly")
                double most = this.config.playerPush();
                if (most > 0.0) {
                    shove(e, 0.8 * most, most, 0.2);
                    this.moved++;
                }
            } else if (e instanceof Mob) {
                if (this.config.mobPush() > 0.0) {
                    shove(e, 0.6 * this.config.mobPush(), 0.9 * this.config.mobPush(), 0.3);
                    this.moved++;
                }
            } else {
                boolean item = e instanceof ItemEntity;
                shove(e, item ? 0.6 : 0.3, item ? 0.9 : 0.45, item ? 0.25 : 0.0);
                this.moved++;
            }
        }
    }

    /** Adds {@code amount} east (its speed east held to {@code cap}) and {@code up}, as JumboStrike.push. */
    private static void shove(Entity e, double amount, double cap, double up) {
        Vec3 v = e.getDeltaMovement();
        double east = Math.max(v.x, Math.min(cap, v.x + amount));
        e.setDeltaMovement(east, v.y + (e.onGround() ? up : 0.0), v.z);
        e.hurtMarked = true;
    }
}
