package dev.ss05.halley.client.roche;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.film.RocheShots;
import dev.ss05.halley.client.film.RocheStoryboard;
import dev.ss05.halley.client.jumbo.JumboFilmHud;
import dev.ss05.halley.client.proxima.ProximaCmeHud;
import dev.ss05.halley.client.proxima.ProximaHud;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/**
 * SA-03A Roche's film overlay (the approved previz): the letterbox closing in, corner marks in ice blue, the white punch
 * that hides the cut to orbit, and the caption with its readout over the lower bar (drawn by compat/tss/client/FilmTitle
 * in RimuLib's lettering). Every caption is held three seconds or more, as the previz asks. 2026-12-22: with the viewer's
 * Educational setting on also the previz's corner readouts and labels, in the CME's form (drawn by FilmTitle too).
 */
public final class RocheHud {
    /** The film's ink: ice blue, and pale for the readouts. */
    public static final int ICE = 0x8FD8FF;
    public static final int PALE = 0xE2F4FF;
    /** Its caption's two lines, much brighter (2026-12-22): over a bright land the strip behind them is mid grey, and the ice blue sank into it. */
    public static final int CAPTION = 0xDDF4FF;
    public static final int DETAIL = 0xFFFFFF;
    /** Earth's radius in metres (the readouts' distances). */
    private static final double EARTH = 6_371_000.0;
    private static final double MILE = 1609.344;
    /**
     * The fluid Roche limit is 2.44 x Earth's radius x the cube root of (Earth's density / the body's). Turned round, the limit
     * the film draws gives the body's density as a share of Earth's (0.183: water ice), and that its mass; so the card and the
     * line can't disagree (they did: 1/24 of Earth's mass belongs to a limit of 3.5 radii, not the 4.3 drawn).
     */
    private static final double DENSITY = Math.pow(2.44 / RochePlan.LIMIT_RADII, 3.0);
    /** Its middle crosses the limit here (worked out from RochePlan.distance: 371.4); its edge has touched it at 352. */
    private static final int CROSSED = 372;

    // The corner readouts' places and sizes, colours: the CME's (ProximaCmeHud, private there), so both films' look alike.
    private static final int READ_LABEL = 0xC9D6E2;
    private static final int READ_VALUE = 0xFFFFFF;
    private static final int READ_WARN = 0xFF6A6A;
    private static final float READ_TOP = 0.095F;
    private static final float READ_SIDE = 0.032F;
    private static final float LABEL_CAP = 0.0125F;
    private static final float VALUE_CAP = 0.024F;
    private static final float LABEL_LINE = 0.022F;
    private static final float VALUE_LINE = 0.04F;
    private static final float READ_GAP = 0.012F;
    private static final float LABEL_FADE = 6.0F;

    // ---- The educational labels (each viewer's own setting). --------------------------------------------------------------
    // Sources, looked up 2026-12-22. (1) Worlds without a star: Sumi et al. 2023, Astronomical Journal 166, 108 (arXiv
    // 2303.08280: about 21 for each star, with a wide margin), and NASA's release on it ("trillions of worlds wandering alone").
    // (2) The limit, and that it is for a body held together only by its own gravity, and (3) the near side pulled harder than
    // the far side: Wikipedia, "Roche limit" (2.44 R (density of the planet / of the moon)^(1/3), Roche's own sum for a fluid
    // body). (4) Shoemaker-Levy 9: NASA NSSDC, "Comet P/Shoemaker-Levy 9 Collision with Jupiter" (torn on 7 July 1992, 1.5 to 2.2
    // hours after it passed Jupiter, at least 21 pieces, which hit Jupiter from 16 to 22 July 1994). (5) Saturn's rings from a lost
    // moon: Wisdom et al. 2022, Science 377, 1285 (a proposal, so "may"). (6) Earth's own ring: Tomkins et al. 2024, Earth and
    // Planetary Science Letters 646 (Monash University's release; a proposal others doubt, so "may").
    private static final String ROGUE_FACT = "WORLDS WITHOUT A STAR ARE REAL: ASTRONOMERS ESTIMATE THAT TRILLIONS OF THEM MAY DRIFT ALONE "
        + "THROUGH OUR GALAXY.";
    private static final String LIMIT_FACT = "THE ROCHE LIMIT: 2.44 \u00D7 EARTH'S RADIUS \u00D7 THE CUBE ROOT OF (EARTH'S DENSITY \u00F7 THE "
        + "BODY'S). FOR THIS WORLD OF ICE: ABOUT 4.3 EARTH RADII.";
    private static final String TIDES_FACT = "TIDES: EARTH PULLS HARDER ON THE NEAR SIDE THAN ON THE FAR SIDE. A BODY HELD TOGETHER ONLY BY "
        + "ITS OWN GRAVITY IS PULLED LONG, THEN APART.";
    private static final String COMET_FACT = "IT HAS HAPPENED: IN 1992 JUPITER TORE COMET SHOEMAKER-LEVY 9 INTO AT LEAST 21 PIECES, WITHIN "
        + "HOURS, NOT SECONDS. THEY HIT JUPITER IN 1994.";
    private static final String SATURN_FACT = "SATURN'S RINGS MAY BE WHAT IS LEFT OF A MOON THAT CAME TOO CLOSE.";
    private static final String RING_FACT = "EARTH MAY HAVE HAD A RING BEFORE: A 2024 STUDY SUGGESTS ONE ABOUT 466 MILLION YEARS AGO, FROM AN "
        + "ASTEROID TORN APART INSIDE THE ROCHE LIMIT.";

