package dev.ss05.halley.client.jumbo;

import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * 2.0.0 (Adam, 2026-11-28: "there should be an indicator that the remote froze jumbo"): for everyone in the server while
 * JuMBO is frozen in time, a small line at the top of the screen with its count down, and, once the choice is open,
 * how to make it; as it is let pass, a moment's line that the day turns again.
 *
 * <p>2026-12-18 (Fable, round 5; Adam: "add an educational mode label that says the shockwave came back around"): JuMBO's
 * first educational label, as the wave comes back round after REPEL, in the CME's label box (low on the left), which both
 * now draw through {@link #eduBox} (compat/tss/client/CmeTitle hands it RimuLib's lettering, this file the game's font).
 */
public final class JumboHud {
    private static final int FROZEN = 0xD8ECFF;
    private static final int HINT = 0xA9B4C2;

    /**
     * The educational labels' box, low on the left (2026-12-17, Fable, C3: the CME's, moved here 2026-12-18 to be shared): its
     * left edge and its foot (fractions of the width and height), how wide its words may run, their cap height, line spacing
     * and the box's padding (fractions of the height), and the words' colour.
     */
    public static final float EDU_LEFT = 0.032F;
    public static final float EDU_FOOT = 0.858F;
    public static final float EDU_WIDTH = 0.34F;
    public static final float EDU_CAP = 0.0118F;
    public static final float EDU_LINE = 0.0235F;
    public static final float EDU_PAD = 0.012F;
    public static final int EDU_TEXT = 0xEAF2F8;
    /** JuMBO's ink along the box's edge (its frozen blue), and the label's fade in and out, ticks (the CME's LABEL_FADE). */
    private static final int JUMBO_INK = 0x8FC4FF;
    private static final double EDU_FADE = 6.0;
    /** The wave's label shows from 20 ticks before it passes the spot to 120 after, within this far of the spot. */
    private static final double WAVE_LABEL_NEAR = 400.0;

    /** How the box's words are measured and drawn: the CME's in RimuLib's lettering, JuMBO's in the game's font. */
    public interface EduFace {
        float width(String text);

        /** {@code text} with its baseline at {@code baseline}, its left edge at {@code x}. */
        void draw(String text, float x, float baseline, float alpha);
    }

    private JumboHud() {
    }

    public static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.hud.isHidden() || mc.player == null) {
            return;
        }
        Font font = mc.font;
        int w = g.guiWidth();
        int y = 22;
        if (JumboState.held()) {
            Component line = Component.translatable("gui.shooting_star_addition.jumbo_hud.frozen", JumboState.count()).withStyle(ChatFormatting.BOLD);
            g.text(font, line, (w - font.width(line)) / 2, y, 0xFF000000 | FROZEN, true);
            if (JumboState.choosable()) {
                Component hint = Component.translatable("gui.shooting_star_addition.jumbo_hud.hint");
                g.text(font, hint, (w - font.width(hint)) / 2, y + 11, 0xFF000000 | HINT, true);
            }
        } else if (JumboState.phase() == JumboState.PASSING && !JumboPassHud.watching
            && since() >= 0.0 && since() < 120.0) {
            float a = (float) Mth.clamp(1.0 - (since() - 80.0) / 40.0, 0.0, 1.0);
            Component line = Component.translatable("gui.shooting_star_addition.jumbo_hud.passing").withStyle(ChatFormatting.BOLD);
            int alpha = Math.max(8, Math.round(a * 255.0F));
            g.text(font, line, (w - font.width(line)) / 2, y, alpha << 24 | FROZEN, true);
        }
        waveLabel(g, mc, font);
    }

    /**
     * 2026-12-18 (Fable, round 5): "the shock wave came back around", with the viewer's Educational setting on, film or not,
     * for players near the spot where L was pressed (dev.ss05.halley.JumboPass.WAVE_BACK, the echo client/jumbo/JumboPush draws).
     * The words are a lang key (gui.shooting_star_addition.jumbo_hud.wave_back_edu). Sources for its facts: Krakatoa 1883, the
     * air wave recorded on barographs round the world, passing each about seven times (three and a half times round): Symons
     * (ed.) 1888, "The Eruption of Krakatoa and Subsequent Phenomena", Royal Society, Strachey's report; Hunga Tonga-Hunga
     * Ha'apai 2022, its Lamb wave seen going round the Earth four times (and three the other way): Matoza et al. 2022, Science
     * 377, 95; Amores et al. 2022, GRL 49, e2022GL098240. A lap at about 310 m/s round 40,000 km takes about 36 hours, a day and
     * a half (the same papers: about 35 h between passes).
     */
    private static void waveLabel(GuiGraphicsExtractor g, Minecraft mc, Font font) {
        if (!dev.ss05.halley.client.HalleyClientConfig.educational() || !JumboState.pushed() || JumboState.skyPhase() != JumboState.PASSING) {
            return;
        }
        double s = JumboState.sincePass();
        double from = dev.ss05.halley.JumboPass.WAVE_BACK - 20.0;
        double to = dev.ss05.halley.JumboPass.WAVE_BACK + 120.0;
        if (s < from || s > to) {
            return;
        }
        Vec3 spot = JumboState.pushAt();
        if (Math.hypot(mc.player.getX() - spot.x, mc.player.getZ() - spot.z) > WAVE_LABEL_NEAR) {
            return;
        }
        float alpha = (float) Math.min(Mth.clamp((s - from) / EDU_FADE, 0.0, 1.0), Mth.clamp((to - s) / EDU_FADE, 0.0, 1.0));
        int w = g.guiWidth();
        int h = g.guiHeight();
        // the game's font, never smaller than three quarters of its own size (the CME's box is drawn in 710-high film units,
        // where its cap is about 8; on a scaled GUI that would be a few pixels)
        float scale = Math.max(0.75F, h * EDU_CAP / 7.0F);
        String text = Component.translatable("gui.shooting_star_addition.jumbo_hud.wave_back_edu").getString();
        eduBox(g, text, alpha, JUMBO_INK, 7.0F * scale, Math.max(w * EDU_WIDTH, 150.0F), new EduFace() {
            @Override
            public float width(String t) {
                return font.width(t) * scale;
            }

            @Override
            public void draw(String t, float x, float baseline, float a) {
                int alpha8 = Math.max(4, Math.round(a * 255.0F));
                g.pose().pushMatrix();
                g.pose().translate(x, baseline - 7.0F * scale);
                g.pose().scale(scale, scale);
                g.text(font, t, 0, 0, alpha8 << 24 | EDU_TEXT, false);
                g.pose().popMatrix();
            }
        }, w, h);
    }

    /**
     * An educational label (2026-12-17, Fable, C3, the CME's; shared 2026-12-18): a small dark box low on the left with the
     * film's ink along its edge, the words wrapped to {@code maxWidth}, {@code cap} their cap height in pixels (the line
     * spacing and padding follow it, as EDU_LINE and EDU_PAD follow EDU_CAP).
     */
    public static void eduBox(GuiGraphicsExtractor g, String text, float alpha, int ink, float cap, float maxWidth, EduFace face, int w, int h) {
        if (text == null || text.isEmpty() || alpha <= 0.004F) {
            return;
        }
        java.util.List<String> lines = wrap(text, face, maxWidth);
        float pad = cap * EDU_PAD / EDU_CAP;
        float line = cap * EDU_LINE / EDU_CAP;
        float widest = 0.0F;
        for (String l : lines) {
            widest = Math.max(widest, face.width(l));
        }
        int left = Math.round(w * EDU_LEFT);
        int foot = Math.round(h * EDU_FOOT);
        int top = Math.round(foot - lines.size() * line - 2.0F * pad + line * 0.35F);
        int right = Math.round(left + widest + 2.0F * pad);
        int shade = Math.round(0.55F * alpha * 255.0F);
        g.fill(left, top, right, foot, shade << 24 | 0x05070A);
        g.fill(left, top, left + Math.max(1, Math.round(h * 0.003F)), foot, Math.round(0.9F * alpha * 255.0F) << 24 | ink);
        float y = top + pad + cap;
        for (String l : lines) {
            face.draw(l, left + pad * 1.4F, y, alpha);
            y += line;
        }
    }

    /** {@code text} broken at its spaces into lines no wider than {@code width} as {@code face} measures them. */
    private static java.util.List<String> wrap(String text, EduFace face, float width) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            String tried = current.isEmpty() ? word : current + " " + word;
            if (!current.isEmpty() && face.width(tried) > width) {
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

    /** Ticks since the day began to turn: at once, or (2026-12-16, L1) when the sun moves again after the push. */
    private static double since() {
        return JumboState.sincePass() - (JumboState.pushed() ? dev.ss05.halley.JumboPass.DAY_FROM : 0);
    }
}
