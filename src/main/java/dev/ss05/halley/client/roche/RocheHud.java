package dev.ss05.halley.client.roche;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.film.RocheShots;
import dev.ss05.halley.client.proxima.ProximaHud;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * SA-03A Roche's film overlay (the approved previz): the letterbox closing in, corner marks in ice blue, the white punch
 * that hides the cut to orbit, and the caption with its readout over the lower bar (drawn by compat/tss/client/FilmTitle
 * in RimuLib's lettering). Every caption is held three seconds or more, as the previz asks.
 */
public final class RocheHud {
    /** The film's ink: ice blue, and pale for the readouts. */
    public static final int ICE = 0x8FD8FF;
    public static final int PALE = 0xE2F4FF;
    /** Earth's radius in metres (the readouts' distances). */
    private static final double EARTH = 6_371_000.0;
    private static final double MILE = 1609.344;

    private RocheHud() {
    }

    /** The tick the first piece lands, small or main (the main fragment's, at IMPACT, when there are no small ones). */
    private static int firstFall(RochePlan p) {
        int first = RochePlan.IMPACT;
        for (RochePlan.Impact c : p.impacts()) {
            first = Math.min(first, c.tick());
        }
        return first;
    }

    public static void film(GuiGraphics g, RocheFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        if (Float.isNaN(ct)) {
            return;
        }
        float fade = Mth.clamp(fx.filmWeight() * 1.6F - 0.3F, 0.0F, 1.0F);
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

    /** Over everything else of the film's overlay, its captions and cards too: nothing yet (the last shot's fade to black). */
    public static void last(GuiGraphics g, RocheFx fx, float partial, int w, int h) {
    }

    /** The film's caption and readout this frame (the previz's captions), with how strongly they show; null for none. */
    @Nullable
    public static ProximaHud.Caption caption(RocheFx fx, float partial) {
        float ct = fx.filmTime(partial);
        if (Float.isNaN(ct)) {
            return null;
        }
        float fade = Mth.clamp(fx.filmWeight() * 1.6F - 0.3F, 0.0F, 1.0F);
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
            // the film; its mass as a ball of ice and rock (about a third of Earth's density)
            // 2026-12-10 (Fable, Adam's pick "0.50" and his words "use the word mass instead of lighter ... half mass
            // or a quarter of the earths mass"): the caption was "A LITTLE SMALLER THAN EARTH, AND LIGHTER". It now
            // gives the mass as a share of Earth's, worked out from the radius like the line under it (at 0.50:
            // 0.125 × 0.33 = 0.041, so "1/24"). "HALF" is only true near 0.50: at any other radius the plain number
            // is shown instead, so the card cannot say something false after BODY_RADIUS changes again
            double r = RochePlan.BODY_RADIUS;
            double mass = r * r * r * 0.33;
            String width = Math.abs(r - 0.5) < 0.03 ? "HALF EARTH'S WIDTH" : String.format(java.util.Locale.ROOT, "%.2f× EARTH'S WIDTH", r);
            caption = width + ", 1/" + Math.round(1.0 / mass) + " OF ITS MASS";
            detail = String.format(java.util.Locale.ROOT, "%.2f× EARTH'S WIDTH · %.2f× ITS MASS · ICE", r, mass);
        } else if (ct < 392) {
            caption = "ROCHE LIMIT · " + distance(RochePlan.LIMIT_RADII * EARTH, miles);
            detail = "INSIDE THIS LINE EARTH'S TIDES BEAT ITS OWN GRAVITY";
        } else if (ct < 460) {
            caption = "LIMIT CROSSED";
            detail = "NOTHING HOLDS IT TOGETHER NOW";
        } else if (ct < RochePlan.UNRAVEL) {
            caption = "TIDAL STRETCHING";
            detail = String.format(Locale.ROOT, "STRETCH  %.2f×", p.stretch(ct));
        } else if (ct < RocheShots.FILM_RING) {
            caption = "UNRAVELLING";
            detail = String.format(Locale.ROOT, "NOT AN EXPLOSION · A STREAM OF PIECES · INTACT %d%%", Math.round(100.0 * p.intact(ct)));
        } else if (ct < RocheShots.FILM_LAND) {
            caption = "THE STREAM WRAPS ROUND EARTH";
            double closed = Mth.clamp((ct - RochePlan.RING_FROM) / (double) (RochePlan.RING_CLOSED - RochePlan.RING_FROM), 0.0, 1.0);
            detail = String.format(Locale.ROOT, "RING  %d%% CLOSED", Math.round(100.0 * closed));
        } else if (ct < (firstFall(p) < RochePlan.IMPACT ? firstFall(p) : RochePlan.HUSH)) {
            // counted down to the strike's own first landing (Codex C27: with no small pieces it counted to one that never came)
            boolean rain = firstFall(p) < RochePlan.IMPACT;
            caption = rain ? "DEBRIS INBOUND" : "FRAGMENT INBOUND";
            detail = String.format(Locale.ROOT, rain ? "FIRST IMPACT IN  %.1f s" : "IMPACT IN  %.1f s",
                Math.max(0.0, ((rain ? firstFall(p) : RochePlan.IMPACT) - ct) / 20.0));
        } else if (ct < RochePlan.HUSH) {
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
        } else if (ct < 1040) {
            caption = "IMPACT";
            detail = "MAIN FRAGMENT · CRATER " + Math.round(p.main().radius() * 2.0) + " BLOCKS WIDE";
        } else {
            caption = "EARTH · RINGED PLANET";
            detail = p.impacts().size() + " CRATERS · FROST SPREADING";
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
    private static void corner(GuiGraphics g, int x, int y, int arm, int dx, int dy, int argb) {
        g.fill(Math.min(x, x + dx * arm), y, Math.max(x, x + dx * arm), y + dy, argb);
        g.fill(x, Math.min(y, y + dy * arm), x + dx, Math.max(y, y + dy * arm), argb);
    }
}
