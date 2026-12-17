package dev.ss05.halley;

import static dev.ss05.halley.ProximaCmePlan.pulse;
import static dev.ss05.halley.ProximaCmePlan.ramp;
import static dev.ss05.halley.ProximaCmePlan.smooth;

import net.minecraft.util.Mth;

/**
 * <b>FABLE'S FILE.</b> SA-04B Proxima CME tick by tick (2026-12-17, the second round: Adam's yes to {@code RETURN/previz/C2b}, whose
 * {@code src/clock.js} holds the same numbers in seconds x 20). There are two: {@link #SHORT}, the 59 s film (60 s is his limit), and
 * {@link #LONG}, the 102 s one behind the setting "Extended cutscenes". The whole strike runs on the clock of whoever cast it
 * ({@link ProximaCmeParams#extended}): the server's world, what everyone sees, the film. Ticks at speed 1; get it from {@link ProximaCmePlan#at}.
 *
 * <p>A moment only the long film has is {@link #NEVER} in the short one (the relay, the impact from orbit), or long past (the star's
 * surface, the inside, the iris: the short film comes upon the sphere already open and being wound).
 */
public final class ProximaCmeClock {
    /** Later than anything: a moment this clock does not have. */
    public static final int NEVER = 1_000_000;
    private static final int PAST = -200;

    /** The windup's jolts and the lines' snaps: thirteen and twelve. */
    public static final int LINES = 12;
    /** How many turns the rings wind the field against each other in all. */
    public static final double ALL_TURNS = 1.8;
    /** The order the lines snap in: the first ones on the camera's side (the previz's). */
    private static final int[] SNAP_ORDER = {0, 11, 2, 10, 1, 9, 3, 8, 4, 7, 5, 6};

    // 2026-12-17 (Fable, C3, round 3; Adam: "make the travelling way more identical to the original"): leaving, Earth from orbit and the zoom
    // out last as long as SA-04A's (27, 41 and 24 ticks: ProximaPlan.ASCENT, ORBIT, WARP, SPACE); what that saves goes to its drift in past Proxima
    public static final ProximaCmeClock LONG = new ProximaCmeClock(true,
        new int[] {60, 87, 128, 152, 260, 330, 416, 464, 540, 608, 820, 910, 1020, 1052, 1060, 1080, 1104, 1164, 1176, 1204, 1240, 1300, 1380, 1432,
            1450, 1520, 1648, 1660, 1710, 1790, 1920, 2040},
        new double[] {608, 640, 668, 692, 714, 732, 748, 762, 774, 784, 794, 802, 810},
        new double[] {910, 938, 960, 976, 988, 997, 1003, 1007.6, 1011, 1013.6, 1015.6, 1017.2});
    public static final ProximaCmeClock SHORT = new ProximaCmeClock(false,
        new int[] {52, 79, 120, 144, PAST, PAST, PAST, PAST, 50, 132, 364, 412, 495, 522, 530, 550, 572, NEVER, NEVER, NEVER, 620, 660, 724, 776,
            796, 840, 920, 932, NEVER, 984, 1080, 1180},
        new double[] {132, 146, 160, 204, 232, 256, 278, 296, 312, 326, 338, 348, 356},
        new double[] {412, 432, 448, 460, 469, 475.6, 480.4, 484, 486.8, 489, 490.8, 492.2});

    public final boolean extended;
    // ---- the film's shots (space ones: only the film shows them) ---------------------------------------------------------
    /** Off the caster and up; within it the white punch through the clouds, and Earth from orbit. */
    public final int LEAVE;
    public final int ORBIT_VIEW;
    public final int TRANSIT;
    /** At Proxima: the long film skims its surface, the short one zooms in on the sphere, out of the streaks. */
    public final int STAR;
    /** Long only: up off the surface; inside the sphere; its iris opens; out through it. */
    public final int CLIMB;
    public final int INSIDE;
    public final int IRIS;
    public final int OUT;
    /** THE WINDUP: the rings swing round over the star's two ends; the first jolt; held at full tension; the first line snaps. */
    public final int RINGS;
    public final int JOLT0;
    public final int HOLD;
    public final int SNAP;
    /** Everything falls into the star (Adam, 2026-11-27: "a little implosion effect with a shockwave when proxima is about to fire")... */
    public final int IMPLOSION;
    /** ...all of it in one white point... */
    public final int POINT;
    /** ...which bounces, and goes out through the iris into the lens, taking everything with it (2026-12-17: "putting it into the blast")... */
    public final int BOUNCE;
    /** ...and is the shot. */
    public final int FIRE;
    /** The film goes after the bolt. */
    public final int RIDE;
    /** Long only: the relay lens half-way, hit; on along the narrower bolt. */
    public final int RELAY_SHOT;
    public final int RELAY_HIT;
    public final int LEAVE_RELAY;
    /** The gate over the land (and the film's, near Earth) starts to unfold. */
    public final int GATE;
    /** The gate catches the bolt, and holds it, heating. */
    public final int CATCH;
    /** It has taken in all of it: the gate's shock wave, seen by everyone ({@link ProximaCmePlan#shockRadius}). */
    public final int SHOCK;
    public final int GATE_FIRES;
    // ---- the world -------------------------------------------------------------------------------------------------------
    /** The flash: the sky burns crimson, what stands in the open burns. */
    public final int FLASH;
    /** The pillar of plasma comes down from the gate, and opens the clouds... */
    public final int PILLAR;
    /** ...near-silence, the colour drained... */
    public final int HUSH;
    /** ...and it lands: the bowl. */
    public final int IMPACT;
    /** Long only: the impact seen from orbit. */
    public final int ORBIT;
    public final int WAVE_SHOT;
    public final int AFTER;
    public final int FILM_END;
    /** The running effect's end: what stays in the sky after it is {@link ProximaCmePlan.Sky}'s. */
    public final int DURATION;

