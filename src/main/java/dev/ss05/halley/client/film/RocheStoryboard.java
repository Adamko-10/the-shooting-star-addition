package dev.ss05.halley.client.film;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.film.MoonStoryboard.Pose;
import dev.ss05.halley.client.film.MoonStoryboard.Stage;
import dev.ss05.halley.client.film.MoonStoryboard.Take;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche's film (the approved previz, now 57 s; docs/2.0.0-PLAN.md), its shots in the world, on the strike's clock,
 * in Luna's film types (see {@link MoonStoryboard} for how {@code k} and {@code stage} work). From
 * {@link RocheShots#FILM_ORBIT} to {@link RocheShots#FILM_LAND} the screen is client/roche/RocheCosmos's scene, so the
 * camera only waits high over the caster then. Every camera is kept over land this game has loaded and out of the ground.
 */
public final class RocheStoryboard {
    /** When the last shot ends: the remote hands the view back to the caster from there. */
    public static final int END = RocheShots.FILM_END;
    /** How high the pull up off the caster's shoulder goes (through the clouds) before the cut to orbit. */
    private static final double RISE = 480.0;

    private RocheStoryboard() {
    }

    public static List<Take> takes(RochePlan plan) {
        List<Take> takes = new ArrayList<>();
        Vec3 mark = plan.target;
        double main = plan.main().radius();
        // 1. Uplink: over the shoulder, close on the remote in the hand; a slow push in.
        takes.add(Take.cut(0, RocheShots.FILM_ASCENT, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 hand = frame(x, feet, 0.36, 1.38, 0.62);
            Vec3 pos = frame(x, feet, l(k, 1.3, 1.08), l(k, 1.72, 1.56), l(k, 2.0, 1.75));
            return new Pose(pos, hand, (float) l(k, 46.0, 40.0), 0.0F);
        }));
        // 2. Leaving Earth, as Proxima's: a whip turn to look straight down, then the pull straight up, faster and faster
        //    through the clouds; at FILM_ORBIT it cuts to Earth from orbit (RocheCosmos) under a white punch.
        takes.add(Take.cut(RocheShots.FILM_ASCENT, RocheShots.FILM_ORBIT, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 fw = x.forward();
            Vec3 across = new Vec3(-fw.z, 0.0, fw.x);
            double secs = k * (RocheShots.FILM_ORBIT - RocheShots.FILM_ASCENT) / 20.0;
            double whip = smooth(secs / 0.15);
            double rise = Math.min(1.0, Math.max(0.0, (secs - 0.1) / 1.2));
            double height = 2.2 + (RISE - 2.2) * (Math.exp(5.0 * rise) - 1.0) / (Math.exp(5.0) - 1.0);
            Vec3 pos = feet.add(fw.scale(-1.2 * (1.0 - whip))).add(across.scale(20.0 * rise * rise)).add(0.0, height, 0.0);
            double pitch = Math.toRadians(l((float) whip, 20.0, 87.0));
            Vec3 look = pos.add(fw.scale(Math.cos(pitch))).add(0.0, -Math.sin(pitch), 0.0);
            return new Pose(x.keep(pos, feet), look, (float) l((float) rise, 70.0, 64.0), 0.0F);
        }));
        // the space shots (RocheCosmos covers the screen): the camera waits where the pull up ended
        takes.add(Take.cut(RocheShots.FILM_ORBIT, RocheShots.FILM_LAND, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 fw = x.forward();
            Vec3 pos = feet.add(new Vec3(-fw.z, 0.0, fw.x).scale(20.0)).add(0.0, RISE, 0.0);
            return new Pose(x.keep(pos, feet), pos.add(fw.scale(0.05)).add(0.0, -1.0, 0.0), 64.0F, 0.0F);
        }));
        // 9. From the ground: over the caster's shoulder, looking up; a slow tilt from the ring across the sky down to the mark.
        Vec3 ringHigh = plan.ringDirection(0.0, 0.0);
        // (2026-12-01: shorter, the first burning pieces already falling across it; the close shot comes before the rain
        // shot, so the wide rain shot has the whole barrage, as the old ending had)
        int close = RocheShots.FILM_CLOSE;
        takes.add(Take.cut(RocheShots.FILM_LAND, close, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 fw = x.forward();
            Vec3 pos = feet.add(fw.scale(-2.6)).add(new Vec3(-fw.z, 0.0, fw.x).scale(1.15)).add(0.0, 2.15, 0.0);
            double e = smooth(k * 1.15 - 0.1);
            Vec3 up = pos.add(ringHigh.scale(200.0));
            Vec3 look = up.lerp(mark.add(0.0, 8.0, 0.0), e);
            return new Pose(x.keep(pos, feet), look, (float) l(k, 74.0, 62.0), 0.0F);
        }));
        // 10a. (2.0.0, Adam: "a significantly more cinematic cutscene") One piece coming in: low beside where it lands,
        //      looking up its burning trail as it comes down, then down onto the spot as it slams in, a jolt and a punch
        //      (a heavy one landing late in the shot if there is one, else the one nearest its end)
        RochePlan.Impact pick = null;
        double best = Double.MAX_VALUE;
        for (RochePlan.Impact c : plan.impacts()) {
            if (c.main()) {
                continue;
            }
            boolean fits = c.tick() >= close + 12 && c.tick() <= RocheShots.FILM_RAIN - 6;
            double score = Math.abs(c.tick() - (RocheShots.FILM_RAIN - 10)) - (fits && plan.heavy(c) ? 1000.0 : 0.0);
            if (score < best) {
                best = score;
                pick = c;
            }
        }
        final RochePlan.Impact near = pick;
        if (near == null) {
            // no smaller pieces: the land shot runs on to the rain shot
            takes.add(Take.cut(close, RocheShots.FILM_RAIN, (x, p, k) -> {
                Vec3 feet = x.feet(p);
                Vec3 fw = x.forward();
                Vec3 pos = feet.add(fw.scale(-2.6)).add(new Vec3(-fw.z, 0.0, fw.x).scale(1.15)).add(0.0, 2.15, 0.0);
                return new Pose(x.keep(pos, feet), mark.add(0.0, 8.0, 0.0), 62.0F, 0.0F);
            }));
        } else {
            takes.add(Take.cut(close, RocheShots.FILM_RAIN, (x, p, k) -> {
                Vec3 at = near.at();
                Vec3 back = plan.fallDirection(near);
                Vec3 flat = new Vec3(back.x, 0.0, back.z);
                flat = flat.lengthSqr() < 1.0E-6 ? x.forward() : flat.normalize();
                Vec3 side = new Vec3(-flat.z, 0.0, flat.x);
                double r = Math.max(6.0, near.radius());
                Vec3 pos = at.add(side.scale(r * 3.2)).add(flat.scale(-r * 1.2)).add(0.0, r * 0.5 + 2.0, 0.0);
                double t = x.time(p);
                double left = Math.max(0.0, near.tick() - t);
                Vec3 look = at.add(back.scale(Math.min(left, 30.0) * r * 0.6)).add(0.0, 2.0, 0.0);
                double since = t - near.tick();
                float roll = since >= 0.0 && since < 12.0 ? (float) (2.2 * Math.sin(since * 2.4) * (1.0 - since / 12.0)) : 0.0F;
                float fov = (float) (since >= 0.0 && since < 8.0 ? 70.0 + 10.0 * Math.exp(-since / 3.0) : 70.0);
                return new Pose(x.keep(pos, x.feet(p)), look, fov, roll);
            }));
        }
        // 10. Debris rain: low on the land, 95 blocks from the mark (on the caster's side), looking at it, the sky full of
        //     burning pieces; a jolt at each landing, a harder one for the heavy ones. The hush (the lens slowly closing
        //     in), then the main piece (it punches back out).
        takes.add(Take.cut(RocheShots.FILM_RAIN, RocheShots.FILM_AFTER, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 back = feet.subtract(mark);
            back = new Vec3(back.x, 0.0, back.z);
            back = back.lengthSqr() < 1.0 ? x.forward().scale(-1.0) : back.normalize();
            Vec3 side = new Vec3(-back.z, 0.0, back.x);
            Vec3 pos = mark.add(back.scale(Math.max(95.0, main * 1.9))).add(side.scale(18.0)).add(0.0, 9.0, 0.0);
            double t = x.time(p);
            float roll = 0.0F;
            for (RochePlan.Impact c : plan.impacts()) {
                double since = t - c.tick();
                if (since >= 0.0 && since < 10.0) {
                    roll += (float) ((c.main() ? 3.0 : plan.heavy(c) ? 1.6 : 0.6) * Math.sin(since * 2.6) * (1.0 - since / 10.0));
                }
            }
            double hush = smooth((t - RochePlan.HUSH) / 10.0) * (1.0 - smooth((t - RochePlan.IMPACT) / 3.0));
            double punch = t >= RochePlan.IMPACT ? Math.exp(-(t - RochePlan.IMPACT) / 8.0) : 0.0;
            float fov = (float) (l(k, 68.0, 74.0) - 12.0 * hush + 14.0 * punch);
            return new Pose(x.keep(pos, feet), mark.add(0.0, 10.0 + 14.0 * (1.0 - k), 0.0), fov, roll);
        }));
        // 11. Afterwards: a slow rise and pull back over the land; the craters, the frost, the ring overhead.
        takes.add(Take.sweep(RocheShots.FILM_AFTER, END, RocheShots.FILM_SWEEP, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 back = feet.subtract(mark);
            back = new Vec3(back.x, 0.0, back.z);
            back = back.lengthSqr() < 1.0 ? x.forward().scale(-1.0) : back.normalize();
            double e = smooth(k);
            Vec3 pos = mark.add(back.scale(l((float) e, main * 2.2, main * 3.4))).add(0.0, l((float) e, main * 0.6, main * 1.8), 0.0);
            return new Pose(x.keep(pos, feet), mark, (float) l((float) e, 66.0, 72.0), 0.0F);
        }));
        return takes;
    }

    private static double smooth(double x) {
        double k = Math.min(1.0, Math.max(0.0, x));
        return k * k * (3.0 - 2.0 * k);
    }

    private static double l(float k, double a, double b) {
        return a + (b - a) * k;
    }

    private static Vec3 frame(Stage x, Vec3 anchor, double r, double u, double f) {
        Vec3 fw = x.forward();
        Vec3 rt = new Vec3(-fw.z, 0.0, fw.x);
        return anchor.add(rt.x * r + fw.x * f, u, rt.z * r + fw.z * f);
    }
}
