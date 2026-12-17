package dev.ss05.halley.client.film;

import dev.ss05.halley.ProximaCmeParams;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.client.film.MoonStoryboard.Pose;
import dev.ss05.halley.client.film.MoonStoryboard.Stage;
import dev.ss05.halley.client.film.MoonStoryboard.Take;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME's film, its shots in the world (2026-12-17, task C3): the cameras of the approved previz
 * ({@code RETURN/previz/C2}, story.js, the cases press, leave, flash, pillar, hush, hit, wave and after) on the strike's clock, in Luna's
 * film types. From {@link ProximaCmePlan#ORBIT_VIEW} to the flash and from {@link ProximaCmePlan#ORBIT} to the wave the screen is a space
 * scene (client/proxima/ProximaCmeOrbit and ProximaCmeCosmos), so the camera only waits high over the caster then.
 *
 * <p>The previz's distances are for power 1: the close ones are scaled by the bowl, the wide ones by the scorch. Everything round the
 * mark is laid out by {@link ProximaCmePlan#forward} and {@link ProximaCmePlan#right}, whichever way the caster faces; only the two
 * shots of the remote in the hand use their own facing. RimuLib reaches a shot with {@code k} eased, so every curve here is worked out
 * from {@code x.time(p)}, as the previz does it. Every camera is drawn back over land this game has loaded ({@link Stage#keep}), and
 * what it looks at is aimed from where it ended up.
 */
public final class ProximaCmeStoryboard {
    /** How far off a look-at point is put when the shot aims along a way rather than at a place. */
    private static final double FAR = 200.0;
    /** How high the pull up off the shoulder goes (through the clouds) before the white punch (camLeave's). */
    private static final double RISE = 480.0;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    private ProximaCmeStoryboard() {
    }

    public static List<Take> takes(ProximaCmePlan plan) {
        List<Take> takes = new ArrayList<>();
        Vec3 mark = plan.target;
        Vec3 f = plan.forward;
        Vec3 r = plan.right;
        // the previz's sizes are power 1's
        double wide = plan.params.scorchRadius() / (double) ProximaCmeParams.SCORCH;

        // 1. Uplink: over the shoulder, close on the remote in their hand, a slow push in; the button at tick 7. (The flare's own camera:
        //    from before them, where the game really holds the remote; the previz's, from behind, only saw grass in the first test run)
        takes.add(Take.cut(0, ProximaCmePlan.LEAVE, (x, p, k) -> {
            double e = eased(x, p, 0, ProximaCmePlan.LEAVE);
            Vec3 feet = x.feet(p);
            Vec3 hand = frame(x, feet, 0.36, 1.38, 0.62);
            Vec3 pos = frame(x, feet, lerp(e, 1.3, 1.08), lerp(e, 1.72, 1.56), lerp(e, 2.0, 1.75));
            if (!FilmLand.sees(pos, hand)) {
                // in a hole too tight for a camera before them: from over their head instead
                pos = feet.add(x.forward().scale(-0.3)).add(0.0, 2.6, 0.0);
            }
            // (a little under the hand: the arm is raised while the button is pressed and hangs lower after it)
            return new Pose(pos, hand.add(0.0, -0.22, 0.0), (float) lerp(e, 44.0, 37.0), 0.0F);
        }));

        // 2. Leaving Earth (camLeave): a whip turn to look straight down, then straight up off the shoulder, faster and faster,
        //    through the clouds; at ORBIT_VIEW the white punch and Earth from orbit (ProximaCmeOrbit).
        takes.add(Take.cut(ProximaCmePlan.LEAVE, ProximaCmePlan.ORBIT_VIEW, (x, p, k) -> {
            double q = ProximaCmePlan.ramp(x.time(p), ProximaCmePlan.LEAVE, ProximaCmePlan.ORBIT_VIEW);
            double turn = ProximaCmePlan.smooth(q / 0.3);
            double rise = rise(q);
            Vec3 feet = x.feet(p);
            Vec3 base = above(feet);
            Vec3 fw = x.forward();
            Vec3 rt = new Vec3(-fw.z, 0.0, fw.x);
            Vec3 pos = base.add(fw.scale(-lerp(turn, 1.5, 0.4))).add(rt.scale(lerp(turn, 0.55, 0.0))).add(0.0, riseOf(rise), 0.0);
            Vec3 look = base.add(fw.scale(lerp(turn, 6.0, 0.05))).add(0.0, lerp(turn, 1.4, 0.0), 0.0);
            Vec3 kept = x.keep(pos, feet);
            return new Pose(kept, look.add(kept.subtract(pos)), (float) lerp(rise, 52.0, 74.0), 0.0F);
        }));
        // the space shots (leaving, the transit, Proxima Centauri, the gate): the camera waits where the pull up ended
        takes.add(Take.cut(ProximaCmePlan.ORBIT_VIEW, ProximaCmePlan.FLASH, (x, p, k) -> aloft(x, p)));

        // 12. The flash: from low at the caster's left, looking up past them; Proxima blazes 58 degrees up beyond, the gate near the
        //     zenith.
        takes.add(Take.cut(ProximaCmePlan.FLASH, ProximaCmePlan.PILLAR, (x, p, k) -> {
            double e = eased(x, p, ProximaCmePlan.FLASH, ProximaCmePlan.PILLAR);
            Vec3 feet = x.feet(p);
            Vec3 pos = above(feet).add(r.scale(lerp(e, -2.5, -2.15))).add(f.scale(lerp(e, -0.95, -0.8))).add(0.0, 0.35, 0.0);
            Vec3 kept = x.keep(pos, feet);
            Vec3 to = r.scale(0.9).subtract(f.scale(0.36)).normalize();
            double up = Math.toRadians(lerp(e, 47.0, 44.0));
            return new Pose(kept, kept.add(to.scale(Math.cos(up) * FAR)).add(0.0, Math.sin(up) * FAR, 0.0), (float) lerp(e, 98.0, 94.0),
                0.0F);
        }));

        // 13 and 14. The pillar and the hush: wide and low, 330 blocks from the mark, a slow tilt up it; held through the hush.
        //     The tilt is kept as an angle, so that it frames the same wherever the camera was drawn in to.
        takes.add(Take.cut(ProximaCmePlan.PILLAR, ProximaCmePlan.HUSH, (x, p, k) ->
            pillar(x, p, mark, f, r, wide, eased(x, p, ProximaCmePlan.PILLAR, ProximaCmePlan.HUSH))));
        takes.add(Take.cut(ProximaCmePlan.HUSH, ProximaCmePlan.IMPACT, (x, p, k) -> pillar(x, p, mark, f, r, wide, 1.0)));

        // 15. Ground zero: a hard cut wide, three-quarters on, 420 blocks out and 50 up.
        takes.add(Take.cut(ProximaCmePlan.IMPACT, ProximaCmePlan.ORBIT, (x, p, k) -> {
            double e = eased(x, p, ProximaCmePlan.IMPACT, ProximaCmePlan.ORBIT);
            Vec3 at = mark.add(f.scale(lerp(e, -400.0, -430.0) * wide)).add(r.scale(lerp(e, 150.0, 165.0) * wide));
            Vec3 pos = over(x, p, near(at, mark), mark.y + lerp(e, 46.0, 58.0) * wide * drawn(at, mark), 3.0);
            return new Pose(pos, mark.add(0.0, 60.0 * wide, 0.0), 72.0F, 0.0F);
        }));
        // 16. Seen from orbit (ProximaCmeOrbit): the camera waits.
        takes.add(Take.cut(ProximaCmePlan.ORBIT, ProximaCmePlan.WAVE_SHOT, (x, p, k) -> aloft(x, p)));

        // 17. The wave: in front of it, pulling back and up as it comes on and passes under.
        takes.add(Take.cut(ProximaCmePlan.WAVE_SHOT, ProximaCmePlan.AFTER, (x, p, k) -> {
            double q = ProximaCmePlan.ramp(x.time(p), ProximaCmePlan.WAVE_SHOT, ProximaCmePlan.AFTER);
            double e = ProximaCmePlan.smooth(q);
            double climb = ProximaCmePlan.ramp(q, 0.25, 1.0);
            Vec3 at = mark.add(f.scale(lerp(e, -405.0, -500.0) * wide)).add(r.scale(lerp(e, -40.0, -90.0) * wide));
            Vec3 pos = over(x, p, at, mark.y + lerp(climb * climb, 9.0, 150.0) * wide, 2.0);
            return new Pose(pos, mark.add(0.0, lerp(e, 55.0, 10.0) * wide, 0.0), 76.0F, 0.0F);
        }));

        // 18. Afterwards: high, a slow turn round the bowl.
        takes.add(Take.cut(ProximaCmePlan.AFTER, ProximaCmePlan.FILM_END, (x, p, k) -> {
            double e = eased(x, p, ProximaCmePlan.AFTER, ProximaCmePlan.FILM_END);
            double turn = lerp(e, -0.5, 0.1);
            double c = Math.cos(turn);
            double s = Math.sin(turn);
            // the way back from the mark toward the caster's side, turned (the previz's atan2 angle plus the turn)
            Vec3 away = new Vec3(-f.x * c + f.z * s, 0.0, -f.x * s - f.z * c);
            Vec3 at = mark.add(away.scale(lerp(e, 400.0, 520.0) * wide));
            Vec3 pos = over(x, p, near(at, mark), mark.y + lerp(e, 170.0, 240.0) * wide * drawn(at, mark), 4.0);
            return new Pose(pos, mark.add(0.0, 45.0 * wide * drawn(at, mark) * drawn(at, mark), 0.0), 68.0F, 0.0F);
        }));
        return takes;
    }

    /**
     * How high over the caster's feet the pull up is at film tick {@code ct}, in blocks (the previz's ALTITUDE readout shows it less
     * one): a whip turn first, then faster and faster, {@link #RISE} at the white punch.
     */
    public static double riseHeight(double ct) {
        return riseOf(rise(ProximaCmePlan.ramp(ct, ProximaCmePlan.LEAVE, ProximaCmePlan.ORBIT_VIEW)));
    }

    /** How far through the climb the pull up is, {@code q} of the way from LEAVE to ORBIT_VIEW (it starts after the whip turn). */
    private static double rise(double q) {
        double k = ProximaCmePlan.ramp(q, 0.22, 1.0);
        return k * k;
    }

    private static double riseOf(double rise) {
        return lerp(rise, 2.3, RISE);
    }

    /** The pillar's shot, {@code q} of the way through its tilt (1 through the hush). */
    private static Pose pillar(Stage x, float p, Vec3 mark, Vec3 f, Vec3 r, double wide, double q) {
        Vec3 at = mark.add(f.scale(-330.0 * wide)).add(r.scale(70.0 * wide));
        Vec3 pos = over(x, p, at, Double.NEGATIVE_INFINITY, 4.0);
        // the previz looks at a point 250 then 165 blocks over the mark, 337 blocks off, from 4 over the ground
        double up = Math.atan2(lerp(q, 250.0, 165.0) * wide - 4.0, 337.3 * wide);
        Vec3 to = flat(mark.subtract(pos), f);
        return new Pose(pos, pos.add(to.scale(Math.cos(up) * FAR)).add(0.0, Math.sin(up) * FAR, 0.0), 84.0F, 0.0F);
    }

    /**
     * How much of the way from the mark a wide camera at {@code at} may stand, 0 to 1: the fog hides the land past the view distance, and a
     * camera further off than most of that films only haze (the whole last shot of the first test run). It comes down with it.
     */
    private static double drawn(Vec3 at, Vec3 mark) {
        double sight = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0 * 0.78;
        return Math.min(1.0, sight / Math.max(1.0, Math.hypot(at.x - mark.x, at.z - mark.z)));
    }

    private static Vec3 near(Vec3 at, Vec3 mark) {
        return mark.lerp(at, drawn(at, mark));
    }

    /**
     * A camera wanted over {@code at} at height {@code y}, but never less than {@code clear} over the land there, drawn back over
     * land this game has loaded first, so that the land's height is the one where it ends up.
     */
    private static Vec3 over(Stage x, float p, Vec3 at, double y, double clear) {
        Vec3 feet = x.feet(p);
        Vec3 kept = x.keep(new Vec3(at.x, Math.max(y, at.y), at.z), feet);
        double ground = FilmLand.level(new Vec3(kept.x, at.y, kept.z));
        return x.keep(new Vec3(kept.x, Math.max(y, ground + clear), kept.z), feet);
    }

    /** Where the camera waits while the screen is space: high over the caster, looking down (the land is ready when it comes back). */
    private static Pose aloft(Stage x, float p) {
        Vec3 feet = x.feet(p);
        Vec3 fw = x.forward();
        Vec3 pos = x.keep(feet.add(fw.scale(-0.4)).add(0.0, RISE, 0.0), feet);
        return new Pose(pos, pos.add(fw.scale(0.05)).subtract(UP), 74.0F, 0.0F);
    }

    /** Their feet, or the land's level over them when they stand well under it (in a hole or a crack: LET IT PASS's). */
    private static Vec3 above(Vec3 feet) {
        double land = FilmLand.level(feet);
        double deep = ProximaCmePlan.smooth((land - feet.y - 1.5) / 2.5);
        return new Vec3(feet.x, Math.max(feet.y, land - 1.5 * (1.0 - deep)), feet.z);
    }

    /** {@code v} along the ground, of length 1; {@code or} where it has no length. */
    private static Vec3 flat(Vec3 v, Vec3 or) {
        Vec3 level = new Vec3(v.x, 0.0, v.z);
        return level.lengthSqr() < 1.0E-6 ? or : level.normalize();
    }

    /** The previz's eased shot fraction, worked out from the film's own clock (RimuLib's k is eased already). */
    private static double eased(Stage x, float p, int from, int to) {
        return ProximaCmePlan.smooth(ProximaCmePlan.ramp(x.time(p), from, to));
    }

    /** A spot beside them: {@code right}, {@code up} and {@code ahead} of their feet, as they face. */
    private static Vec3 frame(Stage x, Vec3 feet, double right, double up, double ahead) {
        Vec3 fw = x.forward();
        return feet.add(new Vec3(-fw.z, 0.0, fw.x).scale(right)).add(fw.scale(ahead)).add(0.0, up, 0.0);
    }

    private static double lerp(double k, double a, double b) {
        return a + (b - a) * k;
    }
}
