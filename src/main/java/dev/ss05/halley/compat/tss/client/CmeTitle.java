package dev.ss05.halley.compat.tss.client;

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
 * its readouts and its educational labels (client/proxima/ProximaCmeHud lists them). The approved previz's titles
 * ({@code RETURN/previz/C2b}, story.js and film.js): PROXIMA CENTAURI glowing in out of a blur, DYSON SPHERE sliding in from both
 * sides (the extended film only: the short one comes upon the sphere already winding), CORONAL MASS EJECTION in plasma just before the
 * shot, and SA-04B PROXIMA, its letters heating from dull red to white, then cooling to a bright rose. Overlay units (710 high); ticks
 * are the previz's seconds x 20, on the cast's clock.
 */
final class CmeTitle {
    /** The display face's cap height at scale 1, and the label and mono faces' (FilmTitle's CAP and SMALL_CAP). */
    private static final float CAP = 11.2F;
    private static final float SMALL_CAP = 6.65F;
    /** The cards' baseline, low on the frame over the captions (the previz's titles stand 22 % up from the foot). */
    private static final float BASE = 0.73F;
    /** The word's cap height on the small scene cards and the big title (the previz's 3.4 and 5.3 of a hundredth of the width). */
    private static final float SMALL = 0.05F;
    private static final float BIG = 0.078F;
    /** The words' tracking (the previz's .14 em) and the labels' (.32 em), in each face's own units. */
    private static final float WORD_TRACKING = 2.2F;
    private static final float LABEL_TRACKING = 3.0F;
    /** The previz's colours: the first card's warm white, the second's, the labels', the rule's and the code's. */
    private static final int CENTAURI = 0xFFE0D6;
    private static final int DYSON = 0xE6EAF2;
    private static final int LABEL = 0xE6ECF2;
    private static final int RULE = 0xCFE3F5;
    private static final int CODE = 0xFFB3C0;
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
        // the long film's card stands over the climb off the star; the short one's as it slows in on the sphere
        centauri(g, ct, at.STAR + (at.extended ? 14.0F : 24.0F), fade, w, h);
        if (at.extended) {
            dyson(g, ct, at.OUT + 36.0F, fade, w, h);
        }
        // its name in SA-04A's plasma lettering, bigger, and shaking till the shot tears it apart (2026-12-17, Adam asked for it)
        FilmTitle.plasma(g, "CORONAL MASS EJECTION", ct, at.FIRE - 19.0F, at.FIRE, fade, 0.082F, 0.05F, w, h);
        proxima(g, ct, at.FLASH + (at.extended ? 10.0F : 8.0F), at.extended ? 72.0F : 60.0F, fade, w, h);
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

    /** PROXIMA CENTAURI (76 ticks from {@code in}): each letter sharpening out of a blur, left to right, in a warm white. */
    private static void centauri(GuiGraphics g, float ct, float in, float fade, int w, int h) {
        float out = in + 76.0F;
        float shown = fade * shown(ct, in, out);
        if (shown <= 0.004F) {
            return;
        }
        String word = "PROXIMA CENTAURI";
        Card card = card(g, word, "RED DWARF \u00B7 M5.5 Ve \u00B7 4.24 LIGHT YEARS", ct, in, shown, SMALL, w, h);
        for (int i = 0; i < word.length(); i++) {
            float q = smooth((ct - in - 0.9F * i) / 10.0F);
            if (q <= 0.0F || word.charAt(i) == ' ') {
                continue;
            }
            String letter = word.substring(i, i + 1);
            float x = card.centre + card.xs[i];
            // the blur it comes out of: a soft, larger copy, fading as the letter sharpens
            letter(g, letter, x, card.base, card.scale, 1.0F + 0.25F * (1.0F - q), TessType.Paint.flat(0xFF000000 | CENTAURI),
                shown * 0.5F * (1.0F - q), 2.5F);
            letter(g, letter, x, card.base, card.scale, 1.0F, TessType.Paint.flat(0xFF000000 | CENTAURI), shown * q, 1.0F);
        }
    }

    /** DYSON SPHERE (80 ticks from {@code in}): the letters sliding in from either side by turns, like panels closing. */
    private static void dyson(GuiGraphics g, float ct, float in, float fade, int w, int h) {
        float out = in + 80.0F;
        float shown = fade * shown(ct, in, out);
        if (shown <= 0.004F) {
            return;
        }
        String word = "DYSON SPHERE";
        Card card = card(g, word, "STELLAR ENGINE \u00B7 980 PANELS \u00B7 160 COLLECTORS", ct, in, shown, SMALL, w, h);
        for (int i = 0; i < word.length(); i++) {
            float q = out3((ct - in - 0.7F * i) / 9.0F);
            if (q <= 0.0F || word.charAt(i) == ' ') {
                continue;
            }
            float side = i % 2 == 1 ? 1.0F : -1.0F;
            letter(g, word.substring(i, i + 1), card.centre + card.xs[i] + side * (1.0F - q) * w * 0.09F, card.base, card.scale, 1.0F,
                TessType.Paint.flat(0xFF000000 | DYSON), shown * q, 1.0F);
        }
    }

