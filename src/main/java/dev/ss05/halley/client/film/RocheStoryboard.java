package dev.ss05.halley.client.film;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.film.MoonStoryboard.Pose;
import dev.ss05.halley.client.film.MoonStoryboard.Stage;
import dev.ss05.halley.client.film.MoonStoryboard.Take;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche's film (the approved previz, now 57 s; docs/2.0.0-PLAN.md), its shots in the world, on the strike's clock,
 * in Luna's film types (see {@link MoonStoryboard} for how {@code k} and {@code stage} work). From
 * {@link RocheShots#FILM_ORBIT} to {@link RocheShots#FILM_LAND} the screen is client/roche/RocheCosmos's scene, so the
 * camera only waits high over the caster then. Every camera is kept over land this game has loaded and out of the ground.
 *
 * <p>2026-12-22 (the polish): the climb runs on the clock to the cut; the land shot starts on the ring; the close shot follows
 * its piece; the main piece is ridden down through the hush ({@link #RIDE}); the last shot rises with the ring over the crater.
 */
public final class RocheStoryboard {
    /** When the last shot ends: the remote hands the view back to the caster from there. */
    public static final int END = RocheShots.FILM_END;
    /** How high the pull up off the caster's shoulder goes (through the clouds) before the cut to orbit. */
    private static final double RISE = 480.0;
    /**
     * The ride with the main piece (Adam's pick, 2026-12-22: "ride the main piece down, the hit itself stays exactly the same"),
     * from here to {@link RochePlan#IMPACT}. It lies inside the rain shot and costs it no landing: the last smaller piece comes
     * down a tick before it (962), its flash is what hides the cut (client/roche/RocheHud's white), and the hush after it had
     * nothing to show but the empty field. At the impact the rain shot's own camera is back, under the hit's flash, as if it had
     * never been away.
     */
    public static final int RIDE = RochePlan.HUSH - 5;
    /** In the last shot the ring stands in the frame from here on, whichever way the caster faced (worked out for every side; see {@link #ringSeen}). */
    public static final int RING_SEEN = 1060;
    /** Whether the last shot of the film now running could turn as far as the ring: not where the land there isn't loaded. */
    private static boolean ringInFrame = true;
    /** How far off a look-at point in the sky is put: a Pose looks at a world POINT, never along a direction. */
    private static final double FAR = 200.0;
    /** The last shot's camera ends at most this far round from where the ring stands straight behind the crater, in degrees. */
    private static final double OFF_RING = 45.0;
    /** How long the last shot's camera takes to rise and go round, and to tilt up, in ticks. */
    private static final double CRANE = 84.0;
    private static final double TILT = 52.0;

    private RocheStoryboard() {
    }

    /** Whether the last shot shows the ring at film tick {@code t} (for its caption). */
    public static boolean ringSeen(double t) {
        return t >= RING_SEEN && ringInFrame;
    }

    public static List<Take> takes(RochePlan plan) {
        ringInFrame = true;
        List<Take> takes = new ArrayList<>();
        Vec3 mark = plan.target;
        // 1. Uplink: over the shoulder, close on the remote in the hand; a slow push in.
        takes.add(Take.cut(0, RocheShots.FILM_ASCENT, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 hand = frame(x, feet, 0.36, 1.38, 0.62);
            Vec3 pos = frame(x, feet, l(k, 1.3, 1.08), l(k, 1.72, 1.56), l(k, 2.0, 1.75));
            return new Pose(pos, hand, (float) l(k, 46.0, 40.0), 0.0F);
        }));
        // 2. Leaving Earth, as Proxima's: a whip turn to look straight down, then the pull straight up, faster and faster
        //    through the clouds; at FILM_ORBIT it cuts to Earth from orbit (RocheCosmos) under a white punch. Timed on the
        //    clock, not on k, as JuMBO's LIFT-OFF: RimuLib hands k eased, which had it at its top, hanging, before the cut.
        takes.add(Take.cut(RocheShots.FILM_ASCENT, RocheShots.FILM_ORBIT, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            Vec3 fw = x.forward();
            Vec3 across = new Vec3(-fw.z, 0.0, fw.x);
            double secs = (x.time(p) - RocheShots.FILM_ASCENT) / 20.0;
            double whip = smooth(secs / 0.15);
            double rise = Math.min(1.0, Math.max(0.0, (secs - 0.1) / 1.35));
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
        // 9. From the ground: over the caster's shoulder, on the ring across the sky; then the camera turns down to the mark, the
        //    first burning pieces already falling there. (2026-12-22: it starts on the part of the ring nearest the way the caster
        //    faces, drifts along it, and takes 25 ticks to turn down; it aimed at the ring's top, which may stand behind them, and
        //    was off it in under a second.)
        int close = RocheShots.FILM_CLOSE;
        final double[] along = {Double.NaN};
        takes.add(Take.cut(RocheShots.FILM_LAND, close, (x, p, k) -> {
            if (Double.isNaN(along[0])) {
                along[0] = facing(plan, x.forward());
            }
            double t = x.time(p);
            Vec3 pos = shoulder(x, p);
            Vec3 ring = plan.ringDirection(along[0] + Math.toRadians(0.1 * (t - RocheShots.FILM_LAND)), 0.0);
            double down = smooth((t - RocheShots.FILM_LAND - 16.0) / 25.0);
            return new Pose(pos, pos.add(turn(ring, mark.add(0.0, 8.0, 0.0).subtract(pos), down).scale(FAR)),
                (float) (74.0 - 12.0 * down), 0.0F);
        }));
        // 10a. (2.0.0, Adam: "a significantly more cinematic cutscene") One piece coming in: low beside where it lands, the
        //      camera on the piece itself all the way down its fall, then a jolt and a punch as it slams in. (2026-12-22: it looked
        //      along the fall at a made-up height, mostly at clouds, and stood nearly twice as far off.) Picked as the shot begins:
        //      a heavy one landing late in the shot if there is one, on land this game has loaded, better dry than in water.
        final RochePlan.Impact[] pick = new RochePlan.Impact[1];
        final boolean[] picked = {false};
        takes.add(Take.sweep(close, RocheShots.FILM_RAIN, RocheShots.FILM_SWEEP, (x, p, k) -> {
            if (!picked[0]) {
                picked[0] = true;
                pick[0] = closePiece(plan, x, x.feet(p));
            }
            RochePlan.Impact near = pick[0];
            if (near == null) {
                // no smaller pieces: the land shot runs on to the rain shot
                return new Pose(shoulder(x, p), mark.add(0.0, 8.0, 0.0), 62.0F, 0.0F);
            }
            double t = x.time(p);
            Vec3 at = near.at();
            // the piece where it is a moment later, so that the camera is on the ground just before it
            Vec3 head = plan.fireball(near, Math.min(near.tick(), Math.max(near.tick() - RochePlan.FALL_TICKS, t + 1.0)));
            Vec3 look = (head == null ? at : head).add(0.0, 2.0, 0.0);
            double since = t - near.tick();
            float roll = since >= 0.0 && since < 12.0 ? (float) (2.2 * Math.sin(since * 2.4) * (1.0 - since / 12.0)) : 0.0F;
            float fov = (float) (since >= 0.0 && since < 8.0 ? 70.0 + 10.0 * Math.exp(-since / 3.0) : 70.0);
            Vec3 pos = x.keep(beside(plan, near, x.forward()), x.feet(p));
            return new Pose(pos, pos.add(look.subtract(pos).normalize().scale(FAR)), fov, roll);
        }));
        // 10. Debris rain: low on the land, 95 blocks from the mark (on the caster's side), looking at it, the sky full of
        //     burning pieces; a jolt at each landing, a harder one for the heavy ones. The hush (the lens slowly closing
        //     in), then the main piece (it punches back out). (2026-12-22: swept into; from RIDE to the impact the camera is with
        //     the main piece. All in one take, so every other frame of the shot is exactly what it was.)
        final Vec3[] stand = new Vec3[1];
        takes.add(Take.sweep(RocheShots.FILM_RAIN, RocheShots.FILM_AFTER, RocheShots.FILM_SWEEP, (x, p, k) -> {
            Vec3 feet = x.feet(p);
            float now = x.time(p);
            if (now >= RIDE && now < RochePlan.IMPACT) {
                if (stand[0] == null) {
                    stand[0] = rideStand(plan, x, feet);
                }
                return ride(plan, stand[0], now);
            }
            Vec3 pos = rainStand(plan, x, feet);
            double t = now;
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
            return new Pose(pos, mark.add(0.0, 10.0 + 14.0 * (1.0 - k), 0.0), fov, roll);
        }));
        // 11. Afterwards (2026-12-22): from where the rain shot stood the camera rises and goes round the crater until the ring
        //     stands behind it, tilting up till the field is the lower third and the ring arches over it; then only a slow rise,
        //     as the picture fades (RocheHud.last). It starts on the rain shot's own last frame, so there is no cut at all.
        final Crane[] crane = new Crane[1];
        takes.add(Take.cut(RocheShots.FILM_AFTER, END, (x, p, k) -> {
            if (crane[0] == null) {
                crane[0] = new Crane(plan, x, x.feet(p));
            }
            return crane[0].pose(x.time(p));
        }));
        return takes;
    }

    // ---- The shots' own cameras. ------------------------------------------------------------------------------------------

    /** Over the caster's shoulder, looking past them. */
    private static Vec3 shoulder(Stage x, float p) {
        Vec3 feet = x.feet(p);
        Vec3 fw = x.forward();
        return x.keep(feet.add(fw.scale(-2.6)).add(new Vec3(-fw.z, 0.0, fw.x).scale(1.15)).add(0.0, 2.15, 0.0), feet);
    }

    /** Which part of the ring (RochePlan.ringDirection's {@code along}) is nearest the way {@code forward} and up, clear of the horizon. */
    private static double facing(RochePlan plan, Vec3 forward) {
        Vec3 wanted = forward.scale(Math.cos(Math.toRadians(38.0))).add(0.0, Math.sin(Math.toRadians(38.0)), 0.0);
        double best = 0.0;
        double most = -2.0;
        for (int i = -60; i <= 60; i += 3) {
            Vec3 way = plan.ringDirection(Math.toRadians(i), 0.0);
            double near = way.dot(wanted);
            if (near > most) {
                most = near;
                best = Math.toRadians(i);
            }
        }
        return best;
    }

    /** Where the close shot stands for a piece: 1.8 of its radii off, to the side and behind where it will come down. */
    private static Vec3 beside(RochePlan plan, RochePlan.Impact near, Vec3 forward) {
        Vec3 from = level(plan.fallDirection(near), forward);
        Vec3 side = new Vec3(-from.z, 0.0, from.x);
        double r = Math.max(6.0, near.radius());
        return near.at().add(side.scale(r * 1.45)).add(from.scale(-r * 1.05)).add(0.0, r * 0.35 + 2.0, 0.0);
    }

    /** The piece the close shot is on, or null when there are no smaller ones. */
    private static RochePlan.Impact closePiece(RochePlan plan, Stage x, Vec3 feet) {
        RochePlan.Impact pick = null;
        double best = Double.MAX_VALUE;
        for (RochePlan.Impact c : plan.impacts()) {
            if (c.main()) {
                continue;
            }
            boolean fits = c.tick() >= RocheShots.FILM_CLOSE + 12 && c.tick() <= RocheShots.FILM_RAIN - 6;
            Vec3 at = beside(plan, c, x.forward());
            Vec3 kept = x.keep(at, feet);
            // (drawn back means that its land is not loaded here)
            boolean loaded = Math.hypot(kept.x - at.x, kept.z - at.z) < 1.0;
            double score = Math.abs(c.tick() - (RocheShots.FILM_RAIN - 10)) + (fits ? 0.0 : 4000.0) + (loaded ? 0.0 : 2000.0)
                + (plan.heavy(c) ? 0.0 : 1000.0) + (c.water() ? 1500.0 : 0.0);
            if (score < best) {
                best = score;
                pick = c;
            }
        }
        return pick;
    }

    /** How far off the land is still clear of the fog, in blocks: a camera further from the mark films only haze. */
    private static double sight() {
        return Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0 * 0.75;
    }

    /**
     * Where the ride's camera stands over the land: across the mark from where the main piece comes, so that it is in front of
     * the lens whichever side of the sky it falls from, 30 degrees off its line (its trail seen from the side), to the caster's
     * side (the land surest to be loaded).
     */
    private static Vec3 rideStand(RochePlan plan, Stage x, Vec3 feet) {
        Vec3 away = level(plan.fallDirection(plan.main()), x.forward()).scale(-1.0);
        Vec3 side = new Vec3(-away.z, 0.0, away.x);
        double off = side.dot(feet.subtract(plan.target)) < 0.0 ? -0.5 : 0.5;
        double r = Math.max(40.0, Math.min(plan.params.mainRadius() * 1.25, sight() * 0.55));
        return x.keep(plan.target.add(away.scale(r * Math.sqrt(1.0 - off * off))).add(side.scale(r * off)).add(0.0, 8.0, 0.0), feet);
    }

    /**
     * The ride (18 ticks): the camera tilts up out of the white onto the main piece, which hangs over the horizon through the
     * first of the hush; then both fall, the camera beside its way, down to the mark.
     */
    private static Pose ride(RochePlan plan, Vec3 stand, double t) {
        double high = Math.max(45.0, Math.min(plan.params.mainRadius() * 1.6, sight() * 0.6));
        double low = high * 0.4;
        // from about power 3.5 the solid piece (RocheRain.bodyRadius) is as big as the way the land lets the camera stand off: it stays
        // over it then (no higher than it must: the land would be in the fog), or the last of the ride is inside the rock
        double body = (14.0 + plan.params.mainRadius() * 0.3) * 0.8;
        if (body > 60.0) {
            low = Math.max(low, 1.35 * body);
            high = Math.max(high, Math.max(low, Math.min(low * 1.4, sight())));
        }
        double fall = Math.min(1.0, Math.max(0.0, (t - RochePlan.HUSH) / (RochePlan.IMPACT - RochePlan.HUSH)));
        double tremble = 0.8 * fall * fall;
        Vec3 pos = stand.add(Math.sin(t * 3.7) * tremble, high + (low - high) * Math.pow(fall, 1.6) + Math.sin(t * 2.9) * tremble, 0.0);
        Vec3 piece = plan.fireball(plan.main(), t);
        Vec3 way = (piece == null ? plan.target : piece).subtract(pos);
        double flat = Math.max(1.0E-3, Math.hypot(way.x, way.z));
        // the piece stands high in the frame, the land under it; at first the lens is still on the land. While it hangs the lens is wide and
        // looks at most 9 degrees up: then the lower third is land near enough to be loaded (it was sky down to 560 blocks off), and the
        // piece, some 40 degrees up, is still well in
        double settled = smooth((t - RIDE) / 6.0);
        double pitch = Math.toDegrees(Math.atan2(way.y, flat)) - (16.0 - 10.0 * smooth((t - 972.0) / 8.0));
        pitch = Math.min(pitch, l((float) smooth((t - 973.0) / 4.0), 9.0, 80.0)) - 24.0 * (1.0 - settled);
        double rad = Math.toRadians(Math.max(-80.0, pitch));
        Vec3 look = pos.add(new Vec3(way.x / flat * Math.cos(rad), Math.sin(rad), way.z / flat * Math.cos(rad)).scale(FAR));
        return new Pose(pos, look, (float) (66.0 + 14.0 * settled), (float) (-3.0 + 6.0 * fall));
    }

    /** The last shot's way: worked out once, as it begins. */
    private static final class Crane {
        private final Vec3 mark;
        /** From the mark: which way round (radians), how far out, how high; at the start and at the end. */
        private final double from;
        private double turn;
        private final double out0;
        private double out1;
        private final double high0;
        private double high1;
        /** How much higher the land under its way needs it. */
        private double lift;
        private final double pitch0;

        Crane(RochePlan plan, Stage x, Vec3 feet) {
            this.mark = plan.target;
            Vec3 start = rainStand(plan, x, feet).subtract(this.mark);
            this.from = Math.atan2(start.z, start.x);
            this.out0 = Math.hypot(start.x, start.z);
            this.high0 = start.y;
            this.pitch0 = Math.toDegrees(Math.atan2(10.0 - start.y, Math.max(1.0, this.out0)));
            Vec3 ring = plan.ringDirection(0.0, 0.0);
            double off = Math.IEEEremainder(Math.atan2(-ring.z, -ring.x) - this.from, Math.PI * 2.0);
            double whole = Math.signum(off) * Math.max(0.0, Math.abs(off) - Math.toRadians(OFF_RING));
            double wanted = Math.max(50.0, Math.min(plan.params.mainRadius() * 2.4, sight() * 0.95));
            // all of its way has to lie over loaded land (with the mark far from the player it flew out over none, and the land was gone):
            // nearer to the crater first, then not so far round; at the worst it only rises where the rain shot stood
            boolean clearWay = false;
            for (int cut = 0; cut <= 10 && !clearWay; cut++) {
                this.turn = whole * (1.0 - cut / 10.0);
                for (double out = wanted; out >= 49.0 && !clearWay; out = out > 50.0 ? Math.max(50.0, out * 0.85) : 0.0) {
                    this.out1 = out;
                    this.high1 = out * 0.24;
                    clearWay = this.loaded(x, feet);
                }
            }
            if (!clearWay) {
                this.turn = 0.0;
                this.out1 = this.out0;
                this.high1 = this.high0 + this.out0 * 0.12;
            }
            // (the lens is some 115 degrees across: the arch is in it as long as its top is not much more than half of that to the side)
            ringInFrame = Math.abs(off - this.turn) < Math.toRadians(70.0);
            // the hills and trees on its way: the highest of them lifts all of it, so that it never jumps over one
            for (int i = 1; i <= 16; i++) {
                Vec3 at = this.at(i / 16.0);
                Vec3 clear = x.keep(at, feet);
                if (Math.hypot(clear.x - at.x, clear.z - at.z) < 1.0) {
                    this.lift = Math.max(this.lift, clear.y - at.y);
                }
            }
        }

        /** Whether the player's game has the land under the whole way (a place where it has not is drawn back toward the player). */
        private boolean loaded(Stage x, Vec3 feet) {
            for (int i = 1; i <= 16; i++) {
                Vec3 at = this.at(i / 16.0);
                Vec3 kept = x.keep(at, feet);
                if (Math.hypot(kept.x - at.x, kept.z - at.z) >= 1.0) {
                    return false;
                }
            }
            return true;
        }

        private Vec3 at(double e) {
            double angle = this.from + this.turn * e;
            double out = l((float) e, this.out0, this.out1);
            return this.mark.add(Math.cos(angle) * out, l((float) e, this.high0, this.high1), Math.sin(angle) * out);
        }

        Pose pose(double t) {
            double since = t - RocheShots.FILM_AFTER;
            double e = smooth(since / CRANE);
            Vec3 pos = this.at(e).add(0.0, this.lift * smooth(since / 14.0) + 0.05 * Math.max(0.0, since - 40.0), 0.0);
            double pitch = Math.toRadians(l((float) smooth((since - 6.0) / TILT), this.pitch0, 20.0));
            Vec3 in = new Vec3(this.mark.x - pos.x, 0.0, this.mark.z - pos.z).normalize();
            Vec3 look = pos.add(in.scale(FAR * Math.cos(pitch))).add(0.0, FAR * Math.sin(pitch), 0.0);
            return new Pose(pos, look, (float) l((float) e, 74.0, 84.0), 0.0F);
        }
    }

    /** Where the rain shot stands: 95 blocks from the mark or more, on the caster's side of it, 9 up. */
    private static Vec3 rainStand(RochePlan plan, Stage x, Vec3 feet) {
        Vec3 back = feet.subtract(plan.target);
        back = new Vec3(back.x, 0.0, back.z);
        back = back.lengthSqr() < 1.0 ? x.forward().scale(-1.0) : back.normalize();
        Vec3 side = new Vec3(-back.z, 0.0, back.x);
        return x.keep(plan.target.add(back.scale(Math.max(95.0, plan.main().radius() * 1.9))).add(side.scale(18.0)).add(0.0, 9.0, 0.0), feet);
    }

    // ---- Helpers. ---------------------------------------------------------------------------------------------------------

    /** {@code v} along the ground, of length 1; {@code or} where it has no length. */
    private static Vec3 level(Vec3 v, Vec3 or) {
        Vec3 flat = new Vec3(v.x, 0.0, v.z);
        return flat.lengthSqr() < 1.0E-6 ? or : flat.normalize();
    }

    /** From looking along {@code a} to looking along {@code b}, {@code k} of the way: round the shorter way and up or down, never over the top. */
    private static Vec3 turn(Vec3 a, Vec3 b, double k) {
        double yaw = Math.atan2(a.z, a.x);
        double round = Math.IEEEremainder(Math.atan2(b.z, b.x) - yaw, Math.PI * 2.0);
        double up = l((float) k, Math.atan2(a.y, Math.hypot(a.x, a.z)), Math.atan2(b.y, Math.hypot(b.x, b.z)));
        double way = yaw + round * k;
        return new Vec3(Math.cos(way) * Math.cos(up), Math.sin(up), Math.sin(way) * Math.cos(up));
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
