package dev.ss05.halley;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * JuMBO's weather (2026-12-03, Adam's rework: "the wind to be more realistic like pmweather", tornadoes, earthquakes and
 * fissures, a tide surge, one of its moons flung past), worked out the same way on the server and on every client from
 * the strike's seed and where it was called, so the server's pushes and cuts land where the clients draw them. Ticks are
 * the plan's (at the speed slider), positions absolute.
 */
public final class JumboWeather {
    private JumboWeather() {
    }

    // ---- Gusts. ------------------------------------------------------------------------------------------------------

    /** How fast the gusts roll east, blocks a tick. */
    public static final double GUST_SPEED = 1.6;
    /** The wind's top speed east at full strength, blocks a tick (what the dust and debris are carried at). */
    public static final double TOP_SPEED = 2.2;

    /** The gust at a spot: 0.54 to 1.4 times the wind, in ragged bands about 120 blocks apart rolling east. */
    public static double gust(double t, double x, double z) {
        double s = (x - t * GUST_SPEED) / 120.0 + 0.35 * Math.sin(z / 85.0 + t * 0.004);
        double g = 0.6 * Math.sin(s * Math.PI * 2.0) + 0.4 * Math.sin(s * Math.PI * 4.6 + 1.7 + z / 140.0);
        return 0.97 + 0.43 * g;
    }

    // ---- Tornadoes (his pick). ---------------------------------------------------------------------------------------

    // 2026-12-18 (Fable, round 5; Adam: "make tornados a bit more frequent and a bit larger"): 10, were 7. Tornadoes 0-6
    // keep their places (the same hashes), 7-9 are new; they come in the same window, closer together (see twister()).
    public static final int TWISTERS = 10;

    /** A tornado on the ground: where, how wide at its foot, how strong (0 to 1, building up and dying away), how old. */
    public record Twister(double x, double z, double radius, double strength, double age) {
    }

    /** Tornado {@code i} at plan tick {@code t}, or null while it isn't on the ground. They live in the storm only. */
    public static Twister twister(long seed, Vec3 origin, int i, double t) {
        // 2026-12-04: after the (later) front, living longer with the wind that now lasts on past the freeze
        // 2026-12-18 (Fable, round 5): 28 ticks apart (were 40), so ten fit the window seven had
        double start = JumboPlan.IMPACT + 120 + i * 28 + 40.0 * hash(seed, i, 1);
        double end = Math.min(start + 220.0 + 180.0 * hash(seed, i, 2), JumboPlan.FULL_WIND_END + 60.0);
        double age = t - start;
        if (age < 0.0 || t > end) {
            return null;
        }
        double ang = Math.PI * 2.0 * hash(seed, i, 3);
        // 2026-12-04 round 4 (Adam: "make the radius of jumbo's effect like 2 times larger"): 110 to 510 out (were 55 to 255)
        double dist = 110.0 + 400.0 * Math.sqrt(hash(seed, i, 4));
        // set down a little west of its place: the wind carries it east
        double x = origin.x + Math.cos(ang) * dist - 60.0 + age * (0.45 + 0.25 * hash(seed, i, 5)) + 12.0 * Math.sin(age * 0.021 + i);
        double z = origin.z + Math.sin(ang) * dist + 20.0 * Math.sin(age * 0.013 + i * 2.1);
        double strength = smooth(age / 50.0) * smooth((end - t) / 60.0);
        // 2026-12-18 (Fable, round 5): about 1.3x wider at its foot, 7 to 13 at full (were 5 to 10)
        double radius = (7.0 + 6.0 * hash(seed, i, 6)) * (0.35 + 0.65 * strength);
        return new Twister(x, z, radius, strength, age);
    }

    // ---- Earthquakes and fissures (his pick). -----------------------------------------------------------------------

