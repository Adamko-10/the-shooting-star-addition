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
import org.jspecify.annotations.Nullable;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME's film: its letterbox, the whites its shots are joined through, its captions, readouts and
 * educational labels (2026-12-17, task C3, second round), as the approved previz has them ({@code RETURN/previz/C2b}: story.js, the
 * reels {@code cme} and {@code cme_short}: caps, reads, edu; cameras.js' filmFrame for the whites). Ticks are the previz's seconds x 20,
 * on the cast's clock ({@link ProximaCmePlan#at}). This file may not name RimuLib (only compat/tss may) and the films' lettering is
 * RimuLib's, so the readouts and labels are only listed here ({@link #readouts}, {@link #label}) and drawn by compat's CmeTitle; the
 * caption goes to FilmTitle.caption. The flashes within the shots far from Earth (the snaps, the bounce, the shot) and on the land (the
 * flash, the impact) are ProximaCmeFx's screen effects.
 *
 * <p>2026-12-17 (Fable, C3, round 3; Adam: "try your best to replicate the original as much as possible"): as SA-04A's ({@link ProximaHud}):
 * its crimson, its whites (the punch, the arrival at Proxima Centauri on both clocks), its captions of one to three instrument words with a
 * terse readout, its radio garble and drop-outs. The corner readouts only in the extended film or with Educational on.
 */
public final class ProximaCmeHud {
    /** The film's ink, for the corner marks and the labels' edge: SA-04A's crimson (2026-12-17, C3, round 3; it was a cool pink). */
    public static final int INK = ProximaHud.CRIMSON;
    /** The readouts: their labels, their values, and a value past its limit (the previz's .read colours). */
    private static final int LABEL = 0xC9D6E2;
    private static final int VALUE = 0xFFFFFF;
    private static final int WARN = 0xFF6A6A;
    private static final double MILE = 1609.344;
    private static final double FOOT = 0.3048;
    private static final String NOISE = "#%/0123456789@&*+=";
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
    // 2026-12-18 (Fable, C3, round 5: the projectile is now drawn as a helix, a flux rope). Source: Vourlidas et al. 2013, "How Many CMEs Have
    // Flux Ropes?", Solar Physics 284, 179 (at least about 40 % of CMEs seen by coronagraphs show a clear flux-rope structure, so "many", not
    // "all"); NASA Goddard, "What is a coronal mass ejection?" (the field carried out with the plasma).
    private static final String FLUX_FACT = "MANY REAL CORONAL MASS EJECTIONS ARE A FLUX ROPE: A BUNDLE OF MAGNETIC FIELD LINES TWISTED "
        + "ROUND EACH OTHER LIKE A ROPE, CARRYING THE STAR'S PLASMA WITH IT.";

    private ProximaCmeHud() {
    }

    /** One educational label: its words, how strongly it shows. */
    public record Label(String text, float alpha) {
    }

    public static void film(GuiGraphicsExtractor g, ProximaCmeFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        if (Float.isNaN(ct) || fade <= 0.01F || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return;
        }
        // the whites two shots are joined through. 2026-12-17 (Fable, C3, round 3, review): full also with reduced flashes, as SA-04A's
        // (ProximaHud never reads worldFlashes): each one covers a hard cut, and a third of it let two thirds of the cut show through
        float white = whites(fx.plan.at, ct);
        if (white > 0.004F) {
            g.fill(0, 0, w, h, (int) (Math.min(1.0F, white) * fade * 255.0F) << 24 | 0xFFFFFF);
        }
        // the white of the warp, hiding the arrival at Proxima Centauri: SA-04A's (ProximaHud), on both clocks
        float arrive = arrival(fx.plan.at, ct);
        if (arrive > 0.004F) {
            g.fill(0, 0, w, h, (int) (arrive * 0.85F * fade * 255.0F) << 24 | 0xF2F4FF);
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
     * The whites the shots are joined through (2026-12-17, C3, round 3: SA-04A's and as few as it has). The punch through the clouds to
     * orbit, SA-04A's (in over 5 ticks, out over 8). About 10 ticks round {@code GATE}: up over the ride's last 5, down over 5, hiding the
     * cut from the ride beside the shot to Earth and the gate. The dive after the gate's shot into the flash on the land. The extended
     * film's blast up into the white, the orbit shot, and the fall back out of it to the wave (cuts between the land and space). The gate's
     * own two pulses are gone. The arrival at Proxima Centauri is {@link #arrival}'s.
     */
    private static float whites(ProximaCmeClock at, float ct) {
        float white = 0.0F;
        if (ct < at.ORBIT_VIEW + 10) {
            white = ramp(ct, at.ORBIT_VIEW - 6.0F, at.ORBIT_VIEW - 1.0F) * (1.0F - ramp(ct, at.ORBIT_VIEW + 1.0F, at.ORBIT_VIEW + 9.0F));
        } else if (ct >= at.GATE - 6 && ct < at.GATE + 6) {
            // (2026-12-17, C3, round 3, the integrator: full for the tick round the cut, as the punch is, not only on its one point)
            white = ramp(ct, at.GATE - 5.5F, at.GATE - 0.5F) * (1.0F - ramp(ct, at.GATE + 0.5F, at.GATE + 5.5F));
        } else if (ct >= at.GATE_FIRES && ct < at.FLASH) {
            white = ramp(ct, at.FLASH - 6.9F, at.FLASH - 0.5F);
        } else if (at.extended && ct >= at.IMPACT && ct < at.ORBIT) {
            // (2026-12-17, C3, round 3, review: full from half a tick before each of the long film's cuts to half a tick after, as at GATE;
            // round 2's 0.95 and 0.9 let a tenth of the cut show)
            white = ramp(ct, at.ORBIT - 4.9F, at.ORBIT - 0.5F);
        } else if (at.extended && ct >= at.ORBIT && ct < at.WAVE_SHOT) {
            white = Math.max(1.0F - ramp(ct, at.ORBIT + 0.5F, at.ORBIT + 10.0F), ramp(ct, at.WAVE_SHOT - 4.9F, at.WAVE_SHOT - 0.5F));
        } else if (at.extended && ct >= at.WAVE_SHOT && ct < at.WAVE_SHOT + 8) {
            white = 1.0F - ramp(ct, at.WAVE_SHOT + 0.5F, at.WAVE_SHOT + 8.0F);
        }
        return white;
    }

    /** SA-04A's white of the warp at {@code STAR} (its SPACE), 0 to 1: in over 5 ticks from 6 before, gone 8 after (drawn at 0.85). */
    private static float arrival(ProximaCmeClock at, float ct) {
        return ramp(ct, at.STAR - 6.0F, at.STAR - 1.0F) * (1.0F - ramp(ct, at.STAR + 1.0F, at.STAR + 8.0F));
    }

    /**
     * The film's caption and readout this frame, with how strongly they show; null when there is none. 2026-12-17 (Fable, C3, round 3): as
     * SA-04A's ({@link ProximaHud#caption}): one to three instrument words, a terse readout under them, "· · ·" at the hush; the radio burst
     * garbles them from when the mass leaves the gate to just after the impact, at SA-04A's speed, and drops them out now and then.
     */
    public static ProximaHud.@Nullable Caption caption(ProximaCmeFx fx, float partial) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        if (Float.isNaN(ct) || fade <= 0.01F || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return null;
        }
        ProximaCmePlan plan = fx.plan;
        ProximaCmeClock at = plan.at;
        boolean miles = HalleyClientConfig.imperial();
        // (moments the short film does not have are NEVER or long past on its clock, so their lines are passed over)
        String caption;
        String detail;
        if (ct < at.LEAVE) {
            caption = "UPLINK";
            detail = "STELLAR REMOTE \u00B7 SA-04B";
        } else if (ct < at.TRANSIT) {
            caption = "ASCENDING";
            detail = "ALTITUDE  " + (ct < at.ORBIT_VIEW ? small(ProximaCmeStoryboard.riseHeight(at, ct), miles)
                : large(ProximaCmeOrbit.altitude(at, ct) * 1000.0, miles, 0));
        } else if (ct < at.STAR) {
            caption = "INTERSTELLAR TRANSIT";
            double k = Mth.clamp((ct - at.TRANSIT) / (double) (at.STAR - at.TRANSIT), 0.0, 1.0);
            detail = String.format(Locale.ROOT, "PROXIMA CENTAURI  %.2f LY", 4.24 * (1.0 - k * k));
        } else if (ct < (at.extended ? at.INSIDE : at.STAR + 48)) {
            // (SA-04A's drift past the star lasts 48 ticks; the long film skims its surface and climbs off it)
            caption = "PROXIMA CENTAURI";
            detail = "4.24 LIGHT YEARS";
        } else if (ct < at.RINGS) {
            caption = "DYSON SPHERE";
            detail = ct < at.IRIS ? "INTERIOR" : "APERTURE OPENING";
        } else if (ct < at.HOLD) {
            caption = "FIELD WINDING";
            detail = ct < at.JOLT0 ? "RINGS ALIGNING" : String.format(Locale.ROOT, "TENSION  %d%%", Math.round(at.tension(ct)));
        } else if (ct < at.SNAP) {
            caption = "HOLD";
            detail = String.format(Locale.ROOT, "TENSION  %d%%", Math.round(at.tension(ct)));
        } else if (ct < at.IMPLOSION) {
            caption = "FIELD BREAKING";
            detail = String.format(Locale.ROOT, "LINES  %d / %d", at.left(ct), ProximaCmeClock.LINES);
        } else if (ct < at.POINT - 4) {
            caption = "IMPLOSION";
            detail = "CORE COLLAPSE";
        } else if (ct < at.FIRE) {
            // the point and the bounce, under the plasma card: nothing else on the screen
            return null;
        } else if (ct < at.GATE && (ct < at.RELAY_SHOT || ct >= at.LEAVE_RELAY)) {
            caption = "FIRED";
            // (2026-12-17, C3, round 3, review: down to 0 as the shot ends at GATE, as SA-04A's countdowns reach 0 with their shot)
            double left = 4.24 * (1.0 - ProximaCmePlan.ramp(ct, at.FIRE, at.GATE));
            detail = String.format(Locale.ROOT, "EARTH  %.2f LY", left);
        } else if (ct < at.GATE) {
            // (2026-12-17, C3, round 3, the integrator: the relay now sends on the same beam, SA-04A's bands and head, so it is not narrowed;
            // once the film rides beside the next head it is FIRED again)
            caption = "RELAY LENS";
            // (2026-12-18, Fable, C3, round 4: no beam any more, it is thrown on; round 5: the helix is a flux rope, Adam's words lose "mass")
            detail = "FLUX ROPE RELAYED";
        } else if (ct < at.SHOCK) {
            caption = "EARTH";
            detail = ct < at.CATCH ? "FLUX ROPE INBOUND" : String.format(Locale.ROOT, "GATE LOAD  %d%%", Math.round(gateLoad(at, ct)));
        } else if (ct < at.GATE_FIRES) {
            caption = "SHOCK WAVE";
            detail = "GATE VENTING";
        } else if (ct < at.FLASH) {
            caption = "EARTH";
            // (2026-12-18, Fable, C3, round 4, the integrator: the gate no longer fires a shot. Review: from orbit it only starts to give, the
            // ball bulging out of the ring; the land lets it go, once, at PILLAR)
            detail = "GATE RELEASING";
        } else if (ct < at.PILLAR) {
            caption = "CME DETECTED";
            detail = "PROXIMA CENTAURI";
        } else if (ct < at.HUSH) {
            caption = "CME INBOUND";
            // 2026-12-18 (Fable, C3, round 4): no pillar any more; the mass's height over the land (its lowest point over the mark's ground)
            detail = small(massHeight(plan, ct), miles);
        } else if (ct < at.IMPACT) {
            caption = "\u00B7 \u00B7 \u00B7";
            detail = "";
        } else if (ct < Math.min(at.ORBIT, at.IMPACT + 32)) {
            caption = "IMPACT";
            detail = "GROUND ZERO";
        } else if (ct < at.WAVE_SHOT && at.extended) {
            caption = ct < at.ORBIT ? "IMPACT" : "ORBIT";
            detail = ct < at.ORBIT ? "GROUND ZERO" : "SECOND SHOCK WAVE";
        } else {
            caption = "SHOCK FRONT";
            detail = small(plan.waveRadius(ct), miles);
        }
        // the radio blackout, SA-04A's: the plasma's radio burst garbles the readouts, and now and then drops them out
        float garble = ct >= at.PILLAR && ct < at.IMPACT + 30 ? 0.3F + 0.3F * Mth.sin(ct * 0.7F) : 0.0F;
        int frame = (int) (ct * 3.0F);
        if (garble > 0.0F && hash(frame, 7) < garble * 0.35F) {
            return null;
        }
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
        // 2026-12-17 (Fable, C3, round 3): SA-04A has none; they stay for the extended film and for a viewer with Educational on
        if (!at.extended && !HalleyClientConfig.educational()) {
            return out;
        }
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
            // the relay lens heats white as the mass hits it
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
                new Edu(at.SNAP + 8, at.IMPLOSION - 4, SNAP_FACT), new Edu(at.FIRE + 24, at.CATCH + 2, FLUX_FACT),
                new Edu(at.CATCH + 4, at.GATE_FIRES, GATE_FACT), new Edu(at.ORBIT + 14, at.WAVE_SHOT - 2, AURORA_FACT)}
            // 2026-12-17 (Fable, C3, round 3): the first waits for the cards at the arrival (CmeTitle: PROXIMA CENTAURI, DYSON SPHERE)
            // (round 5: the flux rope's label over the ride, 3.6 s short / 9.8 s long, before the gate's)
            : new Edu[] {new Edu(at.STAR + 92, at.HOLD - 8, WIND_FACT), new Edu(at.HOLD + 12, at.IMPLOSION - 2, SNAP_FACT),
                new Edu(at.FIRE + 24, at.CATCH - 14, FLUX_FACT), new Edu(at.CATCH - 12, at.GATE_FIRES, GATE_FACT),
                new Edu(at.AFTER - 12, at.FILM_END - 12, AURORA_FACT)};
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

    /** How high the mass's lowest point is over the land at the mark at {@code ct}, 0 once it is down. */
    private static double massHeight(ProximaCmePlan plan, double ct) {
        return Math.max(0.0, ProximaCmeHeavens.massCentre(plan, ct).y - ProximaCmeHeavens.massRadius(plan, ct) - plan.target.y);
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

    private static void corner(GuiGraphicsExtractor g, int x, int y, int arm, int dx, int dy, int argb) {
        g.fill(Math.min(x, x + dx * arm), y, Math.max(x, x + dx * arm), y + dy, argb);
        g.fill(x, Math.min(y, y + dy * arm), x + dx, Math.max(y, y + dy * arm), argb);
    }
}
