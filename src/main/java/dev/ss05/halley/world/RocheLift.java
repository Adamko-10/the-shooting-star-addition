package dev.ss05.halley.world;

import java.util.List;
import net.minecraft.world.phys.AABB;

/**
 * How far up someone has to go so that new land comes under them and not round them ({@link RocheFooting}). Only boxes and numbers, so
 * that it can be checked outside the game.
 */
final class RocheLift {
    /** Touching is not being inside. */
    private static final double SKIN = 1.0E-4;

    /** The solid boxes near {@code box}: of the new land as it will be ({@code fresh}), or of everything else that stays. */
    interface Land {
        List<AABB> solids(AABB box, boolean fresh);
    }

    private RocheLift() {
    }

    /**
     * How far up {@code boxes} (someone, with what they ride and who rides with them) must go together to be out of the new land: 0 when
     * they are, {@link Double#NaN} when something that stays is in the way (a ceiling) or it would be more than {@code most} blocks.
     */
    static double rise(List<AABB> boxes, Land land, double most) {
        double up = 0.0;
        while (true) {
            double next = up;
            for (AABB box : boxes) {
                AABB at = box.move(0.0, up, 0.0).deflate(SKIN);
                for (AABB solid : land.solids(at, true)) {
                    if (solid.intersects(at)) {
                        next = Math.max(next, solid.maxY - box.minY);
                    }
                }
            }
            if (next <= up) {
                break;
            }
            if (next > most) {
                return Double.NaN;
            }
            up = next;
        }
        if (up > 0.0) {
            for (AABB box : boxes) {
                AABB now = box.deflate(SKIN);
                AABB way = now.expandTowards(0.0, up, 0.0);
                for (AABB solid : land.solids(way, false)) {
                    // (what they are stuck in already doesn't hold them)
                    if (solid.intersects(way) && !solid.intersects(now)) {
                        return Double.NaN;
                    }
                }
            }
        }
        return up;
    }

    /** The fastest anyone is thrown up, in blocks a tick. */
    static final double FASTEST = 2.4;

    /** How fast someone must leave the ground to come {@code high} blocks up, under the game's gravity and drag. */
    static double speed(double high) {
        double v = 0.42;
        while (v < FASTEST && peak(v) < high) {
            v += 0.04;
        }
        return Math.min(v, FASTEST);
    }

    /** How high that speed carries them. */
    static double peak(double v) {
        double y = 0.0;
        while (v > 0.0) {
            y += v;
            v = (v - 0.08) * 0.98;
        }
        return y;
    }
}
