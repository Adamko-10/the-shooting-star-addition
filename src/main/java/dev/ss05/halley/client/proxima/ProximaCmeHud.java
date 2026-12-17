package dev.ss05.halley.client.proxima;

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
 * <b>FABLE'S FILE.</b> The Proxima CME's film: its letterbox, its white cuts, its captions and readouts (2026-12-17, task C3), as the
 * approved previz has them ({@code RETURN/previz/C2}: story.js, the film reel's caps and reads; shotlists/cme.md). Ticks are the
 * previz's seconds x 20. This file may not name RimuLib (only compat/tss may) and the films' lettering is RimuLib's, so the readouts
 * are only listed here ({@link #readouts}) and drawn by compat's CmeTitle, as JumboFilmHud's are by FilmTitle; the caption goes to
 * FilmTitle.caption. The previz's educational labels are a later task.
 */
public final class ProximaCmeHud {
    /** The film's ink (the previz's hudCol), for the corner marks. */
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

    // where the readouts stand (the previz's .reads: 9.5 % down, 3.2 % in from either side), and their sizes (fractions of the height)
    private static final float READ_TOP = 0.095F;
    private static final float READ_SIDE = 0.032F;
    private static final float LABEL_CAP = 0.0125F;
    private static final float VALUE_CAP = 0.024F;
    private static final float LABEL_LINE = 0.022F;
    private static final float VALUE_LINE = 0.04F;
    private static final float READ_GAP = 0.012F;

    private ProximaCmeHud() {
    }

    public static void film(GuiGraphics g, ProximaCmeFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        if (Float.isNaN(ct) || fade <= 0.01F || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return;
        }
        // the white at the cuts, a third as strong with reduced flashes: the punch through the clouds to orbit, the arrival at
        // Proxima Centauri, the gate's shock wave and its firing, the cut to orbit after the impact
        float white = Math.max(Math.max(punch(ct), arrival(ct)), Math.max(gateFlash(ct), orbitFlash(ct)));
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

    /** The leave shot's white punch through the cloud layer, which hides the cut to orbit (full at ORBIT_VIEW). */
    private static float punch(float ct) {
        int at = ProximaCmePlan.ORBIT_VIEW;
        return ct < at ? smooth((ct - (at - 5.4F)) / 5.4F) : 1.0F - smooth((ct - at) / 5.4F);
    }

    /** The white at the end of the transit, out of which Proxima Centauri comes (full from tick 189 to 190). */
    private static float arrival(float ct) {
        int at = ProximaCmePlan.STAR;
        return ct < at ? smooth((ct - (at - 8.0F)) / 7.0F) : 1.0F - smooth((ct - at) / 10.0F);
    }

    /** The gate's shot: a flash on its shock wave and a stronger one as it fires, each gone within a few ticks. */
    private static float gateFlash(float ct) {
        if (ct < ProximaCmePlan.GATE || ct >= ProximaCmePlan.FLASH) {
            return 0.0F;
        }
        return (float) Math.max(0.2 * ProximaCmePlan.pulse(ct, ProximaCmePlan.SHOCK + 8, 4.0),
            0.3 * ProximaCmePlan.pulse(ct, ProximaCmePlan.GATE_FIRES, 4.0));
    }

    /** The cut to orbit after the impact: 0.85 white, gone over 7 ticks. */
    private static float orbitFlash(float ct) {
        if (ct < ProximaCmePlan.ORBIT || ct >= ProximaCmePlan.WAVE_SHOT) {
            return 0.0F;
        }
        return 0.85F * (1.0F - smooth((ct - ProximaCmePlan.ORBIT) / 7.0F));
    }

    /** The film's caption and readout this frame, with how strongly they show; null when there is none. */
    @Nullable
    public static ProximaHud.Caption caption(ProximaCmeFx fx, float partial) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        if (Float.isNaN(ct) || fade <= 0.01F || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return null;
        }
        ProximaCmePlan plan = fx.plan;
        boolean miles = HalleyClientConfig.imperial();
        String caption;
        String detail;
        if (ct < 6.0F) {
            return null;
        } else if (ct < 68.0F) {
            caption = "UPLINK \u00B7 PROXIMA CENTAURI";
            detail = "REQUEST: CORONAL MASS EJECTION";
        } else if (ct < ProximaCmePlan.TRANSIT) {
            caption = "ASCENDING";
            detail = "ALTITUDE  " + (ct < ProximaCmePlan.ORBIT_VIEW ? small(ProximaCmeStoryboard.riseHeight(ct) - 1.0, miles)
                : large(ProximaCmeOrbit.altitude(ct) * 1000.0, miles, 0));
        } else if (ct < ProximaCmePlan.STAR) {
            caption = "INTERSTELLAR TRANSIT";
            detail = String.format(Locale.ROOT, "%.2f LIGHT YEARS", 4.24 * ProximaCmePlan.smooth((ct - 126.0) / 60.0));
        } else if (ct < ProximaCmePlan.CLIMB) {
            caption = "THE SURFACE";
            detail = "BOILING PLASMA \u00B7 " + (miles ? "5,070 \u00B0F" : "2,800 \u00B0C");
        } else if (ct < ProximaCmePlan.INSIDE) {
            caption = "A SMALL STAR IS STILL A STAR";
            detail = large(STAR_KM * 1000.0, miles, 0) + " ACROSS \u00B7 17 EARTHS SIDE BY SIDE";
        } else if (ct < ProximaCmePlan.IRIS_SHOT) {
            caption = "INSIDE THE SPHERE";
            detail = "THE MIRRORS FEED THE IRIS";
        } else if (ct < 520.0F) {
            caption = "APERTURE OPENING";
            detail = "TWO SHUTTERS \u00B7 TURNING AGAINST EACH OTHER";
        } else if (ct < ProximaCmePlan.CHARGE) {
            caption = "LENS ARRAY";
            detail = "308 TILES \u00B7 TWO LAYERS";
        } else if (ct < ProximaCmePlan.FULL) {
            caption = "CHARGING";
            detail = String.format(Locale.ROOT, "ABSORBING  %d %%", Math.round(100.0 * ProximaCmePlan.charge(ct)));
        } else if (ct < ProximaCmePlan.IMPLOSION) {
            caption = "OVERCHARGE";
            detail = String.format(Locale.ROOT, "%d %%", Math.round(100.0 + 150.0 * ProximaCmePlan.over(ct)));
        } else if (ct < ProximaCmePlan.POINT - 4) {
            caption = "IMPLOSION";
            detail = "THE LIGHT IS FALLING IN";
        } else if (ct < ProximaCmePlan.FIRE) {
            // the point and the bounce: nothing on the screen but them
            return null;
        } else if (ct < ProximaCmePlan.RELAY_SHOT) {
            // (its name stands over it just then: CmeTitle)
            caption = "FIRED";
            double left = 4.24 * (1.0 - ProximaCmePlan.ramp(ct, ProximaCmePlan.FIRE, ProximaCmePlan.CATCH));
            detail = String.format(Locale.ROOT, "%.2f LIGHT YEARS TO EARTH", left);
        } else if (ct < ProximaCmePlan.GATE) {
            caption = "RELAY LENS";
            detail = "2.1 LIGHT YEARS \u00B7 BEAM NARROWED";
        } else if (ct < ProximaCmePlan.CATCH) {
            caption = "EARTH \u00B7 THE GATE";
            detail = "UNFOLDING \u00B7 BOLT INBOUND";
        } else if (ct < ProximaCmePlan.SHOCK) {
            caption = "PROCESSING";
            detail = String.format(Locale.ROOT, "GATE LOAD  %d %%", Math.round(gateLoad(ct)));
        } else if (ct < ProximaCmePlan.FLASH) {
            caption = ct < ProximaCmePlan.GATE_FIRES ? "SHOCK WAVE" : "RELEASED";
            detail = "THE GATE VENTS INTO SPACE, THEN FIRES";
        } else if (ct < ProximaCmePlan.PILLAR) {
            caption = "FLASH";
            detail = "PROXIMA BLAZES IN THE SKY";
        } else if (ct < ProximaCmePlan.HUSH) {
            caption = "CORONAL MASS EJECTION INBOUND";
            detail = "PILLAR  " + small(plan.pillarLength() * (1.0 - plan.pillarFill(ct)), miles) + " ABOVE THE MARK";
        } else if (ct < ProximaCmePlan.IMPACT + 6) {
            // the hush, and the impact's first moment: silence on the screen too
            return null;
        } else if (ct < ProximaCmePlan.ORBIT) {
            caption = "IMPACT";
            detail = "GROUND ZERO \u00B7 BOWL " + 2 * plan.params.bowlRadius() + " BLOCKS WIDE";
        } else if (ct < ProximaCmePlan.WAVE_SHOT) {
            caption = "THE SECOND SHOCK WAVE";
            detail = "ROUND THE EARTH THROUGH THE AIR \u00B7 SHOWN THOUSANDS OF TIMES FASTER";
        } else if (ct < ProximaCmePlan.AFTER) {
            caption = "SHOCK FRONT";
            detail = small(plan.waveRadius(ct), miles);
        } else {
            caption = "AFTERWARDS";
            detail = "CHARRED TO " + plan.params.charRadius() + " \u00B7 SCORCHED TO " + plan.params.scorchRadius()
                + " \u00B7 AURORAS TONIGHT";
        }
        // the radio blackout, from the pillar to the hush: the text garbled, the same way for a ninth of a second
        float garble = ct >= ProximaCmePlan.PILLAR && ct < ProximaCmePlan.HUSH ? 0.2F + 0.16F * Mth.sin(ct * 0.7F) : 0.0F;
        int frame = (int) (ct * 0.45F);
        return new ProximaHud.Caption(garble(caption, garble, frame), garble(detail, garble, frame + 101), fade);
    }

    /**
     * The readouts in the top corners this frame, for compat's CmeTitle to draw (in JumboFilmHud's form): each a label over a value,
     * stacked down from the top on the previz's side for it.
     */
    public static List<JumboFilmHud.Readout> readouts(ProximaCmeFx fx, float ct, float weight) {
        List<JumboFilmHud.Readout> out = new ArrayList<>();
        float fade = fade(weight);
        if (Float.isNaN(ct) || fade <= 0.01F || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return out;
        }
        int left = 0;
        int right = 0;
        boolean miles = HalleyClientConfig.imperial();
        if (ct >= ProximaCmePlan.CLIMB && ct < ProximaCmePlan.IMPLOSION) {
            double output = 1.0 - 0.34 * ProximaCmePlan.smooth(ProximaCmePlan.charge(ct));
            read(out, left++, false, "PROXIMA \u00B7 OUTPUT", Math.round(100.0 * output) + " %", false, fade);
        }
        if (ct >= 520.0F && ct < 980.0F) {
            double temp = lensTemp(ct);
            read(out, left++, false, "LENS TEMP", kelvin(temp), temp > 5500.0, fade);
        }
        if (ct >= ProximaCmePlan.CHARGE && ct < ProximaCmePlan.IMPLOSION) {
            boolean over = ct >= ProximaCmePlan.FULL;
            long percent = over ? Math.round(100.0 + 150.0 * ProximaCmePlan.over(ct)) : Math.round(100.0 * ProximaCmePlan.charge(ct));
            String value = percent + " %";
            read(out, right++, true, over ? "OVERCHARGE" : "ABSORBING", value, over, fade);
        }
        if (ct >= ProximaCmePlan.RELAY_SHOT && ct < ProximaCmePlan.GATE) {
            // the relay lens heats white as the bolt hits it, then cools a little as it sends it on
            double heat = 0.8 * ProximaCmePlan.smooth((ct - ProximaCmePlan.RELAY_HIT) / 24.0)
                * (1.0 - 0.5 * ProximaCmePlan.smooth((ct - 988.0) / 32.0));
            read(out, right++, true, "RELAY TEMP", kelvin(300.0 + 8200.0 * heat), heat > 0.5, fade);
        }
        if (ct >= ProximaCmePlan.GATE && ct < ProximaCmePlan.FLASH) {
            double load = gateLoad(ct);
            read(out, left++, false, "GATE LOAD", Math.round(load) + " %", load > 200.0, fade);
            read(out, left++, false, "GATE TEMP", kelvin(300.0 + 9000.0 * Math.pow(ProximaCmePlan.gateHold(ct), 1.3)), ct > 1120.0F, fade);
        }
        if (ct >= ProximaCmePlan.WAVE_SHOT) {
            ProximaCmePlan plan = fx.plan;
            double front = plan.waveRadius(ct) / (miles ? FOOT : 1.0);
            String value = String.format(Locale.ROOT, "%,d / ", Math.round(front)) + small(plan.params.scorchRadius(), miles);
            read(out, right, true, "SHOCK FRONT", value, false, fade);
        }
        return out;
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
    private static double gateLoad(double ct) {
        if (ct < ProximaCmePlan.CATCH) {
            return 0.0;
        }
        if (ct < ProximaCmePlan.SHOCK) {
            return 340.0 * Math.pow(ProximaCmePlan.gateHold(ct), 1.4);
        }
        return 340.0 * (1.0 - ProximaCmePlan.smooth((ct - ProximaCmePlan.GATE_FIRES) / 24.0));
    }

    /** The lens's temperature in kelvin: heating through the charge and the overcharge, a spike at the implosion, cooling after it fired. */
    private static double lensTemp(double ct) {
        double cave = ProximaCmePlan.cave(ct);
        return 300.0 + 5200.0 * ProximaCmePlan.smooth(ProximaCmePlan.charge(ct)) + 3900.0 * ProximaCmePlan.smooth(ProximaCmePlan.over(ct))
            + 90000.0 * cave * cave * cave - 3000.0 * ProximaCmePlan.smooth((ct - ProximaCmePlan.FIRE - 10.0) / 130.0);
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

    private static float smooth(float x) {
        float k = Mth.clamp(x, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    private static void corner(GuiGraphics g, int x, int y, int arm, int dx, int dy, int argb) {
        g.fill(Math.min(x, x + dx * arm), y, Math.max(x, x + dx * arm), y + dy, argb);
        g.fill(x, Math.min(y, y + dy * arm), x + dx, Math.max(y, y + dy * arm), argb);
    }
}
