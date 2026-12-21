package dev.ss05.halley.client.roche;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.render.CometVisuals;
import dev.ss05.halley.client.render.GlowBatch;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche's break-up ({@link RochePlan#UNRAVEL}) as the land sees it: half a second of cold daylight on the land, the sky,
 * the clouds and the fog, a ring of light racing over the sky, one deep jolt. (The flash itself hangs in the sky:
 * {@link RocheSky}.) It happens in space, so nothing of the land moves: no smoke, no impact frames, one flash and no flicker.
 */
public final class RocheBurst {
    /** The daylight: full from the break for this many ticks, half {@link #HALF} ticks after the break, gone at {@link #GONE}. */
    private static final double FULL = 2.0;
    private static final double HALF = 10.0;
    private static final double GONE = 70.0;
    /** The sky's colour in it (compat/mixin/ClientLevelMixin; the fog's too). */
    public static final Vec3 SKY = new Vec3(0.80, 0.90, 1.0);
    /** The ring of light crosses the sky in this many ticks (as JuMBO's). */
    private static final double RING = 50.0;
    private static final int BRIGHT = 0xEAF6FF;
    private static final int SOFT = 0x9FD8FF;

    private final RocheFx fx;
    private final RochePlan plan;

    RocheBurst(RocheFx fx) {
        this.fx = fx;
        this.plan = fx.plan;
    }

    /**
     * How much the break-ups running in {@code level} light it now (0: none, 1: full cold daylight), for
     * compat/mixin/ClientLevelMixin, which asks a few times a frame (the land, the sky, the clouds, the stars), and for the fog.
     * One that broke up before this game came does not light anything ({@link RocheArrival#seen}).
     */
    public static float daylight(ClientLevel level, float partial) {
        double most = 0.0;
        for (RocheFx fx : RocheFx.active()) {
            double s = fx.time(partial) - RochePlan.UNRAVEL;
            if (s > -2.0 && s < GONE && fx.arrival.here() && fx.arrival.seen(RochePlan.UNRAVEL)) {
                double light = s < 0.0 ? smooth((s + 2.0) / 2.0)
                    : s < FULL ? 1.0 : Math.pow(0.5, (s - FULL) / (HALF - FULL)) * (1.0 - smooth((s - GONE * 0.4) / (GONE * 0.6)));
                most = Math.max(most, light);
            }
        }
        return most > 0.0 && FilmView.shows(FilmView.ROCHE) ? (float) (most * strength()) : 0.0F;
    }

    /** A third with "world flashes" off (as the CME's), half in megalophobia mode. */
    private static float strength() {
        return !HalleyClientConfig.worldFlashes() ? 1.0F / 3.0F : HalleyClientConfig.megalophobia() ? 0.5F : 1.0F;
    }

    /** On the strike's clock, for what happens once. All its light is a function of the clock, so there is only the note of it. */
    void tick(Vec3 camera, int t) {
        if (this.fx.crossed(RochePlan.UNRAVEL)) {
            HalleyAddon.LOG.debug("SA-03A Roche: it breaks up, plan tick {}", t);
        }
    }

    /** Its light in the world, every frame: the ring of light running out over the sky from where it broke. */
    void render(GlowBatch world, GlowBatch glare, float partial, CometVisuals.Land land) {
        double s = this.fx.time(partial) - RochePlan.UNRAVEL;
        if (s >= 0.0 && s < RING && this.fx.arrival.seen(RochePlan.UNRAVEL)) {
            skyRing(world, (float) (s / RING), this.plan.bodyDirection(RochePlan.UNRAVEL), strength());
        }
    }

    /** On the screen, every frame: a light flash and one jolt, dying away. Not while the film shows space (it has its own). */
    void screen(MoonFx.Screen screen, float partial) {
        double s = this.fx.time(partial) - RochePlan.UNRAVEL;
        if (s < 0.0 || s > 30.0 || !this.fx.arrival.seen(RochePlan.UNRAVEL) || RocheFx.filmInSpace(partial)) {
            return;
        }
        float strength = strength();
        screen.flash(BRIGHT, 0.3F * strength * (float) Math.max(0.0, 1.0 - s / 12.0));
        // (the shake is no light: only megalophobia mode makes it smaller)
        screen.shake(0.6F * (HalleyClientConfig.megalophobia() ? 0.5F : 1.0F) * (float) (1.0 - s / 30.0));
    }

    /**
     * A ring of light bursting over the sky round {@code d}, {@code k} 0 to 1: JuMBO's (JumboFx.skyRing, which belongs to its own
     * effect), in ice blue and a little thinner. Behind the land, as everything in the sky.
     */
    private static void skyRing(GlowBatch world, float k, Vec3 d, float strength) {
        Vec3 u = d.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 v = u.cross(d).normalize();
        double angle = Math.toRadians(4.0 + 150.0 * (1.0 - (1.0 - k) * (1.0 - k)));
        double width = Math.toRadians(2.5 + 7.0 * k);
        float light = 0.9F * strength * (1.0F - k) * (1.0F - k * 0.5F);
        int sectors = 72;
        Vec3[][] at = new Vec3[3][sectors + 1];
        // a soft inner side, a hard bright outer edge
        double[] out = {angle - width, angle, angle + width * 0.4};
        for (int r = 0; r < 3; r++) {
            for (int j = 0; j <= sectors; j++) {
                double a = Math.PI * 2.0 * j / sectors;
                Vec3 side = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
                at[r][j] = world.camera().add(d.scale(Math.cos(out[r])).add(side.scale(Math.sin(out[r]))).scale(700.0));
            }
        }
        for (int j = 0; j < sectors; j++) {
            world.corner(at[0][j], SOFT, 0.0F);
            world.corner(at[0][j + 1], SOFT, 0.0F);
            world.corner(at[1][j + 1], BRIGHT, light);
            world.corner(at[1][j], BRIGHT, light);
            world.corner(at[1][j], BRIGHT, light);
            world.corner(at[1][j + 1], BRIGHT, light);
            world.corner(at[2][j + 1], 0xFFFFFF, 0.0F);
            world.corner(at[2][j], 0xFFFFFF, 0.0F);
        }
    }

    private static double smooth(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }
}
