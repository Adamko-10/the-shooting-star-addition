package dev.ss05.halley.client.roche;

import dev.ss05.halley.RocheParams;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Since when this game has been watching a Roche, for one {@link RocheFx}. Whoever was there at the cast, and stayed, has
 * seen all of it. A player who came after it (their effect begins part-way: {@link RocheParams#startTick}) or is back from
 * another world sees it from then on, without the one-time moments (flashes, impact frames, jolts, blasts) that were
 * already going on, as if they went off on arrival. In any other world nothing of it is heard or seen.
 */
public final class RocheArrival {
    /** The world the strike runs in. */
    @Nullable
    private final ResourceKey<Level> world;
    /** This game's view is not in that world (yet, or any more). Never for a watcher who was there at the cast and stayed. */
    private boolean away;
    /** The plan's tick this game has watched it since: all along, for a cast. */
    private double since = Double.NEGATIVE_INFINITY;

    /** @param data the strike's sizes from the effect packet */
    RocheArrival(int[] data) {
        ClientLevel level = Minecraft.getInstance().level;
        this.world = level != null ? level.dimension() : null;
        if (RocheParams.startTick(data) > 0) {
            this.leave();
        }
    }

    /** Whether this game shows the world the strike runs in. */
    public boolean here() {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.dimension() == this.world;
    }

    /** Whether a one-time moment that began at plan tick {@code start} is shown here: not one from before this game came. */
    public boolean seen(double start) {
        return start >= this.since;
    }

    /** Whether the screen may show it now: this game's view was in its world at the last tick, and still is. */
    boolean watching() {
        return !this.away && this.here();
    }

    /**
     * Once a tick, at the plan's tick {@code t}: whether this game's view is in its world. After a login or a change of
     * world the camera stands where it last was until the new world's first frame is drawn, and sounds and shakes measure
     * from the camera, so an effect that begins part-way waits for that frame (its clock runs on).
     */
    boolean arrived(Minecraft minecraft, int t) {
        if (!this.here()) {
            this.leave();
            return false;
        }
        if (this.away) {
            Entity viewer = minecraft.gameRenderer.getMainCamera().entity();
            if (viewer == null || viewer.level() != minecraft.level) {
                return false;
            }
            this.away = false;
            this.since = t;
        }
        return true;
    }

    private void leave() {
        this.away = true;
        this.since = Double.POSITIVE_INFINITY;
    }
}
