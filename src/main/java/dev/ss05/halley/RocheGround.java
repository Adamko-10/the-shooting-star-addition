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
        // the film's rain shot looks at the mark from the caster's side (RocheStoryboard, rainStand): no piece of either pass on its lens
        double main = params.mainRadius();
        Vec3 back = new Vec3(spared.x - target.x, 0.0, spared.z - target.z);
        back = back.lengthSqr() < 1.0 ? Vec3.ZERO : back.normalize();
        double lensX = target.x + back.x * Math.max(95.0, main * 1.9) - back.z * 18.0;
        double lensZ = target.z + back.z * Math.max(95.0, main * 1.9) + back.x * 18.0;
        for (int tries = 0; tries < TRIES && picked.size() < RocheParams.SMALL; tries++) {
            float kind = random.nextFloat();
            double r = (kind < 0.14F ? 28.0 + 12.0 * random.nextDouble()
                : 11.0 + 6.0 * random.nextDouble() + (kind < 0.45F ? 12.0 * random.nextDouble() : 0.0)) * p;
            double d = (95.0 + 360.0 * random.nextDouble()) * p;
            double a = random.nextDouble() * Math.PI * 2.0;
            double x = target.x + Math.cos(a) * d;
            double z = target.z + Math.sin(a) * d;
            if (Math.hypot(x - spared.x, z - spared.z) < 30.0 * Math.max(1.0, p) + r * 1.45 || d < mainReach + r * 1.45 + 4.0
                || Math.hypot(x - lensX, z - lensZ) < 30.0 + r * 1.45) {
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
        // the second pass
        double small = Math.min(1.0, p);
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

    /** A big crater's bowl: terraces down its wall and a low peak in its middle, as real ones have (the main one and the heavy ones). */
    public boolean stepped(RochePlan.Impact c) {
        return c.main() || this.plan.heavy(c);
    }

    /** What a piece was made of: ice with rock in it, dark rock with ice in its cracks, or old dirty snow. */
    public static final int ICE = 0;
    public static final int ROCK = 1;
    public static final int SNOW = 2;

    /** Which of the three this piece was, by its index (the main one is of ice). */
    public int sort(RochePlan.Impact c) {
        float n = c.main() ? 0.0F : this.plan.noise(c.index(), 83, 1);
        return n < 0.5F ? ICE : n < 0.78F ? ROCK : SNOW;
    }

    /**
     * How deep the bowl is under the ground at this column: the crater's depth in the middle (less its peak), 0 at its edge. Its floor is
     * uneven by up to a block, in swells, or its blocks lie in even rings like an amphitheatre's (2026-12-22).
     */
    public double bowlDepth(RochePlan.Impact c, double x, double z) {
        double k = this.plan.horizontal(c, x, z) / (c.radius() * this.edge(c, x, z));
        if (k >= 1.0) {
            return 0.0;
        }
        double depth = c.depth() * (1.0 - k * k);
        if (this.stepped(c)) {
            // down the wall in slumped terraces: almost half of each flat, then steep to the next (the uppermost third is one slope)
            double s = Mth.clamp((1.0 - k * k) * 3.0 + (this.field(x, z, c.radius() * 0.35, 233) - 0.5) * 0.8 * Math.min(1.0, (1.0 - k) * 5.0), 0.0, 3.0);
            double step = Math.floor(Math.min(s, 2.999));
            double in = s - step;
            depth = c.depth() / 3.0 * (step < 1.0 ? s : step + smooth((in - 0.4) / 0.6));
            depth -= c.depth() * 0.24 * smooth(1.0 - k / 0.22);
        }
        depth += (this.field(x, z, Math.max(6.0, c.radius() * 0.13), 231) - 0.5) * 2.0 * smooth((1.0 - k) / 0.3) * Math.min(1.0, c.depth() / 4.0);
        // never so shallow near the edge that no block is cut there
        return Math.max(depth, Math.min(Math.min(1.0, c.depth()), (1.0 - k) * 40.0));
    }

    /** Rays reach this many radii out from a crater's middle at most. */
    public static final double RAYS = 2.6;

    /**
     * The rays of ice and snow thrown out over the land round a heavy crater and the main one: 0 between them, and on one from 1 at the
     * crater's edge down to 0 at its tip. Each has its own length and narrows outward.
     */
    public double ray(RochePlan.Impact c, double x, double z) {
        double r = this.plan.horizontal(c, x, z);
        if (r < c.radius() || r > c.radius() * RAYS || !this.stepped(c)) {
            return 0.0;
        }
        int rays = c.main() ? 17 : 9;
        double turn = (Math.atan2(z - c.z(), x - c.x()) / (Math.PI * 2.0) + 0.5) * rays;
        int i = Math.min(rays - 1, (int) turn);
        double out = (r - c.radius()) / (c.radius() * (0.55 + (RAYS - 1.55) * this.plan.noise(c.index(), i, 241)));
        if (out >= 1.0) {
            return 0.0;
        }
        double off = (turn - i - 0.2 - 0.6 * this.plan.noise(c.index(), i, 243)) / rays * Math.PI * 2.0 * r;
        return Math.abs(off) > 0.8 + (c.main() ? 3.4 : 2.2) * (1.0 - out) ? 0.0 : 1.0 - out;
    }

    /**
     * How high the rim is raised at this column: its height at the edge, nothing past 1.45 radii. Higher and lower in long swells
     * (2026-12-22: each column drew its own height, and the rim read as loose cubes).
     */
    public double rimHeight(RochePlan.Impact c, double x, double z) {
        double edge = c.radius() * this.edge(c, x, z);
        double r = this.plan.horizontal(c, x, z);
        // (the bowl's outermost blocks can be too shallow to be cut: the rim takes them, or a ring of grass was left between the two)
        if (r > edge * 1.45 || r < edge && (r < edge * 0.9 || this.bowlDepth(c, x, z) >= 0.5)) {
            return 0.0;
        }
        double k = Math.min(1.0, 1.0 - (r - edge) / (edge * 0.45));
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

    /** When the frost from the mark stands still, at its full radius. */
    public static final int FROST_STILL = 1100;
    /** How much of its radius the frost has run at each of {@link RochePlan#FROST}'s jolts, and at the end. */
    private static final double[] FROST_SHARE = {0.0, 0.5, 0.75, 1.0};

    /**
     * How far out the frost's front is from the mark at tick {@code t} (frost round each crater comes with its landing): it leaps at each
     * of the three jolts and slows until the next (2026-12-22: it stood at a half, three quarters and all of its radius, and the snow
     * popped in by chunks). The land turns white right behind it (world/RocheLand), and the clients draw it at this same radius.
     */
    public double frostReach(double t) {
        double f = this.plan.params.frostRadius();
        if (t >= FROST_STILL) {
            return f;
        }
        for (int i = RochePlan.FROST.length - 1; i >= 0; i--) {
            int from = RochePlan.FROST[i];
            if (t >= from) {
                double to = i + 1 < RochePlan.FROST.length ? RochePlan.FROST[i + 1] : FROST_STILL;
                double left = 1.0 - (t - from) / (to - from);
                return f * Mth.lerp(1.0 - left * left * Math.sqrt(left), FROST_SHARE[i], FROST_SHARE[i + 1]);
            }
        }
        return 0.0;
    }
}
