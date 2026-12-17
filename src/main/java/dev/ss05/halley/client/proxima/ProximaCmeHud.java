package dev.ss05.halley.client.proxima;

import dev.ss05.halley.ProximaCmeClock;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.film.ProximaCmeStoryboard;
import dev.ss05.halley.client.jumbo.JumboFilmHud;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME's film: its letterbox, the whites its shots are joined through, its captions, readouts and
 * educational labels (2026-12-17, task C3, second round), as the approved previz has them ({@code RETURN/previz/C2b}: story.js, the
 * reels {@code cme} and {@code cme_short}: caps, reads, edu; cameras.js' filmFrame for the whites). Ticks are the previz's seconds x 20,
 * on the cast's clock ({@link ProximaCmePlan#at}). This file may not name RimuLib (only compat/tss may) and the films' lettering is
 * RimuLib's, so the readouts and labels are only listed here ({@link #readouts}, {@link #label}) and drawn by compat's CmeTitle; the
 * caption goes to FilmTitle.caption. The flashes within the shots far from Earth (the snaps, the bounce, the shot) and on the land (the
 * flash, the impact) are ProximaCmeFx's screen effects.
 */
public final class ProximaCmeHud {
    /** The film's ink (the previz's hudCol), for the corner marks and the labels' edge. */
    public static final int INK = 0xFFB3BF;
    /** The readouts: their labels, their values, and a value past its limit (the previz's .read colours). */
    private static final int LABEL = 0xC9D6E2;
    private static final int VALUE = 0xFFFFFF;
    private static final int WARN = 0xFF6A6A;
    private static final double MILE = 1609.344;
    private static final double FOOT = 0.3048;
    private static final String NOISE = "#%/0123456789@&*+=";
    /** Proxima Centauri's width (the previz's caption: 214,000 km). */
    private static final double STAR_KM = 214000.0;
    /** How long a label takes to come in and to go (the previz's .edu transition, 0.3 s). */
    private static final float LABEL_FADE = 6.0F;

    // where the readouts stand (the previz's .reads: 9.5 % down, 3.2 % in from either side), and their sizes (fractions of the height)
    private static final float READ_TOP = 0.095F;
    private static final float READ_SIDE = 0.032F;
    private static final float LABEL_CAP = 0.0125F;
    private static final float VALUE_CAP = 0.024F;
    private static final float LABEL_LINE = 0.022F;
    private static final float VALUE_LINE = 0.04F;
    private static final float READ_GAP = 0.012F;

    // ---- The educational labels (Adam, 2026-12-17: a setting of each viewer's own, "Short labels that point out the real science"). --
    // Sources: (1) Proxima Centauri: ESO, "Proxima Centauri" (eso.org), and Kervella et al. 2017, A&A 598, L7 (radius 0.154 of the
    // Sun's); a flare star: Howard et al. 2018, ApJL 860, L30. (2) How CMEs build up and (3) let go by reconnection, billions of tonnes:
    // NASA Goddard, "What is a coronal mass ejection?" and NOAA SWPC, "Coronal Mass Ejections" (swpc.noaa.gov). (4) Light takes 4.24
    // years (ESO); the fastest CMEs reach about 3,000 km/s (NOAA SWPC), so 4.24 light years take them about 424 years, a usual one at
    // 500 km/s about 2,500. (5) The Carrington event of 1859: auroras seen in the Caribbean (Green and Boardsen 2006, Adv. Space Res.
    // 38, 130; NOAA NCEI).
    private static final String STAR_FACT = "PROXIMA CENTAURI IS THE NEAREST STAR TO THE SUN: A RED DWARF ABOUT ONE SEVENTH AS WIDE. "
        + "IT IS A FLARE STAR: ITS OUTBURSTS ARE REAL.";
    private static final String WIND_FACT = "THIS IS HOW REAL CORONAL MASS EJECTIONS BUILD UP: A STAR'S MAGNETIC FIELD LINES ARE "
        + "TWISTED AND WOUND, AND STORE MORE AND MORE ENERGY.";
    private static final String SNAP_FACT = "WHEN THE LINES BREAK AND JOIN UP ANEW (MAGNETIC RECONNECTION), THAT ENERGY IS LET GO "
        + "AND CAN THROW BILLIONS OF TONNES OF PLASMA INTO SPACE.";
    private static final String GATE_FACT = "NO GATES OUT THERE: EVEN LIGHT TAKES 4.24 YEARS FROM PROXIMA CENTAURI TO EARTH. A REAL "
        + "CORONAL MASS EJECTION WOULD TAKE HUNDREDS TO THOUSANDS.";
    private static final String AURORA_FACT = "REAL ONES LIGHT AURORAS: IN 1859 THEY WERE SEEN AS FAR SOUTH AS THE CARIBBEAN.";

    private ProximaCmeHud() {
    }

    /** One educational label: its words, how strongly it shows. */
    public record Label(String text, float alpha) {
    }

    public static void film(GuiGraphics g, ProximaCmeFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        if (Float.isNaN(ct) || fade <= 0.01F || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return;
        }
        // the whites two shots are joined through, and the gate's own, a third as strong with reduced flashes
        float white = whites(fx.plan.at, ct);
        if (!HalleyClientConfig.worldFlashes()) {
            white /= 3.0F;
        }
        if (white > 0.004F) {
            g.fill(0, 0, w, h, (int) (Math.min(1.0F, white) * fade * 255.0F) << 24 | 0xFFFFFF);
        }
        int a = (int) (fade * 255.0F);
        int bar = (int) (h * 0.055F * smooth(ct / 12.0F) * fade);
        if (bar > 0) {
            g.fill(0, 0, w, bar, (int) (a * 0.92F) << 24);
            g.fill(0, h - bar, w, h, (int) (a * 0.92F) << 24);
        }
        int ink = a << 24 | INK;
        int m = 12 + bar;
        corner(g, 12, m, 22, 1, 1, ink);
        corner(g, w - 12, m, 22, -1, 1, ink);
        corner(g, 12, h - m, 22, 1, -1, ink);
        corner(g, w - 12, h - m, 22, -1, -1, ink);
    }

    /**
     * The whites the previz's filmFrame joins shots through (2026-12-17, C3): the punch through the clouds to orbit; the extended film's
     * arrival at Proxima Centauri (the short one runs out of the streaks instead); the dive after the gate's shot into the flash on the
     * land; the extended film's blast up into the white, the orbit shot, and the fall back out of it to the wave. And the gate's shot's
     * own two: a flash as its shock wave leaves and a stronger one as it fires (ProximaCmeOrbit draws that shot).
     */
    private static float whites(ProximaCmeClock at, float ct) {
        float white = 0.0F;
        if (ct < at.ORBIT_VIEW) {
            white = ramp(ct, at.ORBIT_VIEW - 5.4F, at.ORBIT_VIEW);
        } else if (ct < at.STAR) {
            white = 1.0F - ramp(ct, at.ORBIT_VIEW, at.ORBIT_VIEW + 5.4F);
            if (at.extended) {
                white = Math.max(white, ramp(ct, at.STAR - 8.0F, at.STAR - 1.0F));
            }
        } else if (at.extended && ct < at.STAR + 10) {
            white = 1.0F - ramp(ct, at.STAR, at.STAR + 10.0F);
        } else if (ct >= at.GATE && ct < at.FLASH) {
            white = Math.max(ramp(ct, at.FLASH - 6.4F, at.FLASH), (float) Math.max(0.2 * ProximaCmePlan.pulse(ct, at.SHOCK + 8, 4.0),
                0.3 * ProximaCmePlan.pulse(ct, at.GATE_FIRES, 4.0)));
        } else if (at.extended && ct >= at.IMPACT && ct < at.ORBIT) {
            white = 0.95F * ramp(ct, at.ORBIT - 4.4F, at.ORBIT);
        } else if (at.extended && ct >= at.ORBIT && ct < at.WAVE_SHOT) {
            white = Math.max(0.95F * (1.0F - ramp(ct, at.ORBIT, at.ORBIT + 10.0F)), 0.9F * ramp(ct, at.WAVE_SHOT - 4.4F, at.WAVE_SHOT));
        } else if (at.extended && ct >= at.WAVE_SHOT && ct < at.WAVE_SHOT + 8) {
            white = 0.9F * (1.0F - ramp(ct, at.WAVE_SHOT, at.WAVE_SHOT + 8.0F));
        }
        return white;
    }

    /** The film's caption and readout this frame, with how strongly they show; null when there is none (story.js' caps). */
    @Nullable
    public static ProximaHud.Caption caption(ProximaCmeFx fx, float partial) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        if (Float.isNaN(ct) || fade <= 0.01F || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return null;
        }
        ProximaCmePlan plan = fx.plan;
        ProximaCmeClock at = plan.at;
        boolean miles = HalleyClientConfig.imperial();
        // (moments the short film does not have are NEVER or long past on its clock, so their lines are passed over)
        int transitEnd = at.extended ? at.STAR : at.STAR + 8;
        String caption;
        String detail;
        if (ct < (at.extended ? 6 : 4)) {
            return null;
        } else if (ct < at.LEAVE + (at.extended ? 8 : 6)) {
            caption = "UPLINK \u00B7 PROXIMA CENTAURI";
            detail = "REQUEST: CORONAL MASS EJECTION";
        } else if (ct < at.TRANSIT) {
            caption = "ASCENDING";
            detail = "ALTITUDE  " + (ct < at.ORBIT_VIEW ? small(ProximaCmeStoryboard.riseHeight(at, ct) - 1.0, miles)
                : large(ProximaCmeOrbit.altitude(at, ct) * 1000.0, miles, 0));
        } else if (ct < transitEnd) {
            caption = "INTERSTELLAR TRANSIT";
            double from = at.extended ? at.TRANSIT + 6 : at.TRANSIT + 2;
            double to = at.extended ? at.STAR - 4 : at.STAR;
            detail = String.format(Locale.ROOT, "%.2f LIGHT YEARS", 4.24 * ProximaCmePlan.smooth((ct - from) / (to - from)));
        } else if (ct < at.CLIMB) {
            caption = "THE SURFACE";
            detail = "BOILING PLASMA \u00B7 " + (miles ? "5,070 \u00B0F" : "2,800 \u00B0C");
        } else if (ct < at.INSIDE) {
            caption = "A SMALL STAR IS STILL A STAR";
            detail = large(STAR_KM * 1000.0, miles, 0) + " ACROSS \u00B7 17 EARTHS SIDE BY SIDE";
        } else if (ct < at.IRIS) {
            caption = "INSIDE THE SPHERE";
            detail = "ONE WALL ROUND A WHOLE STAR";
        } else if (ct < at.RINGS) {
            caption = "APERTURE OPENING";
            detail = "LEAVING THROUGH THE IRIS";
        } else if (ct < at.JOLT0 && at.extended) {
            caption = "THE RINGS TAKE HOLD";
            detail = ProximaCmeClock.LINES + " FIELD LINES CAUGHT";
        } else if (ct < at.HOLD) {
            caption = "WINDING THE STAR";
            detail = String.format(Locale.ROOT, "%.1f TURNS \u00B7 TENSION  %d %%", at.turns(ct), Math.round(at.tension(ct)));
        } else if (ct < at.SNAP) {
            caption = "HOLDING";
            detail = String.format(Locale.ROOT, "TENSION  %d %%", Math.round(at.tension(ct)));
        } else if (ct < at.IMPLOSION) {
            caption = "THE FIELD IS BREAKING";
            detail = at.left(ct) + " OF " + ProximaCmeClock.LINES + " LINES LEFT";
        } else if (ct < at.POINT - 4) {
            caption = "IMPLOSION";
            detail = "NOTHING HOLDS IT ANY MORE";
        } else if (ct < at.FIRE) {
            // the point and the bounce: nothing on the screen but them
            return null;
        } else if (ct < Math.min(at.RELAY_SHOT, at.GATE)) {
            // (its name stands over it just then: CmeTitle)
            caption = "FIRED";
            double left = 4.24 * (1.0 - ProximaCmePlan.ramp(ct, at.FIRE, at.CATCH));
            detail = String.format(Locale.ROOT, "%.2f LIGHT YEARS TO EARTH", left);
        } else if (ct < at.GATE) {
            caption = "RELAY LENS";
            detail = "2.1 LIGHT YEARS \u00B7 BEAM NARROWED";
        } else if (ct < at.CATCH) {
            caption = "EARTH \u00B7 THE GATE";
            detail = "UNFOLDING \u00B7 BOLT INBOUND";
        } else if (ct < at.SHOCK) {
            caption = "PROCESSING";
            detail = String.format(Locale.ROOT, "GATE LOAD  %d %%", Math.round(gateLoad(at, ct)));
        } else if (ct < at.FLASH) {
            caption = ct < at.GATE_FIRES ? "SHOCK WAVE" : "RELEASED";
            detail = "THE GATE VENTS INTO SPACE, THEN FIRES";
        } else if (ct < at.PILLAR) {
            caption = "FLASH";
            detail = "PROXIMA BLAZES IN THE SKY";
        } else if (ct < at.HUSH) {
            caption = "CORONAL MASS EJECTION INBOUND";
            detail = "PILLAR  " + small(plan.pillarLength() * (1.0 - plan.pillarFill(ct)), miles) + " ABOVE THE MARK";
        } else if (ct < at.IMPACT + 6) {
            // the hush, and the impact's first moment: silence on the screen too
            return null;
        } else if (ct < Math.min(at.ORBIT, at.WAVE_SHOT)) {
            caption = "IMPACT";
            detail = "GROUND ZERO \u00B7 BOWL " + 2 * plan.params.bowlRadius() + " BLOCKS WIDE";
        } else if (ct < at.WAVE_SHOT) {
            caption = "THE SECOND SHOCK WAVE";
            detail = "ROUND THE EARTH THROUGH THE AIR \u00B7 SHOWN THOUSANDS OF TIMES FASTER";
        } else if (ct < at.AFTER) {
            caption = "SHOCK FRONT";
            detail = small(plan.waveRadius(ct), miles);
        } else {
            caption = "AFTERWARDS";
            detail = "CHARRED TO " + plan.params.charRadius() + " \u00B7 SCORCHED TO " + plan.params.scorchRadius()
                + " \u00B7 AURORAS TONIGHT";
        }
        // the radio blackout, from the pillar to the hush: the text garbled, the same way for a ninth of a second
        float garble = ct >= at.PILLAR && ct < at.HUSH ? 0.2F + 0.16F * Mth.sin(ct * 0.7F) : 0.0F;
        int frame = (int) (ct * 0.45F);
        return new ProximaHud.Caption(garble(caption, garble, frame), garble(detail, garble, frame + 101), fade);
    }

    /**
     * The readouts in the top corners this frame, for compat's CmeTitle to draw (in JumboFilmHud's form): each a label over a value,
     * stacked down from the top on the previz's side for it (story.js' reads).
     */
    public static List<JumboFilmHud.Readout> readouts(ProximaCmeFx fx, float ct, float weight) {
        List<JumboFilmHud.Readout> out = new ArrayList<>();
        float fade = fade(weight);
        if (Float.isNaN(ct) || fade <= 0.01F || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return out;
        }
        ProximaCmePlan plan = fx.plan;
        ProximaCmeClock at = plan.at;
        int left = 0;
        int right = 0;
        boolean miles = HalleyClientConfig.imperial();
        // the long film shows the star's output from outside the sphere, the short one a second after it arrives
        int seen = at.extended ? at.OUT : at.STAR + 20;
        int wound = at.extended ? at.JOLT0 : at.STAR + 20;
        if (ct >= seen && ct < at.IMPLOSION) {
            double output = ProximaCmeCosmos.output(at, ct);
            read(out, left++, false, "PROXIMA \u00B7 OUTPUT", Math.round(100.0 * output) + " %", output > 1.35, fade);
        }
        if (ct >= wound && ct < at.IMPLOSION) {
            double squeeze = at.squeeze(ct);
            read(out, left++, false, "STAR \u00B7 WAIST", Math.round(100.0 * (1.0 - 0.56 * squeeze)) + " %", squeeze > 0.7, fade);
            double tension = at.tension(ct);
            read(out, right++, true, "FIELD TENSION", Math.round(tension) + " %", tension > 250.0, fade);
        }
        if (ct >= at.SNAP - 10 && ct < at.IMPLOSION) {
            int holding = at.left(ct);
            read(out, right++, true, "LINES HOLDING", holding + " / " + ProximaCmeClock.LINES, holding < 8, fade);
        }
        if (ct >= at.RELAY_SHOT && ct < at.GATE) {
            // the relay lens heats white as the bolt hits it
            double heat = 0.8 * ProximaCmePlan.smooth((ct - at.RELAY_HIT) / 18.0);
            read(out, right++, true, "RELAY TEMP", kelvin(300.0 + 8200.0 * heat), heat > 0.5, fade);
        }
        if (ct >= at.GATE && ct < at.FLASH) {
            double load = gateLoad(at, ct);
            read(out, left++, false, "GATE LOAD", Math.round(load) + " %", load > 200.0, fade);
            read(out, left++, false, "GATE TEMP", kelvin(300.0 + 9000.0 * Math.pow(at.gateHold(ct), 1.3)), ct > at.CATCH + 60, fade);
        }
        if (ct >= at.WAVE_SHOT) {
            double front = plan.waveRadius(ct) / (miles ? FOOT : 1.0);
            String value = String.format(Locale.ROOT, "%,d / ", Math.round(front)) + small(plan.params.scorchRadius(), miles);
            read(out, right, true, "SHOCK FRONT", value, false, fade);
        }
        return out;
    }

    /**
     * The educational label this frame, for compat's CmeTitle to draw low on the left; null when there is none or the viewer has
     * Educational off (it is each viewer's own setting: the labels are only on their own screen). Each film has its own list.
     */
    @Nullable
    public static Label label(ProximaCmeFx fx, float ct, float weight) {
        float fade = fade(weight);
        if (!HalleyClientConfig.educational() || Float.isNaN(ct) || fade <= 0.01F || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return null;
        }
        ProximaCmeClock at = fx.plan.at;
        Edu[] list = at.extended
            ? new Edu[] {new Edu(at.CLIMB + 4, at.INSIDE - 2, STAR_FACT), new Edu(at.JOLT0 + 12, at.JOLT0 + 160, WIND_FACT),
                new Edu(at.SNAP + 8, at.IMPLOSION - 4, SNAP_FACT), new Edu(at.CATCH + 4, at.GATE_FIRES, GATE_FACT),
                new Edu(at.ORBIT + 14, at.WAVE_SHOT - 2, AURORA_FACT)}
            : new Edu[] {new Edu(at.STAR + 28, at.HOLD - 8, WIND_FACT), new Edu(at.HOLD + 12, at.IMPLOSION - 2, SNAP_FACT),
                new Edu(at.CATCH - 12, at.GATE_FIRES, GATE_FACT), new Edu(at.AFTER - 12, at.FILM_END - 12, AURORA_FACT)};
        for (Edu edu : list) {
            if (ct >= edu.from() && ct < edu.to()) {
                float shown = Math.min(ramp(ct, edu.from(), edu.from() + LABEL_FADE), 1.0F - ramp(ct, edu.to() - LABEL_FADE, edu.to()));
                return new Label(edu.text(), shown * fade);
            }
        }
        return null;
    }

    /** One of a film's labels: from and to which tick, and its words (story.js' edu). */
    private record Edu(int from, int to, String text) {
    }

    /** One readout, the {@code row}-th from the top on its side: its label small and pale, its value under it. */
    private static void read(List<JumboFilmHud.Readout> out, int row, boolean right, String label, String value, boolean warn, float fade) {
        float x = right ? 1.0F - READ_SIDE : READ_SIDE;
        float align = right ? 1.0F : 0.0F;
        float top = READ_TOP + row * (LABEL_LINE + VALUE_LINE + READ_GAP);
        out.add(new JumboFilmHud.Readout(label, x, top + LABEL_LINE * 0.8F, align, LABEL_CAP, false, LABEL, 0.7F * fade));
        out.add(new JumboFilmHud.Readout(value, x, top + LABEL_LINE + VALUE_LINE * 0.8F, align, VALUE_CAP, true, warn ? WARN : VALUE,
            fade));
    }

    /** The gate's load, in percent: up to 340 through its hold, then let go as it fires (the previz's gateLoad). */
    private static double gateLoad(ProximaCmeClock at, double ct) {
        if (ct < at.CATCH) {
            return 0.0;
        }
        if (ct < at.SHOCK) {
            return 340.0 * Math.pow(at.gateHold(ct), 1.4);
        }
        return 340.0 * (1.0 - ProximaCmePlan.smooth((ct - at.GATE_FIRES) / 24.0));
    }

    private static String kelvin(double k) {
        return String.format(Locale.ROOT, "%,d K", Math.round(k));
    }

    /** A short distance: metres (blocks), or feet. */
    private static String small(double metres, boolean miles) {
        return miles ? String.format(Locale.ROOT, "%,d ft", Math.round(metres / FOOT))
            : String.format(Locale.ROOT, "%,d m", Math.round(metres));
    }

    /** A long distance: kilometres, or miles, to {@code places} decimals. */
    private static String large(double metres, boolean miles, int places) {
        return String.format(Locale.ROOT, "%,." + places + "f " + (miles ? "mi" : "km"), metres / (miles ? MILE : 1000.0));
    }

    /** {@code text} with about {@code amount} of its letters swapped for noise, the same way for a whole frame (ProximaHud's). */
    private static String garble(String text, float amount, int frame) {
        if (amount <= 0.0F) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            out.append(c != ' ' && hash(frame, i) < amount ? NOISE.charAt((int) (hash(frame, i + 31) * NOISE.length())) : c);
        }
        return out.toString();
    }

    private static float hash(int a, int b) {
        long h = (long) a * 0x9E3779B97F4A7C15L ^ (long) b * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (h >>> 40) / (float) (1L << 24);
    }

    /** The film overlay's own fade (as the other films'). */
    private static float fade(float weight) {
        return Mth.clamp(weight * 1.6F - 0.3F, 0.0F, 1.0F);
    }

    /** The previz's sramp: smoothly from 0 at {@code a} to 1 at {@code b}. */
    private static float ramp(float t, float a, float b) {
        return smooth((t - a) / (b - a));
    }

    private static float smooth(float x) {
        float k = Mth.clamp(x, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    private static void corner(GuiGraphics g, int x, int y, int arm, int dx, int dy, int argb) {
        g.fill(Math.min(x, x + dx * arm), y, Math.max(x, x + dx * arm), y + dy, argb);
        g.fill(x, Math.min(y, y + dy * arm), x + dx, Math.max(y, y + dy * arm), argb);
    }
}
