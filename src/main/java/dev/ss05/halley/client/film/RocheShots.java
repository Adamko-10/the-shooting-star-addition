package dev.ss05.halley.client.film;

import dev.ss05.halley.RochePlan;

/**
 * When SA-03A Roche's film cuts and shows its cards, in ticks of the strike's clock (20 a second). Only the film's own files
 * read these (RocheStoryboard, RocheCosmos, RocheHud, FilmTitle): what happens in the world and when is {@link RochePlan}'s,
 * and no shot moves it.
 *
 * <p>The shots (57 s; the previz's 11, retimed 2026-12-22): the uplink; the whip turn and pull up off the shoulder
 * ({@link #FILM_ASCENT}); the cut to Earth from orbit ({@link #FILM_ORBIT}, under a white punch); low over the ice
 * world ({@link #FILM_SURFACE}); wide beside Earth ({@link #FILM_WIDE}); the Roche limit ({@link #FILM_LINE});
 * pulled long ({@link #FILM_STRETCH}); unravelling ({@link RochePlan#UNRAVEL}); the ring ({@link #FILM_RING}); back on the
 * land, the ring across the sky ({@link #FILM_LAND}); one piece from close by ({@link #FILM_CLOSE}); the debris rain
 * ({@link #FILM_RAIN}); afterwards ({@link #FILM_AFTER}) to {@link #FILM_END}. From FILM_ORBIT to FILM_LAND the screen is
 * client/roche/RocheCosmos's.
 */
public final class RocheShots {
    public static final int FILM_ASCENT = 45;
    public static final int FILM_ORBIT = 74;
    public static final int FILM_SURFACE = 115;
    public static final int FILM_WIDE = 205;
    public static final int FILM_LINE = 320;
    public static final int FILM_STRETCH = 420;
    /** The ride with the debris begins, once the blast is over; one move from here to {@link #FILM_LAND}, with no cut at FILM_RING. */
    public static final int FILM_RIDE = RochePlan.UNRAVEL + 18;
    public static final int FILM_RING = 700;
    public static final int FILM_LAND = 810;
    public static final int FILM_CLOSE = 866;
    public static final int FILM_RAIN = 900;
    public static final int FILM_AFTER = 1020;
    /** The film ends: the remote hands the view back to the caster. */
    public static final int FILM_END = 1140;
    /** From here to {@link #FILM_END} the picture fades to black. */
    public static final int FILM_FADE = FILM_END - 40;
    /** How long the space shots are joined, not cut: from FILM_SURFACE, FILM_WIDE, FILM_LINE and FILM_STRETCH on. */
    public static final int FILM_JOIN = 20;
    /** The quick sweeps into FILM_CLOSE, FILM_RAIN and FILM_AFTER. */
    public static final int FILM_SWEEP = 8;
    /** The title card (SA-03A ROCHE) and the scene card (A NEW RING). */
    public static final int TITLE_IN = 228;
    public static final int TITLE_OUT = 308;
    public static final int RING_CARD_IN = 724;
    public static final int RING_CARD_OUT = 804;

    private RocheShots() {
    }
}
