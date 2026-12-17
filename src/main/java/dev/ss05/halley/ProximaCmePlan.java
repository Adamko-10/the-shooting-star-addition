package dev.ss05.halley;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> SA-04B Proxima CME, tick by tick and place by place (2026-12-17, task C3; the previz Adam approved as shown:
 * {@code RETURN/previz/C2}, whose {@code story.js} holds the same numbers in seconds x 20). Ticks at speed 1. The server's world,
 * what every player sees and the caster's film all read this one plan, so none of them can drift from the others. The film is 90 s;
 * everyone else sees a red star kindle by day, pulse, go out and blaze, then the gate, the flash, the pillar, the impact and the wave.
 */
public final class ProximaCmePlan {
    /** The remote's button (as for the other skills). */
    public static final int PRESS = 7;
    // ---- the film's shots (space ones: only the film shows them) ---------------------------------------------------------
    public static final int LEAVE = 60;
    /** Within the pull up: the white punch through the clouds, and Earth from orbit. */
    public static final int ORBIT_VIEW = 87;
    public static final int TRANSIT = 120;
    public static final int STAR = 190;
    /** The same shot: from skimming the surface to climbing away from it. */
    public static final int CLIMB = 260;
    public static final int INSIDE = 330;
    public static final int IRIS_SHOT = 460;
    public static final int IRIS = 468;
    public static final int GATHER = 512;
    /** The long charge: Proxima's power drawn into the lens, full at {@link #FULL}, then overcharged. */
    public static final int CHARGE = 580;
    public static final int FULL = 720;
    /** Adam, 2026-11-27: "a little implosion effect with a shockwave when proxima is about to fire". */
    public static final int IMPLOSION = 780;
    /** All of it in one white point... */
    public static final int POINT = 812;
    /** ...and it bounces: the shock wave, the star back, blazing from {@link #FIRE} on. */
    public static final int BOUNCE = 820;
    public static final int FIRE = 840;
    /** The film rides beside the bolt. */
    public static final int RIDE = 874;
    public static final int RELAY_SHOT = 920;
    public static final int RELAY_HIT = 936;
    /** The gate over the land (and the film's, near Earth) starts to unfold. */
    public static final int GATE = 1000;
    /** The gate catches the bolt, and holds it, heating. */
    public static final int CATCH = 1060;
    /** The first shock wave: the gate vents into space, a ring of light across everyone's sky. */
    public static final int SHOCK = 1170;
    public static final int GATE_FIRES = 1190;
    // ---- the world -------------------------------------------------------------------------------------------------------
    /** The flash: the sky burns crimson, what stands in the open burns. */
    public static final int FLASH = 1210;
    /** The pillar of plasma comes down from the gate... */
    public static final int PILLAR = 1280;
    /** ...near-silence, the colour drained... */
    public static final int HUSH = 1408;
    /** ...and it lands: the bowl. */
    public static final int IMPACT = 1420;
    /** The wall of fire leaves the bowl's rim this long after the impact, and takes this long to the scorch's edge. */
    public static final int WAVE_DELAY = 12;
    public static final int WAVE_TICKS = 248;
    /** The film: the impact seen from orbit, the wave, afterwards, the end. */
    public static final int ORBIT = 1470;
    public static final int WAVE_SHOT = 1550;
    public static final int AFTER = 1680;
    public static final int FILM_END = 1800;
    /** The running effect's end: what stays in the sky after it is {@link Sky}'s. */
    public static final int DURATION = 1860;

    /** The air's shock runs ahead of the fire, in blocks a tick (330 a second). Only seen, heard and felt. */
    public static final double AIR_SPEED = 16.5;
    /** The rim the blast throws up round the bowl. */
    public static final double RIM = 3.0;
    /** The gate at power 1: this high over the mark, this far back toward the caster, its inner ring this big. */
    private static final double GATE_UP = 520.0;
    private static final double GATE_BACK = 260.0;
    private static final double GATE_RADIUS = 96.0;

