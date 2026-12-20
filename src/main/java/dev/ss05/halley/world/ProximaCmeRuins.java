package dev.ss05.halley.world;

import dev.ss05.halley.ProximaCmePlan;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.GlazedTerracottaBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * <b>FABLE'S FILE.</b> What the Proxima CME's wall of fire does to what is built on its land (2026-12-17, task C3; Adam: "Yes, wreck them"):
 * in the char, houses are blown down to burnt stumps of wall, lower the nearer the bowl, with rubble where a roof came down; out in the
 * scorch they stand, windows broken, holes burnt in their roofs, their wood charred, less and less toward the edge.
 *
 * <p>Built is what is known to be: what burns and is no plant, what isn't a whole block, and masonry. Whole blocks nobody knows (ore, a
 * mod's own rock) count as land, so a strange land is never taken for a house. Blocks that hold things (chests, furnaces, a mod's
 * machines) are left, and so is what they stand on. One {@link ProximaCmeLand} chunk at a time: nothing outside it is read.
 */
final class ProximaCmeRuins {
    /** How far under a column's top its land is looked for when nothing is built there (as the burnt land does). */
    private static final int DEEP = 48;
    /** No land in this column. */
    static final int NONE = Integer.MIN_VALUE;

    private final ServerLevel level;
    private final ProximaCmePlan plan;

    /** The chunk under way, column by column: the land's top, whether something is built on it, the highest block that stays whatever comes. */
    private final int[] land = new int[256];
    private final boolean[] house = new boolean[256];
    private final int[] kept = new int[256];
    /** The column last wrecked: the y of the whole block on top of what stands there, or {@link #NONE}. */
    int top = NONE;

    ProximaCmeRuins(ServerLevel level, ProximaCmePlan plan) {
        this.level = level;
        this.plan = plan;
    }

