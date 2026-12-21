package dev.ss05.halley.client.roche;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.luna.MoonFx;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche on the screen: the landings' jolts, impact frames and flashes, the hush draining the colour, the main hit and
 * the cold after it. {@link RocheFx} calls {@link #screen} every frame, only while this game's view is in the strike's world,
 * and {@link #landed} once for each piece.
 */
final class RocheScreen {
    /**
     * The heavy pieces' impact frames (2026-12-01, his words: "not enough cool impact frames"): punchy runs of four or
     * five, a different run for each piece, one frame a tick (RimuLib's impact looks, as Halley's and Luna's use).
     */
    private static final int[][] HEAVY_FRAMES = {{9, 15, 2}, {3, 1, 3}, {10, 17, 9}, {16, 19, 2}, {9, 3, 15}};

    private final RocheFx fx;
    private final RochePlan plan;

    RocheScreen(RocheFx fx) {
        this.fx = fx;
        this.plan = fx.plan;
    }

    /** A piece lands: the bigger ones kick the camera too (The Shooting Star's own shake, by distance). */
    void landed(RochePlan.Impact c) {
        if (this.plan.heavy(c) || this.plan.middling(c)) {
            this.fx.host.shake(c.at(), this.plan.heavy(c) ? 0.6F : 0.32F, c.radius() * 30.0);
        }
    }

    void screen(MoonFx.Screen screen, float partial) {
        float t = this.fx.time(partial);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        // each smaller piece: a jolt, by how near it landed
        for (RochePlan.Impact c : this.plan.impacts()) {
            float since = t - c.tick();
            if (c.main() || since < 0.0F || since > 24.0F || !this.fx.arrival.seen(c.tick())) {
                continue;
            }
            boolean heavy = this.plan.heavy(c);
            boolean middling = this.plan.middling(c);
            float near = (float) Mth.clamp(1.0 - camera.distanceTo(c.at()) / (c.radius() * (heavy ? 45.0 : 30.0)), 0.0, 1.0);
            // (2026-12-01, his words: "more screenshake") every piece shakes the screen by how near it landed
            screen.shake((heavy ? 1.0F : middling ? 0.65F : 0.45F) * near * (1.0F - since / 24.0F));
            // the heavy pieces: a punchy run of impact frames each, its own, wherever they land in sight; the middling
            // ones two frames when they land near (2026-12-01, his words: "not enough cool impact frames")
            float frames = HalleyClientConfig.impactFrames().strength;
            if (heavy && near > 0.3F && frames > 0.0F) {
                int[] run = HEAVY_FRAMES[Math.floorMod(c.index(), HEAVY_FRAMES.length)];
                int step = (int) since;
                if (step < run.length) {
                    screen.impact(Math.min(1.0F, 0.4F + near) * frames * 0.85F, run[step], c.at());
                }
            } else if (middling && near > 0.55F && frames > 0.0F && since < 2.0F) {
                screen.impact(near * frames * 0.6F, since < 1.0F ? 9 : 2, c.at());
            }
            if (heavy && since < 8.0F) {
                screen.flash(0xEAF6FF, 0.35F * near * (1.0F - since / 8.0F));
                screen.zoomBlur(0.2F * near * (1.0F - since / 8.0F));
            }
        }
        // the hush: the colour drains out
        if (t >= RochePlan.HUSH && t < RochePlan.IMPACT) {
            screen.desaturate(0.5F * (t - RochePlan.HUSH) / (RochePlan.IMPACT - RochePlan.HUSH));
        }
        if (t >= RochePlan.IMPACT) {
            RochePlan.Impact main = this.plan.main();
            float near = (float) Mth.clamp(1.0 - camera.distanceTo(main.at()) / (main.radius() * 12.0), 0.15, 1.0);
            float since = (t - RochePlan.IMPACT) / 20.0F;
            boolean seen = this.fx.arrival.seen(RochePlan.IMPACT);
            if (seen) {
                screen.flash(0xEAF6FF, Math.max(0.0F, 1.0F - since / 1.1F) * near);
                screen.zoomBlur(0.45F * (float) Math.exp(-since * 2.0) * near);
                screen.shake(window(since, 0.0F, 0.05F, 0.8F, 3.0F) * 0.85F * near);
            }
            // the cold after it, fading over the aftermath
            screen.vignette(RocheRain.ICE, 0.25F * near * (float) Math.exp(-since / 6.0));
            float strength = near * HalleyClientConfig.impactFrames().strength;
            int[] modes = {9, 15, 10, 17, 9, 2, 15, 2};
            int step = (int) (since / 0.05F);
            if (seen && strength > 0.0F && step < modes.length) {
                screen.impact(strength, modes[step], main.at());
            }
        }
    }

    private static float window(float t, float in0, float in1, float out0, float out1) {
        return (float) (Mth.clamp((t - in0) / Math.max(in1 - in0, 0.001), 0.0, 1.0)
            * (1.0 - Mth.clamp((t - out0) / Math.max(out1 - out0, 0.001), 0.0, 1.0)));
    }
}