    /**
     * How many ticks a fissure takes to tear open from its middle to its ends (2026-12-04, Adam: "make the fissures more
     * noticeable and arrive more clearly": 3.5 s, so it is seen running across the land; was 40).
     */
    // 2026-12-04 round 4 (Adam: "make them like 5 times as big and appear 5x more"): 140 ticks (they are twice as long)
    // 2026-12-18 (Fable, round 5): 180 ticks, so the 1.5x longer cracks still run across the land at about the same tip speed
    public static final int FISSURE_OPENS = 180;
    /**
     * How many fissures one JuMBO tears open (2026-12-18, Fable, round 5; Adam: "make the cracks in the ground larger but
     * less frequent": 24, were 60 in round 4, 12 before). Each is about 1.6x wider, 1.5x longer and 1.3x deeper, so the
     * blocks cut stay about as many as round 4's (~3x a crack, 0.4x the cracks).
     */
    public static final int FISSURES = 24;
    /** How many of them open as the sky stops (the rest with the blasts); round 4: 12 of 60, round 5: 5 of 24. */
    public static final int FISSURES_FIRST = 5;
    /** How much land between a crack's edge and where the caster stood stays whole at least, blocks. */
    private static final double CASTER_STANDS = 14.0;

    /** A crack in the land: its ends, half-width at its widest, depth, lava at its bottom or not, the tick it opens. */
    public record Fissure(double x0, double z0, double x1, double z1, double width, double depth, boolean lava, int opens, int index) {
        public double length() {
            return Math.hypot(this.x1 - this.x0, this.z1 - this.z0);
        }

        /** A point along it, {@code k} 0 to 1, zigzagging a little. */
        public Vec3 at(double k) {
            double len = this.length();
            double nx = -(this.z1 - this.z0) / len;
            double nz = (this.x1 - this.x0) / len;
            double jag = 2.2 * Math.sin(k * 9.0 + this.index) + 1.2 * Math.sin(k * 23.0 + this.index * 3.0);
            return new Vec3(this.x0 + (this.x1 - this.x0) * k + nx * jag, 0.0, this.z0 + (this.z1 - this.z0) * k + nz * jag);
        }

        /** Its half-width at {@code k}: tapering to nothing at its ends. */
        public double halfWidth(double k) {
            return this.width * Math.pow(Math.max(0.0, Math.sin(Math.PI * k)), 0.6);
        }

        /** How much of it is open at plan tick {@code t}: 0 to 1, from its middle out. */
        public double open(double t) {
            return Math.max(0.0, Math.min(1.0, (t - this.opens) / FISSURE_OPENS));
        }
    }

    /**
     * The tick the ground splits with the config's {@code jumbo_split_beat} on: the second blast (722), about a second and
     * a half after the pressure wall has hit the caster (2026-12-16, Fable, J2; Adam's pick "B: at tick 722").
     */
    public static final int SPLIT = JumboPlan.JOLTS[1];

