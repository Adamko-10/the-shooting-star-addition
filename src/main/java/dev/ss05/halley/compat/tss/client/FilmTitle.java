package dev.ss05.halley.compat.tss.client;

import org.joml.Matrix3x2fStack;
import dev.ss05.halley.client.HalleyClientConfig;
import cyou.rimuru.rimulib.client.text.TessType;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.MoonPlan;
import dev.ss05.halley.ProximaPlan;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.HalleyFx;
import dev.ss05.halley.client.HalleyHud;
import dev.ss05.halley.client.film.JumboStoryboard;
import dev.ss05.halley.client.jumbo.JumboFilmHud;
import dev.ss05.halley.client.jumbo.JumboHud;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.proxima.ProximaCmeHud;
import dev.ss05.halley.client.proxima.ProximaFx;
import dev.ss05.halley.client.proxima.ProximaHud;
import dev.ss05.halley.client.roche.RocheFx;
import dev.ss05.halley.client.roche.RocheHud;
import dev.ss05.halley.client.film.RocheShots;
import dev.ss05.halley.world.Codenames;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The skill's name across its film at the moment it is revealed, the way The Shooting Star 1.5's films title their
 * own skills (asked for on CurseForge): HALLEY as the comet first hangs over the horizon (shot 4), LUNA as the moon
 * cracks open (shot 2). Letter by letter in RimuLib's display type, the remote's own lettering; none of The Shooting
 * Star's assets. Their own setting, title_cards (on by default; RimuLib's legacy film style used to hide them, as it
 * hides The Shooting Star's titles: the user plays with it on). Overlay units (710 high).
 */
final class FilmTitle {
    /** The display face's cap height at scale 1 (RimuLib: its size 16 x 0.7). */
    private static final float CAP = 11.2F;

    /**
     * Proxima's caption and readout over its lower letterbox bar (client/proxima/ProximaHud builds them): the caption
     * tracked wide, the readout in the fixed-width face, so changing numbers don't make it shuffle.
     */
    static void caption(GuiGraphicsExtractor g, ProximaHud.@Nullable Caption c, int w, int h) {
        caption(g, c, w, h, ProximaHud.CRIMSON, ProximaHud.PALE);
    }

    /** A film's caption and readout in its own colours (2.0.0: Roche's ice blue). */
    static void caption(GuiGraphicsExtractor g, ProximaHud.@Nullable Caption c, int w, int h, int ink, int pale) {
        if (c == null || c.alpha() <= 0.01F) {
            return;
        }
        // 2026-12-16 (Fable; Adam's pick "Bigger in all films"): measured by these two faces' own cap. It was divided by
        // the titles' CAP, which drew every film's caption at about 0.6 of the height given here
        float scale = h * 0.0145F / SMALL_CAP;
        float y = h * 0.895F;
        // 2026-12-22 (Roche's polish): a soft dark strip behind both lines: over snow or grass they could not be read; over space
        // it is not seen
        boolean two = !c.detail().isEmpty();
        float wide = Math.max(TessType.width(g, TessType.Face.LABEL, c.caption(), scale, 2.5F),
            two ? TessType.width(g, TessType.Face.MONO, c.detail(), scale * 0.8F, 1.0F) : 0.0F);
        // (2.0.1, after its test: full from over the capitals to under the last line's tails. Its soft edges lay across both lines)
        strip(g, w * 0.5F, wide * 0.5F, h * 0.876F, h * (two ? 0.926F : 0.9F), h, STRIP * c.alpha());
        TessType.draw(g, TessType.Face.LABEL, c.caption(), w * 0.5F, y, 0.5F, scale, 2.5F,
            TessType.Paint.flat(0xFF000000 | ink), c.alpha(), 1.0F);
        TessType.draw(g, TessType.Face.MONO, c.detail(), w * 0.5F, y + h * 0.026F, 0.5F, scale * 0.8F, 1.0F,
            TessType.Paint.flat(0xFF000000 | pale), c.alpha() * 0.8F, 1.0F);
    }

    /** How dark the captions' strip is behind the letters: white snow becomes a dark grey (0.58 left it a mid grey). */
    private static final float STRIP = 0.76F;
    /** How far it fades out over and under the letters (under them only to the letterbox bar) and to the sides, of the frame's height. */
    private static final float STRIP_OVER = 0.034F;
    private static final float STRIP_UNDER = 0.019F;
    private static final float STRIP_SIDE = 0.07F;

    /**
     * A dark strip, as dark as {@code alpha} from {@code top} to {@code foot} and {@code half} to either side of {@code cx}; all of
     * its fading lies outside that, so that no letter stands in it.
     */
    private static void strip(GuiGraphicsExtractor g, float cx, float half, float top, float foot, int h, float alpha) {
        column(g, cx - half, cx + half, top, foot, h, alpha);
        int steps = 20;
        float side = h * STRIP_SIDE / steps;
        for (int i = 0; i < steps; i++) {
            float in = half + side * i;
            float a = alpha * (1.0F - smooth((i + 0.5F) / steps));
            column(g, cx - in - side, cx - in, top, foot, h, a);
            column(g, cx + in, cx + in + side, top, foot, h, a);
        }
    }

    /** One upright slice of the strip, with its soft ends. */
    private static void column(GuiGraphicsExtractor g, float left, float right, float top, float foot, int h, float alpha) {
        int x0 = Math.round(left);
        int x1 = Math.round(right);
        int y0 = Math.round(top);
        int y1 = Math.round(foot);
        if (x1 <= x0 || dark(alpha) == dark(0.0F)) {
            return;
        }
        g.fill(x0, y0, x1, y1, dark(alpha));
        int parts = 3;
        for (int i = 0; i < parts; i++) {
            float near = (float) i / parts;
            float far = (float) (i + 1) / parts;
            int a = dark(alpha * (1.0F - smooth(near)));
            int b = dark(alpha * (1.0F - smooth(far)));
            g.fillGradient(x0, y0 - Math.round(h * STRIP_OVER * far), x1, y0 - Math.round(h * STRIP_OVER * near), b, a);
            g.fillGradient(x0, y1 + Math.round(h * STRIP_UNDER * near), x1, y1 + Math.round(h * STRIP_UNDER * far), a, b);
        }
    }

