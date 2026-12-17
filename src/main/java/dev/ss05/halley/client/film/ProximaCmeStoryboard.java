package dev.ss05.halley.client.film;

import dev.ss05.halley.ProximaCmeClock;
import dev.ss05.halley.ProximaCmeParams;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.client.film.MoonStoryboard.Path;
import dev.ss05.halley.client.film.MoonStoryboard.Pose;
import dev.ss05.halley.client.film.MoonStoryboard.Stage;
import dev.ss05.halley.client.film.MoonStoryboard.Take;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME's film, its shots in the world (2026-12-17, task C3, second round): the land cameras of the approved
 * previz ({@code RETURN/previz/C2b}, cameras.js: C_.press, the crane in filmFrame, camLeave, C_.flash, pillar, toPillar, hit, wave,
 * after, toAfter, home) on the cast's clock ({@link ProximaCmePlan#at}: the 59 s film or the extended one), in Luna's film types. From
 * {@code ORBIT_VIEW} to the flash and from {@code ORBIT} to the wave the screen is a space scene (client/proxima/ProximaCmeOrbit and
 * ProximaCmeCosmos), so the camera only waits then, where the next land shot will want the land loaded.
 *
 * <p>2026-12-17 (Fable, C3): no bare cuts (Adam: "the shots arent mixed together right, the cuts are sudden"). Every camera here is one
 * function of the film's clock ({@link #camera}), and where the previz had a cut it now runs one moving pose into the next
 * ({@link #join}: place, way and lens blended, both poses going on meanwhile), so the takes below meet wherever they are put. The one
 * hard cut left is the impact's, on its impact frames.
 *
 * <p>The previz's distances are for power 1: the close ones are scaled by the bowl, the wide ones by the scorch. Everything round the
 * mark is laid out by {@link ProximaCmePlan#forward} and {@link ProximaCmePlan#right}, whichever way the caster faces; only the shots
 * of the remote in the hand and the crane over the caster's head use their own facing. RimuLib reaches a shot with {@code k} eased,
 * so every curve here is worked out from {@code x.time(p)}. Every camera is drawn back over land this game has loaded
 * ({@link Stage#keep}).
 */
public final class ProximaCmeStoryboard {
    /** How far off a look-at point is put when the shot aims along a way rather than at a place. */
    private static final double FAR = 200.0;
    /** How high the crane over the caster's head goes (through the clouds) before the white punch (camLeave's). */
    private static final double RISE = 480.0;
    /**
     * The crane looks down at the caster a hair toward where it came from (3 degrees), so the picture's top stays the way it came from
     * (the previz's up, the caster's back): a camera that looked straight down would have no way to face, and spin.
     */
    private static final double TILT = 0.055;
    /** The caster's eyes over their feet, where the film ends (a player's eye height). */
    private static final double EYES = 1.62;

    private ProximaCmeStoryboard() {
    }

    public static List<Take> takes(ProximaCmePlan plan) {
        ProximaCmeClock at = plan.at;
        // the shot list's own ends; the camera is the same function across all of them, so they only name the shots
        int[] ends = at.extended
            ? new int[] {0, at.LEAVE, at.ORBIT_VIEW, at.FLASH, at.PILLAR, at.HUSH, at.IMPACT, at.ORBIT, at.WAVE_SHOT, at.AFTER, at.FILM_END}
            : new int[] {0, at.LEAVE, at.ORBIT_VIEW, at.FLASH, at.PILLAR, at.HUSH, at.IMPACT, at.WAVE_SHOT, at.AFTER, at.FILM_END};
        Path path = (x, p, k) -> camera(plan, x, p, x.time(p));
        List<Take> takes = new ArrayList<>();
        for (int i = 0; i + 1 < ends.length; i++) {
            takes.add(Take.cut(ends[i], ends[i + 1], path));
        }
        return takes;
    }

    /** The film's camera on the land at its tick {@code t} (the previz's filmFrame, its land cases). */
    private static Pose camera(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        if (t < at.ORBIT_VIEW) {
            // 1 and 2. Uplink, and the crane over the caster's head up through the clouds to the white punch
            return leave(at, x, p, t);
        }
        if (t < at.FLASH) {
            // the space shots: the camera stays where the crane ended (the land under it is ready for the flash)
            return leave(at, x, p, at.ORBIT_VIEW);
        }
        if (t < at.HUSH) {
            // the flash, and on into the pillar: it rises off the caster and glides back (toPillar)
            double k = ease5((t - at.PILLAR + (at.extended ? 18.0 : 10.0)) / (at.extended ? 48.0 : 36.0));
            return settle(x, p, join(flash(plan, x, p, t), pillar(plan, x, p, t), k, 16.0));
        }
        if (t < at.IMPACT) {
            // the hush: held
            return pillar(plan, x, p, at.HUSH);
        }
        // the impact: the one hard cut, on its impact frames
        Pose wave;
        if (at.extended) {
            if (t < at.ORBIT) {
                // ground zero; the blast takes the camera up with it into the white (the impact from orbit is ProximaCmeOrbit's)
                return hit(plan, x, p, t);
            }
            // (from orbit: it waits over the wave's first place, so that place is loaded as it falls back into it)
            wave = toAfter(plan, x, p, t);
        } else {
            // the short film goes straight on from ground zero to the front of the wave
            wave = settle(x, p, join(hit(plan, x, p, t), toAfter(plan, x, p, t), ease5((t - at.WAVE_SHOT + 18.0) / 36.0), 0.0));
        }
        // and home, into the caster's own eyes, where the game takes over
        return join(wave, home(plan, x, p), ease5((t - at.FILM_END + 64.0) / 64.0), 0.0);
    }

    // ---- 1 and 2: the uplink and the crane. ---------------------------------------------------------------------------------

    /**
     * Close on the remote in their hand from before them, a slow push in, the button at tick 7; from 18 ticks before {@code LEAVE} one
     * crane move up before them and over their head, looking at them all the way, then straight up through the clouds.
     */
    private static Pose leave(ProximaCmeClock at, Stage x, float p, double t) {
        Vec3 feet = x.feet(p);
        Vec3 fw = x.forward();
        Pose press = press(x, p, t, feet);
        double h = riseHeight(at, t);
        Vec3 base = above(feet);
        // over them, a little ahead of them, so the camera's heading stays the press camera's (toward them)
        Vec3 overPos = base.add(fw.scale(0.4)).add(0.0, h, 0.0);
        Vec3 overLook = base.add(fw.scale(0.4 - TILT * h));
        double rise = rise(at, t);
        double k = ease5((t - at.LEAVE + 18.0) / 32.0);
        // the previz lerps the two look-at points (it keeps the caster in the frame), and lifts the move 0.9 blocks in its middle
        Vec3 pos = press.position().lerp(overPos, k).add(0.0, 0.9 * Math.sin(Math.PI * k), 0.0);
        Vec3 look = press.look().lerp(overLook, k);
        Vec3 kept = x.keep(pos, feet);
        return new Pose(kept, look.add(kept.subtract(pos)), (float) lerp(k, press.fov(), lerp(rise, 52.0, 74.0)), 0.0F);
    }

    /** The uplink: before them, close on the remote, a slow push in (C_.press; from before them, where the game holds the remote). */
    private static Pose press(Stage x, float p, double t, Vec3 feet) {
        double e = ProximaCmePlan.smooth(t / 60.0);
        Vec3 hand = frame(x, feet, 0.36, 1.38, 0.62);
        Vec3 pos = frame(x, feet, lerp(e, 1.3, 1.08), lerp(e, 1.72, 1.56), lerp(e, 2.0, 1.75));
        if (!FilmLand.sees(pos, hand)) {
            // in a hole too tight for a camera before them: from over their head instead
            pos = feet.add(x.forward().scale(0.3)).add(0.0, 2.6, 0.0);
        }
        // (a little under the hand: the arm is raised while the button is pressed and hangs lower after it; no lower, or the frame cuts
        // the top of their head off)
        return new Pose(pos, hand.add(0.0, lerp(e, -0.10, -0.04), 0.0), (float) lerp(e, 44.0, 39.0), 0.0F);
    }

    /**
     * How high over the caster's feet the crane is at film tick {@code ct}, in blocks (the previz's ALTITUDE readout shows it less one):
     * faster and faster, {@link #RISE} at the white punch. Before {@code LEAVE} it is where the crane is joined to (camLeave at 0.3).
     */
    public static double riseHeight(ProximaCmeClock at, double ct) {
        return lerp(rise(at, ct), 2.3, RISE);
    }

    private static double rise(ProximaCmeClock at, double ct) {
        double q = Math.max(0.3, (ct - at.LEAVE) / (at.ORBIT_VIEW - at.LEAVE));
        double k = ProximaCmePlan.ramp(q, 0.22, 1.0);
        return k * k;
    }

    // ---- 12 to 14: the flash, the pillar, the hush. -----------------------------------------------------------------------

    /** From low at the caster's left, looking up past them: Proxima blazes 58 degrees up beyond, the gate near the zenith. */
    private static Pose flash(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        double e = ProximaCmePlan.smooth(ProximaCmePlan.ramp(t, at.FLASH, at.PILLAR));
        Vec3 f = plan.forward;
        Vec3 r = plan.right;
        Vec3 feet = x.feet(p);
        Vec3 pos = above(feet).add(r.scale(lerp(e, -2.5, -2.15))).add(f.scale(lerp(e, -0.95, -0.8))).add(0.0, 0.35, 0.0);
        Vec3 kept = x.keep(pos, feet);
        Vec3 to = r.scale(0.9).subtract(f.scale(0.36)).normalize();
        double up = Math.toRadians(lerp(e, 47.0, 44.0));
        return new Pose(kept, kept.add(to.scale(Math.cos(up) * FAR)).add(0.0, Math.sin(up) * FAR, 0.0), (float) lerp(e, 98.0, 94.0), 0.0F);
    }

    /**
     * Wide and low, 330 blocks from the mark, a slow tilt up the pillar from {@code PILLAR} to the hush. The tilt is kept as an angle,
     * so that it frames the same wherever the camera was drawn in to.
     */
    private static Pose pillar(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        double q = ProximaCmePlan.smooth(ProximaCmePlan.ramp(t, at.PILLAR, at.HUSH));
        Vec3 mark = plan.target;
        double wide = wide(plan);
        Vec3 spot = mark.add(plan.forward.scale(-330.0 * wide)).add(plan.right.scale(70.0 * wide));
        Vec3 pos = over(x, p, spot, Double.NEGATIVE_INFINITY, 4.0);
        // the previz looks at a point 250 then 165 blocks over the mark, 337 blocks off, from 4 over the ground
        double up = Math.atan2(lerp(q, 250.0, 165.0) * wide - 4.0, 337.3 * wide);
        Vec3 to = flat(mark.subtract(pos), plan.forward);
        return new Pose(pos, pos.add(to.scale(Math.cos(up) * FAR)).add(0.0, Math.sin(up) * FAR, 0.0), 84.0F, 0.0F);
    }

    // ---- 15 to 18: ground zero, the wave, afterwards, home. -----------------------------------------------------------------

    /** Ground zero: wide, three-quarters on, 420 blocks out and 50 up; in the extended film the blast takes it up into the white. */
    private static Pose hit(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        Vec3 mark = plan.target;
        double wide = wide(plan);
        double e = ProximaCmePlan.smooth((t - at.IMPACT) / 50.0);
        double up = at.extended ? Math.pow(ProximaCmePlan.ramp(t, at.ORBIT - 20.0, at.ORBIT), 2.6) : 0.0;
        Vec3 spot = mark.add(plan.forward.scale(lerp(e, -400.0, -430.0) * wide)).add(plan.right.scale(lerp(e, 150.0, 165.0) * wide));
        Vec3 pos = over(x, p, near(spot, mark), mark.y + lerp(e, 46.0, 58.0) * wide * drawn(spot, mark) + 620.0 * wide * up, 3.0);
        return new Pose(pos, mark.add(0.0, 60.0 * wide, 0.0), (float) (72.0 + 10.0 * up), 0.0F);
    }

    /**
     * The wave: in front of it, going back and up as it comes on and passes under. In the extended film it first falls out of the sky
     * (out of the orbit shot's white) to the front of the wave; before {@code WAVE_SHOT} it waits up there.
     */
    private static Pose wave(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        Vec3 mark = plan.target;
        double wide = wide(plan);
        double k = ProximaCmePlan.ramp(t, at.WAVE_SHOT, at.AFTER);
        double e = ProximaCmePlan.smooth(k);
        double climb = ProximaCmePlan.ramp(k, 0.25, 1.0);
        double fall = at.extended ? Math.pow(1.0 - ProximaCmePlan.ramp(t, at.WAVE_SHOT, at.WAVE_SHOT + 26.0), 3.0) : 0.0;
        Vec3 spot = mark.add(plan.forward.scale(lerp(e, -405.0, -500.0) * wide)).add(plan.right.scale(lerp(e, -40.0, -90.0) * wide));
        double y = mark.y + lerp(climb * climb, 9.0, 150.0) * wide * drawn(spot, mark) + 420.0 * wide * fall;
        // 2026-12-17 (Fable, C3, first run): with a short view distance the camera stands where the wall of fire runs (its top leans 1.18 times
        // as far out), and for a second the picture was only its smoke: it rises over the crown before the wall gets there
        Vec3 stand = near(spot, mark);
        double front = plan.waveRadius(t);
        double lift = ProximaCmePlan.smooth((front * 1.18 - Math.hypot(stand.x - mark.x, stand.z - mark.z) + 140.0) / 120.0);
        y += lift * Math.max(0.0, mark.y + plan.waveHeight(front) + 24.0 - y);
        Vec3 pos = over(x, p, stand, y, 2.5);
        return new Pose(pos, mark.add(0.0, lerp(e, 55.0, 10.0) * wide, 0.0), 76.0F, 0.0F);
    }

    /** Afterwards: high, a slow turn round the bowl. */
    private static Pose after(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        Vec3 mark = plan.target;
        Vec3 f = plan.forward;
        double wide = wide(plan);
        double e = ProximaCmePlan.smooth(ProximaCmePlan.ramp(t, at.AFTER, at.FILM_END));
        double turn = lerp(e, -0.5, 0.1);
        double c = Math.cos(turn);
        double s = Math.sin(turn);
        // the way back from the mark toward the caster's side, turned (the previz's atan2 angle plus the turn)
        Vec3 away = new Vec3(-f.x * c + f.z * s, 0.0, -f.x * s - f.z * c);
        Vec3 spot = mark.add(away.scale(lerp(e, 400.0, 520.0) * wide));
        double drawn = drawn(spot, mark);
        Vec3 pos = over(x, p, near(spot, mark), mark.y + lerp(e, 170.0, 240.0) * wide * drawn, 4.0);
        return new Pose(pos, mark.add(0.0, 45.0 * wide * drawn * drawn, 0.0), 68.0F, 0.0F);
    }

    /** The wave's move going on into the slow turn high over the bowl (toAfter). */
    private static Pose toAfter(ProximaCmePlan plan, Stage x, float p, double t) {
        double k = ease5((t - plan.at.AFTER + 26.0) / 56.0);
        return settle(x, p, join(wave(plan, x, p, t), after(plan, x, p, t), k, 0.0));
    }

    /**
     * The caster's own eyes, where they stand now. For the caster themselves, their own look and lens, so the game takes over without a
     * jump; for anyone else watching their film, the previz's: toward the mark, a little up.
     */
    private static Pose home(ProximaCmePlan plan, Stage x, float p) {
        Vec3 feet = x.feet(p);
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer me = minecraft.player;
        float fov = minecraft.options.fov().get().floatValue();
        if (me != null && me.position().distanceToSqr(feet) < 1.0) {
            Vec3 eye = me.getEyePosition(p);
            return new Pose(eye, eye.add(me.getViewVector(p).scale(FAR)), fov, 0.0F);
        }
        Vec3 eye = feet.add(0.0, EYES, 0.0);
        return new Pose(eye, new Vec3(plan.target.x, eye.y + 4.0, plan.target.z), fov, 0.0F);
    }

    // ---- The join (cameras.js' join). ---------------------------------------------------------------------------------------

    /**
     * From one moving pose to another, {@code k} of the way: the place moved along a line (lifted {@code arc} blocks in the middle), the
     * way it looks turned along the great circle between the two, the lens blended. Both poses go on moving meanwhile.
     */
    private static Pose join(Pose a, Pose b, double k, double arc) {
        if (k <= 0.0) {
            return a;
        }
        if (k >= 1.0) {
            return b;
        }
        Vec3 pos = a.position().lerp(b.position(), k).add(0.0, arc * Math.sin(Math.PI * k), 0.0);
        Vec3 from = a.look().subtract(a.position()).normalize();
        Vec3 to = b.look().subtract(b.position()).normalize();
        double angle = Math.acos(Math.max(-1.0, Math.min(1.0, from.dot(to))));
        Vec3 way;
        if (angle < 1.0E-4 || Math.PI - angle < 1.0E-3) {
            way = from.lerp(to, k).add(0.0, 1.0E-6, 0.0).normalize();
        } else {
            double s = Math.sin(angle);
            way = from.scale(Math.sin((1.0 - k) * angle) / s).add(to.scale(Math.sin(k * angle) / s));
        }
        return new Pose(pos, pos.add(way.scale(FAR)), (float) lerp(k, a.fov(), b.fov()), (float) lerp(k, a.roll(), b.roll()));
    }

    /** A joined pose drawn back over loaded land and out of the ground, as every pose it was made of was (its look moved with it). */
    private static Pose settle(Stage x, float p, Pose pose) {
        Vec3 kept = x.keep(pose.position(), x.feet(p));
        return new Pose(kept, pose.look().add(kept.subtract(pose.position())), pose.fov(), pose.roll());
    }

    // ---- Helpers. ---------------------------------------------------------------------------------------------------------

    /** The previz's sizes are power 1's. */
    private static double wide(ProximaCmePlan plan) {
        return plan.params.scorchRadius() / (double) ProximaCmeParams.SCORCH;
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

    /** A spot beside them: {@code right}, {@code up} and {@code ahead} of their feet, as they face. */
    private static Vec3 frame(Stage x, Vec3 feet, double right, double up, double ahead) {
        Vec3 fw = x.forward();
        return feet.add(new Vec3(-fw.z, 0.0, fw.x).scale(right)).add(fw.scale(ahead)).add(0.0, up, 0.0);
    }

    /** The previz's ease5: smootherstep, still at both ends. */
    private static double ease5(double x) {
        double k = Math.max(0.0, Math.min(1.0, x));
        return k * k * k * (k * (6.0 * k - 15.0) + 10.0);
    }

    private static double lerp(double k, double a, double b) {
        return a + (b - a) * k;
    }
}
