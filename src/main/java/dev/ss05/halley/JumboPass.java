package dev.ss05.halley;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> LET IT PASS, tick by tick (2026-12-16, task L1; Adam's yes to the 3D previz,
 * {@code RETURN/previz/L1/NOTES.md}): the remote gives JuMBO its time back, winds up, and shoves it away. Every tick here
 * is in world ticks since L was pressed ({@link JumboState#sincePass()}); the server's world, every client's sky and the
 * film all read this one plan, as they read {@link JumboPlan} for the cast.
 *
 * <p>It is for a JuMBO that was HELD in time. One let pass on its way, before the lock (only the command can), has nothing
 * to be pushed out of: it drifts off as it always did ({@link JumboState#pushed()} is false then).
 *
 * <p>Adam's picks (2026-12-16): JuMBO "pushed away fast", a film for "everyone nearby", "a visible slide" of the sun, the
 * bald spot in the clouds for "one game day", "the wave comes back round", "a scorched ring on the ground". The numbers
 * are the previz's, or first guesses.
 */
public final class JumboPass {
    // ---- the film's shots ---------------------------------------------------------------------------------------------
    /** Shot 2, space: the clock marks run and its colour floods back. */
    public static final int SPACE_THAW = 30;
    /** Shot 3, the land: the wind-up. */
    public static final int WINDUP = 100;
    /** Shot 4: the held breath. Everything the wind-up set moving stops dead. */
    public static final int HUSH = 165;
    /** Shot 5: the push. The beam, the ring over the ground, the clouds blown out. */
    public static final int PUSH = 187;
    /** Shot 6, space: the wave runs over the Earth and the bald spot opens. */
    public static final int SPACE_WAVE = 228;
    /** Shot 7, space: JuMBO sent off. */
    public static final int SPACE_SENT = 308;
    /** Shot 8, the land: the day turns again. */
    public static final int DAY = 368;
    /** Shot 9: the remote lowered. */
    public static final int HAND = 436;
    /** The film's end (23 s). */
    public static final int FILM_END = 460;

    // ---- the world ----------------------------------------------------------------------------------------------------
    /** Its colour comes back over these ticks (in the film it is in space then). */
    public static final int THAW_FROM = 44;
    public static final int THAW_TICKS = 42;
    /**
     * The shockwave that has run round the Earth rolls over again, weaker (Adam: "The wave comes back round", about ten
     * seconds after the film). The real one would take a day and a half: this is the film's sped-up Earth.
     */
    public static final int WAVE_BACK = FILM_END + 200;

    // ---- The wave coming back round, seen (2026-12-18, Fable, round 5). ------------------------------------------------
    // Adam: "make the shockwave that goes around actually be visible going around which is just a much very much more scaled
    // down version of the one where jumbo arrives and make it a smaller thign but blocks and stuff is still thrown". It comes
    // from the west again, as the arrival's did (it has run right round the Earth), at the arrival's speed, and passes the
    // spot where L was pressed (JumboState.pushAt) at WAVE_BACK. The clients draw its wall (JumboPush, through JumboFx.wall,
    // about a sixth of the arrival's); the server throws plants, loose ground and leaves and pushes things lightly in a band
    // round it (world/JumboEcho). Both work out where it is from these numbers, so nothing new is sent.

    /** How fast it runs east, blocks a tick (the arrival's front's speed). */
    public static final double ECHO_SPEED = JumboPlan.FRONT_SPEED;
    /** It is seen, and works, from 40 ticks before it passes the spot (280 blocks west of it) to 40 after (280 east). */
    public static final int ECHO_FROM = WAVE_BACK - 40;
    public static final int ECHO_TO = WAVE_BACK + 40;
    /** Half its length north to south round the spot, blocks (the server's work; the wall is drawn a little longer). */
    public static final double ECHO_HALF = 96.0;
    /** Its wall: height, half its length along z and brightness (the arrival's: 240, 900, 1). */
    // (2026-12-19, Fable, after the first run of it: 40 high at 0.6 was a faint pale band on the horizon by day, hardly seen. A quarter of
    // the arrival's height at full strength now; its dust, which shows against any sky, carries most of it: JumboFx.echoFoot)
    public static final double ECHO_HEIGHT = 60.0;
    public static final double ECHO_SPAN = 240.0;
    public static final float ECHO_STRENGTH = 1.0F;

    /** Where its front is (x) this many world ticks since L was pressed, for a push made at {@code pushX}. */
    public static double echoX(double pushX, double since) {
        return pushX + (since - WAVE_BACK) * ECHO_SPEED;
    }

    /** Whether it is on its way now (seen and working). */
    public static boolean echoing(double since) {
        return since >= ECHO_FROM && since <= ECHO_TO;
    }
    /** The day slides on by 9 degrees of sky over ten seconds, then the day cycle is back on. */
    public static final int DAY_FROM = 350;
    public static final int DAY_TICKS = 200;
    public static final int DAY_SLIDE = 600;

    /** The bald spot in the clouds: this many blocks round where the push was made. */
    public static final double BALD = 200.0;
    /** It stays for one game day (world ticks from the push), the clouds closing over it in the last part of it. */
    public static final int BALD_LASTS = 24000;
    public static final int BALD_CLOSES = 4000;

    /** The middle of the scorched ring on the ground, in blocks from whoever pushed, and half its width. */
    public static final double SCORCH = 12.0;
    public static final double SCORCH_HALF = 3.0;

    private JumboPass() {
    }

    // ---- JuMBO in the land's sky. --------------------------------------------------------------------------------------

    private static final double[] EXIT = {PUSH, PUSH + 14, SPACE_WAVE, SPACE_SENT, HAND, JumboPlan.DRIFT};

    /** How high it stands, in degrees: held until the push, then fast, and a slow tail down to its set. */
    public static double altitude(double since) {
        return along(since, EXIT, new double[]{JumboPlan.altitude(JumboPlan.LOCK), 54.0, 40.0, 22.0, 14.0, -14.0});
    }

    /** How wide it looks, in degrees. */
    public static double width(double since) {
        return along(since, EXIT, new double[]{JumboPlan.width(JumboPlan.LOCK), 47.0, 32.0, 15.0, 11.0, 7.0});
    }

    /** The way to it from the land (x east, y up): as {@link JumboPlan#direction}, turning 10 degrees on as it goes. */
    public static Vec3 direction(double since) {
        double alt = Math.toRadians(altitude(since));
        double az = Math.toRadians(12.0 + 10.0 * smooth((since - PUSH) / 133.0));
        return new Vec3(-Math.cos(alt) * Math.cos(az), Math.sin(alt), Math.cos(alt) * Math.sin(az)).normalize();
    }

    /** How far its time has come back, 0 (frozen) to 1. */
    public static double thawed(double since) {
        return Mth.clamp((since - THAW_FROM) / THAW_TICKS, 0.0, 1.0);
    }

    /** Its own clock since the press: it starts again from nothing as it thaws. */
    public static double motion(double since) {
        double t = since - THAW_FROM;
        return t <= 0.0 ? 0.0 : t < 60.0 ? t * t / 120.0 : t - 30.0;
    }

    /** How many steps the clock marks have run: one, two, three, then faster and faster. */
    public static int steps(double since) {
        double u = Mth.clamp((since - 32.0) / 60.0, 0.0, 1.0);
        return since < 32.0 ? 0 : (int) (u < 0.36 ? u * 9.0 : 3.0 + Math.pow((u - 0.36) / 0.64, 2.2) * 190.0);
    }

    /** How far the running marks have blurred into one ring, 0 to 1. */
    public static double blur(double since) {
        return smooth((since - 70.0) / 22.0);
    }

    /** How far the push has blown the marks off its rim, 0 to 1 (gone). */
    public static double blown(double since) {
        return Mth.clamp((since - PUSH) / 14.0, 0.0, 1.0);
    }

    /** The wind-up's charge, 0 to 1 (full just before the held breath). */
    public static double charge(double since) {
        return smooth((since - 104.0) / 59.0);
    }

    // ---- The clouds. ---------------------------------------------------------------------------------------------------

    /** The bald spot's radius this many ticks after the push: it opens fast, stays, and closes over at the day's end. */
    public static double bald(double sincePush) {
        if (sincePush <= 0.0 || sincePush >= BALD_LASTS) {
            return 0.0;
        }
        double open = 1.0 - Math.exp(-sincePush / 26.0);
        return BALD * open * (1.0 - smooth((sincePush - (BALD_LASTS - BALD_CLOSES)) / BALD_CLOSES));
    }

    public static double smooth(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    private static double along(double t, double[] at, double[] value) {
        if (t <= at[0]) {
            return value[0];
        }
        for (int i = 1; i < at.length; i++) {
            if (t <= at[i]) {
                return value[i - 1] + (value[i] - value[i - 1]) * smooth((t - at[i - 1]) / (at[i] - at[i - 1]));
            }
        }
        return value[value.length - 1];
    }
}