    /**
     * The fissures of one JuMBO: the first twelve as the sky stops, the rest with the blasts. With jumbo_split_beat on,
     * none opens before {@link #SPLIT}: the first twelve and the first blast's start from there instead.
     */
    public static List<Fissure> fissures(long seed, Vec3 origin) {
        List<Fissure> out = new ArrayList<>();
        boolean split = JumboConfig.tuning().splitBeat();
        for (int i = 0; i < FISSURES; i++) {
            double ang = Math.PI * 2.0 * hash(seed, i, 11);
            // the first two close enough to the caster to be seen tearing open (2026-12-04), the rest anywhere out to 640
            // (round 4: the reach doubled)
            double dist = i < 2 ? 50.0 + 60.0 * hash(seed, i, 12) : 40.0 + 600.0 * Math.sqrt(hash(seed, i, 12));
            double cx = origin.x + Math.cos(ang) * dist;
            double cz = origin.z + Math.sin(ang) * dist;
            double dir = Math.PI * hash(seed, i, 13);
            // 2026-12-04 round 4 (about five times the size): 130 to 330 long, 4.8 to 10.5 wide each side, 18 to 38 deep
            // (round 3: 60 to 150, 2.2 to 4.8, 14 to 30)
            // 2026-12-18 (Fable, round 5): 195 to 495 long, 7.7 to 16.8 wide each side, 24 to 50 deep (round 4: 130 to 330,
            // 4.8 to 10.5, 18 to 38)
            double half = (195.0 + 300.0 * hash(seed, i, 14)) * 0.5;
            // the first few as the sky stops, the rest with the five blasts, a few ticks apart (round 5: 5 of them 12 ticks
            // apart, were 12 of them 6 apart: the same second and a half)
            int first = FISSURES_FIRST;
            int opens = i < first ? JumboPlan.IMPACT + 4 + i * 12
                : JumboPlan.JOLTS[(i - first) % JumboPlan.JOLTS.length] + 3 + 7 * ((i - first) / JumboPlan.JOLTS.length);
            if (split && i < first) {
                opens += SPLIT - (JumboPlan.IMPACT + 4);
            } else if (split && (i - first) % JumboPlan.JOLTS.length == 0) {
                opens += SPLIT - JumboPlan.JOLTS[0];
            }
            double wide = 7.7 + 9.1 * hash(seed, i, 15);
            // never through the caster: a crack under their feet dropped them 30 blocks deep, and the choice and both its films showed its walls
            double nx = -Math.sin(dir);
            double nz = Math.cos(dir);
            double off = (cx - origin.x) * nx + (cz - origin.z) * nz;
            double along = (origin.x - cx) * Math.cos(dir) + (origin.z - cz) * Math.sin(dir);
            double clear = wide + CASTER_STANDS;
            if (Math.abs(off) < clear && Math.abs(along) < half + CASTER_STANDS) {
                double push = (off < 0.0 ? -clear : clear) - off;
                cx += nx * push;
                cz += nz * push;
            }
            out.add(new Fissure(cx - Math.cos(dir) * half, cz - Math.sin(dir) * half, cx + Math.cos(dir) * half, cz + Math.sin(dir) * half,
                wide, 24.0 + 26.0 * hash(seed, i, 16), hash(seed, i, 17) < 0.45, opens, i));
        }
        return out;
    }

    // ---- One of its moons flung past (his pick). ---------------------------------------------------------------------

    public static final int FLING_FROM = 700;
    /** When the flung moon passes closest. */
    public static final int FLING_CLOSEST = 790;
    public static final int FLING_TO = 870;

    // ---- The sea (2026-12-08 round 5, Adam: "still nothing happening with the water, also make it happen sooner"). ----
    // As the sky stops the sea is thrown off its shores (Earth stops, the water doesn't): it draws back from every shore near
    // a player, the sea bed showing, while the wall of wind is still coming; a crest forms out on the water and races in, the
    // sea comes back over the bared bed and floods the land, held there, then runs back. All before the dust storm's haze (it
    // was at 796, 40 s after the cast, inside the haze, a thin sheet of water hardly seen). Ticks are the plan's.

    /** The sea starts drawing back (the quake as the sky stops). */
    public static final int DRAWBACK = JumboPlan.IMPACT + 6;
    /** How long it takes to draw right back (then the bed lies bare until the crest comes back over it). */
    public static final int DRAWBACK_TICKS = 32;
    /** How far out from the shore the water is drawn back, blocks. */
    public static final int DRAW = 14;
    /** The crest shows far out on the water and races in. */
    public static final int CREST = 610;
    /** How far out the crest starts, blocks from the shore. */
    public static final double CREST_OUT = 48.0;
    /** The crest reaches the shore (33 s after the cast; was 796): the flood runs inland. */
    public static final int SURGE = 664;
    /** How long it takes to run its whole way inland. */
    public static final int SURGE_RUN = 56;
    /** How far inland it runs, blocks from the sea (round 5: 40, was 26). */
    public static final int SURGE_REACH = 40;
    /** Held there until this tick, then running back to the shore by {@link #SURGE_END}. */
    public static final int SURGE_BACK = 820;
    public static final int SURGE_END = 900;

