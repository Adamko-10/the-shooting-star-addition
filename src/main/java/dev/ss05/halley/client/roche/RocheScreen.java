package dev.ss05.halley.client.roche;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.luna.MoonFx;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche on the screen: the landings' jolts, impact frames and flashes, the hush draining the colour, the main hit and
 * the cold after it. {@link RocheFx} calls {@link #screen} every frame, only while this game's view is in the strike's world,
 * and {@link #landed} once for each piece. All of it goes by how near the camera is, and none of it is put over a film's
 * space shots.
 */
final class RocheScreen {
    /**
     * The heavy pieces' impact frames (2026-12-01, his words: "not enough cool impact frames"): short, punchy runs, a
     * different run for each piece, one frame a tick (RimuLib's impact looks, as Halley's and Luna's use).
     */
    private static final int[][] HEAVY_FRAMES = {{9, 15, 2}, {3, 1, 3}, {10, 17, 9}, {16, 19, 2}, {9, 3, 15}};
    private static final int[] MIDDLING_FRAMES = {9, 2};
    /** Clear ticks between two runs, and between a middling piece's and a heavy one's: without them half the rain was frames. */
    private static final int CLEAR = 6;
    private static final int CLEAR_OF_HEAVY = 8;
    /** The main hit and the hush are felt in full this near the mark, and not at all past the second. */
    private static final double FULL = 300.0;
    private static final double NOTHING = 1500.0;

    private final RocheFx fx;
    private final RochePlan plan;
    /** For each piece by its index: whether it has landed here, and whether its impact frames were let through. */
    private final boolean[] landed;
    private final boolean[] framed;
    /** How far the frost had run at the last frame, and when its front last passed the camera. */
    private double frost;
    private float frostAt = Float.NEGATIVE_INFINITY;

    RocheScreen(RocheFx fx) {
        this.fx = fx;
        this.plan = fx.plan;
        this.landed = new boolean[this.plan.impacts().size()];
        this.framed = new boolean[this.landed.length];
    }

    /** A piece lands: the bigger ones kick the camera too (The Shooting Star's own shake, by distance). */
    void landed(RochePlan.Impact c) {
        boolean heavy = this.plan.heavy(c);
        if (heavy || this.plan.middling(c)) {
            this.framed[c.index()] = this.getsFrames(c, camera());
            if (!RocheFx.filmInSpace(0.0F)) {
                this.fx.host.shake(c.at(), heavy ? 0.6F : 0.32F, Math.min(NOTHING, c.radius() * 30.0));
            }
        }
        this.landed[c.index()] = true;
    }

    // ---- Which landings get impact frames. ---------------------------------------------------------------------------

    /** How near a landing is, for what it does to the screen: 1 on top of it, 0 out of its reach (and, however big, past {@link #NOTHING}). */
    private float near(RochePlan.Impact c, Vec3 camera) {
        double d = camera.distanceTo(c.at());
        return (float) (Mth.clamp(1.0 - d / (c.radius() * (this.plan.heavy(c) ? 45.0 : 30.0)), 0.0, 1.0) * Mth.clamp((NOTHING - d) / 300.0, 0.0, 1.0));
    }

    private int[] frames(RochePlan.Impact c) {
        return this.plan.heavy(c) ? HEAVY_FRAMES[Math.floorMod(c.index(), HEAVY_FRAMES.length)] : MIDDLING_FRAMES;
    }

    /**
     * Whether {@code c}, landing now, gets its impact frames: the runs stand clear of each other, so where several want them at
     * about the same time the heavy ones go first, then the nearest. The ones still to come count too, as seen from where the
     * camera is now; what has already run stands.
     */
    private boolean getsFrames(RochePlan.Impact c, Vec3 camera) {
        List<RochePlan.Impact> runs = new ArrayList<>();
        List<RochePlan.Impact> want = new ArrayList<>();
        for (RochePlan.Impact o : this.plan.impacts()) {
            if (o.main() || !this.plan.middling(o)) {
                continue;
            }
            if (this.landed[o.index()]) {
                if (this.framed[o.index()]) {
                    runs.add(o);
                }
            } else if (this.near(o, camera) > (this.plan.heavy(o) ? 0.3F : 0.55F)) {
                want.add(o);
            }
        }
        want.sort(Comparator.<RochePlan.Impact, Boolean>comparing(o -> !this.plan.heavy(o)).thenComparing(o -> -this.near(o, camera)));
        for (RochePlan.Impact o : want) {
            boolean clear = true;
            for (RochePlan.Impact r : runs) {
                RochePlan.Impact first = o.tick() < r.tick() ? o : r;
                RochePlan.Impact second = first == o ? r : o;
                int gap = this.plan.heavy(o) == this.plan.heavy(r) ? CLEAR : CLEAR_OF_HEAVY;
                clear &= second.tick() - first.tick() - this.frames(first).length >= gap;
            }
            if (o == c) {
                return clear;
            }
            if (clear) {
                runs.add(o);
            }
        }
        return false;
    }

    // ---- Every frame. ------------------------------------------------------------------------------------------------

    void screen(MoonFx.Screen screen, float partial) {
        // while this client's film shows space, nothing that happens on the land shakes or lights its picture
        if (RocheFx.filmInSpace(partial)) {
            return;
        }
        float t = this.fx.time(partial);
        Vec3 camera = camera();
        // with world flashes off: no impact frames and a third of each flash, as the CME
        float flashes = HalleyClientConfig.worldFlashes() ? 1.0F : 1.0F / 3.0F;
        float frames = HalleyClientConfig.worldFlashes() ? HalleyClientConfig.impactFrames().strength : 0.0F;
        // each smaller piece: a jolt, by how near it landed
        for (RochePlan.Impact c : this.plan.impacts()) {
            float since = t - c.tick();
            if (c.main() || since < 0.0F || since > 24.0F || !this.fx.arrival.seen(c.tick())) {
                continue;
            }
            boolean heavy = this.plan.heavy(c);
            float near = this.near(c, camera);
            // the hush is still: what the last pieces left goes with their light
            float left = near * RocheRain.hushed(c.tick(), t);
            // (2026-12-01, his words: "more screenshake") every piece shakes the screen by how near it landed
            screen.shake((heavy ? 1.0F : this.plan.middling(c) ? 0.65F : 0.45F) * left * (1.0F - since / 24.0F));
            // the heavy pieces: a punchy run of impact frames each, its own, wherever they land in sight; the middling
            // ones two frames when they land near (2026-12-01, his words: "not enough cool impact frames")
            int[] run = this.frames(c);
            int step = (int) since;
            if (this.framed[c.index()] && frames > 0.0F && step < run.length) {
                screen.impact((heavy ? Math.min(1.0F, 0.4F + near) * 0.85F : near * 0.6F) * frames, run[step], c.at());
            }
            if (heavy && since < 8.0F) {
                screen.flash(0xEAF6FF, 0.35F * left * (1.0F - since / 8.0F) * flashes);
                screen.zoomBlur(0.2F * left * (1.0F - since / 8.0F));
            }
        }
        RochePlan.Impact main = this.plan.main();
        double far = Mth.clamp((camera.distanceTo(main.at()) - FULL) / (NOTHING - FULL), 0.0, 1.0);
        float near = (float) (1.0 - far * far * (3.0 - 2.0 * far));
        if (near <= 0.0F) {
            return;
        }
        // the hush: the colour drains out
        if (t >= RochePlan.HUSH && t < RochePlan.IMPACT) {
            screen.desaturate(0.5F * near * (t - RochePlan.HUSH) / (RochePlan.IMPACT - RochePlan.HUSH));
        }
        if (t >= RochePlan.IMPACT) {
            float since = (t - RochePlan.IMPACT) / 20.0F;
            boolean seen = this.fx.arrival.seen(RochePlan.IMPACT);
            if (seen) {
                screen.flash(0xEAF6FF, Math.max(0.0F, 1.0F - since / 1.1F) * near * flashes);
                screen.zoomBlur(0.45F * (float) Math.exp(-since * 2.0) * near);
                screen.shake(window(since, 0.0F, 0.05F, 0.8F, 3.0F) * 0.85F * near);
            }
            // the cold after it, fading over the aftermath; the edge of the screen frosts over for a second as the frost's front
            // passes the camera
            double reach = this.plan.ground.frostReach(t);
            double away = this.plan.horizontal(main, camera.x, camera.z);
            if (this.frost < away && away <= reach && away > main.radius() && this.fx.arrival.seen(RochePlan.FROST[0])) {
                this.frostAt = t;
            }
            this.frost = reach;
            float iced = 0.45F * (1.0F - Mth.clamp((t - this.frostAt) / 24.0F, 0.0F, 1.0F));
            screen.vignette(RocheRain.ICE, Math.max(iced, 0.25F * near * (float) Math.exp(-since / 6.0)));
            int[] modes = {9, 15, 10, 17, 9, 2, 15, 2};
            int step = (int) (since / 0.05F);
            if (seen && frames > 0.0F && step < modes.length) {
                screen.impact(near * frames, modes[step], main.at());
            }
        }
    }

    private static Vec3 camera() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    private static float window(float t, float in0, float in1, float out0, float out1) {
        return (float) (Mth.clamp((t - in0) / Math.max(in1 - in0, 0.001), 0.0, 1.0)
            * (1.0 - Mth.clamp((t - out0) / Math.max(out1 - out0, 0.001), 0.0, 1.0)));
    }
}
