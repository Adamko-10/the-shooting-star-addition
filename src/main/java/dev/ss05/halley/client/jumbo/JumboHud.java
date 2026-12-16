package dev.ss05.halley.client.jumbo;

import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * 2.0.0 (Adam, 2026-11-28: "there should be an indicator that the remote froze jumbo"): for everyone in the server while
 * JuMBO is frozen in time, a small line at the top of the screen with its count down, and, once the choice is open,
 * how to make it; as it is let pass, a moment's line that the day turns again.
 */
public final class JumboHud {
    private static final int FROZEN = 0xD8ECFF;
    private static final int HINT = 0xA9B4C2;

    private JumboHud() {
    }

    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) {
            return;
        }
        Font font = mc.font;
        int w = g.guiWidth();
        int y = 22;
        if (JumboState.held()) {
            Component line = Component.translatable("gui.shooting_star_addition.jumbo_hud.frozen", JumboState.count()).withStyle(ChatFormatting.BOLD);
            g.drawString(font, line, (w - font.width(line)) / 2, y, 0xFF000000 | FROZEN, true);
            if (JumboState.choosable()) {
                Component hint = Component.translatable("gui.shooting_star_addition.jumbo_hud.hint");
                g.drawString(font, hint, (w - font.width(hint)) / 2, y + 11, 0xFF000000 | HINT, true);
            }
        } else if (JumboState.phase() == JumboState.PASSING && !JumboPassHud.watching
            && since() >= 0.0 && since() < 120.0) {
            float a = (float) Mth.clamp(1.0 - (since() - 80.0) / 40.0, 0.0, 1.0);
            Component line = Component.translatable("gui.shooting_star_addition.jumbo_hud.passing").withStyle(ChatFormatting.BOLD);
            int alpha = Math.max(8, Math.round(a * 255.0F));
            g.drawString(font, line, (w - font.width(line)) / 2, y, alpha << 24 | FROZEN, true);
        }
    }

    /** Ticks since the day began to turn: at once, or (2026-12-16, L1) when the sun moves again after the push. */
    private static double since() {
        return JumboState.sincePass() - (JumboState.pushed() ? dev.ss05.halley.JumboPass.DAY_FROM : 0);
    }
}
