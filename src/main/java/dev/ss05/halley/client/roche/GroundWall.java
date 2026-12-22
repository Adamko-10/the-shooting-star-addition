package dev.ss05.halley.client.roche;

import dev.ss05.halley.client.render.GlowBatch;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * A shock wave of SA-03A Roche running out over the land: one thin, low wall of light whose foot follows the ground (the CME's
 * ring of air, {@code ProximaCmeFx.airRing}, for any landing). It took the place of three flat hoops a piece, which crossed
 * each other all over the grass and hung in the sky past the end of the land. Where this game doesn't know the ground, that
 * part of the wall is left out.
 */
final class GroundWall {
    /** How far its foot goes into the ground, so that no gap shows under it between two steps of the land. */
    private static final double SUNK = 1.5;

    private GroundWall() {
    }

    /**
     * The wall {@code radius} blocks round (cx, cz), {@code height} high over the ground, in {@code segments} pieces: at its
     * brightest at the foot, nothing at the top.
     */
    static void draw(GlowBatch world, ClientLevel level, double cx, double cz, double radius, double height, int segments, int rgb,
                     float strength) {
        if (strength <= 0.003F || radius < 1.0) {
            return;
        }
        double[] raw = new double[segments];
        for (int i = 0; i < segments; i++) {
            double a = Math.PI * 2.0 * i / segments;
            raw[i] = ground(level, cx + Math.cos(a) * radius, cz + Math.sin(a) * radius);
        }
        Vec3 last = null;
        for (int j = 0; j <= segments; j++) {
            int i = j % segments;
            double y = raw[i];
            if (Double.isNaN(y)) {
                last = null;
                continue;
            }
            // evened out with its neighbours, so that a rock or a hole doesn't make a tooth in it
            double before = raw[(i + segments - 1) % segments];
            double after = raw[(i + 1) % segments];
            y = ((Double.isNaN(before) ? y : before) + 2.0 * y + (Double.isNaN(after) ? y : after)) * 0.25;
            double a = Math.PI * 2.0 * i / segments;
            Vec3 foot = new Vec3(cx + Math.cos(a) * radius, y - SUNK, cz + Math.sin(a) * radius);
            if (last != null) {
                world.corner(last, rgb, strength);
                world.corner(foot, rgb, strength);
                world.corner(foot.add(0.0, height + SUNK, 0.0), rgb, 0.0F);
                world.corner(last.add(0.0, height + SUNK, 0.0), rgb, 0.0F);
            }
            last = foot;
        }
    }

    /**
     * The first air over the ground at (x, z), under any tree; NaN where the land isn't loaded. A client is only told the
     * heights that count leaves (MOTION_BLOCKING_NO_LEAVES stays empty there), so this steps down through a tree's crown and
     * trunk and the air between them (which the CME's stops at, and so stands on the crown's underside).
     */
    static double ground(ClientLevel level, double x, double z) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        if (!level.hasChunk(bx >> 4, bz >> 4)) {
            return Double.NaN;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
        if (y <= level.getMinBuildHeight()) {
            return Double.NaN;
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(bx, y - 1, bz);
        for (int i = 0; i < 40 && at.getY() > level.getMinBuildHeight(); i++) {
            BlockState state = level.getBlockState(at);
            if (!state.isAir() && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)
                && !(state.canBeReplaced() && state.getFluidState().isEmpty())) {
                break;
            }
            at.move(0, -1, 0);
        }
        return at.getY() + 1;
    }
}