    /**
     * SA-04B PROXIMA ({@code lasts} ticks from {@code in}), big: the code first, then each letter coming in a little large and dull red,
     * heating to white-hot, then cooling to a bright rose, left to right; a glow round each that is wide while it is hot.
     */
    private static void proxima(GuiGraphics g, float ct, float in, float lasts, float fade, int w, int h) {
        float out = in + lasts;
        float shown = fade * shown(ct, in, out);
        if (shown <= 0.004F) {
            return;
        }
        String word = "PROXIMA";
        Card card = card(g, word, "CORONAL MASS EJECTION", ct, in, shown, BIG, w, h);
        float codeScale = card.scale * 0.42F;
        float codeWidth = TessType.width(g, TessType.Face.DISPLAY, Codenames.PROXIMA_CME, codeScale, 1.0F);
        float gap = codeScale * CAP;
        // the code and the word stand on one baseline, centred together
        float wordLeft = w * 0.5F - (codeWidth + gap + card.width) * 0.5F + codeWidth + gap;
        float wordCentre = wordLeft + card.width * 0.5F;
        TessType.draw(g, TessType.Face.DISPLAY, Codenames.PROXIMA_CME, wordLeft - gap - codeWidth, card.base, 0.0F, codeScale, 1.0F,
            TessType.Paint.flat(0xFF000000 | CODE), shown * smooth((ct - in) / 8.0F), 1.2F);
        for (int i = 0; i < word.length(); i++) {
            float q = smooth((ct - in - 1.2F * i) / 10.0F);
            if (q <= 0.0F) {
                continue;
            }
            float hot = smooth((ct - in - 4.0F - 1.2F * i) / 16.0F);
            float cool = smooth((ct - in - 28.0F - 1.2F * i) / 20.0F);
            int green = Math.round(Mth.lerp(cool, Mth.lerp(hot, 40.0F, 255.0F), 96.0F));
            int blue = Math.round(Mth.lerp(cool, Mth.lerp(hot, 30.0F, 245.0F), 120.0F));
            int colour = 0xFF0000 | green << 8 | blue;
            int glow = 0xFF0000 | Math.round(Mth.lerp(cool, 120.0F, 50.0F)) << 8 | 70;
            String letter = word.substring(i, i + 1);
            float x = wordCentre + card.xs[i];
            float big = Mth.lerp(q, 1.22F, 1.0F);
            letter(g, letter, x, card.base, card.scale, big * (1.0F + 0.12F * (1.0F - cool)), TessType.Paint.flat(0xFF000000 | glow),
                shown * q * 0.8F * (0.35F + 0.65F * (1.0F - cool)), 1.0F + 1.5F * (1.0F - cool));
            letter(g, letter, x, card.base, card.scale, big, TessType.Paint.flat(0xFF000000 | colour), shown * q, 1.0F + (1.0F - cool));
        }
    }

    /** A card's frame, laid out once: its veil, its label above, its rule growing under it; then where its letters stand. */
    private record Card(float scale, float base, float centre, float width, float[] xs) {
    }

    private static Card card(GuiGraphics g, String word, String label, float ct, float in, float shown, float cap, int w, int h) {
        float scale = h * cap / CAP;
        float base = h * BASE;
        float centre = w * 0.5F;
        float[] xs = new float[word.length()];
        float width = layout(g, word, scale, xs);
        TessType.veil(g, centre, base - h * cap * 0.5F, width * 0.95F, h * cap * 1.6F, 0.3F * shown);
        TessType.draw(g, TessType.Face.LABEL, label, centre, base - h * cap - h * 0.03F, 0.5F, h * 0.0135F / SMALL_CAP, LABEL_TRACKING,
            TessType.Paint.flat(0xFF000000 | LABEL), shown * smooth((ct - in - 4.0F) / 10.0F), 1.0F);
        // the rule: a third of the frame's width at its longest (the previz's 36 %), drawn out from the middle
        float half = w * 0.18F * smooth((ct - in - 7.0F) / 19.0F);
        if (half > 0.5F) {
            TessType.rule(g, centre - half, centre + half, base + h * 0.025F, Math.max(1.0F, h * 0.0015F),
                TessType.Paint.flat(0xFF000000 | RULE), 0.7F * shown);
        }
        return new Card(scale, base, centre, width, xs);
    }

    /** How strongly a card shows: in over 6 ticks, out over its last 9 (the previz's drawTitles). */
    private static float shown(float ct, float in, float out) {
        if (ct < in || ct > out) {
            return 0.0F;
        }
        return Math.min(smooth((ct - in) / 6.0F), 1.0F - smooth((ct - (out - 9.0F)) / 9.0F));
    }

    /** Each letter's centre, from the word's centre, into {@code xs}; returns the word's width. */
    private static float layout(GuiGraphics g, String word, float scale, float[] xs) {
        float x = 0.0F;
        for (int i = 0; i < word.length(); i++) {
            float lw = TessType.width(g, TessType.Face.DISPLAY, word.substring(i, i + 1), scale, 0.0F);
            xs[i] = x + lw * 0.5F;
            x += lw + (i < word.length() - 1 ? WORD_TRACKING * scale : 0.0F);
        }
        for (int i = 0; i < xs.length; i++) {
            xs[i] -= x * 0.5F;
        }
        return x;
    }

    /** One letter centred on {@code x}, set at {@code scale} on the baseline {@code y}, then grown by {@code grow} about its middle. */
    private static void letter(GuiGraphics g, String letter, float x, float y, float scale, float grow, TessType.Paint paint, float alpha,
                               float halo) {
        if (alpha <= 0.004F) {
            return;
        }
        float lower = CAP * scale * (grow - 1.0F) * 0.5F;
        TessType.draw(g, TessType.Face.DISPLAY, letter, x, y + lower, 0.5F, scale * grow, 0.0F, paint, alpha, halo);
    }

    private static float out3(float x) {
        float k = 1.0F - Mth.clamp(x, 0.0F, 1.0F);
        return 1.0F - k * k * k;
    }

    private static float smooth(float x) {
        float k = Mth.clamp(x, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }
}