    private final double[] jolts;
    private final double[] snaps;

    private ProximaCmeClock(boolean extended, int[] t, double[] jolts, double[] snaps) {
        this.extended = extended;
        this.LEAVE = t[0];
        this.ORBIT_VIEW = t[1];
        this.TRANSIT = t[2];
        this.STAR = t[3];
        this.CLIMB = t[4];
        this.INSIDE = t[5];
        this.IRIS = t[6];
        this.OUT = t[7];
        this.RINGS = t[8];
        this.JOLT0 = t[9];
        this.HOLD = t[10];
        this.SNAP = t[11];
        this.IMPLOSION = t[12];
        this.POINT = t[13];
        this.BOUNCE = t[14];
        this.FIRE = t[15];
        this.RIDE = t[16];
        this.RELAY_SHOT = t[17];
        this.RELAY_HIT = t[18];
        this.LEAVE_RELAY = t[19];
        this.GATE = t[20];
        this.CATCH = t[21];
        this.SHOCK = t[22];
        this.GATE_FIRES = t[23];
        this.FLASH = t[24];
        this.PILLAR = t[25];
        this.HUSH = t[26];
        this.IMPACT = t[27];
        this.ORBIT = t[28];
        this.WAVE_SHOT = t[29];
        this.AFTER = t[30];
        this.FILM_END = t[31];
        this.DURATION = this.IMPACT + 440;
        this.jolts = jolts;
        this.snaps = snaps;
    }

    public static ProximaCmeClock of(boolean extended) {
        return extended ? LONG : SHORT;
    }

    // ---- The windup ("wind and snap", his pick): the previz's W, in ticks. ------------------------------------------------------

    public int jolts() {
        return this.jolts.length;
    }

    /** The tick of jolt {@code i} (0 to 12). */
    public double jolt(int i) {
        return this.jolts[i];
    }

    /** The tick of snap {@code n} (0 to 11), in the order they come. */
    public double snap(int n) {
        return this.snaps[n];
    }

    /** The tick the line {@code line} (0 to 11, round the axis) snaps at. */
    public double snapOf(int line) {
        for (int n = 0; n < LINES; n++) {
            if (SNAP_ORDER[n] == line) {
                return this.snaps[n];
            }
        }
        return this.SNAP;
    }

    /** The two rings swinging round to stand over the star's two ends, 0 to 1. */
    public double align(double t) {
        return smooth((t - this.RINGS) / (this.JOLT0 - 6.0 - this.RINGS));
    }

    /** The field lines coming up out of the star and catching on the rings, 0 to 1. */
    public double grow(double t) {
        return smooth((t - this.RINGS - 24.0) / (this.JOLT0 - 2.0 - this.RINGS - 24.0));
    }

    /** How far the spring is wound, 0 to 1: in jolts that overshoot a little and settle. */
    public double wound(double t) {
        double sum = 0.0;
        for (double j : this.jolts) {
            double k = Mth.clamp((t - j) / 8.4, 0.0, 1.0);
            sum += k <= 0.0 ? 0.0 : k >= 1.0 ? 1.0 : 1.0 - Math.pow(1.0 - k, 3.0) + 0.16 * Math.sin(k * Math.PI * 2.0) * (1.0 - k);
        }
        return sum / this.jolts.length;
    }

    /** The turns one ring has made against the other. */
    public double turns(double t) {
        return ALL_TURNS * this.wound(t);
    }

    /** A jolt's shove, about 1 as it comes, gone in a few ticks. */
    public double kick(double t) {
        double sum = 0.0;
        for (double j : this.jolts) {
            sum += pulse(t, j, 3.2);
        }
        return sum;
    }

    /** A snap's, shorter; over 1 as they run together at the end. */
    public double snapKick(double t) {
        double sum = 0.0;
        for (double s : this.snaps) {
            sum += pulse(t, s, 2.2);
        }
        return sum;
    }

    /** The lines still holding, 12 to 0. */
    public int left(double t) {
        int n = LINES;
        for (double s : this.snaps) {
            if (t >= s) {
                n--;
            }
        }
        return n;
    }

    /** How hard everything trembles, 0 to 1. */
    public double strain(double t) {
        return t >= this.BOUNCE ? 0.0 : smooth(this.wound(t)) * 0.35 + 0.35 * smooth((t - this.HOLD) / (double) (this.SNAP - this.HOLD))
            + 0.3 * smooth((t - this.SNAP) / (double) (this.IMPLOSION - this.SNAP));
    }