    private RocheHud() {
    }

    /** How strongly the film's overlay shows: 0 also while a split screen's frame shows another skill (Stellar Convergence). */
    private static float shown(RocheFx fx) {
        return FilmView.shows(FilmView.ROCHE) ? Mth.clamp(fx.filmWeight() * 1.6F - 0.3F, 0.0F, 1.0F) : 0.0F;
    }

    /** The bowls dug by tick {@code ct}, the main one too: not the landings in water, nor those the main crater took in. */
    private static int craters(RochePlan p, float ct) {
        int n = 0;
        for (RochePlan.Impact c : p.impacts()) {
            if (c.tick() <= ct && p.digs(c)) {
                n++;
            }
        }
        return n;
    }

    /** The tick the first piece lands, small or main (the main fragment's, at IMPACT, when there are no small ones). */
    private static int firstFall(RochePlan p) {
        int first = RochePlan.IMPACT;
        for (RochePlan.Impact c : p.impacts()) {
            first = Math.min(first, c.tick());
        }
        return first;
    }

    public static void film(GuiGraphicsExtractor g, RocheFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        if (Float.isNaN(ct)) {
            return;
        }
        float fade = shown(fx);
        if (fade <= 0.01F) {
            return;
        }
        int a = (int) (fade * 255.0F);
        // the white punch through the cloud layer that hides the cut to orbit
        float punch = smooth((ct - (RocheShots.FILM_ORBIT - 6)) / 5.0F) * (1.0F - smooth((ct - (RocheShots.FILM_ORBIT + 1)) / 8.0F));
        if (punch > 0.01F) {
            g.fill(0, 0, w, h, (int) (punch * fade * 255.0F) << 24 | 0xFFFFFF);
        }
        // and back down to the land, a cold white
        float land = smooth((ct - (RocheShots.FILM_LAND - 5)) / 4.0F) * (1.0F - smooth((ct - (RocheShots.FILM_LAND + 1)) / 8.0F));
        if (land > 0.01F) {
            g.fill(0, 0, w, h, (int) (land * 0.9F * fade * 255.0F) << 24 | 0xEEF7FF);
        }
        // the last small piece's flash as it lands (962), hiding the cut to the main piece; full with reduced flashes too, as the
        // others here: it covers a hard cut
        float ride = smooth((ct - (RocheStoryboard.RIDE - 1.2F)) / 1.0F) * (1.0F - smooth((ct - (RocheStoryboard.RIDE + 0.2F)) / 4.5F));
        if (land <= 0.01F && ride > 0.01F) {
            g.fill(0, 0, w, h, (int) (ride * fade * 255.0F) << 24 | 0xEEF7FF);
        }
        // the main hit's own flash hides the cut back to the rain shot; a viewer without world flashes gets a third of it and no impact
        // frames, so for them this covers it, as the cuts above
        float hit = HalleyClientConfig.worldFlashes() ? 0.0F
            : smooth(ct - (RochePlan.IMPACT - 1.0F)) * (1.0F - smooth((ct - RochePlan.IMPACT) / 6.0F));
        if (hit > 0.01F) {
            g.fill(0, 0, w, h, (int) (hit * fade * 255.0F) << 24 | 0xEEF7FF);
        }
        int bar = (int) (h * 0.055F * Mth.clamp(ct / 12.0F, 0.0F, 1.0F) * fade);
        if (bar > 0) {
            g.fill(0, 0, w, bar, (int) (a * 0.92F) << 24);
            g.fill(0, h - bar, w, h, (int) (a * 0.92F) << 24);
        }
        int ink = a << 24 | ICE;
        int m = 12 + bar;
        corner(g, 12, m, 22, 1, 1, ink);
        corner(g, w - 12, m, 22, -1, 1, ink);
        corner(g, 12, h - m, 22, 1, -1, ink);
        corner(g, w - 12, h - m, 22, -1, -1, ink);
    }