    private static int dark(float alpha) {
        return Math.round(alpha * 255.0F) << 24 | 0x05070A;
    }

    // Halley: shot 4 (ticks 64-122), the telephoto of the comet over the horizon.
    static final float HALLEY_IN = 74.0F;
    static final float HALLEY_OUT = 104.0F;
    static final float HALLEY_END = 114.0F;
    // Luna: shot 2, from the moon cracking open to it tearing loose (the shot cuts at FALL + 12).
    static final float LUNA_IN = MoonPlan.BREAK + 4.0F;
    static final float LUNA_OUT = MoonPlan.FALL + 2.0F;
    static final float LUNA_END = MoonPlan.FALL + 12.0F;

    private static final int ICE = 0x6FE8FF;
    private static final int PALE = 0xE2FBFF;
    private static final int HOT_TOP = 0xFFF1C4;
    private static final int HOT_FOOT = 0xFF6A1E;
    private static final int COOL_TOP = 0xF4F0EA;
    private static final int COOL_FOOT = 0xB4ACA0;
    private static final int GOLD = 0xFFB347;

    private FilmTitle() {
    }

    /** HALLEY: the letters streak in like small comets from high on the right, lock with a flash, then sublimate away. */
    static void halley(GuiGraphicsExtractor g, HalleyFx fx, float partial, int w, int h, HalleyHud.Projector project) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        if (Float.isNaN(ct) || ct < HALLEY_IN || ct > HALLEY_END || fade <= 0.01F || !HalleyClientConfig.titleCards()) {
            return;
        }
        float cap = h * 0.1F;
        float scale = cap / CAP;
        float[] comet = project.project(fx.plan.comet(ct));
        float cx = comet != null ? Mth.clamp(comet[0], w * 0.32F, w * 0.68F) : w * 0.5F;
        // under the comet (its tails rise above it), clear of its range readout beside it
        float base = Mth.clamp((comet != null ? comet[1] : h * 0.45F) + h * 0.12F + cap, h * 0.3F + cap, h * 0.82F);
        String word = "HALLEY";
        float tracking = 1.5F;
        float[] xs = new float[word.length()];
        float width = layout(g, word, scale, tracking, xs);
        Line line = new Line(g, Codenames.HALLEY, scale, cap, width, cx);

        float shown = fade * clamp((ct - HALLEY_IN) / 4.0F) * (1.0F - clamp((ct - HALLEY_OUT) / 10.0F));
        TessType.veil(g, cx, base - cap * 0.5F, line.total * 0.8F, cap * 1.4F, 0.4F * shown);
        TessType.draw(g, TessType.Face.LABEL, "1P/HALLEY  ·  PERIODIC COMET", cx, base - cap - h * 0.035F, 0.5F, scale * 0.3F, 2.5F,
            TessType.Paint.flat(0xFF000000 | PALE), 0.85F * shown, 1.0F);
        // the code name first, flickering on like a readout, then sublimating with the word
        float codeLeave = clamp((ct - HALLEY_OUT) / 6.0F);
        float codeIn = clamp((ct - HALLEY_IN) / 3.0F) * (ct < HALLEY_IN + 4.0F && (int) (ct * 3.0F) % 3 == 0 ? 0.35F : 1.0F);
        TessType.draw(g, TessType.Face.DISPLAY, Codenames.HALLEY, line.codeLeft, base - codeLeave * codeLeave * cap * 0.5F, 0.0F,
            line.codeScale, Line.CODE_TRACKING, TessType.Paint.flat(0xFF000000 | ICE), fade * codeIn * (1.0F - codeLeave), 1.2F);
        cx = line.wordCentre;
        float grow = clamp((ct - HALLEY_IN - 4.0F) / 10.0F);
        float half = line.total * 0.56F * grow * (2.0F - grow);
        TessType.rule(g, line.centre - half, line.centre + half, base + h * 0.018F, Math.max(1.0F, h * 0.003F),
            (u, v) -> 0xFF000000 | mix(ICE, PALE, 1.0F - Math.abs(u - 0.5F) * 2.0F), shown);

