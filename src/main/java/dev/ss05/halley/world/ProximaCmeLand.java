package dev.ss05.halley.world;

import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.compat.StarBridge;
import dev.ss05.halley.content.HalleyContent;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * <b>FABLE'S FILE.</b> The land round the Proxima CME's bowl (2026-12-17, task C3): the rim the blast throws up, then, close behind the
 * wall of fire, the char (trunks to basalt, the ground black, two layers of ash) and the scorch (plants burnt away, the topsoil
 * browned, a thin ash). Buildings: {@link ProximaCmeRuins} (until 2026-12-17 they stood, as with the flare, {@link ProximaLand}).
 *
 * <p>The scorch is 880 blocks across at power 1 and ten times that at power 10, so its chunks are never listed: like Roche's frost,
 * passes walk out from the mark ring by ring of chunks, and only chunks this server has loaded are read, through
 * {@code getChunkNow} (a block asked for outside them would make the server load or generate the chunk on the spot). Each chunk is
 * written once, when the fire has passed right over it, through the remote's carver (relit and resent once, protected blocks never
 * written), for up to {@link #BUDGET_NS} a tick shared by every CME; what loads later is done then, for twenty minutes.
 */
final class ProximaCmeLand {
    /** Server-thread time a tick may spend here, all of them together. */
    private static final long BUDGET_NS = 14_000_000L;
    /** How long the scorch waits for its land to load, after the strike: 20 minutes. */
    private static final long LINGER = 24_000L;

    private static int budgetTick = Integer.MIN_VALUE;
    private static long budgetEnd;

    private final ServerLevel level;
    private final ProximaCmePlan plan;
    private final long madeAt;
    private final int middleX;
    private final int middleZ;
    /** The last square ring of chunks round the mark's that holds scorched land. */
    private final int rings;
    /** What becomes of houses; null: the config lets them stand. */
    @Nullable
    private final ProximaCmeRuins ruins;
    /** Chunks done (the value is not used: a set of longs). */
    private final Long2DoubleOpenHashMap done = new Long2DoubleOpenHashMap();
    /** The pass under way: its ring, its place in it, the radius it works to (below 0: none), what it found. */
    private int ring;
    private int step;
    private double reach = -1.0;
    private boolean worked;
    private boolean sawUnloaded;
    private boolean sawWaiting;
    /** The radius of the last pass that found nothing left to do on loaded land, and whether all of it was loaded. */
    private double clean = -1.0;
    private boolean whole;
    private int rest;

    ProximaCmeLand(ServerLevel level, ProximaCmePlan plan, boolean wreckBuildings) {
        this.level = level;
        this.plan = plan;
        this.madeAt = level.getGameTime();
        this.ruins = wreckBuildings ? new ProximaCmeRuins(level, plan) : null;
        BlockPos targetPos = BlockPos.containing(plan.target);
        this.middleX = targetPos.getX() >> 4;
        this.middleZ = targetPos.getZ() >> 4;
        this.rings = (int) Math.ceil(this.farEdge() / 16.0) + 1;
    }

    /** The scorch at its widest (its edge wanders). */
    private double farEdge() {
        return this.plan.params.scorchRadius() * 1.08 + 1.0;
    }

    private static long deadline(ServerLevel level) {
        int tick = level.getServer().getTickCount();
        if (tick != budgetTick) {
            budgetTick = tick;
            budgetEnd = System.nanoTime() + BUDGET_NS;
        }
        return budgetEnd;
    }

    private double nearest(int cx, int cz) {
        double x = Math.max(cx * 16, Math.min(this.plan.target.x, cx * 16 + 16));
        double z = Math.max(cz * 16, Math.min(this.plan.target.z, cz * 16 + 16));
        return this.plan.horizontal(x, z);
    }

    private double farthest(int cx, int cz) {
        double x = Math.max(Math.abs(cx * 16 - this.plan.target.x), Math.abs(cx * 16 + 16 - this.plan.target.x));
        double z = Math.max(Math.abs(cz * 16 - this.plan.target.z), Math.abs(cz * 16 + 16 - this.plan.target.z));
        return Math.hypot(x, z);
    }

    /**
     * Scorches the loaded chunks the fire has passed right over ({@code fire} blocks out; {@link Double#MAX_VALUE}: all of them), so
     * that the burnt land shows up just behind the wall and not in squares ahead of it.
     */
    void tick(double fire) {
        if (fire <= 0.0) {
            return;
        }
        double all = this.farEdge();
        // the fire stops at the scorch's edge: there everything under it is past
        double to = fire >= this.plan.params.scorchRadius() - 0.5 ? Double.MAX_VALUE : fire;
        long deadline = deadline(this.level);
        // the clock is read after every chunk written (real work) and every 32 skipped ones (cheap)
        int cheap = 0;
        while (cheap != 0 || System.nanoTime() < deadline) {
            cheap = cheap + 1 & 31;
            if (this.reach < 0.0) {
                // a new pass: at once when the fire has run on, else once a second while land waits to load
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
            int cx = this.middleX + (side == 0 ? -d + off : side == 1 ? d : side == 2 ? d - off : -d);
            int cz = this.middleZ + (side == 0 ? -d : side == 1 ? -d + off : side == 2 ? d : d - off);
            if (++this.step >= Math.max(1, 8 * d)) {
                this.step = 0;
                this.ring++;
            }
            if (this.nearest(cx, cz) > all || this.done.containsKey(ChunkPos.pack(cx, cz))) {
                continue;
            }
            if (this.farthest(cx, cz) > this.reach) {
                this.sawWaiting = true;
                continue;
            }
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) {
                this.sawUnloaded = true;
                continue;
            }
            this.burn(chunk);
            this.done.put(ChunkPos.pack(cx, cz), 1.0);
            this.worked = true;
            cheap = 0;
        }
    }

    /** Everything loaded is done (the rest waits for its land to load). */
    boolean loadedDone() {
        return this.clean == Double.MAX_VALUE;
    }

    boolean finished() {
        return this.loadedDone() && this.whole || this.level.getGameTime() - this.madeAt > LINGER;
    }

    // ---- One chunk. ------------------------------------------------------------------------------------------------------

    private void burn(LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        int minY = this.level.getMinY();
        int maxY = this.level.getMaxY() + 1;
        boolean houses = this.ruins != null && this.ruins.survey(chunk);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
            for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                double r = this.plan.horizontal(x + 0.5, z + 0.5);
                double edge = this.plan.edge(x + 0.5, z + 0.5);
                double scorch = this.plan.params.scorchRadius() * edge;
                // the bowl's own carving takes the columns it cuts; the outer edge frays
                if (this.plan.bowlDepth(r / edge) >= 0.5 || r >= scorch || r > scorch - 10.0 && this.plan.noise(x, 0, z) < (r - scorch + 10.0) / 10.0) {
                    continue;
                }
                boolean charred = r < this.plan.params.charRadius() * edge;
                if (houses && charred) {
                    int dry = this.ruins.boil(chunk, blocks, x, z);
                    if (dry != ProximaCmeRuins.NONE) {
                        this.lay(chunk, blocks, chunk.getBlockState(at.set(x, dry, z)), x, dry, z, charred, r, r / edge, minY, maxY);
                    }
                }
                if (houses && this.ruins.houseAt(x, z)) {
                    // 2026-12-17 (Fable, C3; Adam: "Yes, wreck them"): a house, wrecked or scorched; where nothing of it is left, the land burns
                    int under = this.ruins.wreck(chunk, blocks, x, z, r, charred);
                    if (under != ProximaCmeRuins.NONE) {
                        this.lay(chunk, blocks, chunk.getBlockState(at.set(x, under, z)), x, under, z, charred, r, r / edge, minY, maxY);
                    }
                    if (this.ruins.top != ProximaCmeRuins.NONE) {
                        this.ash(chunk, blocks, x, this.ruins.top + 1, z, charred, r, maxY);
                    }
                    continue;
                }
                // (a chunk's height is the top block's own y, the level's the first free one over it)
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top; y > Math.max(minY, top - 48); y--) {
                    at.set(x, y, z);
                    BlockState was = chunk.getBlockState(at);
                    if (was.isAir()) {
                        continue;
                    }
                    if (!was.getFluidState().isEmpty()) {
                        break;
                    }
                    if (burnsAway(was) || onLeaves(chunk, was, at)) {
                        blocks.put(at.immutable(), Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    if (was.is(BlockTags.LOGS)) {
                        if (charred) {
                            BlockState basalt = Blocks.BASALT.defaultBlockState();
                            if (was.hasProperty(RotatedPillarBlock.AXIS)) {
                                basalt = basalt.setValue(RotatedPillarBlock.AXIS, was.getValue(RotatedPillarBlock.AXIS));
                            }
                            blocks.put(at.immutable(), basalt);
                        }
                        continue;
                    }
                    this.lay(chunk, blocks, was, x, y, z, charred, r, r / edge, minY, maxY);
                    break;
                }
            }
        }
        if (houses) {
            this.ruins.loosen(chunk, blocks);
        }
        if (!blocks.isEmpty()) {
            StarBridge.paint(this.level, blocks);
        }
    }

    /** The burnt ground of one column whose land's top is {@code was} at {@code y}, the rim on it, the ash on that. ({@code out}: 1 at the bowl's edge.) */
    private void lay(LevelChunk chunk, Map<BlockPos, BlockState> blocks, BlockState was, int x, int y, int z, boolean charred, double r, double out, int minY, int maxY) {
        BlockState ground = this.ground(was, x, y, z, charred, r);
        if (ground == null) {
            // ore, a machine, water: left as it is
            return;
        }
        BlockPos at = new BlockPos(x, y, z);
        blocks.put(at, ground);
        if (charred && y > minY && chunk.getBlockState(at.below()).is(BlockTags.SUBSTRATE_OVERWORLD)) {
            blocks.put(at.below(), Blocks.COARSE_DIRT.defaultBlockState());
        }
        int rim = (int) Math.round(this.plan.rimHeight(out) + this.plan.noise(x, 3, z) * 0.9 - 0.45);
        int lies = y;
        for (int i = 1; i <= rim && y + i < maxY - 1; i++) {
            BlockPos up = new BlockPos(x, y + i, z);
            if (!blocks.getOrDefault(up, chunk.getBlockState(up)).isAir()) {
                break;
            }
            blocks.put(up, this.plan.noise(x, y + i, z) < 0.6F ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.BASALT.defaultBlockState());
            lies = y + i;
        }
        this.ash(chunk, blocks, x, lies + 1, z, charred, r, maxY);
    }

    /**
     * Ash settles in drifts over the charred land, two layers deep here and there, and thins out toward the scorch's edge. (It is pale: over
     * most of the char, as in the first test runs, the burnt land looked like snow instead of black.)
     */
    private void ash(LevelChunk chunk, Map<BlockPos, BlockState> blocks, int x, int y, int z, boolean charred, double r, int maxY) {
        if (y >= maxY) {
            return;
        }
        BlockPos up = new BlockPos(x, y, z);
        double k = (r - this.plan.params.charRadius()) / Math.max(1.0, this.plan.params.scorchRadius() - this.plan.params.charRadius());
        double drift = this.plan.field(x, z, 13.0, 95);
        double share = charred ? 0.05 + 0.55 * ProximaCmePlan.smooth((drift - 0.55) / 0.3) : 0.3 * (1.0 - k);
        if (this.plan.noise(x, y + 7, z) >= share || !blocks.getOrDefault(up, chunk.getBlockState(up)).isAir()) {
            return;
        }
        blocks.put(up, HalleyContent.PROXIMA_ASH.defaultBlockState().setValue(SnowLayerBlock.LAYERS, charred && drift > 0.78 ? 2 : 1));
    }

    /** Leaves, plants, flowers, crops, vines and snow: burnt away (as the flare's). */
    static boolean burnsAway(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.getBlock() instanceof VegetationBlock || state.getBlock() instanceof VineBlock
            || state.is(BlockTags.REPLACEABLE) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW);
    }

    /** Soil on top of a tree: a village's path runs over one that way. It is no land, and goes with the leaves. */
    static boolean onLeaves(LevelChunk chunk, BlockState was, BlockPos at) {
        if (!soil(was)) {
            return false;
        }
        BlockState under = chunk.getBlockState(at.below());
        return under.is(BlockTags.LEAVES) || under.is(BlockTags.LOGS);
    }

    /** Ground nobody laid: soil, sand, gravel, rock, clay (badlands and desert rock apart, see {@link #ground}). */
    static boolean natural(BlockState was) {
        return soil(was) || was.is(BlockTags.SAND) || was.is(Blocks.GRAVEL) || was.is(BlockTags.BASE_STONE_OVERWORLD) || was.is(Blocks.CLAY);
    }

    private static boolean soil(BlockState was) {
        return was.is(BlockTags.SUBSTRATE_OVERWORLD) || was.is(Blocks.DIRT_PATH) || was.is(Blocks.FARMLAND);
    }

    /** What the top of the natural ground becomes, its own state when it stays, or null when it isn't natural ground at all. */
    private BlockState ground(BlockState was, int x, int y, int z, boolean charred, double r) {
        boolean soil = soil(was);
        if (!natural(was)) {
            // badlands and desert rock (houses are built of it too) only take the ash
            return was.is(BlockTags.TERRACOTTA) || was.is(Blocks.SANDSTONE) ? was : null;
        }
        float n = this.plan.noise(x, y, z);
        if (charred) {
            // blackest at the bowl, here and there still glowing
            float k = (float) ((r - this.plan.params.bowlRadius()) / Math.max(1.0, this.plan.params.charRadius() - this.plan.params.bowlRadius()));
            if (n > 0.985F + 0.015F * k) {
                return Blocks.MAGMA_BLOCK.defaultBlockState();
            }
            return n < 0.55F - 0.28F * k ? Blocks.BLACKSTONE.defaultBlockState()
                : n < 0.8F - 0.25F * k ? Blocks.BASALT.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
        }
        if (!soil) {
            return was;
        }
        float k = (float) ((r - this.plan.params.charRadius()) / Math.max(1.0, this.plan.params.scorchRadius() - this.plan.params.charRadius()));
        return n < 0.85F - 0.6F * k ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT.defaultBlockState();
    }
}
