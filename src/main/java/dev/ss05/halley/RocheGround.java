package dev.ss05.halley;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * What SA-03A Roche does to the ground, as numbers: where the small craters go ({@link #pickCraters}, once, on the server as it
 * is cast), the shape of a crater's bowl and rim, and how far the frost has spread. {@link RochePlan} says when each piece
 * lands and how big it is; {@link RochePlan#ground} is its strike's.
 */
public final class RocheGround {
    private final RochePlan plan;
    /** A crater's edge wanders in and out round the circle (its rough edge). */
    private final float wobbleA;
    private final float wobbleB;

    /** From the plan's own constructor, once it knows its landings. */
    RocheGround(RochePlan plan) {
        this.plan = plan;
        this.wobbleA = (float) ((plan.seed & 0xFFFF) / 65535.0 * Math.PI * 2.0);
        this.wobbleB = (float) ((plan.seed >>> 40 & 0xFFFF) / 65535.0 * Math.PI * 2.0);
    }

    // ---- The small craters' places (the server picks them when it is cast). ------------------------------------

    /**
     * Picks up to {@link RocheParams#SMALL} small craters round {@code target}: radius 11 to 40 (most 11 to 17, a third up
     * to 29, a few heavy ones 28 to 40; 2026-12-01, his words: "the explosions should also be larger"), 95 to 455 blocks
     * out (times the power), never within 30 blocks of the caster ({@code spared}), never overlapping each other
     * or the main crater; {@code spot} says what a spot is (0: no good, 1: dry land, 2: water: the piece comes down in it,
     * stored with its radius negative) and {@code ground} gives its height (the water's surface there).
     */
    public static int[] pickCraters(Vec3 target, Vec3 spared, long seed, RocheParams params, java.util.function.ToIntFunction<int[]> spot,
                                    java.util.function.ToIntBiFunction<Integer, Integer> ground) {
        RandomSource random = RandomSource.create(seed ^ 0x52_6F_63_68_65L);
        double p = params.power();
        double mainReach = params.mainRadius() * 1.45;
        List<double[]> picked = new ArrayList<>();
        List<Integer> out = new ArrayList<>();
        for (int tries = 0; tries < 1600 && picked.size() < RocheParams.SMALL; tries++) {
            float kind = random.nextFloat();
            double r = (kind < 0.14F ? 28.0 + 12.0 * random.nextDouble()
                : 11.0 + 6.0 * random.nextDouble() + (kind < 0.45F ? 12.0 * random.nextDouble() : 0.0)) * p;
            double d = (95.0 + 360.0 * random.nextDouble()) * p;
            double a = random.nextDouble() * Math.PI * 2.0;
            double x = target.x + Math.cos(a) * d;
            double z = target.z + Math.sin(a) * d;
            if (Math.hypot(x - spared.x, z - spared.z) < 30.0 * Math.max(1.0, p) + r * 1.45 || d < mainReach + r * 1.45 + 4.0) {
                continue;
            }
            boolean clear = true;
            for (double[] o : picked) {
                if (Math.hypot(o[0] - x, o[1] - z) < (o[2] + r) * 1.45 + 6.0) {
                    clear = false;
                    break;
                }
            }
            int bx = Mth.floor(x);
            int bz = Mth.floor(z);
            int kindOfSpot = clear ? spot.applyAsInt(new int[] {bx, bz}) : 0;
            if (kindOfSpot == 0) {
                continue;
            }
            picked.add(new double[] {x, z, r});
            out.add(bx - Mth.floor(target.x));
            out.add(ground.applyAsInt(bx, bz));
            out.add(bz - Mth.floor(target.z));
            out.add((int) Math.round(r * 10.0) * (kindOfSpot == 2 ? -1 : 1));
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    // ---- The craters' shapes. -----------------------------------------------------------------------------------

    /** A crater's rough edge: this column's radius is the crater's times this (about ±1.6 blocks on the main one). */
    public double edge(RochePlan.Impact c, double x, double z) {
        double a = Math.atan2(z - c.z(), x - c.x()) + c.index() * 1.7;
        double rough = Math.min(0.08, 1.6 / Math.max(4.0, c.radius()));
        return 1.0 + rough * (0.6 * Math.sin(3.0 * a + this.wobbleA) + 0.4 * Math.sin(7.0 * a + this.wobbleB));
    }

    /** How deep the bowl is under the ground at this column: the crater's depth in the middle, 0 at its edge. */
    public double bowlDepth(RochePlan.Impact c, double x, double z) {
        double k = this.plan.horizontal(c, x, z) / (c.radius() * this.edge(c, x, z));
        return k >= 1.0 ? 0.0 : c.depth() * (1.0 - k * k);
    }

    /** How high the rim is raised at this column: its height at the edge, nothing past 1.45 radii. */
    public double rimHeight(RochePlan.Impact c, double x, double z) {
        double edge = c.radius() * this.edge(c, x, z);
        double r = this.plan.horizontal(c, x, z);
        if (r < edge || r > edge * 1.45) {
            return 0.0;
        }
        double k = 1.0 - (r - edge) / (edge * 0.45);
        return c.rim() * k * k * (0.75 + 0.5 * this.plan.noise(Mth.floor(x), 7, Mth.floor(z)));
    }

    /** How far frost has spread from the mark by tick {@code t} (frost round each crater comes with its landing). */
    public double frostReach(double t) {
        double f = this.plan.params.frostRadius();
        if (t < RochePlan.FROST[0]) {
            return 0.0;
        }
        return t < RochePlan.FROST[1] ? f * 0.5 : t < RochePlan.FROST[2] ? f * 0.75 : f;
    }
}
