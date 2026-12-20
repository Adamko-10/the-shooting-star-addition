package dev.ss05.halley.client.proxima;

import dev.ss05.halley.JumboState;
import dev.ss05.halley.ProximaCmeParams;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.ProximaParams;
import dev.ss05.halley.client.FilmView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> Which Proxima CME this client sees in its sky, and at which tick of its plan (2026-12-17, task C3): the one running, or,
 * after it, the one the server says left something in this world's sky (world/ProximaCmeSky). Everything that draws the star, the
 * auroras and the storm asks {@link #sight} and works from {@link ProximaCmePlan} alone, whose functions go on long after
 * the strike; so whoever joins an hour later sees what those who watched it see. The gate is only a running strike's ({@link #gate}).
 */
public final class ProximaCmeAfter {
    /**
     * @param t    the plan's tick, the partial one in (far past its clock's {@code DURATION} once the strike is over)
     * @param left how much of what stays in the sky is left, 1 to 0: below 1 only as a strike ends whose server keeps nothing
     *             ({@code keep_in_sky = false})
     * @param live the running strike, or null after it
     */
    public record Sight(ProximaCmePlan plan, double t, float left, @Nullable ProximaCmeFx live) {
        /** World ticks since it landed; below 0 before. */
        public double since() {
            return this.t - this.plan.at.IMPACT;
        }
    }

    private static String world = "";
    @Nullable
    private static ProximaCmePlan plan;
    /** This game's world clock at the impact. */
    private static double landed;

    private ProximaCmeAfter() {
    }

    /** From the server: what is in this world's sky ({@code since} below 0: nothing). */
    public static void received(String where, Vec3 target, long seed, int[] params, int since) {
        world = where;
        plan = since < 0 ? null : new ProximaCmePlan(target, seed, ProximaCmeParams.decode(params));
        landed = JumboState.clock.getAsDouble() - since;
    }

    /** Leaving the world. */
    public static void clear() {
        plan = null;
    }

    /** A strike's effect ends at its tick {@code t}: its sky goes on from there (its clock may have run at another speed than the world's). */
    static void goOn(ProximaCmePlan of, double t) {
        if (plan != null && plan.seed == of.seed && t > of.at.IMPACT) {
            landed = JumboState.clock.getAsDouble() - (t - of.at.IMPACT);
        }
    }

    /**
     * The CMEs in this client's sky now: those running, the furthest along first (two casters' may run at once), then what an older one
     * left. Empty when there is none.
     */
    public static List<Sight> sights(float partial) {
        if (plan == null && ProximaCmeFx.active().isEmpty() || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return List.of();
        }
        List<Sight> all = new ArrayList<>(2);
        boolean running = false;
        for (ProximaCmeFx fx : ProximaCmeFx.active()) {
            double t = fx.time(partial);
            if (t < fx.plan.at.DURATION) {
                float left = fx.plan.params.stays() ? 1.0F : 1.0F - (float) ProximaCmePlan.smooth((t - fx.plan.at.IMPACT - 240.0) / 180.0);
                all.add(new Sight(fx.plan, t, left, fx));
                running |= plan != null && fx.plan.seed == plan.seed;
            }
        }
        all.sort(Comparator.comparingDouble(s -> -s.t()));
        if (plan != null && !running && world.equals(JumboState.here.get())) {
            double since = JumboState.clock.getAsDouble() - landed;
            // (a bowl that stays hot for good goes on shimmering after the auroras)
            if (since >= 0.0 && (since <= ProximaCmePlan.Sky.AURORA_LASTS || plan.params.radiationTicks() == ProximaParams.PERMANENT)) {
                all.add(new Sight(plan, plan.at.IMPACT + since, 1.0F, null));
            }
        }
        return all;
    }

    /**
     * 2026-12-17 (Fable, C3, round 3; Adam's bug: "the gates are in the sky forever and duplicate"): whether the {@code i}th of {@code sights} shows its
     * gate, with everything that belongs to it (its plates, ring, disc, glow, the mass it holds, the light it vents, the card painted of it for a
     * shader pack). Only a running strike's ({@link Sight#live}): what a strike leaves in the sky after it, and so whatever a client that joins later
     * is told of, never has one. Only while its clock has one ({@link dev.ss05.halley.ProximaCmeClock#gateThere}: from GATE until it has folded up,
     * GATE_GONE after the impact). And not while a newer strike of the same caster ({@link ProximaCmeFx#casterId}) shows its own; two casters'
     * strikes may each show theirs.
     */
    static boolean gate(List<Sight> sights, int i) {
        Sight sight = sights.get(i);
        if (sight.live() == null || !sight.plan().at.gateThere(sight.t())) {
            return false;
        }
        // 2026-12-17 (Fable, C3, round 3, review): newer by when it was cast (serial), wherever it sits in the list: the list is sorted by each
        // strike's own clock, and a newer strike cast at a higher speed can pass an older one's tick
        for (int j = 0; j < sights.size(); j++) {
            Sight newer = sights.get(j);
            if (j != i && newer.live() != null && newer.live().casterId == sight.live().casterId && newer.live().serial > sight.live().serial
                && newer.plan().at.gateThere(newer.t())) {
                return false;
            }
        }
        return true;
    }

    /** The first of {@link #sights}, or null. */
    @Nullable
    public static Sight sight(float partial) {
        List<Sight> all = sights(partial);
        return all.isEmpty() ? null : all.getFirst();
    }

    /** Whether anything of a CME may have to be painted for this frame's sky (not for a bowl that only stays hot). */
    public static boolean painted() {
        Sight s = sight(0.0F);
        return s != null && s.since() <= ProximaCmePlan.Sky.AURORA_LASTS;
    }

    /** How hard the magnetic storm blows where the camera is, 0 to 1: from when the mass leaves the gate, within the scorch, for five minutes. */
    public static double storm(float partial, Vec3 camera) {
        double most = 0.0;
        for (Sight s : sights(partial)) {
            most = Math.max(most, storm(s, camera));
        }
        return most;
    }

    private static double storm(Sight s, Vec3 camera) {
        if (s.t() < s.plan().at.PILLAR) {
            return 0.0;
        }
        double reach = s.plan().params.scorchRadius();
        double near = 1.0 - ProximaCmePlan.smooth((s.plan().horizontal(camera.x, camera.z) - reach) / (reach * 0.25));
        return near * s.left() * (s.since() < 0.0 ? ProximaCmePlan.smooth((s.t() - s.plan().at.PILLAR) / 30.0) : ProximaCmePlan.Sky.storm(s.since()));
    }

    /**
     * From compat/mixin, after {@link ProximaFx#compassSpin}: a compass's needle while the storm blows here, wandering, each compass
     * its own way; -1: it points as usual.
     */
    public static float compassSpin(int seed) {
        if (plan == null && ProximaCmeFx.active().isEmpty()) {
            return -1.0F;
        }
        Vec3 camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().position();
        double storm = storm(0.0F, camera);
        if (storm < 0.05) {
            return -1.0F;
        }
        double s = System.nanoTime() / 1.0E9;
        double wander = (0.5 + 1.4 * storm) * s + seed * 0.618 + 0.15 * Math.sin(s * 5.3 + seed);
        return (float) Mth.positiveModulo(wander, 1.0);
    }

    /** The hole in this world's clouds while its strike runs: {x, z, how far it reaches}, or null (after it the server keeps it, BaldSky). */
    @Nullable
    public static double[] clouds() {
        double[] widest = null;
        for (ProximaCmeFx fx : ProximaCmeFx.active()) {
            double t = fx.time(0.0F);
            // (2026-12-18, Fable, C3, round 4: nothing opens before the impact, ProximaCmePlan.cloudsOpen; the mass falls through them)
            if (t < fx.plan.at.IMPACT || t >= fx.plan.at.DURATION) {
                continue;
            }
            double open = fx.plan.cloudsOpen(t) * (fx.plan.params.stays() ? 1.0 : 1.0 - ProximaCmePlan.smooth((t - fx.plan.at.IMPACT - 240.0) / 180.0));
            if (open > 1.0 && (widest == null || open > widest[2])) {
                widest = new double[] {fx.plan.target.x, fx.plan.target.z, open};
            }
        }
        return widest;
    }
}