    public final Vec3 target;
    public final long seed;
    public final ProximaCmeParams params;
    /** From the caster to the mark, level, and the way to the right of it. */
    public final Vec3 forward;
    public final Vec3 right;
    private final float wobbleA;
    private final float wobbleB;

    public ProximaCmePlan(Vec3 target, long seed, ProximaCmeParams params) {
        this.target = target;
        this.seed = seed;
        this.params = params;
        double yaw = Math.toRadians(params.bearing10() / 10.0);
        this.forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        this.right = new Vec3(-this.forward.z, 0.0, this.forward.x);
        this.wobbleA = (float) ((seed & 0xFFFF) / 65535.0 * Math.PI * 2.0);
        this.wobbleB = (float) ((seed >>> 16 & 0xFFFF) / 65535.0 * Math.PI * 2.0);
    }

    // ---- The land. -------------------------------------------------------------------------------------------------------

    public double horizontal(double x, double z) {
        return Math.hypot(x - this.target.x, z - this.target.z);
    }

    /** The bowl's, the char's and the scorch's edges wander in and out: this column's are the radii times this. */
    public double edge(double x, double z) {
        double a = Math.atan2(z - this.target.z, x - this.target.x);
        return 1.0 + 0.045 * Math.sin(3.0 * a + this.wobbleA) + 0.03 * Math.sin(7.0 * a + this.wobbleB);
    }

    /** How deep the bowl is {@code r} blocks from the mark (r already divided by {@link #edge}): wide and flat, steep at its wall. */
    public double bowlDepth(double r) {
        double k = r / this.params.bowlRadius();
        return k >= 1.0 ? 0.0 : this.params.depth() * (1.0 - k * k * k);
    }

    /** How high the rim stands {@code r} blocks from the mark (r divided by {@link #edge}): highest at the bowl's edge, gone 16 % further out. */
    public double rimHeight(double r) {
        double k = (r / this.params.bowlRadius() - 1.0) / 0.16;
        return k < 0.0 || k >= 1.0 ? 0.0 : RIM * Math.min(1.5, Math.sqrt(this.params.power())) * (1.0 - smooth(k));
    }

    /** How far out the wall of fire is at {@code t}: at the bowl's rim, then fast, slowing as it nears the scorch's edge (0 before it). */
    public double waveRadius(double t) {
        double since = t - IMPACT - WAVE_DELAY;
        if (since < 0.0) {
            return 0.0;
        }
        double k = Math.min(1.0, since / WAVE_TICKS);
        return this.params.bowlRadius() + (this.params.scorchRadius() - this.params.bowlRadius()) * (1.0 - Math.pow(1.0 - k, 1.5));
    }

    /** How far out the air's shock is at {@code t} (0 before the impact). */
    public double airRadius(double t) {
        return Math.max(0.0, t - IMPACT) * AIR_SPEED;
    }

    /** The clouds stand open this far round the mark: the pillar shoves them aside as it comes through, the impact throws them back. */
    public double cloudsOpen(double t) {
        double through = PILLAR + (IMPACT - PILLAR) * 0.62;
        return t < IMPACT ? this.cloudsWide() * 0.431 * smooth((t - through + 22.0) / 46.0) : Sky.clouds(t - IMPACT, this.cloudsWide());
    }

    /** The hole in the clouds at its widest: 580 blocks round the mark at power 1 (250 as the pillar comes through). */
    public double cloudsWide() {
        return 580.0 * Mth.clamp(Math.sqrt(this.params.power()), 0.4, 2.0);
    }

