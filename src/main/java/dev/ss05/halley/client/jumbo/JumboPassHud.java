package dev.ss05.halley.client.jumbo;

import dev.ss05.halley.JumboPass;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.jumbo.JumboFilmHud.Readout;
import dev.ss05.halley.client.proxima.ProximaHud;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/**
 * <b>FABLE'S FILE.</b> The flat layer of LET IT PASS's film (2026-12-16, task L1; the previz's words and ticks): the bars,
 * the punches that hide the cuts to and from space, the captions and the readouts. Like {@link JumboFilmHud} it may not name
 * RimuLib, so the words are only listed here and drawn by compat/tss/client/FilmTitle.jumboPass, which has the cards too.
 * {@code s} is world ticks since L was pressed.
 */
public final class JumboPassHud {
    private static final int ALARM = 0xFF9A6A;
    private static final float READ_X = 0.925F;
    /** Whether this film is on this player's screen now (JumboHud keeps its own line off it). */
    public static boolean watching;

    private JumboPassHud() {
    }

    public static void film(GuiGraphicsExtractor g, float s, float weight, int w, int h) {
        float fade = FilmView.shows(FilmView.JUMBO) ? JumboFilmHud.fade(weight) : 0.0F;
        if (fade <= 0.01F) {
            return;
        }
        // a shade under the caption: in the first run the Earth's clouds swallowed it
        ProximaHud.Caption words = caption(s, weight);
        if (words != null && words.alpha() > 0.01F) {
            g.fillGradient(0, (int) (h * 0.78F), w, h, 0, (int) (words.alpha() * 0.8F * 255.0F) << 24);
        }
        JumboFilmHud.fill(g, w, h, 0xE6F0FF, JumboFilmHud.punch(s, JumboPass.SPACE_THAW, 4.0F) * 0.85F * fade);
        JumboFilmHud.fill(g, w, h, 0xFFF4E2, JumboFilmHud.punch(s, JumboPass.WINDUP, 4.0F) * 0.8F * fade);
        JumboFilmHud.fill(g, w, h, 0xFFF4E2, JumboFilmHud.punch(s, JumboPass.SPACE_WAVE, 6.0F) * fade);
        JumboFilmHud.fill(g, w, h, 0xFFF4E2, JumboFilmHud.punch(s, JumboPass.DAY, 5.0F) * 0.9F * fade);
        int bar = (int) (h * 0.055F * Mth.clamp(s / 8.0F, 0.0F, 1.0F) * fade);
        int a = (int) (fade * 255.0F);
        if (bar > 0) {
            g.fill(0, 0, w, bar, (int) (a * 0.92F) << 24);
            g.fill(0, h - bar, w, h, (int) (a * 0.92F) << 24);
        }
        int ink = a << 24 | JumboFilmHud.INK;
        int m = 12 + bar;
        JumboFilmHud.corner(g, 12, m, 22, 1, 1, ink);
        JumboFilmHud.corner(g, w - 12, m, 22, -1, 1, ink);
        JumboFilmHud.corner(g, 12, h - m, 22, 1, -1, ink);
        JumboFilmHud.corner(g, w - 12, h - m, 22, -1, -1, ink);
        // the push's charge as a bar under its number
        float shown = charging(s) * fade;
        if (shown > 0.01F) {
            int x1 = Math.round(w * READ_X);
            int x0 = x1 - Math.round(w * 0.156F);
            int y0 = Math.round(h * 0.236F);
            int y1 = y0 + Math.max(2, Math.round(h * 0.007F));
            double charge = JumboPass.charge(s);
            g.fill(x0, y0, x1, y1, (int) (shown * 0.25F * 255.0F) << 24 | 0xFFFFFF);
            g.fill(x0, y0, x0 + (int) Math.round((x1 - x0) * charge), y1,
                (int) (shown * 255.0F) << 24 | (charge >= 0.85 ? ALARM : JumboFilmHud.PALE));
        }
    }

    private static float charging(float s) {
        return JumboFilmHud.inOut(s, 106.0F, JumboPass.PUSH, 5.0F);
    }