    /** How far the incoming crest is from the shore at plan tick {@code t} (blocks out on the water), or -1 when none. */
    public static double crest(double t) {
        if (t < CREST || t > SURGE) {
            return -1.0;
        }
        double k = (t - CREST) / (double) (SURGE - CREST);
        // faster and faster as it comes in (about 1.4 blocks a tick as it reaches the shore)
        return CREST_OUT * (1.0 - Math.pow(k, 1.6));
    }

    /**
     * Where the sea's edge is at plan tick {@code t}, in blocks from the old shoreline: negative out on the water (drawn
     * back), positive inland (flooding). Water columns {@code d} blocks from the shore are bared while it is at or beyond
     * {@code -d}; land {@code d} blocks inland is under water while it is at or beyond {@code d}.
     */
    public static double seaFront(double t) {
        if (t < DRAWBACK || t >= SURGE_END) {
            return 0.0;
        }
        if (t < SURGE) {
            double back = -DRAW * smooth((t - DRAWBACK) / DRAWBACK_TICKS);
            double c = crest(t);
            // the crest brings the sea back over the bared bed as it comes in
            return c >= 0.0 && c < DRAW ? Math.max(back, -c) : back;
        }
        if (t < SURGE + SURGE_RUN) {
            double k = (t - SURGE) / SURGE_RUN;
            return SURGE_REACH * (1.0 - (1.0 - k) * (1.0 - k));
        }
        if (t < SURGE_BACK) {
            return SURGE_REACH;
        }
        return SURGE_REACH * (1.0 - smooth((t - SURGE_BACK) / (double) (SURGE_END - SURGE_BACK)));
    }

    /** Where the flung moon is in the land's sky (unit vector; null when it isn't), its width in degrees in {@code size[0]}. */
    public static Vec3 flungMoon(double t, double[] size) {
        if (t < FLING_FROM || t > FLING_TO) {
            return null;
        }
        double k = (t - FLING_FROM) / (double) (FLING_TO - FLING_FROM);
        // out from beside JuMBO in the west, over the sky a little south of overhead, down to the eastern horizon
        double sweep = Math.toRadians(-60.0 + 175.0 * (k < 0.5 ? 2.0 * k * k : 1.0 - 2.0 * (1.0 - k) * (1.0 - k)));
        double tilt = Math.toRadians(28.0);
        Vec3 dir = new Vec3(Math.sin(sweep), Math.cos(sweep) * Math.cos(tilt), Math.cos(sweep) * Math.sin(tilt));
        // 2026-12-18 (Fable, round 5; Adam: "make the moon flinging past earth visible ... i do wanna see it"): bigger and
        // longer at closest, up to 16 degrees wide (was 11.2) and over 5 degrees for about 5 s (sigma 60 ticks, was 34)
        // (with the wider curve it would start at 2.8 degrees out of nothing at FLING_FROM: it grows in from its far size over
        // the first 50 ticks instead; at FLING_TO it is already below the eastern horizon)
        double near = Math.exp(-Math.pow((t - FLING_CLOSEST) / 60.0, 2.0)) * smooth((t - FLING_FROM) / 50.0);
        size[0] = 1.2 + 14.8 * near;
        return dir.normalize();
    }

    // ---- Shared bits. ------------------------------------------------------------------------------------------------

    public static double smooth(double x) {
        double k = Math.max(0.0, Math.min(1.0, x));
        return k * k * (3.0 - 2.0 * k);
    }

    /** 0 to 1, the same for the same numbers. */
    public static double hash(long seed, int a, int b) {
        long h = seed * 0x9E3779B97F4A7C15L + a * 0xBF58476D1CE4E5B9L + b * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        h *= 0x7FB5D329728EA185L;
        h ^= h >>> 27;
        h *= 0x81DADEF4BC2DD44DL;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }
}
