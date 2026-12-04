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

    public static final int TWISTERS = 7;

    /** A tornado on the ground: where, how wide at its foot, how strong (0 to 1, building up and dying away), how old. */
    public record Twister(double x, double z, double radius, double strength, double age) {
    }

    /** Tornado {@code i} at plan tick {@code t}, or null while it isn't on the ground. They live in the storm only. */
    public static Twister twister(long seed, Vec3 origin, int i, double t) {
        // 2026-12-04: after the (later) front, living longer with the wind that now lasts on past the freeze
        double start = JumboPlan.IMPACT + 120 + i * 40 + 40.0 * hash(seed, i, 1);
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
        double radius = (5.0 + 5.0 * hash(seed, i, 6)) * (0.35 + 0.65 * strength);
        return new Twister(x, z, radius, strength, age);
    }

    // ---- Earthquakes and fissures (his pick). -----------------------------------------------------------------------

    /**
     * How many ticks a fissure takes to tear open from its middle to its ends (2026-12-04, Adam: "make the fissures more
     * noticeable and arrive more clearly": 3.5 s, so it is seen running across the land; was 40).
     */
    // 2026-12-04 round 4 (Adam: "make them like 5 times as big and appear 5x more"): 140 ticks (they are twice as long)
    public static final int FISSURE_OPENS = 140;
    /** How many fissures one JuMBO tears open (round 4: 60, were 12). */
    public static final int FISSURES = 60;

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

    /** The fissures of one JuMBO: the first three as the sky stops, the rest with the blasts. */
    public static List<Fissure> fissures(long seed, Vec3 origin) {
        List<Fissure> out = new ArrayList<>();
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
            double half = (130.0 + 200.0 * hash(seed, i, 14)) * 0.5;
            // twelve as the sky stops, the rest with the five blasts, a few ticks apart
            int opens = i < 12 ? JumboPlan.IMPACT + 4 + i * 6
                : JumboPlan.JOLTS[(i - 12) % JumboPlan.JOLTS.length] + 3 + 7 * ((i - 12) / JumboPlan.JOLTS.length);
            out.add(new Fissure(cx - Math.cos(dir) * half, cz - Math.sin(dir) * half, cx + Math.cos(dir) * half, cz + Math.sin(dir) * half,
                4.8 + 5.7 * hash(seed, i, 15), 18.0 + 20.0 * hash(seed, i, 16), hash(seed, i, 17) < 0.45, opens, i));
        }
        return out;
    }

    // ---- One of its moons flung past (his pick), and the sea it drags (tide surge, his pick). ------------------------

    public static final int FLING_FROM = 700;
    /** When the flung moon passes closest (and the sea surges onto the coasts). */
    public static final int FLING_CLOSEST = 790;
    public static final int FLING_TO = 870;
    public static final int SURGE = FLING_CLOSEST + 6;
    /** How long the sea keeps surging in (2026-12-04: 4 s, was 2). */
    // 2026-12-04 round 3 (Adam: "i dont see ... tsunamis and tides"): 7 s, 26 blocks inland (were 4 s, 16)
    public static final int SURGE_TICKS = 140;
    /** How far inland the surge runs, blocks from the sea. */
    public static final int SURGE_REACH = 26;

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
        double near = Math.exp(-Math.pow((t - FLING_CLOSEST) / 34.0, 2.0));
        size[0] = 1.2 + 10.0 * near;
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