    /** How far the star is squeezed at its waist, 0 to 1: by the winding, and further as fewer lines have to hold it. */
    public double squeeze(double t) {
        return t >= this.BOUNCE ? Math.max(0.0, 1.0 - (t - this.BOUNCE) / 2.4) : 0.8 * smooth(this.wound(t) * 0.92)
            + 0.08 * smooth((t - this.HOLD) / (double) (this.SNAP - this.HOLD)) + 0.14 * (1.0 - this.left(t) / (double) LINES);
    }

    /** The FIELD TENSION readout, in percent. */
    public double tension(double t) {
        return t < this.HOLD ? 300.0 * Math.pow(this.wound(t), 1.3)
            : 300.0 + 100.0 * smooth((t - this.HOLD) / (double) (this.SNAP - this.HOLD)) + 220.0 * (1.0 - this.left(t) / (double) LINES);
    }

    /** The implosion: 0 nothing, 1 everything in one point; it lets go at {@link #BOUNCE}, within a third of a second. */
    public double cave(double t) {
        if (t < this.IMPLOSION) {
            return 0.0;
        }
        if (t < this.POINT) {
            return Math.pow(ramp(t, this.IMPLOSION, this.POINT), 2.2);
        }
        if (t < this.BOUNCE) {
            return 1.0;
        }
        return Math.pow(1.0 - ramp(t, this.BOUNCE, this.BOUNCE + 6), 3.0);
    }

    /** After the bounce: how far out along the axis the point has gone, 0 (the star's middle) to 1 (the lens, just before the shot). */
    public double pointWay(double t) {
        return t < this.BOUNCE ? 0.0 : smooth((t - this.BOUNCE - 2.0) / (this.FIRE - this.BOUNCE - 7.6));
    }

    /** The star, left a dim ember by the shot, coming back: 0 to 1. */
    public double relit(double t) {
        return smooth((t - this.FIRE - 16.0) / 64.0);
    }

    // ---- The gate. -----------------------------------------------------------------------------------------------------------

    /**
     * The gate is SA-04A's (2026-12-17, Fable, C3, round 3): its plates come and unfold in a second, as there. And it goes: folded up and gone
     * three seconds after the impact (Adam's bug: "the gates are in the sky forever and duplicate").
     */
    public static final int GATE_FOLDS = 20;
    public static final int GATE_GONE = 64;

    /** How far the gate has unfolded, 0 to 1 (SA-04A's 0.35 s and 0.6 s), and back to 0 after the impact. */
    public double gateOpen(double t) {
        return smooth((t - this.GATE - 7.0) / 12.0) * (1.0 - smooth((t - this.IMPACT - GATE_FOLDS) / 28.0));
    }

    /** 1 while the gate is there, to 0 as its plates shrink away ({@code ProximaCosmos.Gate.keep}). */
    public double gateKeep(double t) {
        return 1.0 - smooth((t - this.IMPACT - GATE_FOLDS - 20.0) / (GATE_GONE - GATE_FOLDS - 20.0));
    }

    /** Whether there is a gate at all at {@code t}. */
    public boolean gateThere(double t) {
        return t >= this.GATE && t < this.IMPACT + GATE_GONE;
    }

    /** The gate's hold on the bolt, 0 as it catches it, 1 as it vents. */
    public double gateHold(double t) {
        return ramp(t, this.CATCH, this.SHOCK);
    }

    /** How hard the gate rattles, 0 to 1. */
    public double gateShake(double t) {
        return t < this.GATE_FIRES ? this.gateHold(t) : 0.0;
    }

    /** How hot the gate's panels are, 0 (dark) to 1 (white-hot); after the impact they cool as it folds up. */
    public double gateHeat(double t) {
        return Math.pow(this.gateHold(t), 1.3) * (1.0 - 0.8 * smooth((t - this.IMPACT) / GATE_GONE));
    }

    // ---- Proxima in everyone's sky. ---------------------------------------------------------------------------------------------

    /**
     * How bright Proxima is in the real sky: it kindles as the film gets there, throbs with every jolt of the winding, flickers as the lines snap,
     * goes out in the implosion, then blazes (about 1) from {@link #FIRE}, and after the impact settles to the bright red star
     * {@link ProximaCmePlan.Sky} keeps for a game day.
     */
    public double starBright(double t) {
        if (t < this.FIRE) {
            return (0.25 * smooth((t - this.STAR + 50.0) / 110.0) + 0.4 * smooth(this.wound(t))
                + 0.12 * smooth((t - this.HOLD) / (double) (this.SNAP - this.HOLD)) + 0.16 * Math.min(1.0, this.kick(t))
                + 0.35 * Math.min(1.0, this.snapKick(t))) * (1.0 - 0.97 * this.cave(t));
        }
        return t < this.IMPACT ? 1.0 + 0.9 * Math.exp(-(t - this.FIRE) / 12.0) : ProximaCmePlan.Sky.star(t - this.IMPACT);
    }
}