        // the way the letters come in from (screen y runs down), and how far they start out
        float dx = 0.8F;
        float dy = -0.6F;
        float reach = h * 0.55F;
        for (int i = 0; i < word.length(); i++) {
            float start = HALLEY_IN + 1.3F * i;
            if (ct < start) {
                continue;
            }
            float fly = clamp((ct - start) / 6.0F);
            float eased = 1.0F - cube(1.0F - fly);
            float away = (1.0F - eased) * reach;
            float locked = ct - (start + 6.0F);
            float flash = locked >= 0.0F ? (float) Math.exp(-locked / 1.6F) : 0.75F;
            float leave = clamp((ct - (HALLEY_OUT + 0.8F * i)) / 6.0F);
            float x = cx + xs[i] + dx * away;
            float y = base + dy * away - leave * leave * cap * 0.9F;
            float alpha = fade * Math.min(1.0F, fly * 3.0F) * (1.0F - leave);
            TessType.Paint ice = ice(flash);
            String letter = word.substring(i, i + 1);
            // the streak: fading copies behind it while it flies, a trail of vapour below it as it sublimates
            for (int k = 4; k >= 1; k--) {
                float back = (float) Math.sqrt(1.0F - eased) * h * 0.05F * k;
                float vapour = leave * cap * 0.22F * k;
                float a = alpha * 0.45F * (1.0F - k / 5.0F) * Math.min(1.0F, Math.max((1.0F - eased) * 3.0F, leave * 2.0F));
                letter(g, letter, x + dx * back, y + dy * back + vapour, scale, 0.0F, ice, a, 0.0F);
            }
            letter(g, letter, x, y, scale, 0.0F, ice, alpha, 1.5F);
        }
    }

    /**
     * LUNA: the letters crack in from the middle outward, glowing molten and shuddering as the moon does, cool to the
     * moon's grey, then drop away and burn up as it tears loose and falls.
     */
    static void luna(GuiGraphicsExtractor g, MoonFx fx, float partial, int w, int h, HalleyHud.@Nullable Projector project) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        if (Float.isNaN(ct) || ct < LUNA_IN || ct > LUNA_END || fade <= 0.01F || !HalleyClientConfig.titleCards()) {
            return;
        }
        float cap = h * 0.11F;
        float scale = cap / CAP;
        Vec3 moon = fx.plan.centre(ct);
        float[] at = project != null ? project.project(moon) : null;
        float above = h * 0.5F;
        float cx = w * 0.5F;
        if (at != null) {
            cx = Mth.clamp(at[0], w * 0.32F, w * 0.68F);
            float[] edge = project.project(moon.add(screenUp(moon).scale(fx.plan.params.moonRadius())));
            float r = edge != null ? (float) Math.hypot(edge[0] - at[0], edge[1] - at[1]) : 0.0F;
            above = at[1] - r - h * 0.04F;
        }
        // over the moon, below the letterbox and the top corners' lines
        float base = Mth.clamp(above, h * 0.15F + cap, h * 0.5F);
        String word = "LUNA";
        float tracking = 2.0F;
        float[] xs = new float[word.length()];
        float width = layout(g, word, scale, tracking, xs);
        Line line = new Line(g, Codenames.LUNA, scale, cap, width, cx);

        float shown = fade * clamp((ct - LUNA_IN) / 4.0F) * (1.0F - clamp((ct - LUNA_OUT) / 8.0F));
        TessType.veil(g, cx, base - cap * 0.5F, line.total * 0.85F, cap * 1.4F, 0.4F * shown);
        TessType.draw(g, TessType.Face.LABEL, "THE MOONFALL", cx, base - cap - h * 0.035F, 0.5F, scale * 0.3F, 2.5F,
            TessType.Paint.flat(0xFF000000 | 0xFFE2C8), 0.85F * shown, 1.0F);
        float grow = clamp((ct - LUNA_IN - 3.0F) / 12.0F);
        float half = line.total * 0.6F * grow * (2.0F - grow);
        TessType.rule(g, line.centre - half, line.centre + half, base + h * 0.018F, Math.max(1.0F, h * 0.003F),
            (u, v) -> 0xFF000000 | mix(HOT_FOOT, GOLD, 1.0F - Math.abs(u - 0.5F) * 2.0F), shown);
        // the code name glows in with the first letters, cools with them, and is the first thing to break away
        float codeSince = ct - LUNA_IN;
        float codeFall = clamp((ct - LUNA_OUT) / 7.0F);
        float codeDrop = codeFall * codeFall;
        float codeHeat = Math.max(1.0F - clamp((codeSince - 4.0F) / 14.0F), codeFall * 0.8F);
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(line.codeLeft, base + codeDrop * cap * 1.8F);
        pose.rotate((float) Math.toRadians(-codeDrop * 18.0F));
        TessType.draw(g, TessType.Face.DISPLAY, Codenames.LUNA, -codeDrop * cap * 0.3F, 0.0F, 0.0F, line.codeScale, Line.CODE_TRACKING,
            molten(codeHeat), fade * clamp(codeSince / 3.0F) * (1.0F - codeFall), 1.2F);
        pose.popMatrix();
        cx = line.wordCentre;

        float mid = (word.length() - 1) * 0.5F;
        for (int i = 0; i < word.length(); i++) {
            float rank = Math.abs(i - mid);
            float start = LUNA_IN + 1.6F * rank;
            if (ct < start) {
                continue;
            }
            float since = ct - start;
            float rise = clamp(since / 5.0F);
            float eased = 1.0F - cube(1.0F - rise);
            float shudder = (float) Math.exp(-since / 6.0F) * cap * 0.05F * Mth.sin(ct * 2.7F + i * 1.9F);
            // the outer letters go first, as the moon's edge breaks away
            float fall = clamp((ct - (LUNA_OUT + 1.2F * (1.5F - rank))) / 7.0F);
            float drop = fall * fall;
            float heat = Math.max(1.0F - clamp((since - 4.0F) / 14.0F), fall * 0.8F);
            float x = cx + xs[i] + shudder + (i < mid ? -1.0F : 1.0F) * drop * cap * 0.3F;
            float y = base + (1.0F - eased) * cap * 0.35F + drop * cap * 1.8F;
            float tilt = (i < mid ? -1.0F : 1.0F) * drop * 24.0F;
            float alpha = fade * Math.min(1.0F, rise * 2.5F) * (1.0F - fall);
            String letter = word.substring(i, i + 1);
            TessType.Paint paint = molten(heat);
            // while hot, a soft larger copy round it for a glow
            if (heat > 0.05F) {
                TessType.Paint glow = TessType.Paint.flat(0xFF000000 | HOT_FOOT);
                letter(g, letter, x, y + cap * 0.03F, scale * 1.07F, tilt, glow, alpha * 0.35F * heat, 0.0F);
            }
            letter(g, letter, x, y, scale, tilt, paint, alpha, 1.5F);
        }
    }

    /** Where Proxima's four cards stand: low on the frame, over the captions (the previz's). */
    private static final float PROXIMA_BASE = 0.72F;

    /**
     * PROXIMA CENTAURI as the film first sees the star in its shell: wide-tracked, each letter glowing in out of a red
     * blur, left to right, cooling to a warm white; a rule drawn out under it.
     */
    static void centauri(GuiGraphicsExtractor g, ProximaFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        float in = ProximaPlan.SPACE + 6.0F;
        if (Float.isNaN(ct) || ct < in || ct > in + 41.0F || fade <= 0.01F || !HalleyClientConfig.titleCards()) {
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

    /** DYSON SPHERE as the iris opens: steel letters sliding in from either side like panels. */
    static void dyson(GuiGraphicsExtractor g, ProximaFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        float in = ProximaPlan.IRIS + 7.0F;
        if (Float.isNaN(ct) || ct < in || ct > in + 36.0F || fade <= 0.01F || !HalleyClientConfig.titleCards()) {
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
     * SOLAR FLARE as SA-04A's lens charges, torn apart as the beam fires. (2026-12-17, Adam: it said CORONAL MASS EJECTION, which is
     * SA-04B's name now; the lettering is as it was.)
     */
    static void solarFlare(GuiGraphicsExtractor g, ProximaFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        if (Float.isNaN(ct) || fade <= 0.01F || !HalleyClientConfig.titleCards()) {
            return;
        }
        plasma(g, "SOLAR FLARE", ct, ProximaPlan.BEAM - 18.0F, ProximaPlan.BEAM, fade, 0.07F, 0.0F, w, h);
    }

    /**
     * Words of half-formed, flickering plasma, coming in letter by letter from tick {@code in} and torn apart from {@code tearAt} on, as
     * the shot goes (SA-04A's SOLAR FLARE, SA-04B's CORONAL MASS EJECTION). {@code size}: the capitals' height, of the screen's;
     * {@code shake}: how hard the letters jitter until then (of that height; SA-04A's only flicker, 0).
     */
    static void plasma(GuiGraphicsExtractor g, String word, float ct, float in, float tearAt, float fade, float size, float shake, int w, int h) {
        float held = tearAt - in;
        if (ct < in || ct > tearAt + 10.0F) {
            return;
        }
        float cap = h * size;
        float scale = cap / CAP;
        float cx = w * 0.5F;
        float base = h * PROXIMA_BASE;
        float[] xs = new float[word.length()];
        layout(g, word, scale, 1.6F, xs);
        float tear = smooth((ct - tearAt) / 9.0F);
        float shown = fade * window(ct, in, in + 5.0F, tearAt + 3.0F, tearAt + 10.0F);
        float mid = (word.length() - 1) * 0.5F;
        // it shakes harder and harder toward the shot
        float jitter = cap * shake * (0.35F + 0.65F * clamp((ct - in) / held)) * (1.0F - tear);
        for (int i = 0; i < word.length(); i++) {
            float since = ct - in - 0.4F * i;
            if (since < 0.0F || word.charAt(i) == ' ') {
                continue;
            }
            // half-formed: each letter flickers in and out of its filaments
            float flicker = 0.55F + 0.45F * Mth.sin(ct * 1.1F + i * 1.7F);
            float side = i < mid ? -1.0F : 1.0F;
            float x = cx + xs[i] + (i - mid) * tear * tear * cap * 0.9F + jitter * Mth.sin(ct * 5.3F + i * 2.9F);
            float y = base + Mth.sin(i * 2.1F) * tear * cap * 1.2F + jitter * Mth.sin(ct * 6.7F + i * 4.1F);
            float alpha = shown * clamp(since / 3.0F) * flicker * (1.0F - tear);
            TessType.Paint plasma = (u, v) -> 0xFF000000 | mix(0xFFF0F5, 0xFF5A8C, v * 0.8F + 0.2F * tear);
            letter(g, word.substring(i, i + 1), x, y, scale, side * tear * 22.0F, plasma, alpha, 1.6F);
        }
    }

    /**
     * SA-04 PROXIMA at the flash, bigger: the code name burns in first, then each letter flares in white-hot and a
     * little large, left to right, settling and burning down to crimson; a rule drawn out under it.
     */
    static void proxima(GuiGraphicsExtractor g, ProximaFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        float in = ProximaPlan.FLASH + 5;
        if (Float.isNaN(ct) || ct < in || ct > ProximaPlan.FRONT || fade <= 0.01F || !HalleyClientConfig.titleCards()) {
            return;
        }
        float cap = h * 0.12F;
        float scale = cap / CAP;
        float cx = w * 0.5F;
        float base = h * PROXIMA_BASE;
        String word = "PROXIMA";
        float tracking = 2.4F;
        float[] xs = new float[word.length()];
        float width = layout(g, word, scale, tracking, xs);
        Line line = new Line(g, Codenames.PROXIMA, scale, cap, width, cx);

        float shown = fade * window(ct, in, in + 4.0F, ProximaPlan.FLASH + 29, ProximaPlan.FRONT);
        TessType.veil(g, cx, base - cap * 0.5F, line.total * 0.85F, cap * 1.4F, 0.4F * shown);
        TessType.draw(g, TessType.Face.LABEL, "SOLAR FLARE \u00B7 CLASS " + dev.ss05.halley.ProximaParams.flareClass(fx.plan.params.power()),
            cx, base - cap - h * 0.035F, 0.5F, scale * 0.28F, 3.0F, TessType.Paint.flat(0xFF000000 | 0xFFC8D2), 0.85F * shown, 1.0F);
        float half = w * 0.18F * smooth((ct - in - 5.0F) / 12.0F);
        TessType.rule(g, line.centre - half, line.centre + half, base + h * 0.02F, Math.max(1.0F, h * 0.003F),
            (u, v) -> 0xFF000000 | mix(0xFFFFFF, FLARE_FOOT, Math.abs(u - 0.5F) * 2.0F), shown);
        float codeIn = smooth((ct - in) / 6.0F);
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(line.codeLeft, base);
        TessType.draw(g, TessType.Face.DISPLAY, Codenames.PROXIMA, 0.0F, 0.0F, 0.0F, line.codeScale, Line.CODE_TRACKING,
            TessType.Paint.flat(0xFF000000 | 0xFFB3C0), shown * codeIn, 1.2F);
        pose.popMatrix();
        cx = line.wordCentre;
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
                letter(g, letter, cx + xs[i], base + cap * 0.03F, big * 1.08F, 0.0F, TessType.Paint.flat(0xFF000000 | FLARE_TOP),
                    alpha * 0.45F * heat, 0.0F);
            }
            letter(g, letter, cx + xs[i], base, big, 0.0F, flare(heat), alpha, 1.0F + heat);
        }
    }

    /**
     * 2.0.0: SA-03A ROCHE as the ice world slides in beside Earth (the previz's shot 4, RocheShots.TITLE_IN to TITLE_OUT): the letters pulled
     * tall as they come in, let go to their shape, then drifting apart at the end, as the world itself will be. 2026-12-22: low on
     * the left, as JuMBO's, on the empty black: Roche is large on the right of that shot now. Before it the corner readouts and
     * the educational label, which do not obey title_cards.
     */
    static void roche(GuiGraphicsExtractor g, RocheFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        lessons(g, RocheHud.readouts(fx, partial), RocheHud.label(fx, partial), RocheHud.ICE, w, h);
        float in = RocheShots.TITLE_IN;
        float out = RocheShots.TITLE_OUT;
        if (Float.isNaN(ct) || ct < in || ct > out || fade <= 0.01F || !HalleyClientConfig.titleCards()
            || !FilmView.shows(FilmView.ROCHE)) {
            return;
        }
        float cap = h * 0.12F;
        float scale = cap / CAP;
        float left = w * JUMBO_LEFT;
        float base = h * 0.8F;
        String word = "ROCHE";
        float[] xs = new float[word.length()];
        float width = layout(g, word, scale, 2.6F, xs);
        // (measured once for its width, then set from the left, as jumboTitle does)
        float total = new Line(g, Codenames.ROCHE, scale, cap, width, 0.0F).total;
        Line line = new Line(g, Codenames.ROCHE, scale, cap, width, left + total * 0.5F);
        float cx = line.centre;
        float shown = fade * window(ct, in, in + 6.0F, out - 14.0F, out);
        TessType.veil(g, cx, base - cap * 0.5F, line.total * 0.85F, cap * 1.4F, 0.4F * shown);
        TessType.draw(g, TessType.Face.LABEL, "ROGUE ICE WORLD \u00B7 NO STAR", left, base - cap - h * 0.035F, 0.0F, scale * 0.28F, 3.0F,
            TessType.Paint.flat(0xFF000000 | PALE), 0.85F * shown, 1.0F);
        float ruled = line.total * smooth((ct - in - 5.0F) / 24.0F);
        TessType.rule(g, left, left + ruled, base + h * 0.02F, Math.max(1.0F, h * 0.003F),
            (u, v) -> 0xFF000000 | mix(0xFFFFFF, ICE, u), shown);
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(line.codeLeft, base);
        TessType.draw(g, TessType.Face.DISPLAY, Codenames.ROCHE, 0.0F, 0.0F, 0.0F, line.codeScale, Line.CODE_TRACKING,
            TessType.Paint.flat(0xFF000000 | RocheHud.ICE), shown * smooth((ct - in) / 6.0F), 1.2F);
        pose.popMatrix();
        cx = line.wordCentre;
        float drift = smooth((ct - (out - 22.0F)) / 22.0F);
        for (int i = 0; i < word.length(); i++) {
            float q = smooth((ct - in - 1.0F - 1.5F * i) / 9.0F);
            if (q <= 0.0F) {
                continue;
            }
            // pulled tall coming in (the tide on it), let go to its shape; at the end the letters drift apart
            float tall = 1.0F + 1.4F * (1.0F - q);
            // (to the right only: the code name stands on their left)
            float apart = i * drift * cap * 0.45F;
            float alpha = shown * q * (1.0F - drift * 0.6F);
            pose.pushMatrix();
            pose.translate(cx + xs[i] + apart, base);
            pose.scale(1.0F, tall);
            pose.translate(-(cx + xs[i] + apart), -base);
            letter(g, word.substring(i, i + 1), cx + xs[i] + apart, base - drift * cap * 0.15F * ((i * 37) % 5 - 2),
                scale, drift * 6.0F * ((i % 2) * 2 - 1), ice(1.0F - q), alpha, 1.0F + (1.0F - q));
            pose.popMatrix();
        }
    }

    /**
     * What a film shows with the viewer's Educational setting on: its corner readouts and its label, in the CME's lettering
     * (CmeTitle draws its own the same way, privately).
     */
    private static void lessons(GuiGraphicsExtractor g, java.util.List<JumboFilmHud.Readout> readouts, @Nullable ProximaCmeHud.Label label,
                                int ink, int w, int h) {
        for (JumboFilmHud.Readout r : readouts) {
            TessType.draw(g, r.number() ? TessType.Face.MONO : TessType.Face.LABEL, r.text(), w * r.x(), h * r.y(), r.align(),
                h * r.cap() / SMALL_CAP, r.number() ? 1.0F : 2.5F, TessType.Paint.flat(0xFF000000 | r.rgb()), r.alpha(), 1.0F);
        }
        if (label == null || label.alpha() <= 0.004F) {
            return;
        }
        float scale = h * JumboHud.EDU_CAP / SMALL_CAP;
        JumboHud.eduBox(g, label.text(), label.alpha(), ink, h * JumboHud.EDU_CAP, w * JumboHud.EDU_WIDTH, new JumboHud.EduFace() {
            @Override
            public float width(String text) {
                return TessType.width(g, TessType.Face.LABEL, text, scale, 1.0F);
            }

            @Override
            public void draw(String text, float x, float baseline, float alpha) {
                TessType.draw(g, TessType.Face.LABEL, text, x, baseline, 0.0F, scale, 1.0F,
                    TessType.Paint.flat(0xFF000000 | JumboHud.EDU_TEXT), alpha, 1.0F);
            }
        }, w, h);
    }

    /** 2.0.0: the scene card A NEW RING as the stream closes round Earth (RocheShots.RING_CARD_IN to RING_CARD_OUT): small, glowing in out of a blur. */
    static void ring(GuiGraphicsExtractor g, RocheFx fx, float partial, int w, int h) {
        float ct = fx.filmTime(partial);
        float fade = fade(fx.filmWeight());
        float in = RocheShots.RING_CARD_IN;
        float out = RocheShots.RING_CARD_OUT;
        if (Float.isNaN(ct) || ct < in || ct > out || fade <= 0.01F || !HalleyClientConfig.titleCards()
            || !FilmView.shows(FilmView.ROCHE)) {
            return;
        }
        float cap = h * 0.065F;
        float scale = cap / CAP;
        float cx = w * 0.5F;
        // (2026-12-22: low, clear under the ring, right over the caption; it was printed across the front of it)
        float base = h * 0.86F;
        String word = "A NEW RING";
        float[] xs = new float[word.length()];
        float width = layout(g, word, scale, 3.0F, xs);
        float shown = fade * window(ct, in, in + 8.0F, out - 12.0F, out);
        TessType.veil(g, cx, base - cap * 0.5F, width * 0.9F, cap * 1.5F, 0.3F * shown);
        TessType.draw(g, TessType.Face.LABEL, "EARTH \u00B7 RINGED PLANET", cx, base - cap - h * 0.03F, 0.5F, scale * 0.32F, 3.0F,
            TessType.Paint.flat(0xFF000000 | PALE), 0.85F * shown, 1.0F);
        for (int i = 0; i < word.length(); i++) {
            float q = smooth((ct - in - 0.8F * i) / 9.0F);
            if (q <= 0.0F || word.charAt(i) == ' ') {
                continue;
            }
            letter(g, word.substring(i, i + 1), cx + xs[i], base + cap * 0.04F, scale * (1.0F + 0.3F * (1.0F - q)), 0.0F,
                TessType.Paint.flat(0xFF000000 | RocheHud.ICE), shown * 0.5F * (1.0F - q * 0.7F), 0.0F);
            letter(g, word.substring(i, i + 1), cx + xs[i], base, scale, 0.0F, ice(0.4F * (1.0F - q)), shown * q, 1.0F + (1.0F - q));
        }
    }

    // ---- SA-03B JuMBO's film (FABLE'S, 2026-12-12, J1). Never run in a game: every size and place is a guess. ----

    /** JuMBO's code name beside the word; the cold pale of its TIME LOCK card and the grey-blue under it. */
    private static final int JUMBO_CODE = 0xE9D6BA;
    private static final int JUMBO_COLD = 0xE6F0FF;
    private static final int JUMBO_COLD_FOOT = 0xB8CBE6;
    /** Where the title and the two cards over the land start, from the left edge (the previz's 96 of 1280). */
    private static final float JUMBO_LEFT = 0.075F;
    /** The cap of TessType's LABEL and MONO faces at scale 1 (size 9.5 x 0.7; CAP is DISPLAY's, 16 x 0.7). */
    private static final float SMALL_CAP = 6.65F;

    /**
     * 2026-12-12 (Fable, J1): all the lettering of SA-03B JuMBO's film, from StarClientBridge.renderFilmHud's one
     * call. First the readouts (client/jumbo/JumboFilmHud lists them, with their places: that file may not name
     * RimuLib, and the lettering is RimuLib's). They are part of the film like its captions, so they do not obey
     * title_cards. Then the title card of shot 4 and the three scene cards, which do, behind the same guard as
     * roche() above (HalleyClientConfig.titleCards() only, so they still show in RimuLib's legacy film style).
     */
    static void jumbo(GuiGraphicsExtractor g, float ct, float weight, int w, int h) {
        float fade = fade(weight);
        if (Float.isNaN(ct) || fade <= 0.01F || !FilmView.shows(FilmView.JUMBO)) {
            return;
        }
        for (JumboFilmHud.Readout r : JumboFilmHud.readouts(ct, weight)) {
            // numbers in the fixed-width face, labels tracked wide, as caption() sets a film's two lines
            TessType.Face face = r.number() ? TessType.Face.MONO : TessType.Face.LABEL;
            TessType.draw(g, face, r.text(), w * r.x(), h * r.y(), r.align(), h * r.cap() / SMALL_CAP,
                r.number() ? 1.0F : 2.5F, TessType.Paint.flat(0xFF000000 | r.rgb()), r.alpha(), 1.0F);
        }
        if (!HalleyClientConfig.titleCards()) {
            return;
        }
        jumboTitle(g, ct, fade, w, h);
        float left = w * JUMBO_LEFT;
        // the sun stops (580 to 640 today): top left, clear of the land and of the readouts on the right
        jumboCard(g, "IMPACT \u00B7 THE SUN STOPS", "", ct, JumboPlan.IMPACT, JumboPlan.IMPACT + 60.0F, fade, left,
            true, h * 0.17F, h * 0.034F, JumboFilmHud.PALE, JumboFilmHud.INK, h);
        // 2026-12-12 (Fable, Adam's pick "B: at tick 722"): this card comes in with the film's impact frames
        // (JumboFilmHud) at the second blast, and stays to 790
        // 2026-12-19 (Fable, round 5): it ends with its shot now: the new shot of the flung Moon begins at 778, and the card hung 12 ticks into it
        jumboCard(g, "THE SPLIT", "", ct, JumboStoryboard.SPLIT, Math.min(JumboStoryboard.SPLIT + 68.0F, JumboStoryboard.SHOT_FLING), fade, left, true,
            h * 0.17F, h * 0.034F, JumboFilmHud.PALE, JumboFilmHud.INK, h);
        // the time lock, low and centred over shot 12. 2026-12-12 (Fable): the previz holds it to 960, 16 ticks into
        // the next shot; with the cut to orbit kept it ends 4 ticks before the cut back to the land (886 to 940) so
        // that it does not ride across the white punch; with that cut off there is no punch and it keeps the 960
        float lockOut = JumboStoryboard.FREEZE_TO + (JumboStoryboard.FREEZE_ORBIT ? -4.0F : 16.0F);
        jumboCard(g, "TIME LOCK", "JuMBO ONLY", ct, JumboStoryboard.FREEZE_FROM + 2.0F, lockOut, fade, w * 0.5F, false,
            h * 0.8F, h * 0.06F, JUMBO_COLD, JUMBO_COLD_FOOT, h);
    }

    /**
     * 2026-12-16 (Fable, L1): the lettering of LET IT PASS's film, {@code s} ticks since L was pressed: its readouts
     * (client/jumbo/JumboPassHud lists them) and its three cards, by the same rules as {@link #jumbo}'s.
     */
    static void jumboPass(GuiGraphicsExtractor g, float s, float weight, int w, int h) {
        float fade = fade(weight);
        if (fade <= 0.01F || !FilmView.shows(FilmView.JUMBO)) {
            return;
        }
        for (JumboFilmHud.Readout r : dev.ss05.halley.client.jumbo.JumboPassHud.readouts(s, weight)) {
            TessType.draw(g, r.number() ? TessType.Face.MONO : TessType.Face.LABEL, r.text(), w * r.x(), h * r.y(), r.align(),
                h * r.cap() / SMALL_CAP, r.number() ? 1.0F : 2.5F, TessType.Paint.flat(0xFF000000 | r.rgb()), r.alpha(), 1.0F);
        }
        if (!HalleyClientConfig.titleCards()) {
            return;
        }
        float left = w * JUMBO_LEFT;
        jumboCard(g, "TIME LOCK RELEASED", "JuMBO ONLY", s, 38.0F, 94.0F, fade, left, true, h * 0.17F, h * 0.034F, JUMBO_COLD,
            JUMBO_COLD_FOOT, h);
        jumboCard(g, "THE DAY TURNS AGAIN", "", s, 380.0F, 434.0F, fade, w * 0.5F, false, h * 0.8F, h * 0.06F, JumboFilmHud.PALE,
            JumboFilmHud.INK, h);
        jumboCard(g, "JuMBO \u00B7 ON ITS WAY", "", s, 438.0F, 462.0F, fade, left, true, h * 0.86F, h * 0.026F, JumboFilmHud.PALE,
            JumboFilmHud.INK, h);
    }

    /**
     * The title card of JuMBO's film, over the shot of Earth as a marble in front of it (JumboStoryboard.TITLE_IN to
     * TITLE_OUT, 190 to 300 today): low on the left, the label, then SA-03B small and JuMBO large on one baseline, a
     * rule growing under them from the left. Each letter slides in fast from the right and is braked to a dead stop,
     * a streak behind it while it moves, and is then held perfectly still: the way JuMBO stops the Earth.
     */
    private static void jumboTitle(GuiGraphicsExtractor g, float ct, float fade, int w, int h) {
        float in = JumboStoryboard.TITLE_IN;
        float out = JumboStoryboard.TITLE_OUT;
        if (ct < in || ct > out) {
            return;
        }
        float cap = h * 0.11F;
        float scale = cap / CAP;
        float left = w * JUMBO_LEFT;
        float base = h * 0.8F;
        String word = "JuMBO";
        float[] xs = new float[word.length()];
        float width = layout(g, word, scale, 2.6F, xs);
        // Line centres the code name and the word on a point: measured once for their width, then set from the left
        float total = new Line(g, Codenames.JUMBO, scale, cap, width, 0.0F).total;
        Line line = new Line(g, Codenames.JUMBO, scale, cap, width, left + total * 0.5F);
        float shown = fade * window(ct, in, in + 10.0F, out - 10.0F, out);
        TessType.veil(g, line.centre, base - cap * 0.5F, line.total * 0.85F, cap * 1.4F, 0.4F * shown);
        TessType.draw(g, TessType.Face.LABEL, "JUPITER-MASS BINARY OBJECT \u00B7 NO STAR", left,
            base - cap - h * 0.035F, 0.0F, scale * 0.28F, 3.0F, TessType.Paint.flat(0xFF000000 | JumboFilmHud.INK),
            0.85F * shown * smooth((ct - in - 6.0F) / 18.0F), 1.0F);
        float ruled = line.total * smooth((ct - in - 10.0F) / 50.0F);
        TessType.rule(g, left, left + ruled, base + h * 0.02F, Math.max(1.0F, h * 0.003F),
            (u, v) -> 0xFF000000 | mix(JumboFilmHud.PALE, JumboFilmHud.INK, u), shown);
        TessType.draw(g, TessType.Face.DISPLAY, Codenames.JUMBO, line.codeLeft, base, 0.0F, line.codeScale,
            Line.CODE_TRACKING, TessType.Paint.flat(0xFF000000 | JUMBO_CODE), shown * smooth((ct - in) / 14.0F), 1.2F);
        // how far to the right a letter starts out (the previz's 520 of 1280)
        float reach = w * 0.4F;
        TessType.Paint paint = jumboPaint(JumboFilmHud.PALE, JumboFilmHud.INK, 0.0F);
        for (int i = 0; i < word.length(); i++) {
            // a letter every 5 ticks, each 26 ticks on its way: the distance left falls as a cube, so it comes in
            // fast and its speed runs down to nothing exactly as it arrives, with no bounce and no drift after
            float k = clamp((ct - in - 4.0F - 5.0F * i) / 26.0F);
            if (k <= 0.0F) {
                continue;
            }
            float away = cube(1.0F - k) * reach;
            String letter = word.substring(i, i + 1);
            float x = line.wordCentre + xs[i] + away;
            if (k < 1.0F) {
                // the streak behind it (to its right), shrinking to nothing as it stops
                float edge = x + TessType.width(g, TessType.Face.DISPLAY, letter, scale, 0.0F) * 0.5F;
                TessType.rule(g, edge, edge + away * 0.5F, base - cap * 0.42F, Math.max(1.0F, h * 0.007F),
                    (u, v) -> 0xFF000000 | JumboFilmHud.PALE, 0.25F * (1.0F - k) * shown);
            }
            letter(g, letter, x, base, scale, 0.0F, paint, shown * k, 1.0F);
        }
    }

    /**
     * One of JuMBO's scene cards, in the form of Roche's A NEW RING above (small, each letter glowing in out of a
     * blur, a soft veil behind), but set where the previz has it: from {@code x} rightward when {@code left}, else
     * centred on it; {@code base} is the baseline, {@code under} a smaller line below the word ("" for none).
     */
    private static void jumboCard(GuiGraphicsExtractor g, String word, String under, float ct, float in, float out, float fade,
                                  float x, boolean left, float base, float cap, int top, int foot, int h) {
        if (ct < in || ct > out) {
            return;
        }
        float scale = cap / CAP;
        float[] xs = new float[word.length()];
        float width = layout(g, word, scale, 3.0F, xs);
        float cx = left ? x + width * 0.5F : x;
        float shown = fade * window(ct, in, in + 8.0F, out - 12.0F, out);
        TessType.veil(g, cx, base - cap * 0.5F, width * 0.9F, cap * 1.5F, 0.3F * shown);
        if (!under.isEmpty()) {
            TessType.draw(g, TessType.Face.LABEL, under, cx, base + cap * 0.3F + h * 0.03F, 0.5F, scale * 0.32F, 3.0F,
                TessType.Paint.flat(0xFF000000 | foot), 0.85F * shown, 1.0F);
        }
        for (int i = 0; i < word.length(); i++) {
            float q = smooth((ct - in - 0.8F * i) / 9.0F);
            if (q <= 0.0F || word.charAt(i) == ' ') {
                continue;
            }
            String letter = word.substring(i, i + 1);
            // the blur it glows in out of: a soft, larger copy in the foot's colour, fading as the letter sharpens
            letter(g, letter, cx + xs[i], base + cap * 0.04F, scale * (1.0F + 0.3F * (1.0F - q)), 0.0F,
                TessType.Paint.flat(0xFF000000 | foot), shown * 0.5F * (1.0F - q * 0.7F), 0.0F);
            letter(g, letter, cx + xs[i], base, scale, 0.0F, jumboPaint(top, foot, 0.4F * (1.0F - q)), shown * q,
                1.0F + (1.0F - q));
        }
    }

    /** {@code top} at a letter's head, toward {@code foot} at its foot, lifted to white by {@code flash}. */
    private static TessType.Paint jumboPaint(int top, int foot, float flash) {
        return (u, v) -> 0xFF000000 | mix(mix(top, foot, v * 0.5F), 0xFFFFFF, flash);
    }

    /** Up from {@code a} to {@code b}, held, down from {@code c} to {@code d}, eased. */
    private static float window(float t, float a, float b, float c, float d) {
        return smooth((t - a) / (b - a)) * (1.0F - smooth((t - c) / (d - c)));
    }

    private static float smooth(float x) {
        float k = clamp(x);
        return k * k * (3.0F - 2.0F * k);
    }

    // ---- Helpers. ---------------------------------------------------------------------------------------------------

    /** The title's line: the code name (smaller, on the same baseline), a gap, then the word, centred together. */
    private static final class Line {
        static final float CODE_TRACKING = 1.0F;
        final float codeScale;
        final float total;
        final float centre;
        final float codeLeft;
        final float wordCentre;

        Line(GuiGraphicsExtractor g, String code, float scale, float cap, float wordWidth, float centre) {
            this.codeScale = scale * 0.42F;
            float codeWidth = TessType.width(g, TessType.Face.DISPLAY, code, this.codeScale, CODE_TRACKING);
            float gap = cap * 0.4F;
            this.total = codeWidth + gap + wordWidth;
            this.centre = centre;
            this.codeLeft = centre - this.total * 0.5F;
            this.wordCentre = this.codeLeft + codeWidth + gap + wordWidth * 0.5F;
        }
    }

    /** Each letter's centre, from the word's centre, into {@code xs}; returns the word's width. */
    private static float layout(GuiGraphicsExtractor g, String word, float scale, float tracking, float[] xs) {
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
    private static void letter(GuiGraphicsExtractor g, String letter, float x, float y, float scale, float degrees, TessType.Paint paint,
                               float alpha, float halo) {
        if (alpha <= 0.004F) {
            return;
        }
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        float middle = CAP * scale * 0.5F;
        pose.translate(x, y - middle);
        if (degrees != 0.0F) {
            pose.rotate((float) Math.toRadians(degrees));
        }
        TessType.draw(g, TessType.Face.DISPLAY, letter, 0.0F, middle, 0.5F, scale, 0.0F, paint, alpha, halo);
        pose.popMatrix();
    }

    /** Proxima's crimson, top and foot. */
    private static final int FLARE_TOP = 0xFF4A6A;
    private static final int FLARE_FOOT = 0x8E0F2A;

    /** White-hot while {@code heat} is 1, burning down to crimson at 0. */
    private static TessType.Paint flare(float heat) {
        return (u, v) -> 0xFF000000 | mix(mix(FLARE_TOP, FLARE_FOOT, v), mix(0xFFFFFF, 0xFFD0DA, v), heat);
    }

    /** Pale at the top to ice blue at the foot, lifted toward white by {@code flash}. */
    private static TessType.Paint ice(float flash) {
        return (u, v) -> 0xFF000000 | mix(mix(0xFFFFFF, ICE, v * 0.85F), 0xFFFFFF, flash);
    }

    /** White-hot to orange while {@code heat} is 1, the moon's pale grey once it is 0. */
    private static TessType.Paint molten(float heat) {
        return (u, v) -> 0xFF000000 | mix(mix(COOL_TOP, COOL_FOOT, v), mix(HOT_TOP, HOT_FOOT, v), heat);
    }

    /** A direction across the screen's up, at {@code at}, for its size on screen. */
    private static Vec3 screenUp(Vec3 at) {
        Vec3 view = at.subtract(MoonFx.camera()).normalize();
        Vec3 right = view.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-6) {
            right = new Vec3(1.0, 0.0, 0.0);
        }
        return right.normalize().cross(view).normalize();
    }

    /** The film overlay's own fade (as HalleyHud.film and MoonHud.film). */
    private static float fade(float weight) {
        return Mth.clamp(weight * 1.6F - 0.3F, 0.0F, 1.0F);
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
}