    /** Over everything else of the film's overlay, its captions and cards too: the last shot's fade to black, as JuMBO's. */
    public static void last(GuiGraphicsExtractor g, RocheFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        if (Float.isNaN(ct)) {
            return;
        }
        float black = smooth((ct - RocheShots.FILM_FADE) / (RocheShots.FILM_END - RocheShots.FILM_FADE)) * shown(fx);
        if (black > 0.004F) {
            g.fill(0, 0, w, h, (int) (black * 255.0F) << 24);
        }
    }

    /**
     * The readouts in the top corners this frame (the previz's), only with Educational on, as the CME's short film: a label over
     * a value, for FilmTitle to draw.
     */
    public static List<JumboFilmHud.Readout> readouts(RocheFx fx, float partial) {
        List<JumboFilmHud.Readout> out = new ArrayList<>();
        float ct = fx.filmTime(partial);
        float fade = shown(fx);
        if (Float.isNaN(ct) || fade <= 0.01F || !HalleyClientConfig.educational()) {
            return out;
        }
        RochePlan p = fx.plan;
        int left = 0;
        if (ct >= RocheShots.FILM_SURFACE && ct < RochePlan.UNRAVEL) {
            read(out, left++, false, "DISTANCE TO EARTH", distance((p.distance(ct) - 1.0) * EARTH, HalleyClientConfig.imperial()), false, fade);
        }
        if (ct >= RocheShots.FILM_LINE && ct < RochePlan.UNRAVEL + 20) {
            // the tide against its own gravity: 100 % on the line, growing with the cube of how near it is
            double stress = 100.0 * Math.pow(RochePlan.LIMIT_RADII / p.distance(ct), 3.0);
            read(out, left, false, "TIDAL STRESS", Math.round(stress) + " %", stress >= 100.0, fade);
        }
        if (ct >= RochePlan.PIECES_FROM && ct < RocheShots.FILM_RING - 60) {
            double intact = p.intact(ct);
            read(out, 0, true, "INTACT", Math.round(100.0 * intact) + " %", intact < 0.99, fade);
        } else if (ct >= RocheShots.FILM_RING && ct < RocheShots.FILM_CLOSE) {
            read(out, 0, true, "RING", Math.round(100.0 * RocheCosmos.closed(ct)) + " %", false, fade);
        }
        return out;
    }

    /** The educational label this frame, or null (none now, or the viewer has Educational off). None under the title cards. */
    @Nullable
    public static ProximaCmeHud.Label label(RocheFx fx, float partial) {
        float ct = fx.filmTime(partial);
        float fade = shown(fx);
        if (Float.isNaN(ct) || fade <= 0.01F || !HalleyClientConfig.educational()) {
            return null;
        }
        String text;
        float from;
        float to;
        if (ct < RocheShots.FILM_WIDE) {
            from = RocheShots.FILM_SURFACE + 5;
            to = RocheShots.FILM_WIDE;
            text = ROGUE_FACT;
        } else if (ct < RocheShots.FILM_STRETCH) {
            from = RocheShots.FILM_LINE + 4;
            to = RocheShots.FILM_STRETCH;
            text = LIMIT_FACT;
        } else if (ct < RochePlan.UNRAVEL) {
            from = RocheShots.FILM_STRETCH + 4;
            to = RochePlan.UNRAVEL - 6;
            text = TIDES_FACT;
        } else if (ct < RocheShots.FILM_RING + 10) {
            from = RocheShots.FILM_RIDE;
            to = RocheShots.FILM_RING + 10;
            text = COMET_FACT;
        } else if (ct < RocheShots.FILM_CLOSE) {
            from = RocheShots.FILM_LAND + 4;
            to = RocheShots.FILM_CLOSE;
            text = SATURN_FACT;
        } else {
            from = RocheShots.FILM_AFTER + 10;
            to = RocheShots.FILM_FADE + 16;
            text = RING_FACT;
        }
        if (ct < from || ct >= to) {
            return null;
        }
        return new ProximaCmeHud.Label(text, fade * smooth((ct - from) / LABEL_FADE) * smooth((to - ct) / LABEL_FADE));
    }