    /** A steady random number in [0, 1) for a block (materials, ragged edges). */
    public float noise(int x, int y, int z) {
        long h = Mth.getSeed(x, y, z) ^ this.seed;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 40) / (float) (1L << 24);
    }

    /** A smooth random field over the land, 0 to 1, with features about {@code size} blocks across (veins, patches). */
    public double field(double x, double z, double size, int kind) {
        double fx = x / size;
        double fz = z / size;
        int ix = Mth.floor(fx);
        int iz = Mth.floor(fz);
        double kx = smooth(fx - ix);
        double kz = smooth(fz - iz);
        return Mth.lerp(kz, Mth.lerp(kx, this.noise(ix, kind, iz), this.noise(ix + 1, kind, iz)),
            Mth.lerp(kx, this.noise(ix, kind, iz + 1), this.noise(ix + 1, kind, iz + 1)));
    }

    // ---- The gate and the pillar. ------------------------------------------------------------------------------------------

    /** A strong cast's gate is bigger and higher, a weak one's smaller, but never as much as its crater. */
    public double gateScale() {
        return Mth.clamp(Math.sqrt(this.params.power()), 0.6, 1.8);
    }

    public double gateRadius() {
        return GATE_RADIUS * this.gateScale();
    }

    /** Where the gate hangs over the land. */
    public Vec3 gatePosition() {
        double k = this.gateScale();
        return this.target.add(this.forward.scale(-GATE_BACK * k)).add(0.0, GATE_UP * k, 0.0);
    }

    /** The way the pillar comes down, from the gate to the mark. */
    public Vec3 pillarDirection() {
        return this.target.subtract(this.gatePosition()).normalize();
    }

    public double pillarLength() {
        return this.target.distanceTo(this.gatePosition());
    }

    /** How far down the pillar has come at {@code t}, 0 (the gate) to 1 (the mark, at the impact). */
    public double pillarFill(double t) {
        return Math.pow(ramp(t, PILLAR, IMPACT), 1.35);
    }

    /** How strongly the pillar shows: from the moment it starts until a few seconds after it landed. */
    public double pillarShown(double t) {
        return t <= PILLAR ? 0.0 : 1.0 - smooth((t - IMPACT - 10.0) / 58.0);
    }

    /** How far the gate has unfolded, 0 to 1. */
    public static double gateOpen(double t) {
        return smooth((t - GATE - 8.0) / 44.0);
    }

    /** The gate's hold on the bolt, 0 as it catches it, 1 as it vents. */
    public static double gateHold(double t) {
        return ramp(t, CATCH, SHOCK);
    }

    /** How hard the gate rattles, 0 to 1. */
    public static double gateShake(double t) {
        return t < GATE_FIRES ? gateHold(t) : 0.0;
    }

    /** How hot the gate's panels are, 0 (dark) to 1 (white-hot); after the impact they cool over {@link Sky#GATE_COOLS}. */
    public static double gateHeat(double t) {
        return Math.pow(gateHold(t), 1.3) * (t < IMPACT ? 1.0 : Sky.gateHeat(t - IMPACT));
    }

    // ---- Proxima in everyone's sky, and the lens far away. ------------------------------------------------------------------

    /** The way to Proxima Centauri from the land: high, a little behind the caster and to their right. It does not turn with the sky. */
    public Vec3 starDirection() {
        return this.forward.scale(-0.25).add(this.right.scale(0.45)).add(0.0, 0.82, 0.0).normalize();
    }

    /** The lens's charge, 0 to 1 ({@link #FULL}). */
    public static double charge(double t) {
        return ramp(t, CHARGE + 10, FULL);
    }

    /** The overcharge, 0 to 1, just before the implosion. */
    public static double over(double t) {
        return ramp(t, FULL, IMPLOSION - 4);
    }

    /** The implosion: 0 nothing, 1 everything in one point; it lets go at {@link #BOUNCE}, within a third of a second. */
    public static double cave(double t) {
        if (t < IMPLOSION) {
            return 0.0;
        }
        if (t < POINT) {
            return Math.pow(ramp(t, IMPLOSION, POINT), 2.2);
        }
        if (t < BOUNCE) {
            return 1.0;
        }
        double k = ramp(t, BOUNCE, BOUNCE + 6);
        return Math.pow(1.0 - k, 3.0);
    }

    /**
     * How bright Proxima is in the real sky: it kindles from tick 140, pulses through the charge, goes out in the implosion, then
     * blazes (about 1) from {@link #FIRE}, and after the impact settles to the bright red star {@link Sky} keeps for a game day.
     */
    public static double starBright(double t) {
        if (t < FIRE) {
            double pulse = 0.8 + 0.2 * Math.sin(t * 0.35);
            return (0.25 * smooth((t - 140.0) / 160.0) + 0.45 * smooth(charge(t)) * pulse + 0.3 * smooth(over(t))) * (1.0 - 0.97 * cave(t));
        }
        return t < IMPACT ? 1.0 + 0.9 * Math.exp(-(t - FIRE) / 12.0) : Sky.star(t - IMPACT);
    }

    /**
     * What a CME leaves in a world's sky after its strike, by world ticks since its impact (the world keeps when and where:
     * {@code world/ProximaCmeSky}). Adam's yes to the previz: the gate cools for about five minutes, Proxima stays the brightest star
     * for a game day, auroras three nights, a magnetic storm for five minutes and the radio out for one within the scorch.
     */
    public static final class Sky {
        /** How bright the star stays (a blaze is 1). */
        public static final double STAR = 0.34;
        public static final int STAR_LASTS = 24000;
        public static final int GATE_COOLS = 6000;
        public static final int AURORA_LASTS = 72000;
        public static final int STORM_LASTS = 6000;
        public static final int RADIO_LASTS = 1200;
        /** The clouds' hole closes over with the same day, in its last part. */
        public static final int CLOUDS_LAST = 24000;
        public static final int CLOUDS_CLOSE = 4000;

        private Sky() {
        }

        /** From the blaze down to {@link #STAR} within a minute, then steady, fading out in the last two minutes of its day. */
        public static double star(double since) {
            return since < 0.0 ? 0.0 : (STAR + (1.0 - STAR) * (1.0 - smooth((since - 120.0) / 900.0)))
                * (1.0 - smooth((since - STAR_LASTS + 2400.0) / 2400.0));
        }

        /** White-hot at the impact, orange within half a minute, dull red for most of it, then dark. */
        public static double gateHeat(double since) {
            return (0.25 + 0.75 * Math.exp(-since / 420.0)) * (1.0 - smooth((since - GATE_COOLS + 1800.0) / 1700.0));
        }

        /** The gate itself folds up and is gone at the end of its cooling. */
        public static double gate(double since) {
            return 1.0 - smooth((since - GATE_COOLS + 200.0) / 200.0);
        }

        public static double aurora(double since) {
            return smooth((since - 180.0) / 400.0) * (1.0 - smooth((since - AURORA_LASTS + 6000.0) / 6000.0));
        }

        public static double storm(double since) {
            return since < 0.0 || since >= STORM_LASTS ? 0.0 : 1.0 - 0.6 * since / STORM_LASTS;
        }

        /** The hole in the clouds {@code since} the impact, {@code wide} blocks round the mark at its widest. */
        public static double clouds(double since, double wide) {
            return since < 0.0 || since >= CLOUDS_LAST ? 0.0 : wide * (1.0 - 0.569 * Math.exp(-since / 32.0))
                * (1.0 - smooth((since - CLOUDS_LAST + CLOUDS_CLOSE) / CLOUDS_CLOSE));
        }
    }

    // ---- Small sums. --------------------------------------------------------------------------------------------------------

    public static double ramp(double t, double from, double to) {
        return Mth.clamp((t - from) / (to - from), 0.0, 1.0);
    }

    public static double smooth(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    /** 1 at {@code at}, dying away with this many ticks; 0 before it. */
    public static double pulse(double t, double at, double decay) {
        return t < at ? 0.0 : Math.exp(-(t - at) / decay);
    }
}
