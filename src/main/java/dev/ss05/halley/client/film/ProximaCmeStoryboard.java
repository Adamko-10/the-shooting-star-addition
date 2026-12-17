package dev.ss05.halley.client.film;

import dev.ss05.halley.ProximaCmeClock;
import dev.ss05.halley.ProximaCmeParams;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.ProximaPlan;
import dev.ss05.halley.client.film.MoonStoryboard.Path;
import dev.ss05.halley.client.film.MoonStoryboard.Pose;
import dev.ss05.halley.client.film.MoonStoryboard.Stage;
import dev.ss05.halley.client.film.MoonStoryboard.Take;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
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
 *
 * <p>2026-12-17 (Fable, C3, round 3; Adam: "try your best to replicate the original as much as possible"): the shots are SA-04A's own
 * ({@link ProximaStoryboard}, its numbers word for word, on this clock): its uplink and its whip and exponential pull up through the clouds;
 * on the land its flash beside the caster, its front low beside the mark, its slow turn high over the land, its hush looking up into what
 * comes down (fov 76 to 92, roll 0 to 4), its ground zero three-quarters on, its shock wave pulling back, and its last shot wide on the
 * bowl, where RimuLib hands the view back (no glide into the caster's eyes any more). Placed for our gate (360 up, 180 back, ring 70) and
 * our bigger bowl. Joined by short blends (8 to 16 ticks) instead of one floating camera; the impact stays the one hard cut.
 */
public final class ProximaCmeStoryboard {
    /** How far off a look-at point is put when the shot aims along a way rather than at a place. */
    private static final double FAR = 200.0;
    /** How long a shot-to-shot blend on the land takes, in ticks (Adam's "no sudden cuts", kept short so the shots still read as shots). */
    private static final double BLEND = 16.0;
    /** How much of the pillar's time SA-04A's front shot has before its slow turn takes over (48 of its 112 ticks, FRONT to HUSH). */
    private static final double FRONT_SHARE = 48.0 / 112.0;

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

    /** The film's camera on the land at its tick {@code t}. */
    private static Pose camera(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        if (t < at.ORBIT_VIEW) {
            // 1 and 2. Uplink, and the whip and the pull straight up through the clouds to the white punch
            return leave(at, x, p, t);
        }
        if (t < at.FLASH) {
            // the space shots (ProximaCmeOrbit, ProximaCmeCosmos cover the screen): the camera waits where the pull up ended, as SA-04A's does
            return leave(at, x, p, at.ORBIT_VIEW);
        }
        if (t < at.IMPACT) {
            // the flash, the pillar coming down, the hush
            return beforeImpact(plan, x, p, t);
        }
        // the impact: the one hard cut, on its impact frames
        Pose land;
        if (at.extended) {
            if (t < at.ORBIT) {
                // ground zero; the blast takes the camera up with it into the white (the impact from orbit is ProximaCmeOrbit's)
                return hit(plan, x, p, t);
            }
            // (from orbit: it waits high over the wave's first place, so that place is loaded as it falls back into it)
            land = wave(plan, x, p, t);
        } else {
            // the short film goes on from ground zero into the shock wave
            double k = ease5((t - at.WAVE_SHOT + BLEND * 0.5) / BLEND);
            land = k >= 1.0 ? wave(plan, x, p, t) : k <= 0.0 ? hit(plan, x, p, t) : join(hit(plan, x, p, t), wave(plan, x, p, t), k, 0.0);
        }
        // and SA-04A's last shot, wide on the bowl (its sweep blends in over 10 ticks); the film ends there and RimuLib hands the view back
        double k = ease5((t - at.AFTER + 5.0) / 10.0);
        if (k <= 0.0) {
            return land;
        }
        return settle(x, p, join(land, after(plan, x, p, t), k, 0.0));
    }

    // ---- 1 and 2: the uplink and the pull up (SA-04A's takes 1 and 2). --------------------------------------------------------

    /**
     * Close on the remote in their hand (SA-04A's take 1, fov 46 to 40); from {@code LEAVE} SA-04A's take 2: a whip turn to look straight
     * down (0.15 s), then the pull straight up, easing in, then faster and faster through the clouds, drifting a little sideways. The two
     * are blended over 5 ticks (SA-04A cuts there; Adam: "no sudden cuts"), short enough that it still whips.
     */
    private static Pose leave(ProximaCmeClock at, Stage x, float p, double t) {
        double k = ease5((t - at.LEAVE + 1.0) / 5.0);
        if (k <= 0.0) {
            return press(at, x, p, t);
        }
        Pose up = pullUp(at, x, p, t);
        return k >= 1.0 ? up : join(press(at, x, p, t), up, k, 0.0);
    }

    /** SA-04A's take 1: over the caster's shoulder, close on the remote in their hand, a slow push in (its frame numbers and lens). */
    private static Pose press(ProximaCmeClock at, Stage x, float p, double t) {
        Vec3 feet = x.feet(p);
        double k = ProximaCmePlan.ramp(t, 0.0, at.LEAVE);
        Vec3 hand = frame(x, feet, 0.36, 1.38, 0.62);
        Vec3 pos = frame(x, feet, lerp(k, 1.3, 1.08), lerp(k, 1.72, 1.56), lerp(k, 2.0, 1.75));
        if (!FilmLand.sees(pos, hand)) {
            // in a hole too tight for a camera there: from over their head instead
            pos = feet.add(x.forward().scale(0.3)).add(0.0, 2.6, 0.0);
        }
        return new Pose(pos, hand, (float) lerp(k, 46.0, 40.0), 0.0F);
    }

    /** SA-04A's take 2 ({@code ProximaStoryboard}, its lines 48-60), word for word, from {@code LEAVE} on this clock. */
    private static Pose pullUp(ProximaCmeClock at, Stage x, float p, double t) {
        Vec3 feet = x.feet(p);
        Vec3 fw = x.forward();
        Vec3 across = new Vec3(-fw.z, 0.0, fw.x);
        double secs = Math.max(0.0, t - at.LEAVE) / 20.0;
        double whip = ProximaCmePlan.smooth(secs / 0.15);
        double rise = rise(secs);
        double height = riseHeight(at, at.LEAVE + secs * 20.0);
        Vec3 pos = feet.add(fw.scale(-1.2 * (1.0 - whip))).add(across.scale(20.0 * rise * rise)).add(0.0, height, 0.0);
        double pitch = Math.toRadians(lerp(whip, 20.0, 87.0));
        Vec3 look = pos.add(fw.scale(Math.cos(pitch))).add(0.0, -Math.sin(pitch), 0.0);
        Vec3 kept = x.keep(pos, feet);
        return new Pose(kept, look.add(kept.subtract(pos)), (float) lerp(rise, 70.0, 64.0), 0.0F);
    }

    /**
     * How high over the caster's feet the pull up is at film tick {@code ct}, in blocks: SA-04A's own ({@link ProximaStoryboard#riseHeight},
     * called on its clock), easing in, then faster and faster, 480 blocks at the white punch.
     */
    public static double riseHeight(ProximaCmeClock at, double ct) {
        return ProximaStoryboard.riseHeight(ProximaPlan.ASCENT + (ct - at.LEAVE));
    }

    /** How far through the rise {@code secs} after it starts (the first 0.1 s is the whip turn to look down): SA-04A's. */
    private static double rise(double secs) {
        return Math.min(1.0, Math.max(0.0, (secs - 0.1) / 1.2));
    }

    // ---- The flash, the pillar, the hush (SA-04A's shots 8, 9, its slow turn and 10). ---------------------------------------------

    /** The flash, joined into the front low by the mark, the slow turn high over the land and the hush, each blend 8 to 16 ticks. */
    private static Pose beforeImpact(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        double split = at.PILLAR + FRONT_SHARE * (at.HUSH - at.PILLAR);
        // the flash holds until the pillar has left the gate (Adam's gate and its beam in the picture as it starts), then the front
        double kFront = ease5((t - at.PILLAR - 4.0) / BLEND);
        double kTurn = ease5((t - split + BLEND * 0.5) / BLEND);
        // the hush is short (12 ticks, as SA-04A's): its blend is 8, half of it before
        double kHush = ease5((t - at.HUSH + 4.0) / 8.0);
        Pose pose = null;
        if (kFront < 1.0) {
            pose = flash(plan, x, p, t);
        }
        if (kFront > 0.0 && kTurn < 1.0) {
            Pose front = front(plan, x, p, t, split);
            pose = pose == null ? front : join(pose, front, kFront, 0.0);
        }
        if (kTurn > 0.0 && kHush < 1.0) {
            Pose turn = turn(plan, x, p, t, split);
            pose = pose == null ? turn : join(pose, turn, kTurn, 0.0);
        }
        if (kHush > 0.0) {
            Pose hush = hush(plan, x, p, t);
            pose = pose == null ? hush : join(pose, hush, kHush, 0.0);
        }
        return settle(x, p, pose);
    }

    /**
     * SA-04A's flash (shot 8): back on the land just behind the caster at eye height, fov 62 to 70, looking up the way it will come: here at
     * our gate, a little toward the mark, so its ring and the beam leaving it are in the picture as the pillar starts.
     */
    private static Pose flash(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        double k = ProximaCmePlan.ramp(t, at.FLASH, at.PILLAR);
        Vec3 feet = x.feet(p);
        Vec3 gate = plan.gatePosition();
        // behind them as seen from the gate (SA-04A: behind them as they face the front), 1.1 back and 1.7 up
        Vec3 from = flat(gate.subtract(feet), plan.forward);
        Vec3 pos = above(feet).add(from.scale(-1.1)).add(0.0, 1.7, 0.0);
        Vec3 look = gate.lerp(plan.target, 0.12);
        Vec3 kept = x.keep(pos, feet);
        return new Pose(kept, look, (float) lerp(k, 62.0, 70.0), 0.0F);
    }

    /** The pillar's leading end at {@code t}: the gate at {@code PILLAR}, the mark at the impact (SA-04A's front's nose, for our pillar). */
    private static Vec3 head(ProximaCmePlan plan, double t) {
        return plan.gatePosition().add(plan.pillarDirection().scale(plan.pillarLength() * plan.pillarFill(t)));
    }

    /**
     * SA-04A's front (shot 9): low beside the mark, a little toward where it comes from, looking up half way to what comes down and 40
     * higher, fov 78 to 72. Here the gate and the pillar leaving it, the bowl's size for its distances.
     */
    private static Pose front(ProximaCmePlan plan, Stage x, float p, double t, double split) {
        ProximaCmeClock at = plan.at;
        double k = ProximaCmePlan.ramp(t, at.PILLAR, split);
        double bowl = plan.params.bowlRadius();
        // (2026-12-17, C3, round 3, review: away from the gate, as SA-04A's is away from where its front comes from (its -from is our +forward);
        // mirrored, it stood under the gate looking 71 degrees up at sky only)
        Vec3 spot = plan.target.add(plan.right.scale(bowl * 0.8)).add(plan.forward.scale(bowl * 0.5));
        Vec3 pos = over(x, p, spot, Double.NEGATIVE_INFINITY, 2.4);
        return new Pose(pos, pos.lerp(head(plan, t), 0.5).add(0.0, 40.0, 0.0), (float) lerp(k, 78.0, 72.0), 0.0F);
    }

    /**
     * SA-04A's slow turn high over the land: round the mark from -30 to 25 degrees, 0.9 of the scorch out, 0.35 to 0.22 of it up, looking
     * at the land between the mark and what comes down (here the pillar's head, further up it: our gate is higher than its front's nose),
     * fov 70 to 80. Never further out than the land is drawn ({@link #near}).
     */
    private static Pose turn(ProximaCmePlan plan, Stage x, float p, double t, double split) {
        ProximaCmeClock at = plan.at;
        double k = ProximaCmePlan.ramp(t, split, at.HUSH);
        Vec3 mark = plan.target;
        double scorch = plan.params.scorchRadius();
        double angle = Math.toRadians(lerp(k, -30.0, 25.0));
        Vec3 around = plan.right.scale(Math.cos(angle)).add(plan.forward.scale(Math.sin(angle)));
        Vec3 spot = mark.add(around.scale(scorch * 0.9));
        double drawn = drawn(spot, mark);
        Vec3 pos = over(x, p, near(spot, mark), mark.y + scorch * lerp(k, 0.35, 0.22) * drawn, 4.0);
        return new Pose(pos, mark.lerp(head(plan, t), 0.6), (float) lerp(k, 70.0, 80.0), 0.0F);
    }

    /**
     * SA-04A's hush (shot 10, {@code ProximaStoryboard:95-98}): on the ground at the bowl's edge, 1.6 of its radius out (here to the side,
     * where the pillar crosses the picture), looking up into the head of what comes down; the camera goes on moving: fov 76 to 92, roll 0
     * to 4 degrees.
     */
    private static Pose hush(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        double k = ProximaCmePlan.ramp(t, at.HUSH, at.IMPACT);
        Vec3 spot = plan.target.add(plan.right.scale(plan.params.bowlRadius() * 1.6));
        Vec3 pos = over(x, p, near(spot, plan.target), Double.NEGATIVE_INFINITY, 2.0);
        return new Pose(pos, head(plan, t), (float) lerp(k, 76.0, 92.0), (float) lerp(k, 0.0, 4.0));
    }

    // ---- Ground zero, the wave, afterwards (SA-04A's shots 11, 12 and 13). ---------------------------------------------------------

    /** Three-quarters on, on the caster's side (the land there is loaded): the line SA-04A's ground zero and shock wave share. */
    private static Vec3 quarter(ProximaCmePlan plan) {
        return plan.right.scale(0.7).add(plan.forward.scale(-0.7)).normalize();
    }

    /**
     * SA-04A's ground zero (shot 11): a hard cut wide and three-quarters on, 2.4 to 3.2 bowl radii out, 0.5 to 1 up, looking 0.3 of it over
     * the mark, fov 66 to 74. In the extended film the blast then takes it up into the white (the impact from orbit follows).
     */
    private static Pose hit(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        Vec3 mark = plan.target;
        double bowl = plan.params.bowlRadius();
        double e = ProximaCmePlan.smooth(ProximaCmePlan.ramp(t, at.IMPACT, Math.min(at.ORBIT, at.WAVE_SHOT)));
        double up = at.extended ? Math.pow(ProximaCmePlan.ramp(t, at.ORBIT - 20.0, at.ORBIT), 2.6) : 0.0;
        Vec3 spot = mark.add(quarter(plan).scale(lerp(e, bowl * 2.4, bowl * 3.2)));
        double y = mark.y + lerp(e, bowl * 0.5, bowl * 1.0) * drawn(spot, mark) + 620.0 * wide(plan) * up;
        Vec3 pos = over(x, p, near(spot, mark), y, 3.0);
        return new Pose(pos, mark.add(0.0, bowl * 0.3, 0.0), (float) (lerp(e, 66.0, 74.0) + 10.0 * up), 0.0F);
    }

    /**
     * SA-04A's shock wave (shot 12): pulling back and rising along the same line, 0.8 to 1.05 of the scorch out, 0.1 to 0.3 up, looking at
     * the land 0.45 of the way out to the wall of fire, fov 76 to 66, swaying 2 degrees. It rises over the wall's crown before it gets there
     * (with a short view distance the picture was only its smoke). In the extended film it first falls out of the orbit shot's white.
     */
    private static Pose wave(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        Vec3 mark = plan.target;
        double scorch = plan.params.scorchRadius();
        double bowl = plan.params.bowlRadius();
        double k = ProximaCmePlan.ramp(t, at.WAVE_SHOT, at.AFTER);
        double e = ProximaCmePlan.smooth(k);
        double fall = at.extended ? Math.pow(1.0 - ProximaCmePlan.ramp(t, at.WAVE_SHOT, at.WAVE_SHOT + 26.0), 3.0) : 0.0;
        Vec3 line = quarter(plan);
        Vec3 spot = mark.add(line.scale(lerp(e, scorch * 0.8, scorch * 1.05)));
        Vec3 stand = near(spot, mark);
        double y = mark.y + lerp(e, scorch * 0.1, scorch * 0.3) * drawn(spot, mark) + 420.0 * wide(plan) * fall;
        // 2026-12-17 (Fable, C3, first run): over the wall of fire's crown before it gets there (its top leans 1.18 times as far out)
        double front = plan.waveRadius(t);
        double lift = ProximaCmePlan.smooth((front * 1.18 - Math.hypot(stand.x - mark.x, stand.z - mark.z) + 140.0) / 120.0);
        y += lift * Math.max(0.0, mark.y + plan.waveHeight(front) + 24.0 - y);
        Vec3 pos = over(x, p, stand, y, 2.5);
        Vec3 look = mark.add(line.scale(front * 0.45)).add(0.0, lerp(e, bowl * 0.4, 4.0), 0.0);
        return new Pose(pos, look, (float) lerp(e, 76.0, 66.0), (float) (2.0 * Math.sin(k * Math.PI)));
    }

    /**
     * SA-04A's last shot (13): rising high over the scorched land, turning 30 degrees round it, 0.3 to 0.45 of the scorch out and 0.18 to
     * 0.32 up, looking at the glassy bowl smoking in the middle, fov 66 to 72 (close enough that the bowl stays out of the fog).
     */
    private static Pose after(ProximaCmePlan plan, Stage x, float p, double t) {
        ProximaCmeClock at = plan.at;
        Vec3 mark = plan.target;
        double scorch = plan.params.scorchRadius();
        double k = ProximaCmePlan.ramp(t, at.AFTER, at.FILM_END);
        // SA-04A's "high": a little to the side and back toward where it came from (here the gate's side, the caster's)
        Vec3 high = plan.right.scale(0.6).add(plan.forward.scale(-0.8)).normalize();
        double angle = Math.toRadians(lerp(k, 0.0, 30.0));
        Vec3 around = high.scale(Math.cos(angle)).add(new Vec3(-high.z, 0.0, high.x).scale(Math.sin(angle)));
        Vec3 spot = mark.add(around.scale(scorch * lerp(k, 0.3, 0.45)));
        Vec3 pos = over(x, p, near(spot, mark), mark.y + scorch * lerp(k, 0.18, 0.32) * drawn(spot, mark), 4.0);
        return new Pose(pos, mark, (float) lerp(k, 66.0, 72.0), 0.0F);
    }

    // ---- The join (cameras.js' join). ---------------------------------------------------------------------------------------

    /**
     * From one moving pose to another, {@code k} of the way: the place moved along a line (lifted {@code arc} blocks in the middle), the
     * way it looks turned along the great circle between the two, the lens and the roll blended. Both poses go on moving meanwhile.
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
