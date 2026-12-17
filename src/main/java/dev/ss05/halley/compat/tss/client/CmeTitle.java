package dev.ss05.halley.compat.tss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import cyou.rimuru.rimulib.mc1211.client.text.TessType;
import dev.ss05.halley.ProximaCmeClock;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.jumbo.JumboFilmHud;
import dev.ss05.halley.client.proxima.ProximaCmeFx;
import dev.ss05.halley.client.proxima.ProximaCmeHud;
import dev.ss05.halley.world.Codenames;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME's title and scene cards (2026-12-17, task C3), in the remote's own lettering as {@link FilmTitle}'s,
 * its readouts and its educational labels (client/proxima/ProximaCmeHud lists them). Overlay units (710 high); ticks on the cast's clock.
 *
 * <p>2026-12-17 (Fable, C3, round 3; Adam: "try your best to replicate the original as much as possible"): the cards are SA-04A's
 * ({@link FilmTitle#centauri}, {@code dyson}, {@code proxima}), copied with their lengths (41, 36 and 31 ticks), sizes (0.07, 0.08 and 0.12 of
 * the height), colours, heat ramp and gradient rules, at SA-04A's times after the arrival and the flash (FilmTitle takes a ProximaFx and
 * is the home session's, so its numbers are copied here, not called). CORONAL MASS EJECTION stays in SA-04A's plasma lettering
 * ({@link FilmTitle#plasma}), as big as it fits across the frame.
 */
final class CmeTitle {
    /** The display face's cap height at scale 1, and the label and mono faces' (FilmTitle's CAP and SMALL_CAP). */
    private static final float CAP = 11.2F;
    private static final float SMALL_CAP = 6.65F;
    /** Where SA-04A's cards stand: low on the frame, over the captions (FilmTitle's PROXIMA_BASE). */
    private static final float PROXIMA_BASE = 0.72F;
    /** Proxima's crimson, top and foot (FilmTitle's FLARE_TOP, FLARE_FOOT). */
    private static final int FLARE_TOP = 0xFF4A6A;
    private static final int FLARE_FOOT = 0x8E0F2A;
    /** The code's tracking beside a title word (FilmTitle's Line.CODE_TRACKING). */
    private static final float CODE_TRACKING = 1.0F;
    /**
     * CORONAL MASS EJECTION's plasma: at most as big as SA-04 PROXIMA's word (0.12 of the height), and never wider than this much of the
     * frame, so it keeps clear of the edges; and how hard it shakes until the shot tears it apart (Adam asked for it bigger and shaking).
     */
    private static final float PLASMA_MAX = 0.12F;
    private static final float PLASMA_ACROSS = 0.86F;
    private static final float PLASMA_SHAKE = 0.05F;
    /** The plasma lettering's tracking (FilmTitle.plasma's). */
    private static final float PLASMA_TRACKING = 1.6F;
    /**
     * The educational labels' box, low on the left (the previz's .edu): its left edge and its foot (fractions of the width and height:
     * clear of the readouts above and of the caption on the bar's edge below), how wide its words may run (a third of the width),
     * their cap height and line spacing (fractions of the height), the box's padding.
     */
    private static final float EDU_LEFT = 0.032F;
    private static final float EDU_FOOT = 0.858F;
    private static final float EDU_WIDTH = 0.34F;
    private static final float EDU_CAP = 0.0118F;
    private static final float EDU_LINE = 0.0235F;
    private static final float EDU_PAD = 0.012F;
    private static final int EDU_TEXT = 0xEAF2F8;

    private CmeTitle() {
    }

    static void draw(GuiGraphics g, ProximaCmeFx fx, float ct, float weight, int w, int h) {
        float fade = Mth.clamp(weight * 1.6F - 0.3F, 0.0F, 1.0F);
        if (Float.isNaN(ct) || fade <= 0.01F || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return;
        }
        // the readouts are part of the film, as its captions: they do not wait on title_cards
        for (JumboFilmHud.Readout r : ProximaCmeHud.readouts(fx, ct, weight)) {
            TessType.draw(g, r.number() ? TessType.Face.MONO : TessType.Face.LABEL, r.text(), w * r.x(), h * r.y(), r.align(),
                h * r.cap() / SMALL_CAP, r.number() ? 1.0F : 2.5F, TessType.Paint.flat(0xFF000000 | r.rgb()), r.alpha(), 1.0F);
        }
        // nor do the educational labels: they wait only on the viewer's own Educational setting
        label(g, ProximaCmeHud.label(fx, ct, weight), w, h);
        if (!HalleyClientConfig.titleCards()) {
            return;
        }
        ProximaCmeClock at = fx.plan.at;
        // SA-04A's: PROXIMA CENTAURI 6 ticks after the arrival's white; DYSON SPHERE 7 after the iris starts to open, only in the extended
        // film. 2026-12-17 (Fable, C3, round 3, review): the short film shows it no more (as in CME 4): there it came under FIELD WINDING,
        // where SA-04A's card always sits under its caption DYSON SPHERE · APERTURE OPENING
        centauri(g, ct, at.STAR + 6.0F, fade, w, h);
        if (at.extended) {
            dyson(g, ct, at.IRIS + 7.0F, fade, w, h);
        }
        // its name in SA-04A's plasma lettering, as big as it fits, and shaking till the shot tears it apart (2026-12-17, Adam asked for it)
        FilmTitle.plasma(g, "CORONAL MASS EJECTION", ct, at.FIRE - 19.0F, at.FIRE, fade, plasmaSize(g, "CORONAL MASS EJECTION", w, h),
            PLASMA_SHAKE, w, h);
        // SA-04A's: 5 ticks after the flash, for 31 (its FLASH + 5 to FRONT)
        proxima(g, ct, at.FLASH + 5.0F, fade, w, h);
    }

    /**
     * 2026-12-17 (Fable, C3): an educational label, in a small dark box low on the left with the film's ink along its edge, its words
     * wrapped to a third of the width (the previz's .edu; Adam: "Short labels that point out the real science").
     */
    private static void label(GuiGraphics g, @Nullable ProximaCmeHud.Label label, int w, int h) {
        if (label == null || label.alpha() <= 0.004F) {
            return;
        }
        float scale = h * EDU_CAP / SMALL_CAP;
        List<String> lines = wrap(g, label.text(), scale, w * EDU_WIDTH);
        float pad = h * EDU_PAD;
        float line = h * EDU_LINE;
        float widest = 0.0F;
        for (String l : lines) {
            widest = Math.max(widest, TessType.width(g, TessType.Face.LABEL, l, scale, 1.0F));
        }
        int left = Math.round(w * EDU_LEFT);
        int foot = Math.round(h * EDU_FOOT);
        int top = Math.round(foot - lines.size() * line - 2.0F * pad + line * 0.35F);
        int right = Math.round(left + widest + 2.0F * pad);
        int shade = Math.round(0.55F * label.alpha() * 255.0F);
        g.fill(left, top, right, foot, shade << 24 | 0x05070A);
        g.fill(left, top, left + Math.max(1, Math.round(h * 0.003F)), foot,
            Math.round(0.9F * label.alpha() * 255.0F) << 24 | ProximaCmeHud.INK);
        float y = top + pad + h * EDU_CAP;
        for (String l : lines) {
            TessType.draw(g, TessType.Face.LABEL, l, left + pad * 1.4F, y, 0.0F, scale, 1.0F, TessType.Paint.flat(0xFF000000 | EDU_TEXT),
                label.alpha(), 1.0F);
            y += line;
        }
    }

    /** {@code text} broken at its spaces into lines no wider than {@code width} in the label face at {@code scale}. */
    private static List<String> wrap(GuiGraphics g, String text, float scale, float width) {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            String tried = current.isEmpty() ? word : current + " " + word;
            if (!current.isEmpty() && TessType.width(g, TessType.Face.LABEL, tried, scale, 1.0F) > width) {
                lines.add(current.toString());
                current = new StringBuilder(word);
            } else {
                current = new StringBuilder(tried);
            }
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }

    /**
     * The plasma words' cap height, of the screen's: {@link #PLASMA_MAX}, or less where the words would run wider than {@link #PLASMA_ACROSS}
     * of the frame (FilmTitle.plasma lays them out by letter widths plus its tracking, both in proportion to the size).
     */
    private static float plasmaSize(GuiGraphics g, String word, int w, int h) {
        float scale = 1.0F;
        float width = layout(g, word, scale, PLASMA_TRACKING, new float[word.length()]);
        if (width <= 0.0F) {
            return PLASMA_MAX;
        }
        // width at size s: width * (h * s / CAP)
        return Math.min(PLASMA_MAX, w * PLASMA_ACROSS * CAP / (width * h));
    }

    /**
     * PROXIMA CENTAURI as the film first sees the star in its shell (SA-04A's, 41 ticks from {@code in}): wide-tracked, each letter glowing
     * in out of a red blur, left to right, cooling to a warm white; a rule drawn out under it.
     */
    private static void centauri(GuiGraphics g, float ct, float in, float fade, int w, int h) {
        if (ct < in || ct > in + 41.0F) {
            return;
        }
        float cap = h * 0.07F;
        float scale = cap / CAP;
        float cx = w * 0.5F;
        float base = h * PROXIMA_BASE;
        String word = "PROXIMA CENTAURI";
        float[] xs = new float[word.length()];
        float width = layout(g, word, scale, 3.0F, xs);
        float shown = fade * window(ct, in, in + 8.0F, in + 32.0F, in + 41.0F);
        TessType.veil(g, cx, base - cap * 0.5F, width * 0.9F, cap * 1.5F, 0.35F * shown);
        TessType.draw(g, TessType.Face.LABEL, "RED DWARF \u00B7 M5.5 Ve \u00B7 4.24 LIGHT YEARS", cx, base - cap - h * 0.03F, 0.5F,
            scale * 0.32F, 3.0F, TessType.Paint.flat(0xFF000000 | 0xE9E1EE), 0.85F * shown, 1.0F);
        float half = w * 0.21F * smooth((ct - in - 6.0F) / 16.0F);
        TessType.rule(g, cx - half, cx + half, base + h * 0.02F, Math.max(1.0F, h * 0.003F),
            (u, v) -> 0xFF000000 | mix(0xFFECE2, 0xFF4A3C, Math.abs(u - 0.5F) * 2.0F), shown);
        for (int i = 0; i < word.length(); i++) {
            float q = smooth((ct - in - 0.9F * i) / 9.0F);
            if (q <= 0.0F || word.charAt(i) == ' ') {
                continue;
            }
            TessType.Paint warm = TessType.Paint.flat(0xFF000000 | mix(0xFF786E, 0xFFECE2, q));
            // the blur it glows in out of: a soft, larger red copy, fading as the letter sharpens
            letter(g, word.substring(i, i + 1), cx + xs[i], base + cap * 0.04F, scale * (1.0F + 0.25F * (1.0F - q)), 0.0F,
                TessType.Paint.flat(0xFF000000 | 0xFF463C), shown * 0.6F * (1.0F - q * 0.7F), 0.0F);
            letter(g, word.substring(i, i + 1), cx + xs[i], base, scale, 0.0F, warm, shown * q, 1.0F + 2.0F * (1.0F - q));
        }
    }

    /** DYSON SPHERE (SA-04A's, 36 ticks from {@code in}): steel letters sliding in from either side like panels. */
    private static void dyson(GuiGraphics g, float ct, float in, float fade, int w, int h) {
        if (ct < in || ct > in + 36.0F) {
            return;
        }
        float cap = h * 0.08F;
        float scale = cap / CAP;
        float cx = w * 0.5F;
        float base = h * PROXIMA_BASE;
        String word = "DYSON SPHERE";
        float[] xs = new float[word.length()];
        float width = layout(g, word, scale, 2.6F, xs);
        float shown = fade * window(ct, in, in + 5.0F, in + 28.0F, in + 36.0F);
        TessType.veil(g, cx, base - cap * 0.5F, width * 0.9F, cap * 1.5F, 0.35F * shown);
        TessType.draw(g, TessType.Face.LABEL, "STELLAR ENGINE \u00B7 980 PANELS", cx, base - cap - h * 0.03F, 0.5F, scale * 0.3F, 3.0F,
            TessType.Paint.flat(0xFF000000 | 0xE9E1EE), 0.85F * shown, 1.0F);
        float half = w * 0.15F * smooth((ct - in - 5.0F) / 12.0F);
        TessType.rule(g, cx - half, cx + half, base + h * 0.02F, Math.max(1.0F, h * 0.003F),
            (u, v) -> 0xFF000000 | mix(0xE6EAF2, 0xFF8C5A, Math.abs(u - 0.5F) * 2.0F), shown);
        TessType.Paint steel = (u, v) -> 0xFF000000 | mix(0xE6EAF2, 0x6A7080, v);
        for (int i = 0; i < word.length(); i++) {
            float q = 1.0F - cube(1.0F - clamp((ct - in - 0.7F * i) / 8.0F));
            if (q <= 0.0F) {
                continue;
            }
            float side = i % 2 == 0 ? -1.0F : 1.0F;
            letter(g, word.substring(i, i + 1), cx + xs[i] + side * (1.0F - q) * cap * 2.5F, base, scale, 0.0F, steel, shown * q, 1.0F);
        }
    }

    /**
     * SA-04B PROXIMA at the flash, as SA-04A's SA-04 PROXIMA (31 ticks from {@code in}), big: the code burns in first, then each letter
     * flares in white-hot and a little large, left to right, settling and burning down to crimson; a white-to-crimson rule drawn out under
     * it. Its label is the CME's (SA-04A's names its flare's class).
     */
    private static void proxima(GuiGraphics g, float ct, float in, float fade, int w, int h) {
        float out = in + 31.0F;
        if (ct < in || ct > out) {
            return;
        }
        float cap = h * 0.12F;
        float scale = cap / CAP;
        float cx = w * 0.5F;
        float base = h * PROXIMA_BASE;
        String word = "PROXIMA";
        float[] xs = new float[word.length()];
        float width = layout(g, word, scale, 2.4F, xs);
        // the code and the word on one baseline, centred together (FilmTitle's Line)
        float codeScale = scale * 0.42F;
        float codeWidth = TessType.width(g, TessType.Face.DISPLAY, Codenames.PROXIMA_CME, codeScale, CODE_TRACKING);
        float gap = cap * 0.4F;
        float total = codeWidth + gap + width;
        float codeLeft = cx - total * 0.5F;
        float wordCentre = codeLeft + codeWidth + gap + width * 0.5F;

        float shown = fade * window(ct, in, in + 4.0F, in + 24.0F, out);
        TessType.veil(g, cx, base - cap * 0.5F, total * 0.85F, cap * 1.4F, 0.4F * shown);
        TessType.draw(g, TessType.Face.LABEL, "CORONAL MASS EJECTION", cx, base - cap - h * 0.035F, 0.5F, scale * 0.28F, 3.0F, TessType.Paint.flat(0xFF000000 | 0xFFC8D2), 0.85F * shown, 1.0F);
        float half = w * 0.18F * smooth((ct - in - 5.0F) / 12.0F);
        TessType.rule(g, cx - half, cx + half, base + h * 0.02F, Math.max(1.0F, h * 0.003F),
            (u, v) -> 0xFF000000 | mix(0xFFFFFF, FLARE_FOOT, Math.abs(u - 0.5F) * 2.0F), shown);
        float codeIn = smooth((ct - in) / 6.0F);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(codeLeft, base, 0.0F);
        TessType.draw(g, TessType.Face.DISPLAY, Codenames.PROXIMA_CME, 0.0F, 0.0F, 0.0F, codeScale, CODE_TRACKING,
            TessType.Paint.flat(0xFF000000 | 0xFFB3C0), shown * codeIn, 1.2F);
        pose.popPose();
        for (int i = 0; i < word.length(); i++) {
            float q = smooth((ct - in - 1.0F - i) / 7.0F);
            if (q <= 0.0F) {
                continue;
            }
            float heat = 1.0F - smooth((ct - in - 6.0F - i) / 12.0F);
            float alpha = shown * q;
            String letter = word.substring(i, i + 1);
            float big = scale * (1.25F - 0.25F * q);
            if (heat > 0.05F) {
                letter(g, letter, wordCentre + xs[i], base + cap * 0.03F, big * 1.08F, 0.0F, TessType.Paint.flat(0xFF000000 | FLARE_TOP),
                    alpha * 0.45F * heat, 0.0F);
            }
            letter(g, letter, wordCentre + xs[i], base, big, 0.0F, flare(heat), alpha, 1.0F + heat);
        }
    }

    // ---- Helpers (FilmTitle's, copied). -----------------------------------------------------------------------------------------

    /** Each letter's centre, from the word's centre, into {@code xs}; returns the word's width. */
    private static float layout(GuiGraphics g, String word, float scale, float tracking, float[] xs) {
        float x = 0.0F;
        for (int i = 0; i < word.length(); i++) {
            float lw = TessType.width(g, TessType.Face.DISPLAY, word.substring(i, i + 1), scale, 0.0F);
            xs[i] = x + lw * 0.5F;
            x += lw + (i < word.length() - 1 ? tracking * scale : 0.0F);
        }
        for (int i = 0; i < xs.length; i++) {
            xs[i] -= x * 0.5F;
        }
        return x;
    }

    /** One letter centred on {@code x}, its baseline on {@code y}, turned {@code degrees} about its middle. */
    private static void letter(GuiGraphics g, String letter, float x, float y, float scale, float degrees, TessType.Paint paint,
                               float alpha, float halo) {
        if (alpha <= 0.004F) {
            return;
        }
        PoseStack pose = g.pose();
        pose.pushPose();
        float middle = CAP * scale * 0.5F;
        pose.translate(x, y - middle, 0.0F);
        if (degrees != 0.0F) {
            pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        }
        TessType.draw(g, TessType.Face.DISPLAY, letter, 0.0F, middle, 0.5F, scale, 0.0F, paint, alpha, halo);
        pose.popPose();
    }

    /** White-hot while {@code heat} is 1, burning down to crimson at 0. */
    private static TessType.Paint flare(float heat) {
        return (u, v) -> 0xFF000000 | mix(mix(FLARE_TOP, FLARE_FOOT, v), mix(0xFFFFFF, 0xFFD0DA, v), heat);
    }

    /** Up from {@code a} to {@code b}, held, down from {@code c} to {@code d}, eased. */
    private static float window(float t, float a, float b, float c, float d) {
        return smooth((t - a) / (b - a)) * (1.0F - smooth((t - c) / (d - c)));
    }

    private static int mix(int a, int b, float k) {
        k = clamp(k);
        int r = (int) Mth.lerp(k, a >> 16 & 0xFF, b >> 16 & 0xFF);
        int gr = (int) Mth.lerp(k, a >> 8 & 0xFF, b >> 8 & 0xFF);
        int bl = (int) Mth.lerp(k, a & 0xFF, b & 0xFF);
        return r << 16 | gr << 8 | bl;
    }

    private static float cube(float k) {
        return k * k * k;
    }

    private static float clamp(float k) {
        return Mth.clamp(k, 0.0F, 1.0F);
    }

    private static float smooth(float x) {
        float k = clamp(x);
        return k * k * (3.0F - 2.0F * k);
    }
}
