package dev.ss05.halley.client.film;

import dev.ss05.halley.client.render.ShaderPacks;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Keeps a film's camera where there is something to see: this game only has the land the server has sent it round the
 * player (their view distance), so a camera placed further out than that films an empty void, and one placed inside a
 * hill films the dark. The first is drawn back toward the player until it is over loaded land (with a chunk to spare,
 * so the edge isn't in shot), the second lifted out of the ground.
 */
public final class FilmLand {
    private FilmLand() {
    }

    public static Vec3 keep(Vec3 pos, Vec3 home) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return pos;
        }
        // ClientLevel.hasChunk always returns true in 1.21.1. Only the cache knows what actually arrived.
        ClientChunkCache chunks = level.getChunkSource();
        // The cache has a padding of chunks beyond the player's render grid. A detached camera there can see only sky.
        Vec3 viewer = minecraft.player != null ? minecraft.player.position() : home;
        int viewRadius = minecraft.options.getEffectiveRenderDistance() - 1;
        Vec3 at = pos;
        for (int i = 0; !loadedAround(chunks, at, viewer, viewRadius); i++) {
            if (i == 16) {
                at = viewer;
                break;
            }
            at = at.lerp(viewer, 0.12);
        }
        int x = Mth.floor(at.x);
        int z = Mth.floor(at.z);
        BlockPos block = BlockPos.containing(at);
        if (chunks.hasChunk(x >> 4, z >> 4) && !level.getBlockState(block).getCollisionShape(level, block).isEmpty()) {
            double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            at = new Vec3(at.x, Math.max(at.y, ground + 1.6), at.z);
        }
        // 1.9.0: under water (seen on a coast): just over its surface instead
        BlockPos wet = BlockPos.containing(at);
        if (chunks.hasChunk(x >> 4, z >> 4) && !level.getFluidState(wet).isEmpty()) {
            at = new Vec3(at.x, Math.max(at.y, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1.2), at.z);
        }
        // 1.9.0: in the air under a tree's crown, or right beside one, the leaves fill the shot (seen in both films):
        // over the canopy instead
        double canopy = Double.NEGATIVE_INFINITY;
        for (int dx = -4; dx <= 4; dx += 2) {
            for (int dz = -4; dz <= 4; dz += 2) {
                int cx = Mth.floor(at.x) + dx;
                int cz = Mth.floor(at.z) + dz;
                if (!chunks.hasChunk(cx >> 4, cz >> 4)) {
                    continue;
                }
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, cx, cz);
                if (level.getBlockState(new BlockPos(cx, top - 1, cz)).is(BlockTags.LEAVES)) {
                    canopy = Math.max(canopy, top);
                }
            }
        }
        if (at.y < canopy + 1.5) {
            at = new Vec3(at.x, canopy + 2.2, at.z);
        }
        return at;
    }

    /**
     * {@code pos}, lifted over the top of its own column (land, trees, water) if it is under it: {@link #keep} lifts only what is
     * inside a block, so a camera could still stand in a cave or under a ledge. Not in a world with a roof, whose top that is.
     */
    public static Vec3 above(Vec3 pos) {
        ClientLevel level = Minecraft.getInstance().level;
        int x = Mth.floor(pos.x);
        int z = Mth.floor(pos.z);
        if (level == null || level.dimensionType().hasCeiling() || !level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
            return pos;
        }
        double top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1.6;
        return pos.y >= top ? pos : new Vec3(pos.x, top, pos.z);
    }

    /**
     * The height of the cloud layer here, or NaN where there are none (another dimension, or clouds switched off without
     * a shader pack: a pack draws its own clouds at about the game's height whatever the game's cloud setting says).
     */
    public static double cloudHeight() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !ShaderPacks.active() && minecraft.options.cloudStatus().get() == CloudStatus.OFF) {
            return Double.NaN;
        }
        // 26.3: no DimensionSpecialEffects; the cloud height is an environment attribute, read at the camera
        return minecraft.gameRenderer.mainCamera().attributeProbe().getValue(EnvironmentAttributes.CLOUD_HEIGHT,
            minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true));
    }

    /**
     * The height of the land round {@code at} (the middle one of a ring of heights 10 blocks out), or its own where none of
     * it is loaded. 2026-12-16 (Fable, L1): whoever pushes JuMBO away may stand at the bottom of a crack the quake tore open.
     */
    public static double level(Vec3 at) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return at.y;
        }
        double[] heights = new double[16];
        int n = 0;
        for (int i = 0; i < heights.length; i++) {
            int x = Mth.floor(at.x + Math.cos(Math.PI * i / 8.0) * 10.0);
            int z = Mth.floor(at.z + Math.sin(Math.PI * i / 8.0) * 10.0);
            if (level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                // (never the map without the leaves: the server does not send that one, and here it is empty)
                heights[n++] = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            }
        }
        if (n == 0) {
            return at.y;
        }
        java.util.Arrays.sort(heights, 0, n);
        return heights[n / 2];
    }

    /** Whether a camera at {@code from} sees {@code to}: no block, water or lava between them (2026-12-16, L1). */
    public static boolean sees(Vec3 from, Vec3 to) {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null || level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY,
            CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    /** Whether the chunk under the camera and the ones next to it are loaded. */
    private static boolean loadedAround(ClientChunkCache chunks, Vec3 at, Vec3 viewer, int viewRadius) {
        int cx = Mth.floor(at.x) >> 4;
        int cz = Mth.floor(at.z) >> 4;
        return Math.abs(cx - (Mth.floor(viewer.x) >> 4)) <= viewRadius
            && Math.abs(cz - (Mth.floor(viewer.z) >> 4)) <= viewRadius
            && chunks.hasChunk(cx, cz) && chunks.hasChunk(cx + 1, cz) && chunks.hasChunk(cx - 1, cz)
            && chunks.hasChunk(cx, cz + 1) && chunks.hasChunk(cx, cz - 1);
    }
}
