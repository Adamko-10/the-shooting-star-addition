package dev.ss05.halley.client.film;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.film.MoonStoryboard.Path;
import dev.ss05.halley.client.film.MoonStoryboard.Pose;
import dev.ss05.halley.client.film.MoonStoryboard.Stage;
import dev.ss05.halley.client.film.MoonStoryboard.Take;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche's film (the approved previz, now 57 s; docs/2.0.0-PLAN.md), its shots in the world, on the strike's clock,
 * in Luna's film types (see {@link MoonStoryboard} for how {@code k} and {@code stage} work). From
 * {@link RocheShots#FILM_ORBIT} to {@link RocheShots#FILM_LAND} the screen is client/roche/RocheCosmos's scene, so the
 * camera only waits high over the caster then. Every camera is kept over land this game has loaded and out of the ground.
 *
 * <p>2026-12-22 (the polish): the climb runs on the clock to the cut; the land shot starts on the ring; the close shot follows
 * its piece; the main piece is ridden down through the hush ({@link #RIDE}); the last shot rises with the ring over the crater.
 *
 * <p>Two rules since the first test game (2026-12-22), for every shot over the land. <b>What a camera looks at is never far away</b>
 * ({@link #toward}): RimuLib takes a look-at POINT and moves the camera along its line of sight to just past whatever stands between
 * the two. With a point 200 blocks off that was a tree on the way (43 s), and, once the camera looked down, the ground itself (44.6 s:
 * 137 blocks forward, 58 under the land). <b>Where a camera stands is worked out once</b> ({@link Stand}), before the land under it is
 * cut: asked anew each frame, one lifted onto a hill fell with the hill.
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
    /** From when the last shot of the film now running has the ring in its frame (never: the land did not let it turn that far). */
    private static double ringFrom = Double.MAX_VALUE;
    /** The last shot's caption is on the hit at least this long. */
    private static final double HIT_READ = RochePlan.IMPACT + 60;
    /** The last shot's camera ends this far round from where the ring stands straight behind the crater, in degrees: the arch's top is 54
     *  degrees up, out of a frame that is almost half land, so it is one of the ring's legs that rises out of the field behind the crater. */
    private static final double OFF_RING = 50.0;
    /**
     * How far up the middle of the picture the land goes in the last shot (to where it fades out), and in the ride while the piece hangs. Of
     * the whole picture that is a little less, 44 and 26 %: its end is a circle, lower at the sides.
     */
    private static final double FIELD = 0.48;
    private static final double UNDER_THE_PIECE = 0.31;
    /** How long the last shot's camera takes to rise and go round, and to tilt up, in ticks. */
    private static final double CRANE = 84.0;
    private static final double TILT = 30.0;

    private RocheStoryboard() {
    }

    /** Whether the last shot shows the ring at film tick {@code t} (for its caption). */
    public static boolean ringSeen(double t) {
        return t >= ringFrom;
    }

    public static List<Take> takes(RochePlan plan) {
        ringFrom = Double.MAX_VALUE;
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
        final Vec3[] over = new Vec3[1];
        Path land = (x, p, k) -> {
            if (Double.isNaN(along[0])) {
                along[0] = facing(plan, x.forward());
            }
            double t = x.time(p);
            Vec3 pos = shoulder(x, p, over);
            Vec3 ring = plan.ringDirection(along[0] + Math.toRadians(0.1 * (t - RocheShots.FILM_LAND)), 0.0);
            double down = smooth((t - RocheShots.FILM_LAND - 16.0) / 25.0);
            return toward(pos, pos.add(turn(ring, mark.add(0.0, 8.0, 0.0).subtract(pos), down)), 74.0 - 12.0 * down, 0.0F);
        };
        takes.add(Take.cut(RocheShots.FILM_LAND, close, land));
        // 10a. (2.0.0, Adam: "a significantly more cinematic cutscene") One piece coming in: low beside where it lands, the
        //      camera on the piece itself all the way down its fall, then a jolt and a punch as it slams in. (2026-12-22: it looked
        //      along the fall at a made-up height, mostly at clouds, and stood nearly twice as far off.) Picked as the shot begins:
        //      a heavy one landing late in the shot if there is one, on land this game has loaded, better dry than in water.
        final RochePlan.Impact[] pick = new RochePlan.Impact[1];
        final boolean[] picked = {false};
        final Stand low = new Stand(plan);
        Path piece = (x, p, k) -> {
            if (!picked[0]) {
                picked[0] = true;
                pick[0] = closePiece(plan, x, x.feet(p));
            }
            RochePlan.Impact near = pick[0];
            if (near == null) {
                // no smaller pieces: the land shot runs on to the rain shot
                return toward(shoulder(x, p, over), mark.add(0.0, 8.0, 0.0), 62.0, 0.0F);
            }
            double t = x.time(p);
            Vec3 at = near.at();
            // the piece where it is a moment later, so that the camera is on the ground just before it
            Vec3 head = plan.fireball(near, Math.min(near.tick(), Math.max(near.tick() - RochePlan.FALL_TICKS, t + 1.0)));
            Vec3 look = (head == null ? at : head).add(0.0, 2.0, 0.0);
            double since = t - near.tick();
            float roll = since >= 0.0 && since < 12.0 ? (float) (2.2 * Math.sin(since * 2.4) * (1.0 - since / 12.0)) : 0.0F;
            double fov = since >= 0.0 && since < 8.0 ? 70.0 + 10.0 * Math.exp(-since / 3.0) : 70.0;
            return toward(low.at(x, x.feet(p), () -> beside(plan, near, x.forward())), look, fov, roll);
        };
        takes.add(Take.cut(close, RocheShots.FILM_RAIN, swept(close, land, piece)));
        // 10. Debris rain: low on the land, 95 blocks from the mark (on the caster's side), looking at it, the sky full of
        //     burning pieces; a jolt at each landing, a harder one for the heavy ones. The hush (the lens slowly closing
        //     in), then the main piece (it punches back out). (2026-12-22: swept into; from RIDE to the impact the camera is with
        //     the main piece. All in one take, so every other frame of the shot is exactly what it was.)
        final Stand rideAt = new Stand(plan);
        final Stand rainAt = new Stand(plan);
        Path rain = (x, p, k) -> {
            Vec3 feet = x.feet(p);
            float now = x.time(p);
            if (now >= RIDE && now < RochePlan.IMPACT) {
                return ride(plan, rideAt.at(x, feet, () -> rideStand(plan, x, feet)), now, x.reach());
            }
            Vec3 pos = rainAt.at(x, feet, () -> rainStand(plan, x, feet));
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
            return toward(pos, mark.add(0.0, 10.0 + 14.0 * (1.0 - k), 0.0), l(k, 68.0, 74.0) - 12.0 * hush + 14.0 * punch, roll);
        };
        takes.add(Take.cut(RocheShots.FILM_RAIN, RocheShots.FILM_AFTER, swept(RocheShots.FILM_RAIN, piece, rain)));
        // 11. Afterwards (2026-12-22): from where the rain shot stood the camera rises and goes round the crater until a leg of the ring
        //     stands behind it, the crater whole and the field round it filling the lower 45 % of the picture all the way; then only
        //     a slow rise, as the picture fades (RocheHud.last). It starts on the rain shot's own last frame, so there is no cut at all.
        final Crane[] crane = new Crane[1];
        takes.add(Take.cut(RocheShots.FILM_AFTER, END, (x, p, k) -> {
            if (crane[0] == null) {
                Vec3 feet = x.feet(p);
                crane[0] = new Crane(plan, x, feet, rainAt.at(x, feet, () -> rainStand(plan, x, feet)));
                ringFrom = Math.max(HIT_READ, crane[0].ringFrom());
            }
            Pose pose = crane[0].pose(x.time(p));
            Vec3 clear = x.above(pose.position());
            return clear.y <= pose.position().y ? pose
                : new Pose(clear, clear.add(pose.look().subtract(pose.position())), pose.fov(), pose.roll());
        }));
        return takes;
    }

    // ---- The shots' own cameras. ------------------------------------------------------------------------------------------

    /**
     * A camera at {@code pos} looking at {@code at}: given as a point one block before the lens, so that nothing can stand between the
     * two (see the class comment).
     */
    private static Pose toward(Vec3 pos, Vec3 at, double fov, float roll) {
        return new Pose(pos, pos.add(at.subtract(pos).normalize()), (float) fov, roll);
    }

    /** A camera's place over the land, worked out once, when its shot first asks: from then on the land can lift it, never let it down. */
    private static final class Stand {
        private final RochePlan plan;
        private Vec3 at;

        Stand(RochePlan plan) {
            this.plan = plan;
        }

        Vec3 at(Stage x, Vec3 feet, Supplier<Vec3> wanted) {
            if (this.at == null) {
                Vec3 pos = x.keep(wanted.get(), feet);
                // (over the rims to come as well, so that none thrown up under it lifts it in the middle of its shot)
                double high = pos.y;
                for (RochePlan.Impact c : this.plan.impacts()) {
                    double rim = this.plan.digs(c) && this.plan.horizontal(c, pos.x, pos.z) >= c.radius() ? this.plan.ground.rimHeight(c, pos.x, pos.z) : 0.0;
                    if (rim > 0.0) {
                        high = Math.max(high, Math.max(c.y(), x.above(new Vec3(pos.x, c.y(), pos.z)).y) + rim + 1.6);
                    }
                }
                this.at = new Vec3(pos.x, high, pos.z);
            }
            this.at = x.above(this.at);
            return this.at;
        }
    }

    /**
     * The quick sweep from one shot into the next, {@link RocheShots#FILM_SWEEP} ticks from {@code start}. (RimuLib's own blend went
     * straight through hills, and with the look-at points tipped the camera up at the sky on its way.)
     */
    private static Path swept(int start, Path from, Path to) {
        return (x, p, k) -> {
            Pose b = to.pose(x, p, k);
            double e = smooth((x.time(p) - start) / (double) RocheShots.FILM_SWEEP);
            if (e >= 1.0) {
                return b;
            }
            Pose a = from.pose(x, p, 1.0F);
            Vec3 way = a.position().lerp(b.position(), e);
            Vec3 pos = e <= 0.0 ? way : x.above(way);
            return toward(pos, pos.add(turn(a.look().subtract(a.position()), b.look().subtract(b.position()), e)), l((float) e, a.fov(), b.fov()),
                (float) l((float) e, a.roll(), b.roll()));
        };
    }

    /** Over the caster's shoulder, looking past them. {@code over}: how far the land had it moved as the shot began (it stays so). */
    private static Vec3 shoulder(Stage x, float p, Vec3[] over) {
        Vec3 feet = x.feet(p);
        Vec3 fw = x.forward();
        Vec3 pos = feet.add(fw.scale(-2.6)).add(new Vec3(-fw.z, 0.0, fw.x).scale(1.15)).add(0.0, 2.15, 0.0);
        if (over[0] == null) {
            over[0] = x.keep(pos, feet).subtract(pos);
        }
        pos = pos.add(over[0]);
        Vec3 clear = x.keep(pos, feet);
        return new Vec3(pos.x, Math.max(pos.y, clear.y), pos.z);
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

    /**
     * Where the ride's camera stands over the land: across the mark from where the main piece comes, so that it is in front of
     * the lens whichever side of the sky it falls from, 30 degrees off its line (its trail seen from the side), to the caster's
     * side (the land surest to be loaded). As far off as the land allows: the piece hangs lower in the sky from there, and there is room
     * for the land under it.
     */
    private static Vec3 rideStand(RochePlan plan, Stage x, Vec3 feet) {
        Vec3 away = level(plan.fallDirection(plan.main()), x.forward()).scale(-1.0);
        Vec3 side = new Vec3(-away.z, 0.0, away.x);
        double off = side.dot(feet.subtract(plan.target)) < 0.0 ? -0.5 : 0.5;
        double r = Math.max(40.0, Math.min(plan.params.mainRadius() * 1.7, x.reach() * 0.53));
        return x.keep(plan.target.add(away.scale(r * Math.sqrt(1.0 - off * off))).add(side.scale(r * off)).add(0.0, 8.0, 0.0), feet);
    }

    /**
     * The ride (18 ticks): the camera tilts up out of the white onto the main piece, which hangs over the horizon through the
     * first of the hush; then both fall, the camera beside its way, down to the mark.
     */
    private static Pose ride(RochePlan plan, Vec3 stand, double t, double reach) {
        double high = Math.max(26.0, Math.min(plan.params.mainRadius() * 0.7, reach * 0.21));
        double low = high * 0.5;
        // from about power 3.5 the solid piece (RocheRain.bodyRadius) is as big as the way the land lets the camera stand off: it stays
        // over it then (no higher than it must: the land would be in the fog), or the last of the ride is inside the rock
        double body = (14.0 + plan.params.mainRadius() * 0.3) * 0.8;
        if (body > 60.0) {
            low = Math.max(low, 1.35 * body);
            high = Math.max(high, Math.max(low, Math.min(low * 1.4, reach * 0.75)));
        }
        double fall = Math.min(1.0, Math.max(0.0, (t - RochePlan.HUSH) / (RochePlan.IMPACT - RochePlan.HUSH)));
        double tremble = 0.8 * fall * fall;
        Vec3 pos = stand.add(Math.sin(t * 3.7) * tremble, high + (low - high) * Math.pow(fall, 1.6) + Math.sin(t * 2.9) * tremble, 0.0);
        Vec3 piece = plan.fireball(plan.main(), t);
        Vec3 way = (piece == null ? plan.target : piece).subtract(pos);
        double flat = Math.max(1.0E-3, Math.hypot(way.x, way.z));
        double settled = smooth((t - RIDE) / 6.0);
        double fov = 66.0 + 20.0 * settled;
        double tan = Math.tan(Math.toRadians(fov * 0.5));
        double up = Math.toDegrees(Math.atan2(way.y, flat));
        // while it hangs: the land under it as high in the picture as UNDER_THE_PIECE says, but the piece whole under the upper bar in any
        // case; then the lens goes down with it (at first it is still on the land)
        double whole = up + Math.toDegrees(Math.asin(Math.min(0.6, 1.15 * body / way.length()))) - Math.toDegrees(Math.atan(0.86 * tan));
        double hang = Math.max(pitch(UNDER_THE_PIECE, fov, pos.y - plan.target.y, reach * 0.96), whole);
        // (it falls through the still picture first: turned after it at once, the land went out of the frame again)
        double pitch = l((float) smooth((t - 975.0) / 5.0), hang, up - 6.0) - 24.0 * (1.0 - settled);
        double rad = Math.toRadians(Math.max(-80.0, pitch));
        Vec3 look = pos.add(way.x / flat * Math.cos(rad), Math.sin(rad), way.z / flat * Math.cos(rad));
        return toward(pos, look, fov, (float) (-3.0 + 6.0 * fall));
    }

    /**
     * How far up a lens of {@code fov} degrees looks (in degrees) for level land to fill the lower {@code share} of the picture, up to
     * where it fades out {@code edge} blocks off, seen from {@code high} over it.
     */
    private static double pitch(double share, double fov, double high, double edge) {
        return Math.toDegrees(Math.atan((1.0 - 2.0 * share) * Math.tan(Math.toRadians(fov * 0.5))) - Math.atan2(high, edge));
    }

    /** The last shot's way: worked out once, as it begins. */
    private static final class Crane {
        /** How finely its way is looked over. */
        private static final int STEPS = 16;
        private final RochePlan plan;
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
        /** How far off the land ends in front of the camera, along its way. */
        private final double[] edge = new double[STEPS + 1];

        Crane(RochePlan plan, Stage x, Vec3 feet, Vec3 stand) {
            this.plan = plan;
            this.mark = plan.target;
            Vec3 start = stand.subtract(this.mark);
            this.from = Math.atan2(start.z, start.x);
            this.out0 = Math.hypot(start.x, start.z);
            this.high0 = start.y;
            this.pitch0 = Math.toDegrees(Math.atan2(10.0 - start.y, Math.max(1.0, this.out0)));
            // as far out as shows the crater's far rim before the game's fog begins (it lay in it, a white mist with a flat top); a crater
            // too wide for that is looked into from its near edge
            double r = plan.params.mainRadius();
            double clear = x.reach() * 0.9;
            double wanted = Math.max(50.0, Math.max(Math.min(r * 2.4, clear - r * 1.15), Math.min(r * 0.95, clear * 0.95)));
            Vec3 ring = plan.ringDirection(0.0, 0.0);
            double behind = Math.atan2(-ring.z, -ring.x) - this.from;
            // all of its way has to lie over loaded land (with the mark far from the player it flew out over none, and the land was gone), and
            // there should be land in front of it: to either leg of the ring, not so far round, or nearer to the crater, whatever is best
            double best = -Double.MAX_VALUE;
            double bestTurn = 0.0;
            double bestOut = 0.0;
            for (int side = -1; side <= 1; side += 2) {
                double whole = Math.IEEEremainder(behind + side * Math.toRadians(OFF_RING), Math.PI * 2.0);
                for (int cut = 0; cut <= 10; cut++) {
                    this.turn = whole * (1.0 - cut / 10.0);
                    for (double out = wanted; out >= 49.0; out = out > 50.0 ? Math.max(50.0, out * 0.85) : 0.0) {
                        this.out1 = out;
                        this.high1 = height(out, clear);
                        double score = 0.6 * out / wanted - 0.06 * cut - 0.05 * Math.abs(this.turn);
                        if (score + 0.8 <= best || !this.loaded(x, feet)) {
                            continue;
                        }
                        score += 0.8 * Math.min(1.0, this.ahead(x, feet, 1.0) / clear);
                        if (score > best) {
                            best = score;
                            bestTurn = this.turn;
                            bestOut = out;
                        }
                    }
                }
            }
            this.turn = bestTurn;
            this.out1 = bestOut > 0.0 ? bestOut : this.out0;
            this.high1 = bestOut > 0.0 ? height(bestOut, clear) : this.high0 + this.out0 * 0.12;
            // the hills and trees on its way: the highest of them lifts all of it, so that it never jumps over one
            for (int i = 0; i <= STEPS; i++) {
                Vec3 at = this.at(i / (double) STEPS);
                this.edge[i] = this.ahead(x, feet, i / (double) STEPS);
                if (i > 0) {
                    this.lift = Math.max(this.lift, x.above(at).y - at.y);
                }
            }
        }

        /** How high it ends: well over the crater's rim, to look into the bowl, but not so high that the land's end comes far up the picture. */
        private static double height(double out, double clear) {
            return Math.min(out * 0.38, clear * 0.24);
        }

        /** Whether the player's game has the land under the whole way (a place where it has not is drawn back toward the player). */
        private boolean loaded(Stage x, Vec3 feet) {
            for (int i = 1; i <= STEPS; i++) {
                if (!here(x, feet, this.at(i / (double) STEPS))) {
                    return false;
                }
            }
            return true;
        }

        private static boolean here(Stage x, Vec3 feet, Vec3 at) {
            Vec3 kept = x.keep(at, feet);
            return Math.hypot(kept.x - at.x, kept.z - at.z) < 1.0;
        }

        /** How far the land goes on in front of the camera {@code e} of its way along, over the mark: to the fog, or to the last of it loaded. */
        private double ahead(Stage x, Vec3 feet, double e) {
            Vec3 at = this.at(e);
            Vec3 in = new Vec3(this.mark.x - at.x, 0.0, this.mark.z - at.z).normalize();
            double far = 16.0;
            while (far < x.reach() * 0.96 && here(x, feet, at.add(in.scale(far)))) {
                far += 16.0;
            }
            return Math.min(far, x.reach() * 0.96);
        }

        private Vec3 at(double e) {
            double angle = this.from + this.turn * e;
            double out = l((float) e, this.out0, this.out1);
            return this.mark.add(Math.cos(angle) * out, l((float) e, this.high0, this.high1), Math.sin(angle) * out);
        }

        /** The first tick from which on a good piece of the ring stands in its frame, or never. */
        double ringFrom() {
            double since = Double.MAX_VALUE;
            for (int t = END; t >= RocheShots.FILM_AFTER && this.ringIn(this.pose(t)); t -= 2) {
                since = t;
            }
            return since;
        }

        /** Whether at least 20 degrees of the ring's arch are between the land and the upper bar (on a screen of 16:10, narrower than most). */
        private boolean ringIn(Pose pose) {
            Vec3 f = pose.look().subtract(pose.position()).normalize();
            Vec3 right = f.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
            Vec3 up = right.cross(f);
            double tan = Math.tan(Math.toRadians(pose.fov() * 0.5));
            int in = 0;
            for (int i = -88; i <= 88; i += 2) {
                Vec3 way = this.plan.ringDirection(Math.toRadians(i), 0.0);
                double depth = way.dot(f);
                if (depth > 0.05 && way.y > 0.02 && Math.abs(way.dot(right) / depth) < tan * 1.55 && way.dot(up) / depth < tan * 0.88) {
                    in += 2;
                }
            }
            return in >= 20;
        }

        Pose pose(double t) {
            double since = t - RocheShots.FILM_AFTER;
            double e = smooth(since / CRANE);
            Vec3 pos = this.at(e).add(0.0, this.lift * smooth(since / 14.0) + 0.05 * Math.max(0.0, since - 40.0), 0.0);
            double fov = l((float) e, 74.0, 84.0);
            int i = Math.min(STEPS - 1, (int) (e * STEPS));
            double end = l((float) (e * STEPS - i), this.edge[i], this.edge[i + 1]);
            Vec3 in = new Vec3(this.mark.x - pos.x, 0.0, this.mark.z - pos.z).normalize();
            // (where the land fades out may still be the bowl's floor, at a high power; but never so far down that the ring goes out above)
            double floor = this.mark.y - this.plan.ground.bowlDepth(this.plan.main(), pos.x + in.x * end, pos.z + in.z * end);
            double pitch = Math.toRadians(l((float) smooth(since / TILT), this.pitch0, Math.max(-16.0, pitch(FIELD, fov, pos.y - floor, end))));
            return toward(pos, pos.add(in.scale(Math.cos(pitch))).add(0.0, Math.sin(pitch), 0.0), fov, 0.0F);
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
