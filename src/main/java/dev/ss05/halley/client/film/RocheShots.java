package dev.ss05.halley.client.film;

import dev.ss05.halley.RochePlan;

/**
 * When SA-03A Roche's film cuts and shows its cards, in ticks of the strike's clock (20 a second). Only the film's own files
 * read these (RocheStoryboard, RocheCosmos, RocheHud, FilmTitle): what happens in the world and when is {@link RochePlan}'s,
 * and no shot moves it.
 *
 * <p>The shots (the previz's 11, 55 s): the uplink; the whip turn and pull up off the shoulder
 * ({@link #FILM_ASCENT}); the cut to Earth from orbit ({@link #FILM_ORBIT}, under a white punch); low over the ice
 * world ({@link #FILM_SURFACE}); wide beside Earth ({@link #FILM_WIDE}); the Roche limit ({@link #FILM_LINE});
 * pulled long ({@link #FILM_STRETCH}); unravelling ({@link RochePlan#UNRAVEL}); the ring ({@link #FILM_RING}); back on the
 * land, the ring across the sky ({@link #FILM_LAND}); one piece from close by ({@link #FILM_CLOSE}); the debris rain
 * ({@link #FILM_RAIN}); afterwards ({@link #FILM_AFTER}) to {@link #FILM_END}. From FILM_ORBIT to FILM_LAND the screen is
 * client/roche/RocheCosmos's.
 */
public final class RocheShots {
    public static final int FILM_ASCENT = 60;
    public static final int FILM_ORBIT = 89;
    public static final int FILM_SURFACE = 130;
    public static final int FILM_WIDE = 220;
    public static final int FILM_LINE = 320;
    public static final int FILM_STRETCH = 420;
    public static final int FILM_RING = 700;
    public static final int FILM_LAND = 810;
    public static final int FILM_CLOSE = 866;
    public static final int FILM_RAIN = 900;
    public static final int FILM_AFTER = 1020;
    /** The film ends: the remote hands the view back to the caster. */
    public static final int FILM_END = 1100;
    /** The title card (SA-03A ROCHE) and the scene card (A NEW RING). */
    public static final int TITLE_IN = 232;
    public static final int TITLE_OUT = 316;
    public static final int RING_CARD_IN = 724;
    public static final int RING_CARD_OUT = 804;

    private RocheShots() {
    }
}
