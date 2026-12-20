package dev.ss05.halley;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03B JuMBO, part 1: the brake (docs/2.0.0-PLAN.md; the approved previz's NOTES.md, "JuMBO, part 1"). A starless
 * giant bigger than Jupiter passes Earth and brakes its spin: the whole sky lurches and stops (the day cycle is switched
 * off for the whole world at the IMPACT), a front of wind crosses from the west and strips the land round the caster in
 * three jolts, and at the TIME LOCK the remote freezes JuMBO alone in time. It is then held, frozen, until someone picks
 * one of the remote's two red rows (UNPAUSE?: the crash, stage 4; LET IT PASS?) or ten minutes pass.
 *
 * <p>Ticks are counted from the cast, at the remote's speed slider, as for the other skills; once JuMBO is held its
 * count and its time-out run on the world's clock (ten real minutes whatever the slider).
 *
 * <p>Where it is in the sky is the same for everyone and every cast: it rises in the west and climbs toward the east
 * (it is what Earth turns away from as it brakes), so every client draws it from the clock alone.
 */
public final class JumboPlan {
    public static final int PRESS = 7;
    /** A small banded disc low in the west, behind the clouds. */
    public static final int VISIBLE = 20;
    /** A very low drone; animals go quiet. */
    public static final int DRONE = 140;
    /**
     * The brake: the clouds overhead start to streak east. 2026-12-18 (Fable, round 5; Adam: "extend the shot a bit to show
     * the earth slowing down"): 380 (was 440), so the film's Earth slows for 6 s in space before the cut to the land at 500.
     * Read by the client only (JumboCosmos, JumboFilmHud, JumboFx's brake sound) and by {@link #altitude} below.
     */
    public static final int BRAKE = 380;
    /** The whole sky lurches: the day runs forward about 30 game seconds, slowing. */
    public static final int LURCH = 544;
    /** IMPACT: the sun stops (the day cycle is switched off for the whole world). */
    public static final int IMPACT = 580;
    /** How far the day runs on over the lurch (in day ticks: about 30 game seconds). */
    public static final int LURCH_DAY_TICKS = 600;
    /** The wind front leaves the far west at the IMPACT and crosses the land at this speed (blocks a tick: 140 a second). */
    public static final double FRONT_SPEED = 7.0;
    /**
     * Where the front starts, this far west of the caster: it reaches them about 109 ticks (5.4 s) after the IMPACT
     * (2026-12-04, Adam: "make the shockwave take a little longer to arrive and make it more epic"; was 430, 61 ticks).
     */
    public static final double FRONT_START = 760.0;
    /**
     * The land round the caster is torn apart in five blasts (2.0.0, Adam 2026-11-29: "more explosive and do even more
     * damage", his pick "5 blasts"): the first as the wind front reaches the caster (the shockwave), four more over the
     * next six seconds. Each blast walks the land after the one before has finished.
     */
    // 2026-12-04 (the shockwave later): the first as the front reaches the caster (IMPACT + 109), the rest spaced wider so
    // each walks further out before the next starts from the middle again (were 642, 664, 690, 722, 760)
    public static final int[] JOLTS = {690, 722, 758, 800, 848};
    /** The remote at its limit: LOAD 100% to 480%, sparks from 772, static 832 to 878. */
    public static final int OVERLOAD = 740;
    /** The TIME LOCK: only JuMBO is frozen (bands, moons, colour). */
    public static final int LOCK = 880;
    /** The remote's two rows turn red with their count. */
    public static final int ROWS = 932;
    /** The film's end (54 s); JuMBO stays frozen. */
    public static final int FILM_END = 1080;
    /**
     * The full wind ends at the lock (2.0.0, his pick "~20 s burst": violent from the front to the freeze, about 12 s
     * at the caster), then dies over ten seconds to a light breeze for as long as JuMBO is held (his pick "Light breeze";
     * was a hard breeze, 0.45, for two minutes).
     */
    // 2026-12-04 (Adam: "make the wind last longer"): full for 20 s more after the freeze, then dying over 15 s (it was
    // full only until the freeze, about 12 s at the caster; now about 30 s)
    public static final int FULL_WIND_END = LOCK + 400;
    /** How long the full wind takes to die down to the breeze. */
    public static final int WIND_FADE = 300;
    public static final double BREEZE = 0.15;
    /** With no choice made, it lets it pass by itself this many world ticks after the lock (ten minutes). */
    public static final int TIME_OUT = 12000;
    /** Letting it pass: JuMBO thaws, then drifts off along its path, shrinking to a point (in world ticks). */
    public static final int THAW = 20;
    public static final int DRIFT = 900;
    /** As it goes, the day slides on a little (in day ticks) and the day cycle is switched back on. */
    public static final int PASS_DAY_TICKS = 240;
    /** The wind dies over this many world ticks once it passes. */
    public static final int WIND_DIES = 200;
    /** How long the effect runs if nothing holds it (only when the lock never comes: a failed cast). */
    public static final int DURATION = FILM_END + 40;

    /** JuMBO's width in Earth radii, and where it is frozen: 31 Earth radii from Earth's centre. */
    public static final double BODY_RADII = 12.5;
    public static final double FROZEN_DISTANCE = 31.0;

    private JumboPlan() {
    }

    // ---- Where it is in the land's sky. ----------------------------------------------------------------------------

    /**
     * How wide JuMBO looks, in degrees across, at this tick: 1 at first sight, 6 by 240, 10 by 440, 14 at the IMPACT,
     * 26 by 720, 49 at the lock (frozen at 31 Earth radii).
     */
    public static double width(double t) {
        if (t < VISIBLE) {
            return 0.0;
        }
        return piecewise(t, new double[]{VISIBLE, 240, 440, IMPACT, 720, LOCK}, new double[]{1.0, 6.0, 10.0, 14.0, 26.0, 49.0});
    }

    /** How high it stands, in degrees above the western horizon: 11 at first sight, 30 at the brake, 56 at the lock. */
    public static double altitude(double t) {
        return piecewise(t, new double[]{VISIBLE, BRAKE, IMPACT, LOCK}, new double[]{11.0, 30.0, 38.0, 56.0});
    }

    /** The way to JuMBO's middle from the land at this tick (a unit vector; x east, y up). */
    public static Vec3 direction(double t) {
        double alt = Math.toRadians(altitude(t));
        // a little south of west, so it never stands right in line with the sun's path
        double az = Math.toRadians(12.0);
        return new Vec3(-Math.cos(alt) * Math.cos(az), Math.sin(alt), Math.cos(alt) * Math.sin(az)).normalize();
    }

    /** How much of the day the lurch has run on by this tick (0 to 1, slowing: fast at first, stopping dead at the IMPACT). */
    public static double lurch(double t) {
        double k = Mth.clamp((t - LURCH) / (double) (IMPACT - LURCH), 0.0, 1.0);
        return 1.0 - (1.0 - k) * (1.0 - k);
    }

    // ---- The wind. --------------------------------------------------------------------------------------------------

    /** How far east of the caster's x the wind front is at this tick (blocks; negative: still to the west). */
    public static double front(double t) {
        return t < IMPACT ? -1.0E9 : -FRONT_START + (t - IMPACT) * FRONT_SPEED;
    }

    /**
     * The wind's strength at this tick, at a spot {@code east} blocks east of the caster (0 to 1): nothing before the
     * front reaches it, full behind it to {@link #FULL_WIND_END}, then a hard breeze while JuMBO is held.
     */
    public static double wind(double t, double east) {
        double front = front(t);
        if (east > front) {
            return 0.0;
        }
        // it builds up behind the front over about 120 blocks
        double behind = Mth.clamp((front - east) / 120.0, 0.0, 1.0);
        double strength = t < FULL_WIND_END ? 1.0 : Math.max(BREEZE, 1.0 - (t - FULL_WIND_END) / (double) WIND_FADE * (1.0 - BREEZE));
        return strength * (0.35 + 0.65 * behind);
    }

    private static double piecewise(double t, double[] at, double[] value) {
        if (t <= at[0]) {
            return value[0];
        }
        for (int i = 1; i < at.length; i++) {
            if (t <= at[i]) {
                double k = (t - at[i - 1]) / (at[i] - at[i - 1]);
                k = k * k * (3.0 - 2.0 * k);
                return value[i - 1] + (value[i] - value[i - 1]) * k;
            }
        }
        return value[value.length - 1];
    }
}
