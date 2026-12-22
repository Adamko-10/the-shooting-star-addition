package dev.ss05.halley.client.roche;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.film.RocheShots;
import dev.ss05.halley.client.proxima.ProximaCosmos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The cameras of SA-03A Roche's space shots (client/roche/RocheCosmos draws what they see), from {@link RocheShots#FILM_ORBIT}
 * to {@link RocheShots#FILM_LAND}: one unbroken move. Each shot is a pose for any film tick, also a little before and after its
 * own time, so that one can be joined into the next by turning and moving between the two (as the CME's film does) and none is cut to.
 *
 * <p>Everything is seen from one side of the line from Earth to the ice world, the Sun's, with Earth on the left and the ice
 * world on the right: so the two never change places, and both show their day side wherever this cast's world comes from.
 */
final class RocheCamera {
    private static final double R = RochePlan.BODY_RADIUS;
    /** The crossing from Earth to the ice world is over (a little longer than the other joins: it goes a hundred and fifty Earth radii). */
    private static final double CROSSED = RocheShots.FILM_SURFACE + 23.0;
    /** The camera leaves the ice a little before the wide shot's tick, so that the whole world is in as the title comes. */
    private static final double LIFT_FROM = RocheShots.FILM_WIDE - 8.0;
    private static final double LIFT_TO = RocheShots.TITLE_IN;
    /** The ride falls back from the blast with the debris (the moving sketch's numbers, previz ROCHE-BREAK). */
    private static final double RIDE_FROM = RochePlan.UNRAVEL + 4.0;
    private static final double RIDE_TO = RocheShots.FILM_RING;
    /** In to the ring's inner side; then up and back until the whole ring is in the picture, under its card. */
    private static final double INNER_FROM = RocheShots.FILM_RING - 22.0;
    private static final double INNER_TO = RocheShots.FILM_RING + 24.0;
    private static final double RISE_FROM = RocheShots.FILM_RING + 12.0;
    private static final double RISE_TO = RocheShots.FILM_LAND - 36.0;
    /** The picture's own turn from the ice shot's upright (its ground) to the title's (the ring's plane), up to 137 degrees: over these. */
    private static final double ROLL_FROM = 180.0;
    private static final double ROLL_TO = 244.0;

    private final RochePlan plan;
    /** From Earth through where the world broke; the Sun's side of that; the film's up. */
    private final Vec3 u;
    private final Vec3 v;
    private final Vec3 n;
    private final double aspect;

    /** One frame's camera; {@code warp}: how far the stars are drawn out into streaks, 0 to 1. */
    record Pose(Vec3 eye, Vec3 look, Vec3 up, double fov, double near, double far, double warp) {
    }

    private RocheCamera(RochePlan plan, RocheCosmos.Ring ring, double aspect) {
        this.plan = plan;
        this.u = ring.u();
        this.v = sunSide(ring);
        // (this way round, seen from the Sun's side, Earth is on the left)
        this.n = this.v.cross(this.u).normalize();
        this.aspect = aspect;
    }

    /**
     * The way across the line from Earth to the ice world, in the ring's plane, that is on the Sun's side of it; where neither side
     * is much more so, the one that has the light coming from above (the film's up goes with it).
     */
    static Vec3 sunSide(RocheCosmos.Ring ring) {
        Vec3 v = ring.v();
        return v.add(v.cross(ring.u()).scale(0.6)).dot(ProximaCosmos.SUN) < 0.0 ? v.scale(-1.0) : v;
    }

    /** The camera at film tick {@code ct}; {@code aspect}: the window's width over its height. */
    static Pose at(RochePlan plan, RocheCosmos.Ring ring, double ct, double aspect) {
        RocheCamera c = new RocheCamera(plan, ring, aspect);
        Pose p = c.pose(ct);
        double shake = c.shake(ct);
        if (shake <= 0.0) {
            return p;
        }
        Vec3 off = c.n.scale(Math.sin(ct * 2.9) * shake).add(c.toEarth(ct).scale(Math.cos(ct * 3.7) * shake));
        return new Pose(p.eye.add(off), p.look.add(off), p.up, p.fov, p.near, p.far, p.warp);
    }

    private Pose pose(double ct) {
        if (ct < CROSSED) {
            return ct < RocheShots.FILM_SURFACE ? this.orbit(ct) : this.crossing(ct);
        }
        if (ct < LIFT_TO) {
            return ct < LIFT_FROM ? this.surface(ct) : this.lift(ct);
        }
        if (ct < RocheShots.FILM_STRETCH) {
            return join(this.title(ct), this.line(ct), ease(through(ct, RocheShots.FILM_LINE, RocheShots.FILM_LINE + RocheShots.FILM_JOIN)));
        }
        if (ct < RIDE_FROM) {
            return join(this.line(ct), this.stretch(ct), ease(through(ct, RocheShots.FILM_STRETCH, RocheShots.FILM_STRETCH + RocheShots.FILM_JOIN)));
        }
        Pose p = this.ride(ct);
        p = join(p, this.inner(ct), ease(through(ct, INNER_FROM, INNER_TO)));
        return join(p, this.whole(ct), ease(through(ct, RISE_FROM, RISE_TO)));
    }

    // ---- The shots. -------------------------------------------------------------------------------------------------

    /** 2 (its second half). Earth from orbit, as SA-04A's: pulling straight out from over the caster's spot until the globe fits. */
    private Pose orbit(double ct) {
        double q = Math.max(0.0, (ct - RocheShots.FILM_ORBIT) / (RocheShots.FILM_SURFACE - RocheShots.FILM_ORBIT));
        double alt = ProximaCosmos.altitude(Math.min(q, 1.0));
        Vec3 eye = RocheCosmos.SPOT.scale(1.0 + alt).add(RocheCosmos.EAST.scale(0.06 * alt)).add(RocheCosmos.NORTH.scale(-0.03 * alt));
        return new Pose(eye, RocheCosmos.SPOT.scale(1.0 - smooth(q * 1.25)), RocheCosmos.NORTH, lerp(62.0, 42.0, smooth(q)),
            0.0005 + 0.002 * alt, 400.0, 0.0);
    }

    /**
     * From Earth out to the ice world in a little over a second: backwards, Earth held in the picture as it shrinks to a marble, the
     * stars streaking; then the ice comes up from below. (Both shots look at Earth, so the camera never has to turn round.)
     */
    private Pose crossing(double ct) {
        double k = through(ct, RocheShots.FILM_SURFACE, CROSSED);
        Pose from = this.orbit(ct);
        Pose to = this.surface(ct);
        Vec3 w = this.body(ct);
        // straight there (Earth is seen from where it ends, so nothing is in the way): faster and faster by how far Earth is, then
        // slower and slower by how near the ice is, the same to the eye all along
        double start = from.eye.length();
        double way = to.eye.distanceTo(from.eye);
        double out = Math.log(way * 0.5 / start + 1.0);
        double in = Math.log(way * 0.5 / 0.02 + 1.0);
        double g = (k < 0.3 ? k * k / 0.6 : k - 0.15) / 0.85 * (out + in);
        double gone = g < out ? start * (Math.exp(g) - 1.0) : way - 0.02 * (Math.exp(out + in - g) - 1.0);
        Vec3 eye = from.eye.lerp(to.eye, gone / way);
        // Earth is looked at as long as it fills the picture, then it goes to its place over the horizon
        Pose p = joinOneWay(new Pose(eye, Vec3.ZERO, from.up, from.fov, 0.0, 0.0, 0.0), moved(to, eye), smooth(through(k, 0.1, 1.0)), this.settledTurn());
        return new Pose(eye, p.look, p.up, p.fov, near(eye, w), 3000.0, Math.sin(Math.PI * clamp(k * 1.2)) * 0.9);
    }

    /** The turn from Earth's view to the ice's as the crossing ends: which way round every one before it goes too ({@link #joinOneWay}). */
    private Quaterniond settledTurn() {
        Pose from = this.orbit(CROSSED);
        Pose to = this.surface(CROSSED);
        return frame(new Pose(to.eye, Vec3.ZERO, from.up, from.fov, 0.0, 0.0, 0.0)).conjugate().mul(frame(to));
    }

    /** 3. A world of ice: gliding low over its sunlit plains, looking a little down, Earth a small blue ball just over its horizon. */
    private Pose surface(double ct) {
        Pose p = this.ground(ct);
        return new Pose(p.eye, p.look, this.rolled(p, ct), p.fov, p.near, p.far, p.warp);
    }

    /**
     * What is up for a camera looking as {@code p} does, from the ice shot's last seconds to the title's first: the ice's own upright,
     * carried along to where it looks, turning slowly and evenly over to the ring's normal. (It was all made up within the lift-off,
     * at up to 190 degrees a second.)
     */
    private Vec3 rolled(Pose p, double ct) {
        if (ct <= ROLL_FROM) {
            return p.up;
        }
        if (ct >= ROLL_TO) {
            return this.n;
        }
        Vec3 f = p.look.subtract(p.eye).normalize();
        Pose low = this.ground(Math.min(ct, LIFT_TO));
        Vec3 was = low.look.subtract(low.eye).normalize();
        Quaterniond carry = new Quaterniond().rotationTo(was.x, was.y, was.z, f.x, f.y, f.z);
        Vector3d c = carry.transform(new Vector3d(low.up.x, low.up.y, low.up.z));
        Vec3 from = new Vec3(c.x, c.y, c.z);
        from = safe(from.subtract(f.scale(from.dot(f))), this.v);
        Vec3 to = safe(this.n.subtract(f.scale(this.n.dot(f))), from);
        double left = Math.atan2(to.cross(from).dot(f), to.dot(from)) * (1.0 - smooth(through(ct, ROLL_FROM, ROLL_TO)));
        return to.scale(Math.cos(left)).add(f.cross(to).scale(Math.sin(left)));
    }

    private Pose ground(double ct) {
        Vec3 w = this.body(ct);
        Vec3 toEarth = w.scale(-1.0).normalize();
        Vec3 sun = ProximaCosmos.SUN;
        Vec3 side = safe(sun.subtract(toEarth.scale(sun.dot(toEarth))), this.v);
        Vec3 across = toEarth.cross(side).normalize();
        // on the half of the terminator's circle nearest to where the next shot stands
        double hand = across.dot(this.v) < 0.0 ? -1.0 : 1.0;
        double k = (ct - RocheShots.FILM_SURFACE) / (RocheShots.FILM_WIDE - RocheShots.FILM_SURFACE);
        double turn = Math.toRadians(lerp(52.0, 34.0, k)) * hand;
        Vec3 stand = side.scale(Math.cos(turn)).add(across.scale(Math.sin(turn)));
        double height = lerp(0.016, 0.030, smooth(k));
        // how far the horizon lies under level from so high, and Earth four degrees over it
        double dip = Math.acos(1.0 / (1.0 + height));
        double rise = Math.toRadians(4.0) - dip;
        Vec3 upHere = stand.scale(Math.cos(rise)).add(toEarth.scale(Math.sin(rise))).normalize();
        Vec3 along = toEarth.subtract(upHere.scale(toEarth.dot(upHere))).normalize();
        double fov = 50.0;
        double down = dip + Math.atan(0.16 * Math.tan(Math.toRadians(fov * 0.5)));
        Vec3 eye = w.add(upHere.scale(R * (1.0 + height)));
        Vec3 look = eye.add(along.scale(Math.cos(down)).subtract(upHere.scale(Math.sin(down))));
        return new Pose(eye, look, upHere, fov, 0.0015, 1000.0, 0.0);
    }

    /** Straight up off the ice, then round behind it, until the whole world is in the picture. */
    private Pose lift(double ct) {
        double k = through(ct, LIFT_FROM, LIFT_TO);
        Pose from = this.surface(ct);
        Pose to = this.title(ct);
        Vec3 w = this.body(ct);
        Vec3 eye = around(w, from.eye, to.eye, ease(k), smooth(through(k, 0.18, 1.0)));
        Pose p = join(moved(from, eye), moved(to, eye), ease(through(k, 0.08, 0.95)));
        return new Pose(eye, p.look, p.up, p.fov, near(eye, w), 3000.0, 0.0);
    }

    /**
     * 4. The title: the ice world large on the right, three-quarter lit, Earth beyond it on the left and growing as the two come
     * together (from 6 to 28 % of the picture's height: only the ice world's own way does that), a slow push in.
     */
    private Pose title(double ct) {
        double k = (ct - RocheShots.TITLE_IN) / (RocheShots.FILM_LINE - RocheShots.TITLE_IN);
        double fov = 42.0;
        double tan = Math.tan(Math.toRadians(fov * 0.5));
        // at 16:9 or less; on a wider screen they stand as far apart as there, not further
        double wide = Math.min(this.aspect, 16.0 / 9.0);
        Vec3 w = this.body(ct);
        double far = w.length();
        double dist = lerp(3.25, 2.95, k);
        // where on the picture (-1 to 1) the world is held, and how far left and up of it Earth should be
        // (as high as that so that the title's last letters, whose tops are at two thirds of the way down, stay clear of its lower edge)
        double x = 0.40;
        double y = 0.17;
        double dx = (x + 0.32) * tan * wide;
        double dy = 0.13 * tan;
        double apart = Math.atan(Math.hypot(dx, dy));
        // the triangle camera, world, Earth: how far round from straight behind the world the camera stands to see them so far apart
        double round = apart + Math.asin(Mth.clamp(dist * Math.sin(apart) / far, -1.0, 1.0));
        Vec3 out = w.scale(1.0 / far);
        Vec3 tilt = this.v.scale(dx).add(this.n.scale(dy)).normalize();
        tilt = safe(tilt.subtract(out.scale(tilt.dot(out))), this.v);
        Vec3 eye = w.add(out.scale(Math.cos(round) * dist)).add(tilt.scale(Math.sin(round) * dist));
        // (still rolling upright in its first second: the world is held where it is all the same)
        Vec3 up = this.n;
        for (int i = 0; i < 2 && ct < ROLL_TO; i++) {
            up = this.rolled(new Pose(eye, aim(eye, w, up, x * wide / this.aspect, y, fov, this.aspect), up, fov, 0.05, 3000.0, 0.0), ct);
        }
        return new Pose(eye, aim(eye, w, up, x * wide / this.aspect, y, fov, this.aspect), up, fov, 0.05, 3000.0, 0.0);
    }

    /** 5. The line: from 20 degrees over the ring's plane, the ice world near, the limit drawn round Earth beyond; never quite still. */
    private Pose line(double ct) {
        double k = (ct - RocheShots.FILM_LINE) / (RocheShots.FILM_STRETCH - RocheShots.FILM_LINE);
        double e = clamp(k);
        double round = Math.toRadians(lerp(40.0, 32.0, k));
        double over = Math.toRadians(lerp(22.0, 13.0, smooth((k - 0.45) / 0.55)));
        double dist = lerp(3.15, 2.75, k);
        double fov = lerp(46.0, 50.0, e);
        Vec3 w = this.body(ct);
        Vec3 eye = w.add(this.u.scale(Math.cos(round) * Math.cos(over) * dist)).add(this.v.scale(Math.sin(round) * Math.cos(over) * dist))
            .add(this.n.scale(Math.sin(over) * dist));
        double wide = Math.min(this.aspect, 16.0 / 9.0) / this.aspect;
        return new Pose(eye, aim(eye, w, this.n, lerp(0.38, 0.20, smooth(k)) * wide, lerp(-0.16, -0.04, smooth(k)), fov, this.aspect), this.n, fov,
            0.05, 3000.0, 0.0);
    }

    /**
     * 6. Pulled long (2.0.0, Adam: "stretch should be more cinematic"): from behind the world the camera arcs round to its side
     * while it pushes in, rolling a little; the last two seconds rush in on its opening cracks. Then it blows apart in front of
     * the camera: a jolt back with the blast, the lens widening. Earth stays in the picture to the end.
     */
    private Pose stretch(double ct) {
        double k = smooth((ct - RocheShots.FILM_STRETCH) / (RochePlan.UNRAVEL - RocheShots.FILM_STRETCH));
        double rush = smooth((ct - RochePlan.UNRAVEL + 40.0) / 38.0) * (1.0 - smooth((ct - RochePlan.UNRAVEL) / 5.0));
        double blast = 1.0 - Math.exp(-Math.max(0.0, ct - RochePlan.UNRAVEL) / 9.0);
        Vec3 w = this.body(Math.min(ct, RochePlan.UNRAVEL));
        Vec3 toEarth = w.scale(-1.0).normalize();
        double arc = Math.toRadians(lerp(-62.0, -14.0, k));
        Vec3 from = this.v.scale(Math.cos(arc)).add(toEarth.scale(Math.sin(arc)));
        double dist = lerp(5.6, 3.9, k) - 0.45 * rush + 2.6 * blast;
        Vec3 eye = w.add(from.scale(R * dist)).add(this.n.scale(R * lerp(0.9, 0.6, k)));
        double roll = Math.toRadians(lerp(-9.0, 3.0, k));
        Vec3 up = this.n.scale(Math.cos(roll)).add(from.cross(this.n).normalize().scale(Math.sin(roll)));
        return new Pose(eye, w.add(toEarth.scale(R * lerp(0.45, 1.35, k))), up, 50.0 + 6.0 * blast, 0.02, 1000.0, 0.0);
    }

    /** 7. The ride: falling back with the debris along its way round Earth, just outside the ring to be, Earth growing on the inner side. */
    private Pose ride(double ct) {
        double g = smooth((ct - RIDE_FROM) / 95.0);
        double far = (ct - RIDE_FROM) / (RIDE_TO - RIDE_FROM);
        double a = lerp(0.25, 1.05, far);
        Pose s = this.stretch(ct);
        Vec3 beside = this.onRing(a, lerp(5.6, 4.75, far), lerp(0.55, 0.42, far));
        Vec3 eye = s.eye.lerp(beside, g);
        Pose from = new Pose(eye, s.look, s.up, s.fov, 0.02, 1000.0, 0.0);
        Pose to = new Pose(eye, this.onRing(a + 1.0, 1.9, -0.1), this.n, 53.0, 0.02, 1000.0, 0.0);
        return join(from, to, smooth((ct - RochePlan.UNRAVEL - 10.0) / 85.0));
    }

    /** 8. A new ring: over its band to the inner side and along it, the pieces streaming by, Earth big beside them. */
    private Pose inner(double ct) {
        double k = (ct - INNER_FROM) / (RISE_TO - INNER_FROM);
        double a = lerp(1.0, 1.55, k);
        Vec3 eye = this.onRing(a, lerp(4.2, 3.55, smooth(k * 2.2)), lerp(0.46, 0.34, k));
        return new Pose(eye, this.onRing(a + 1.25, 2.0, -0.12), this.n, 58.0, 0.02, 1000.0, 0.0);
    }

    /** Its end: up and back out of the ring until all of it stands round Earth, clear of the card under it; still drifting. */
    private Pose whole(double ct) {
        double k = (ct - RISE_FROM) / (RocheShots.FILM_LAND - RISE_FROM);
        double a = lerp(1.15, 1.42, k);
        double over = Math.toRadians(lerp(17.0, 15.0, k));
        double dist = lerp(10.6, 10.0, k);
        Vec3 eye = this.onRing(a, Math.cos(over) * dist, Math.sin(over) * dist);
        // the ring is as wide as the picture: on a narrower screen the lens opens until it fits
        double fov = 2.0 * Math.toDegrees(Math.atan(Math.tan(Math.toRadians(16.6)) * Math.max(1.0, 16.0 / 9.0 / this.aspect)));
        return new Pose(eye, aim(eye, Vec3.ZERO, this.n, 0.0, 0.22, fov, this.aspect), this.n, fov, 0.05, 1000.0, 0.0);
    }

    /** A slow tremor as it is pulled, a hard shake as it blows (half as fast as the bigger explosion's size, 2026-12-10). */
    private double shake(double ct) {
        if (ct < RocheShots.FILM_STRETCH) {
            return 0.0;
        }
        double k = smooth((ct - RocheShots.FILM_STRETCH) / (RochePlan.UNRAVEL - RocheShots.FILM_STRETCH));
        double pull = (0.006 + 0.03 * k * k) * smooth((ct - RocheShots.FILM_STRETCH) / 20.0) * (1.0 - smooth((ct - RochePlan.UNRAVEL) / 40.0));
        return R * (pull + this.plan.explosion(ct) * 0.09 * RochePlan.burstGain(0.5));
    }

    // ---- Helpers. ---------------------------------------------------------------------------------------------------

    private Vec3 body(double ct) {
        return RocheCosmos.body(this.plan, ct);
    }

    private Vec3 toEarth(double ct) {
        return this.body(ct).scale(-1.0).normalize();
    }

    private Vec3 onRing(double angle, double radius, double over) {
        return this.u.scale(Math.cos(angle) * radius).add(this.v.scale(Math.sin(angle) * radius)).add(this.n.scale(over));
    }

    /** How near things may be drawn: a small part of the way down to the ice, so that low over it nothing is cut off. */
    private static double near(Vec3 eye, Vec3 world) {
        return Mth.clamp((eye.distanceTo(world) - R) * 0.1, 0.0015, 0.05);
    }

    private static Pose moved(Pose p, Vec3 eye) {
        return new Pose(eye, eye.add(p.look.subtract(p.eye)), p.up, p.fov, p.near, p.far, p.warp);
    }

    /**
     * A way from {@code a} to {@code b} round the ice world {@code w}: its distance {@code k} of the way (by its size, not its
     * miles: from a hundred radii away to a hundredth, as fast to the eye all along), its side {@code turn} of the way.
     */
    private static Vec3 around(Vec3 w, Vec3 a, Vec3 b, double k, double turn) {
        Vec3 from = a.subtract(w);
        Vec3 to = b.subtract(w);
        double h0 = Math.max(1.0E-4, from.length() - R);
        double h1 = Math.max(1.0E-4, to.length() - R);
        double height = Math.exp(lerp(Math.log(h0), Math.log(h1), k));
        return w.add(between(from.normalize(), to.normalize(), turn).scale(R + height));
    }

    /** A way {@code k} of the turn from {@code a} to {@code b}, both of length 1. */
    private static Vec3 between(Vec3 a, Vec3 b, double k) {
        double angle = Math.acos(Mth.clamp(a.dot(b), -1.0, 1.0));
        double s = Math.sin(angle);
        return s < 1.0E-4 ? b : a.scale(Math.sin((1.0 - k) * angle) / s).add(b.scale(Math.sin(k * angle) / s)).normalize();
    }

    /** From one pose to another: place, turn, tilt and lens (as ProximaCmeOrbit.join, which is that file's own). */
    private static Pose join(Pose a, Pose b, double k) {
        if (k <= 0.0) {
            return a;
        }
        if (k >= 1.0) {
            return b;
        }
        Quaterniond turn = frame(a).slerp(frame(b), k);
        Vector3d way = turn.transform(new Vector3d(0.0, 0.0, -1.0));
        Vector3d up = turn.transform(new Vector3d(0.0, 1.0, 0.0));
        Vec3 eye = a.eye.lerp(b.eye, k);
        return new Pose(eye, eye.add(way.x, way.y, way.z), new Vec3(up.x, up.y, up.z), lerp(a.fov, b.fov, k), lerp(a.near, b.near, k),
            lerp(a.far, b.far, k), lerp(a.warp, b.warp, k));
    }

    /**
     * As {@link #join}, for two poses whose turn into each other passes half a round as time goes on: the shorter way would change sides
     * there, and the picture snap round in one frame (one cast in thirteen, 2026-12-22). So it always goes the way {@code settled} does.
     */
    private static Pose joinOneWay(Pose a, Pose b, double k, Quaterniond settled) {
        Quaterniond from = frame(a);
        Quaterniond turn = from.conjugate(new Quaterniond()).mul(frame(b));
        if ((settled.w < 0.0 ? -1.0 : 1.0) * turn.dot(settled) < 0.0) {
            turn.set(-turn.x, -turn.y, -turn.z, -turn.w);
        }
        double s = Math.sqrt(turn.x * turn.x + turn.y * turn.y + turn.z * turn.z);
        if (s > 1.0E-9) {
            double angle = k * 2.0 * Math.atan2(s, turn.w);
            from.mul(new Quaterniond().fromAxisAngleRad(turn.x / s, turn.y / s, turn.z / s, angle));
        }
        Vector3d way = from.transform(new Vector3d(0.0, 0.0, -1.0));
        Vector3d up = from.transform(new Vector3d(0.0, 1.0, 0.0));
        Vec3 eye = a.eye.lerp(b.eye, k);
        return new Pose(eye, eye.add(way.x, way.y, way.z), new Vec3(up.x, up.y, up.z), lerp(a.fov, b.fov, k), lerp(a.near, b.near, k),
            lerp(a.far, b.far, k), lerp(a.warp, b.warp, k));
    }

    /** A camera's turn: the rotation taking its own axes (right, up, back) to the scene's. */
    private static Quaterniond frame(Pose p) {
        Vec3 forward = p.look.subtract(p.eye).normalize();
        Vec3 right = safe(forward.cross(p.up), safe(forward.cross(new Vec3(1.0, 0.0, 0.0)), new Vec3(0.0, 0.0, 1.0)));
        Vec3 up = right.cross(forward);
        return new Quaterniond().setFromNormalized(new Matrix3d(right.x, right.y, right.z, up.x, up.y, up.z, -forward.x, -forward.y, -forward.z));
    }

    /** Where to look so that {@code hold} lands at ({@code nx}, {@code ny}) of the picture, -1 to 1 (as JumboCosmos.aim, that file's own). */
    private static Vec3 aim(Vec3 eye, Vec3 hold, Vec3 up, double nx, double ny, double fov, double aspect) {
        double tan = Math.tan(Math.toRadians(fov * 0.5));
        Vec3 to = hold.subtract(eye);
        Vec3 f0 = to.normalize();
        Vec3 r0 = f0.cross(up).normalize();
        Vec3 u0 = r0.cross(f0);
        double wx = nx;
        double wy = ny;
        Vec3 forward = f0;
        for (int i = 0; i < 6; i++) {
            forward = f0.subtract(r0.scale(wx * tan * aspect)).subtract(u0.scale(wy * tan)).normalize();
            Vec3 r = forward.cross(up).normalize();
            Vec3 over = r.cross(forward);
            double depth = to.dot(forward);
            wx += nx - to.dot(r) / depth / (tan * aspect);
            wy += ny - to.dot(over) / depth / tan;
        }
        return eye.add(forward);
    }

    private static double through(double t, double from, double to) {
        return clamp((t - from) / (to - from));
    }

    private static Vec3 safe(Vec3 v, Vec3 otherwise) {
        return v.lengthSqr() < 1.0E-8 ? otherwise : v.normalize();
    }

    /** Still at both ends and gentle there (the CME's joins ease the same way). */
    private static double ease(double x) {
        double k = clamp(x);
        return k * k * k * (k * (6.0 * k - 15.0) + 10.0);
    }

    private static double smooth(double x) {
        double k = clamp(x);
        return k * k * (3.0 - 2.0 * k);
    }

    private static double clamp(double x) {
        return Mth.clamp(x, 0.0, 1.0);
    }

    private static double lerp(double a, double b, double k) {
        return a + (b - a) * k;
    }
}
