package dev.ss05.halley.client.roche;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.render.CometVisuals;
import dev.ss05.halley.client.render.GlowBatch;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche's break-up ({@link RochePlan#UNRAVEL}) as the land sees it: its daylight on the land, sky and clouds, a ring of
 * light over the sky, one jolt. (The flash itself hangs in the sky: {@link RocheSky}.) Nothing of it is made yet: only the
 * places it is called from.
 */
public final class RocheBurst {
    private final RocheFx fx;
    private final RochePlan plan;

    RocheBurst(RocheFx fx) {
        this.fx = fx;
        this.plan = fx.plan;
    }

    /**
     * How much the break-ups running in {@code level} light it now (0: none, 1: full cold daylight), for
     * compat/mixin/ClientLevelMixin, which asks up to three times a frame (the land, the sky, the clouds). One that broke up
     * before this game came does not light anything ({@link RocheArrival#seen}).
     */
    public static float daylight(ClientLevel level, float partial) {
        return 0.0F;
    }

    /** On the strike's clock, for what happens once (a jolt). */
    void tick(Vec3 camera, int t) {
    }

    /** Its light in the world, every frame. */
    void render(GlowBatch world, GlowBatch glare, float partial, CometVisuals.Land land) {
    }

    /** On the screen, every frame. */
    void screen(MoonFx.Screen screen, float partial) {
    }
}