    public static ProximaHud.@Nullable Caption caption(float s, float weight) {
        float fade = FilmView.shows(FilmView.JUMBO) ? JumboFilmHud.fade(weight) : 0.0F;
        if (fade <= 0.01F) {
            return null;
        }
        if (s >= 42.0F && s < 96.0F) {
            return of("Its own speed comes back with its time: 30 km/s", "the remote never carried it, it only held it still", s, 42, 96, fade);
        }
        if (s >= JumboPass.PUSH + 9 && s < JumboPass.SPACE_WAVE - 2) {
            return of("PUSH: 1.9 x 10^27 kg x 10 km/s", "momentum = mass x speed", s, JumboPass.PUSH + 9, JumboPass.SPACE_WAVE - 2, fade);
        }
        if (s >= 240.0F && s < 304.0F) {
            return of("The air takes the push too", "in 2022 the Hunga Tonga eruption's pressure wave really did run round the Earth",
                s, 240, 304, fade);
        }
        if (s >= 316.0F && s < 364.0F) {
            // 1.9e27 kg pushed to 10 km/s is 9.5e34 J; the Sun gives out 3.8e26 W, so 250 s of it
            return of("That push = the Sun's whole output for 4 minutes", "9.5 x 10^34 joules, enough to bend its path by 18 degrees",
                s, 316, 364, fade);
        }
        return null;
    }

    private static ProximaHud.Caption of(String caption, String detail, float s, float from, float to, float fade) {
        return new ProximaHud.Caption(caption, detail, fade * JumboFilmHud.inOut(s, from, to, 7.0F));
    }

    public static List<Readout> readouts(float s, float weight) {
        List<Readout> list = new ArrayList<>();
        float fade = FilmView.shows(FilmView.JUMBO) ? JumboFilmHud.fade(weight) : 0.0F;
        if (fade <= 0.01F) {
            return list;
        }
        float held = (1.0F - Mth.clamp((s - 24.0F) / 5.0F, 0.0F, 1.0F)) * fade;
        if (held > 0.01F) {
            list.add(new Readout("SA-03B \u00B7 JuMBO \u00B7 FROZEN " + JumboState.countAtPass(), 0.075F, 0.90F, 0.0F, 0.020F, false,
                0xE6F0FF, held));
        }
        float charge = charging(s) * fade;
        if (charge > 0.01F) {
            int percent = (int) Math.round(JumboPass.charge(s) * 100.0);
            list.add(new Readout("PUSH CHARGE", READ_X, 0.158F, 1.0F, 0.016F, false, JumboFilmHud.INK, charge));
            list.add(new Readout(percent + "%", READ_X, 0.219F, 1.0F, 0.042F, true, percent >= 85 ? ALARM : JumboFilmHud.PALE, charge));
        }
        float far = JumboFilmHud.inOut(s, 314.0F, JumboPass.DAY - 4, 6.0F) * fade;
        if (far > 0.01F) {
            list.add(new Readout("DISTANCE", READ_X, 0.158F, 1.0F, 0.016F, false, JumboFilmHud.INK, far));
            list.add(new Readout(Math.round(JumboPassCosmos.distance(s)) + " Earth radii", READ_X, 0.211F, 1.0F, 0.034F, true,
                JumboFilmHud.PALE, far));
            list.add(new Readout("shown thousands of times faster", READ_X, 0.245F, 1.0F, 0.014F, false, JumboFilmHud.PALE, far * 0.8F));
        }
        float day = JumboFilmHud.inOut(s, 374.0F, JumboPass.HAND - 2, 6.0F) * fade;
        if (day > 0.01F) {
            // the day's length as Earth spins up again: 24 h over how much of its spin is back
            double spin = JumboPass.smooth((s - 378.0) / 44.0);
            boolean still = spin < 0.02;
            String text = still ? "STOPPED" : spin > 0.985 ? "24 h 00 m" : Math.round(24.0 / spin) + " h";
            list.add(new Readout("DAY LENGTH", READ_X, 0.158F, 1.0F, 0.016F, false, JumboFilmHud.INK, day));
            list.add(new Readout(text, READ_X, 0.215F, 1.0F, 0.038F, true, still ? 0xFF8A66 : JumboFilmHud.PALE, day));
        }
        return list;
    }
}
