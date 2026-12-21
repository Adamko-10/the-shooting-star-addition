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

    /** How many spots the first pass tries, and the second (which grows less choosy over its last {@link #EASING} tries). */
    private static final int TRIES = 1600;
    private static final int MORE_TRIES = 3200;
    private static final int EASING = 2400;

    /**
     * Picks {@link RocheParams#SMALL} small craters round {@code target}: radius 11 to 40 (most 11 to 17, a third up
     * to 29, a few heavy ones 28 to 40; 2026-12-01, his words: "the explosions should also be larger"), 95 to 455 blocks
     * out (times the power), never within 30 blocks of the caster ({@code spared}), never overlapping each other
     * or the main crater; {@code spot} says what a spot is (0: no good, 1: dry land, 2: water: the piece comes down in it,
     * stored with its radius negative; it is given x, z and how far round it the land has to be loaded) and {@code ground}
     * gives its height (the water's surface there).
     *
     * <p>2026-12-22 (Roche's polish, P3): those distances grow with the power and loaded land does not, so a player at render
     * distance 12 got about half of the pieces, and none above power 2. What the first pass can't place, a second one puts
     * anywhere from 25 blocks off the mark to the edge of the land ({@code edge} blocks out), no bigger than at power 1 and
     * closer together. The ones that come down where the main crater will be cut nothing ({@link RochePlan#digs}).
     */
    public static int[] pickCraters(Vec3 target, Vec3 spared, long seed, RocheParams params, double edge, java.util.function.ToIntFunction<int[]> spot,
                                    java.util.function.ToIntBiFunction<Integer, Integer> ground) {
        RandomSource random = RandomSource.create(seed ^ 0x52_6F_63_68_65L);
        double p = params.power();
        double mainReach = params.mainRadius() * 1.45;
        List<double[]> picked = new ArrayList<>();
        List<Integer> out = new ArrayList<>();
        for (int tries = 0; tries < TRIES && picked.size() < RocheParams.SMALL; tries++) {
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
            int kindOfSpot = clear ? spot.applyAsInt(new int[] {bx, bz, 0}) : 0;
            if (kindOfSpot == 0) {
                continue;
            }
            picked.add(new double[] {x, z, r});
            add(out, target, bx, bz, ground.applyAsInt(bx, bz), r, kindOfSpot == 2);
        }
        // the second pass; the film's rain shot looks at the mark from the caster's side (RocheStoryboard, take 10): none on its lens
        double small = Math.min(1.0, p);
        double main = params.mainRadius();
        Vec3 back = new Vec3(spared.x - target.x, 0.0, spared.z - target.z);
        back = back.lengthSqr() < 1.0 ? Vec3.ZERO : back.normalize();
        double lensX = target.x + back.x * Math.max(95.0, main * 1.9) - back.z * 18.0;
        double lensZ = target.z + back.z * Math.max(95.0, main * 1.9) + back.x * 18.0;
        for (int tries = 0; tries < MORE_TRIES && picked.size() < RocheParams.SMALL; tries++) {
            // little land is loaded at a short render distance: toward the end smaller pieces, closer together, so that all find a place
            double ease = Mth.clamp((tries - (MORE_TRIES - EASING)) / (double) EASING, 0.0, 1.0);
            float kind = random.nextFloat();
            double r = (kind < 0.14 * (1.0 - ease) ? 28.0 + 12.0 * random.nextDouble()
                : 11.0 + 6.0 * random.nextDouble() + (kind < 0.45 * (1.0 - ease) ? 12.0 * random.nextDouble() : 0.0)) * small * (1.0 - 0.45 * ease);
            double d = 25.0 + Math.max(0.0, edge - 25.0) * Math.sqrt(random.nextDouble());
            double a = random.nextDouble() * Math.PI * 2.0;
            double x = target.x + Math.cos(a) * d;
            double z = target.z + Math.sin(a) * d;
            double keep = 30.0 + r * 1.45;
            if (Math.hypot(x - spared.x, z - spared.z) < keep || Math.hypot(x - lensX, z - lensZ) < keep) {
                continue;
            }
            // one that digs stays out of the main bowl (cut into it, it would leave a notch in its wall)
            if (d >= mainReach - 2.0 && d < (main + r) * 1.1) {
                continue;
            }
            double spacing = 1.0 - 0.5 * ease;
            boolean clear = true;
            for (double[] o : picked) {
                if (Math.hypot(o[0] - x, o[1] - z) < (o[2] + r + 6.0) * spacing) {
                    clear = false;
                    break;
                }
            }
            int bx = Mth.floor(x);
            int bz = Mth.floor(z);
            int kindOfSpot = clear ? spot.applyAsInt(new int[] {bx, bz, Mth.ceil(r * 1.12)}) : 0;
            if (kindOfSpot == 0) {
                continue;
            }
            picked.add(new double[] {x, z, r});
            add(out, target, bx, bz, ground.applyAsInt(bx, bz), r, kindOfSpot == 2);
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /** One small crater's four ints ({@link RocheParams#craters}). */
    private static void add(List<Integer> out, Vec3 target, int x, int z, int y, double r, boolean water) {
        out.add(x - Mth.floor(target.x));
        out.add(y);
        out.add(z - Mth.floor(target.z));
        out.add((int) Math.round(r * 10.0) * (water ? -1 : 1));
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

    /**
     * How high the rim is raised at this column: its height at the edge, nothing past 1.45 radii. Higher and lower in long swells
     * (2026-12-22: each column drew its own height, and the rim read as loose cubes).
     */
    public double rimHeight(RochePlan.Impact c, double x, double z) {
        double edge = c.radius() * this.edge(c, x, z);
        double r = this.plan.horizontal(c, x, z);
        if (r < edge || r > edge * 1.45) {
            return 0.0;
        }
        double k = 1.0 - (r - edge) / (edge * 0.45);
        return c.rim() * k * k * (0.6 + 0.8 * this.field(x, z, Math.max(5.0, c.radius() * 0.22), 201));
    }

    // ---- Smooth fields, for veins, patches and drifts. ----------------------------------------------------------

    /** A smooth random field over the land, 0 to 1, with features about {@code size} blocks across (the Proxima CME's, ProximaCmePlan). */
    public double field(double x, double z, double size, int kind) {
        double fx = x / size;
        double fz = z / size;
        int ix = Mth.floor(fx);
        int iz = Mth.floor(fz);
        double kx = smooth(fx - ix);
        double kz = smooth(fz - iz);
        return Mth.lerp(kz, Mth.lerp(kx, this.plan.noise(ix, kind, iz), this.plan.noise(ix + 1, kind, iz)),
            Mth.lerp(kx, this.plan.noise(ix, kind, iz + 1), this.plan.noise(ix + 1, kind, iz + 1)));
    }

    /** Whether a long winding crack, about {@code wide} blocks across, runs through this column: where a field crosses its middle. */
    public boolean crack(double x, double z, double size, double wide, int kind) {
        return Math.abs(this.field(x, z, size, kind) - 0.5) < 0.5 * wide / size;
    }

    /** A field that only changes round a crater (about {@code around} features in the circle): what was thrown outward from its middle. */
    public double outward(RochePlan.Impact c, double x, double z, double around, int kind) {
        double r = Math.max(0.01, this.plan.horizontal(c, x, z));
        double size = Math.PI * 2.0 / around;
        return this.field((x - c.x()) / r + 40.0 * c.index(), (z - c.z()) / r, size, kind);
    }

    public static double smooth(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    // ---- The frost. ----------------------------------------------------------------------------------------------

    /** How far frost has spread from the mark by tick {@code t} (frost round each crater comes with its landing). */
    public double frostReach(double t) {
        double f = this.plan.params.frostRadius();
        if (t < RochePlan.FROST[0]) {
            return 0.0;
        }
        return t < RochePlan.FROST[1] ? f * 0.5 : t < RochePlan.FROST[2] ? f * 0.75 : f;
    }
}