    /** One readout, the {@code row}-th from the top on its side: its label small and pale, its value under it (the CME's). */
    private static void read(List<JumboFilmHud.Readout> out, int row, boolean right, String label, String value, boolean warn, float fade) {
        float x = right ? 1.0F - READ_SIDE : READ_SIDE;
        float align = right ? 1.0F : 0.0F;
        float top = READ_TOP + row * (LABEL_LINE + VALUE_LINE + READ_GAP);
        out.add(new JumboFilmHud.Readout(label, x, top + LABEL_LINE * 0.8F, align, LABEL_CAP, false, READ_LABEL, 0.7F * fade));
        out.add(new JumboFilmHud.Readout(value, x, top + LABEL_LINE + VALUE_LINE * 0.8F, align, VALUE_CAP, true,
            warn ? READ_WARN : READ_VALUE, fade));
    }

    /** The film's caption and readout this frame (the previz's captions), with how strongly they show; null for none. */
    public static ProximaHud.@Nullable Caption caption(RocheFx fx, float partial) {
        float ct = fx.filmTime(partial);
        if (Float.isNaN(ct)) {
            return null;
        }
        float fade = shown(fx);
        if (fade <= 0.01F) {
            return null;
        }
        RochePlan p = fx.plan;
        boolean miles = HalleyClientConfig.imperial();
        String caption;
        String detail;
        if (ct < 6) {
            return null;
        } else if (ct < RocheShots.FILM_ASCENT + 8) {
            caption = "ROGUE BODY DETECTED";
            detail = "STELLAR REMOTE · SA-03A · UPLINK";
        } else if (ct < RocheShots.FILM_SURFACE) {
            caption = "ASCENDING";
            detail = ct < RocheShots.FILM_ORBIT ? "LEAVING THE GROUND" : "ALTITUDE  " + distance(RocheCosmosAltitude.of(ct) * EARTH, miles);
        } else if (ct < RocheShots.FILM_WIDE) {
            caption = "ROGUE ICE WORLD";
            detail = "NO STAR · " + distance((p.distance(ct) - 1.0) * EARTH, miles) + " FROM EARTH";
        } else if (ct < RocheShots.FILM_LINE) {
            // 2026-12-04 (Adam: "i want roche's text to not say larger then earth, a little smaller"): from its real size in
            // the film; its mass from the density that belongs to the limit it breaks at (DENSITY)
            // 2026-12-10 (Fable, Adam's pick "0.50" and his words "use the word mass instead of lighter ... half mass
            // or a quarter of the earths mass"): the caption was "A LITTLE SMALLER THAN EARTH, AND LIGHTER". It now
            // gives the mass as a share of Earth's, worked out from the radius like the line under it (at 0.50:
            // 0.125 × 0.33 = 0.041, so "1/24"; 2026-12-22: 0.125 × 0.183, "1/44", as the drawn limit has it). "HALF" is only true near 0.50: at any other radius the plain number
            // is shown instead, so the card cannot say something false after BODY_RADIUS changes again
            double r = RochePlan.BODY_RADIUS;
            double mass = r * r * r * DENSITY;
            String width = Math.abs(r - 0.5) < 0.03 ? "HALF EARTH'S WIDTH" : String.format(java.util.Locale.ROOT, "%.2f× EARTH'S WIDTH", r);
            caption = width + ", 1/" + Math.round(1.0 / mass) + " OF ITS MASS";
            detail = String.format(java.util.Locale.ROOT, "%.2f× EARTH'S WIDTH · %.3f× ITS MASS · ICE", r, mass);
        } else if (ct < CROSSED) {
            caption = "ROCHE LIMIT · " + distance(RochePlan.LIMIT_RADII * EARTH, miles);
            detail = "INSIDE THIS LINE EARTH'S TIDES BEAT ITS OWN GRAVITY";
        } else if (ct < 460) {
            caption = "LIMIT CROSSED";
            detail = "NOTHING HOLDS IT TOGETHER NOW";
        } else if (ct < RochePlan.UNRAVEL) {
            caption = "TIDAL STRETCHING";
            detail = String.format(Locale.ROOT, "STRETCH  %.2f×", p.stretch(ct));
        } else if (ct < 640) {
            // (2026-12-22: it said "UNRAVELLING / NOT AN EXPLOSION", under the explosion he asked to have doubled)
            caption = "TORN APART";
            detail = String.format(Locale.ROOT, "INTACT  %d%%", Math.round(100.0 * p.intact(ct)));
        } else if (ct < RocheShots.FILM_RING) {
            caption = "CAUGHT IN ORBIT";
            detail = "PIECES ADRIFT";
        } else if (ct < RocheShots.FILM_LAND) {
            caption = "THE STREAM WRAPS ROUND EARTH";
            detail = String.format(Locale.ROOT, "RING  %d%% CLOSED", Math.round(100.0 * RocheCosmos.closed(ct)));
        } else if (ct < (firstFall(p) < RochePlan.IMPACT ? firstFall(p) : RochePlan.HUSH)) {
            // counted down to the strike's own first landing (Codex C27: with no small pieces it counted to one that never came)
            boolean rain = firstFall(p) < RochePlan.IMPACT;
            caption = rain ? "DEBRIS INBOUND" : "FRAGMENT INBOUND";
            detail = String.format(Locale.ROOT, rain ? "FIRST IMPACT IN  %.1f s" : "IMPACT IN  %.1f s",
                Math.max(0.0, ((rain ? firstFall(p) : RochePlan.IMPACT) - ct) / 20.0));
        } else if (ct < RocheStoryboard.RIDE) {
            caption = "DEBRIS RAIN";
            int landed = 0;
            for (RochePlan.Impact c : p.impacts()) {
                if (c.tick() <= ct) {
                    landed++;
                }
            }
            detail = String.format(Locale.ROOT, "IMPACTS  %d / %d", landed, p.impacts().size());
        } else if (ct < RochePlan.IMPACT) {
            caption = "· · ·";
            detail = "";
        } else if (!RocheStoryboard.ringSeen(ct)) {
            caption = "IMPACT";
            detail = "MAIN FRAGMENT · CRATER " + Math.round(p.main().radius() * 2.0) + " BLOCKS WIDE";
        } else {
            // (only once the ring is in the frame)
            int bowls = craters(p, ct);
            caption = "EARTH · RINGED PLANET";
            detail = bowls + (bowls == 1 ? " CRATER" : " CRATERS") + " · FROST SPREADING";
        }
        return new ProximaHud.Caption(caption, detail, fade);
    }