    /** Looks a chunk over; false: nothing is built on it. */
    boolean survey(LevelChunk chunk) {
        boolean any = false;
        int minY = this.level.getMinBuildHeight();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int x0 = chunk.getPos().getMinBlockX();
        int z0 = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < 256; i++) {
            int x = x0 + (i & 15);
            int z = z0 + (i >> 4);
            int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            this.house[i] = false;
            this.kept[i] = NONE;
            this.land[i] = NONE;
            int floor = NONE;
            for (int y = top; y > minY; y--) {
                if (!this.house[i] && y <= top - DEEP) {
                    break;
                }
                BlockState was = chunk.getBlockState(at.set(x, y, z));
                if (was.isAir()) {
                    continue;
                }
                if (was.getFluidState().isEmpty() && (ProximaCmeLand.burnsAway(was) || was.is(BlockTags.LOGS) || ProximaCmeLand.onLeaves(chunk, was, at))) {
                    continue;
                }
                if (!was.getFluidState().isEmpty() || !this.built(chunk, was, at)) {
                    if ((was.is(Blocks.SANDSTONE) || was.is(BlockTags.TERRACOTTA) || this.house[i] && was.is(BlockTags.BASE_STONE_OVERWORLD))
                        && this.hollow(chunk, x, y, z, minY)) {
                        // a floor or a flat roof of natural rock (a desert tower's): the land is further down. Never soil: that may be
                        // the thin ground over a cave, and the house would fall into it
                        this.house[i] = true;
                        any = true;
                        floor = Math.max(floor, y);
                        continue;
                    }
                    // (so far down that it must be a cave under thin ground: the ground it is, then)
                    this.land[i] = floor != NONE && floor - y > 32 ? floor : y;
                    break;
                }
                this.house[i] = true;
                any = true;
                if (this.kept[i] == NONE && holds(was)) {
                    this.kept[i] = y;
                }
            }
            if (this.house[i] && this.land[i] == NONE) {
                // built over nothing at all
                this.land[i] = minY;
            }
        }
        return any;
    }

    /** Whether there is room or something built under this block: within the three below it. */
    private boolean hollow(LevelChunk chunk, int x, int y, int z, int minY) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int d = 1; d <= 3 && y - d > minY; d++) {
            BlockState under = chunk.getBlockState(at.set(x, y - d, z));
            if (under.isAir() || under.getFluidState().isEmpty() && this.built(chunk, under, at)) {
                return true;
            }
        }
        return false;
    }

    /**
     * In the char: the water of a well or a fountain (what stands higher than the land round it) boils away. A pond or a river lies level with its
     * banks and stays. Returns the y of what lay under it, or {@link #NONE}.
     */
    int boil(LevelChunk chunk, Map<BlockPos, BlockState> blocks, int x, int z) {
        int i = (z & 15) << 4 | x & 15;
        int low = this.lowest(i, 4);
        if (this.land[i] == NONE || low >= this.land[i]) {
            return NONE;
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int y = this.land[i];
        for (; y > low - 1 && y > this.land[i] - 8 && chunk.getBlockState(at.set(x, y, z)).is(Blocks.WATER); y--) {
            blocks.put(at.immutable(), Blocks.AIR.defaultBlockState());
        }
        return y < this.land[i] ? y : NONE;
    }

    /** Whether something is built in this column of the chunk last surveyed. */
    boolean houseAt(int x, int z) {
        return this.house[(z & 15) << 4 | x & 15];
    }

    /**
     * The land under the house in this column. A wall of plain stone or terracotta is natural ground by its block: it is told by the land two
     * blocks round it lying much lower.
     */
    private int under(int i) {
        int here = this.land[i];
        int low = this.lowest(i, 2);
        return here - low > 2 && here - low < 24 ? low : here;
    }

    /** The lowest land within this many blocks of the column (inside the chunk). */
    private int lowest(int i, int round) {
        int low = this.land[i];
        for (int dz = -round; dz <= round; dz++) {
            for (int dx = -round; dx <= round; dx++) {
                int x = (i & 15) + dx;
                int z = (i >> 4) + dz;
                if (x >= 0 && x < 16 && z >= 0 && z < 16 && this.land[z << 4 | x] != NONE) {
                    low = Math.min(low, this.land[z << 4 | x]);
                }
            }
        }
        return low;
    }

    /**
     * Wrecks (in the char) or scorches the house in this column into {@code blocks}. Returns the y of the land under it when nothing covers it
     * now and it burns like any other, or {@link #NONE}; {@link #top} says what stands there, for the ash.
     */
    int wreck(LevelChunk chunk, Map<BlockPos, BlockState> blocks, int x, int z, double r, boolean charred) {
        int i = (z & 15) << 4 | x & 15;
        int base = this.under(i);
        int roof = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        double bowl = this.plan.params.bowlRadius();
        double charR = this.plan.params.charRadius();
        double k = charred ? Mth.clamp((r - bowl) / Math.max(1.0, charR - bowl), 0.0, 1.0)
            : Mth.clamp((r - charR) / Math.max(1.0, this.plan.params.scorchRadius() - charR), 0.0, 1.0);
        // broken off along a smooth line from block to block, not each column for itself
        int stump = (int) Math.round((0.2 + 3.8 * k) * (0.3 + 1.2 * this.plan.field(x, z, 3.5, 96)));
        boolean hole = !charred && this.plan.field(x, z, 4.0, 97) < 0.55 * (1.0 - 0.8 * k);
        boolean held = true;
        boolean inside = false;
        boolean dropped = false;
        int felled = 0;
        int stands = NONE;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = base + 1; y <= roof; y++) {
            BlockState was = chunk.getBlockState(at.set(x, y, z));
            if (y <= this.kept[i]) {
                // a chest, and what it stands on: in the char a burnt pile up to it, so that nothing hangs in the air
                if (charred && !holds(was) && !Protected.is(was)) {
                    blocks.put(at.immutable(), this.plan.noise(x, y, z) < 0.5F ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.SMOOTH_BASALT.defaultBlockState());
                    stands = y;
                } else if (!was.isAir()) {
                    stands = y;
                }
                continue;
            }
            if (was.isAir()) {
                held = false;
                inside = true;
                dropped = false;
                continue;
            }
            if (!was.getFluidState().isEmpty() || Protected.is(was)) {
                if (charred && was.is(Blocks.WATER)) {
                    blocks.put(at.immutable(), Blocks.AIR.defaultBlockState());
                }
                held = false;
                dropped = false;
                continue;
            }
            float n = this.plan.noise(x, y, z);
            // soot lies in patches a few blocks wide that run on round corners and up walls
            double soot = 0.82 * this.plan.field(x + y * 0.6, z - y * 0.6, 3.2, 98) + 0.18 * n;
            BlockState now;
            if (ProximaCmeLand.burnsAway(was) || ProximaCmeLand.onLeaves(chunk, was, at)) {
                now = null;
                held = false;
            } else if (charred) {
                boolean post = was.is(BlockTags.LOGS) && (!was.hasProperty(RotatedPillarBlock.AXIS) || was.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y);
                boolean stays = held && y - base <= stump + (post ? 3 : 0) && !this.fragile(chunk, was, at) && !straw(was);
                now = stays ? burnt(chunk, was, at, n, soot, 1.0) : null;
                if (!stays) {
                    held = false;
                    felled++;
                }
            } else {
                now = this.scorched(chunk, was, at, n, soot, k, hole && inside, dropped);
            }
            dropped = now == null;
            if (now == null) {
                blocks.put(at.immutable(), Blocks.AIR.defaultBlockState());
                continue;
            }
            if (now != was) {
                blocks.put(at.immutable(), now);
            }
            stands = y;
        }
        if (charred && felled >= 3 && stands < this.level.getMaxBuildHeight() - 2 && this.plan.noise(x, 5, z) < 0.15 + 0.3 * k) {
            // rubble where it came down
            int lies = Math.max(stands, base) + 1;
            BlockPos on = new BlockPos(x, lies, z);
            if (base > this.level.getMinBuildHeight() && blocks.getOrDefault(on, chunk.getBlockState(on)).isAir() && this.whole(chunk, blocks, on.below())) {
                blocks.put(on, this.plan.noise(x, 6, z) < 0.5F ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState());
                stands = lies;
            }
        }
        this.top = stands != NONE && this.whole(chunk, blocks, new BlockPos(x, stands, z)) ? stands : NONE;
        // (out in the scorch also where only a roof's edge hangs over it or a fence stands on it)
        BlockPos over = new BlockPos(x, base + 1, z);
        return stands == NONE || !charred && !this.whole(chunk, blocks, over) ? base : NONE;
    }

    /**
     * Torches, ladders, signs and lanterns whose wall or beam burnt away (a column is wrecked without knowing the next ones). Only inside this
     * chunk: one on its edge may be left hanging.
     */
    void loosen(LevelChunk chunk, Map<BlockPos, BlockState> blocks) {
        Map<BlockPos, BlockState> gone = new HashMap<>();
        for (Map.Entry<BlockPos, BlockState> entry : blocks.entrySet()) {
            if (!entry.getValue().isAir()) {
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos next = entry.getKey().relative(side);
                if (next.getX() >> 4 != chunk.getPos().x || next.getZ() >> 4 != chunk.getPos().z || blocks.containsKey(next) || !this.houseAt(next.getX(), next.getZ())) {
                    continue;
                }
                BlockState was = chunk.getBlockState(next);
                boolean hung = was.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? was.getValue(BlockStateProperties.HORIZONTAL_FACING) == side
                    : was.hasProperty(BlockStateProperties.HANGING) && was.getValue(BlockStateProperties.HANGING) && side == Direction.DOWN;
                if (hung && was.getFluidState().isEmpty() && !holds(was) && hangs(chunk, was, next)) {
                    gone.put(next, Blocks.AIR.defaultBlockState());
                }
            }
        }
        blocks.putAll(gone);
    }

    // ---- Block by block. ---------------------------------------------------------------------------------------------------

    private boolean whole(LevelChunk chunk, Map<BlockPos, BlockState> blocks, BlockPos at) {
        return blocks.getOrDefault(at, chunk.getBlockState(at)).isCollisionShapeFullBlock(chunk, at);
    }

    private boolean built(LevelChunk chunk, BlockState was, BlockPos at) {
        if (ProximaCmeLand.natural(was) || was.is(BlockTags.TERRACOTTA) || was.is(Blocks.SANDSTONE) || was.is(BlockTags.ICE) || Protected.is(was)) {
            return false;
        }
        return burns(chunk, was, at) || straw(was) || was.hasBlockEntity() || masonry(was) || !was.isCollisionShapeFullBlock(chunk, at);
    }

    /** Wood, wool, hay: what fire takes. */
    private static boolean burns(LevelChunk chunk, BlockState was, BlockPos at) {
        return was.ignitedByLava() || was.isFlammable(chunk, at, Direction.UP);
    }

    /** What burns up without leaving anything. */
    private static boolean straw(BlockState was) {
        return was.is(Blocks.HAY_BLOCK) || was.is(BlockTags.WOOL) || was.is(BlockTags.WOOL_CARPETS) || was.is(Blocks.DRIED_KELP_BLOCK)
            || was.is(Blocks.PUMPKIN) || was.is(Blocks.CARVED_PUMPKIN) || was.is(Blocks.JACK_O_LANTERN) || was.is(Blocks.MELON);
    }

    private static final TagKey<Block> COBBLESTONES = blockTag("c", "cobblestones");
    private static final TagKey<Block> FORGE_COBBLESTONE = blockTag("forge", "cobblestone");
    private static final TagKey<Block> GLASS_BLOCKS = blockTag("c", "glass_blocks");
    private static final TagKey<Block> FORGE_GLASS = blockTag("forge", "glass");
    private static final TagKey<Block> GLASS_PANES = blockTag("c", "glass_panes");
    private static final TagKey<Block> FORGE_GLASS_PANES = blockTag("forge", "glass_panes");
    private static final TagKey<Block> CONCRETES = blockTag("c", "concretes");
    private static final TagKey<Block> GLAZED_TERRACOTTAS = blockTag("c", "glazed_terracottas");

    private static TagKey<Block> blockTag(String namespace, String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    private static boolean cobblestone(BlockState was) {
        return was.is(COBBLESTONES) || was.is(FORGE_COBBLESTONE) || was.is(Blocks.COBBLESTONE) || was.is(Blocks.MOSSY_COBBLESTONE)
            || was.is(Blocks.COBBLED_DEEPSLATE);
    }

    private static boolean glassBlock(BlockState was) {
        return was.is(GLASS_BLOCKS) || was.is(FORGE_GLASS) || was.is(Blocks.GLASS) || was.is(Blocks.TINTED_GLASS)
            || was.getBlock() instanceof StainedGlassBlock;
    }

    private static boolean masonry(BlockState was) {
        return cobblestone(was) || was.is(BlockTags.STONE_BRICKS) || glassBlock(was) || was.is(CONCRETES)
            || was.is(GLAZED_TERRACOTTAS) || was.getBlock() instanceof GlazedTerracottaBlock || was.is(Blocks.BRICKS) || was.is(Blocks.MUD_BRICKS)
            || was.is(Blocks.SMOOTH_STONE)
            || was.is(Blocks.CUT_SANDSTONE) || was.is(Blocks.SMOOTH_SANDSTONE) || was.is(Blocks.CHISELED_SANDSTONE)
            || was.is(Blocks.CUT_RED_SANDSTONE) || was.is(Blocks.SMOOTH_RED_SANDSTONE) || was.is(Blocks.CHISELED_RED_SANDSTONE)
            || was.is(Blocks.POLISHED_GRANITE) || was.is(Blocks.POLISHED_DIORITE) || was.is(Blocks.POLISHED_ANDESITE)
            || was.is(Blocks.POLISHED_DEEPSLATE) || was.is(Blocks.DEEPSLATE_BRICKS) || was.is(Blocks.DEEPSLATE_TILES)
            || was.is(Blocks.QUARTZ_BLOCK) || was.is(Blocks.QUARTZ_BRICKS) || was.is(Blocks.QUARTZ_PILLAR) || was.is(Blocks.SMOOTH_QUARTZ)
            || was.getBlock() instanceof SlabBlock || was.is(Blocks.NETHER_BRICKS) || was.is(Blocks.POLISHED_BLACKSTONE_BRICKS);
    }

    /** It may hold somebody's things: anything with a block entity that isn't just furnishing. */
    private static boolean holds(BlockState was) {
        Block block = was.getBlock();
        return was.hasBlockEntity() && !(block instanceof BedBlock || block instanceof SignBlock || block instanceof AbstractBannerBlock || block instanceof BellBlock
            || block instanceof CampfireBlock || block instanceof LecternBlock && !was.getValue(LecternBlock.HAS_BOOK));
    }

    private static boolean glass(BlockState was) {
        return glassBlock(was) || was.is(GLASS_PANES) || was.is(FORGE_GLASS_PANES) || was.is(Blocks.GLASS_PANE)
            || was.getBlock() instanceof StainedGlassPaneBlock;
    }

    /** It only holds on to another block: no body of its own, or a ladder, a lantern, a bell. */
    private static boolean hangs(LevelChunk chunk, BlockState was, BlockPos at) {
        Block block = was.getBlock();
        return was.getCollisionShape(chunk, at).isEmpty() && !(block instanceof FenceGateBlock) || block instanceof LadderBlock || block instanceof LanternBlock || block instanceof BellBlock;
    }

    /** What no stump of wall has left. */
    private boolean fragile(LevelChunk chunk, BlockState was, BlockPos at) {
        Block block = was.getBlock();
        return glass(was) || hangs(chunk, was, at) || block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof BedBlock
            || block instanceof FenceBlock || block instanceof FenceGateBlock || !was.isCollisionShapeFullBlock(chunk, at)
            && !(block instanceof StairBlock || block instanceof SlabBlock || block instanceof WallBlock);
    }

    /** The scorch's share; null: gone. {@code hole}: the roof is open here; {@code dropped}: what it stood on has gone. */
    private BlockState scorched(LevelChunk chunk, BlockState was, BlockPos at, float n, double soot, double k, boolean hole, boolean dropped) {
        Block block = was.getBlock();
        boolean burns = burns(chunk, was, at);
        if (glass(was)) {
            return n < 1.0 - 0.7 * k ? null : was;
        }
        if (straw(was)) {
            return n < 0.9 - 0.5 * k ? null : was;
        }
        if (block instanceof BedBlock || hole && (burns || was.is(BlockTags.LOGS))) {
            return null;
        }
        if (dropped && !was.isCollisionShapeFullBlock(chunk, at) && !(block instanceof StairBlock || block instanceof SlabBlock || block instanceof WallBlock)) {
            // a door, a torch, a carpet, a pot
            return null;
        }
        if (burns && (hangs(chunk, was, at) || block instanceof FenceBlock)) {
            return n < 0.5 * (1.0 - k) ? null : was;
        }
        return burns || masonry(was) ? burnt(chunk, was, at, n, soot, (burns ? 0.75 : 0.35) * (1.0 - k)) : was;
    }

    /**
     * Charred: wood to basalt and blackstone, masonry blackened, about this {@code share} of it (masonry less), where the {@code soot} lies
     * thickest; {@code n} only picks between blocks of one shade.
     */
    private static BlockState burnt(LevelChunk chunk, BlockState was, BlockPos at, float n, double soot, double share) {
        boolean burns = burns(chunk, was, at);
        boolean all = share >= 1.0;
        double line = 0.15 + 0.7 * share * (burns ? 1.0 : 0.65);
        if (share <= 0.0 || soot >= line && !(burns && all)) {
            return all && was.is(Blocks.STONE_BRICKS) && n < 0.6F ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : was;
        }
        Block block = was.getBlock();
        if (was.is(BlockTags.LOGS)) {
            BlockState basalt = Blocks.BASALT.defaultBlockState();
            return was.hasProperty(RotatedPillarBlock.AXIS) ? basalt.setValue(RotatedPillarBlock.AXIS, was.getValue(RotatedPillarBlock.AXIS)) : basalt;
        }
        if (block instanceof StairBlock) {
            return Blocks.BLACKSTONE_STAIRS.withPropertiesOf(was);
        }
        if (block instanceof SlabBlock) {
            return Blocks.BLACKSTONE_SLAB.withPropertiesOf(was);
        }
        if (block instanceof WallBlock) {
            return Blocks.BLACKSTONE_WALL.withPropertiesOf(was);
        }
        if (!burns) {
            return n < 0.5F ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        }
        return all && n > 0.975F ? Blocks.MAGMA_BLOCK.defaultBlockState() : n < 0.55F ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.SMOOTH_BASALT.defaultBlockState();
    }
}
