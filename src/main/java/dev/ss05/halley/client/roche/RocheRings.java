package dev.ss05.halley.client.roche;

import dev.ss05.halley.RocheParams;
import dev.ss05.halley.RochePlan;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;

/**
 * The rings Roche leaves in the sky after its strike ends (the previz: it stays 3 game days, thinning from its inner
 * edge, the last band fading at the end; a server setting keeps it for good). Kept on the client that saw it form, by
 * the world's game time (so a stopped day cycle doesn't hold it), drawn by {@link RocheSky}. Gone when the player
 * leaves the world.
 */
public final class RocheRings {
    /** One ring: the strike that made it, and the game ticks it formed and goes ({@link Long#MAX_VALUE}: never). */
    public record Ring(ClientLevel level, RochePlan plan, long from, long until) {
        /** How much of it has thinned away (0: whole, 1: gone). */
        public double thin(long now) {
            return this.until == Long.MAX_VALUE ? 0.0 : Mth.clamp((now - this.from) / (double) Math.max(1L, this.until - this.from), 0.0, 1.0);
        }
    }

    private static final List<Ring> RINGS = new ArrayList<>();

    private RocheRings() {
    }

    static void add(ClientLevel level, RochePlan plan) {
        long now = level.getGameTime();
        int ticks = plan.params.ringTicks();
        RINGS.add(new Ring(level, plan, now, ticks == RocheParams.FOREVER ? Long.MAX_VALUE : now + Math.max(20, ticks)));
        // the newest few only (Codex C14: every kept ring was drawn every frame, so the cost grew with each cast)
        while (RINGS.size() > MAX_RINGS) {
            RINGS.remove(0);
        }
    }

    /** At most this many rings in the sky at once (the oldest goes). */
    private static final int MAX_RINGS = 3;

    /** The rings still in this world's sky. */
    public static List<Ring> active(ClientLevel level) {
        long now = level.getGameTime();
        RINGS.removeIf(ring -> ring.level != level || now > ring.until);
        return RINGS;
    }

    public static boolean any() {
        return !RINGS.isEmpty();
    }

    /** Leaving the world. */
    public static void clearAll() {
        RINGS.clear();
    }
}