    /** A distance as players read it: km (or miles), with thousands grouped. */
    private static String distance(double metres, boolean miles) {
        double v = miles ? metres / MILE : metres / 1000.0;
        return String.format(Locale.ROOT, "%,d %s", Math.round(v), miles ? "mi" : "km");
    }

    /** The orbit shot's altitude in Earth radii (as the scene's camera, client/roche/RocheCosmos). */
    private static final class RocheCosmosAltitude {
        static double of(float ct) {
            double q = Mth.clamp((ct - RocheShots.FILM_ORBIT) / (double) (RocheShots.FILM_SURFACE - RocheShots.FILM_ORBIT), 0.0, 1.0);
            return dev.ss05.halley.client.proxima.ProximaCosmos.altitude(q);
        }
    }

    private static float smooth(float x) {
        float k = Mth.clamp(x, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    /** An L-shaped corner mark, its arms {@code arm} long, opening toward (dx, dy). */
    private static void corner(GuiGraphicsExtractor g, int x, int y, int arm, int dx, int dy, int argb) {
        g.fill(Math.min(x, x + dx * arm), y, Math.max(x, x + dx * arm), y + dy, argb);
        g.fill(x, Math.min(y, y + dy * arm), x + dx, Math.max(y, y + dy * arm), argb);
    }
}
