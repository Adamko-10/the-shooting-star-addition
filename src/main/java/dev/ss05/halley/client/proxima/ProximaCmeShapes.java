package dev.ss05.halley.client.proxima;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.ProximaCmeClock;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> The solid shapes the Proxima CME's scenes are built of (2026-12-17, task C3), as quads in the space shaders' vertex
 * format ({@link ProximaCosmos#vertex}: place, uv, colour, normal), into a batch begun with {@code VertexFormat.Mode.QUADS}. The gate is
 * here because it is drawn twice, over the land and in the film near Earth, and must be one and the same thing: since round 3 SA-04A's own
 * ({@link #gateAt}); the previz's model of two rings and 32 boxes, and the torus and cylinder only it used, are gone.
 */
public final class ProximaCmeShapes {
    private ProximaCmeShapes() {
    }

    /** One flat quad round {@code centre}, half-axes {@code a} and {@code b}, uv 0 to 1 across it. */
    public static void quad(BufferBuilder out, Vec3 centre, Vec3 a, Vec3 b, int rgb, float alpha, Vec3 normal) {
        ProximaCosmos.vertex(out, centre.subtract(a).subtract(b), 0.0F, 0.0F, rgb, alpha, normal);
        ProximaCosmos.vertex(out, centre.add(a).subtract(b), 1.0F, 0.0F, rgb, alpha, normal);
        ProximaCosmos.vertex(out, centre.add(a).add(b), 1.0F, 1.0F, rgb, alpha, normal);
        ProximaCosmos.vertex(out, centre.subtract(a).add(b), 0.0F, 1.0F, rgb, alpha, normal);
    }

    /** A box round {@code centre} with these half-axes (at right angles to each other), each face with uv 0 to 1. */
    public static void box(BufferBuilder out, Vec3 centre, Vec3 a, Vec3 b, Vec3 c, int rgb, float alpha) {
        Vec3 na = a.normalize();
        Vec3 nb = b.normalize();
        Vec3 nc = c.normalize();
        quad(out, centre.add(c), a, b, rgb, alpha, nc);
        quad(out, centre.subtract(c), a, b, rgb, alpha, nc.scale(-1.0));
        quad(out, centre.add(b), a, c, rgb, alpha, nb);
        quad(out, centre.subtract(b), a, c, rgb, alpha, nb.scale(-1.0));
        quad(out, centre.add(a), b, c, rgb, alpha, na);
        quad(out, centre.subtract(a), b, c, rgb, alpha, na.scale(-1.0));
    }

    /** A tube along {@code points}, {@code radius} thick; uv.x runs along it, uv.y round it. */
    public static void tube(BufferBuilder out, Vec3[] points, double radius, int sides, int rgb, float alpha) {
        Vec3[] last = null;
        Vec3[] lastNormal = null;
        Vec3 side = null;
        for (int i = 0; i < points.length; i++) {
            Vec3 way = points[Math.min(i + 1, points.length - 1)].subtract(points[Math.max(i - 1, 0)]).normalize();
            // carried along from ring to ring, so that the tube does not twist
            Vec3 seed = side == null ? (Math.abs(way.y) < 0.9 ? ProximaCosmos.UP : new Vec3(1.0, 0.0, 0.0)) : side;
            side = seed.subtract(way.scale(seed.dot(way))).normalize();
            Vec3 other = way.cross(side);
            Vec3[] now = new Vec3[sides + 1];
            Vec3[] normal = new Vec3[sides + 1];
            for (int j = 0; j <= sides; j++) {
                double b = Math.PI * 2.0 * j / sides;
                normal[j] = side.scale(Math.cos(b)).add(other.scale(Math.sin(b)));
                now[j] = points[i].add(normal[j].scale(radius));
            }
            if (last != null) {
                strip(out, last, lastNormal, now, normal, (i - 1.0F) / (points.length - 1), (float) i / (points.length - 1), rgb, alpha);
            }
            last = now;
            lastNormal = normal;
        }
    }

    private static void strip(BufferBuilder out, Vec3[] a, Vec3[] an, Vec3[] b, Vec3[] bn, float ua, float ub, int rgb, float alpha) {
        int sides = a.length - 1;
        for (int j = 0; j < sides; j++) {
            float v0 = (float) j / sides;
            float v1 = (j + 1.0F) / sides;
            ProximaCosmos.vertex(out, a[j], ua, v0, rgb, alpha, an[j]);
            ProximaCosmos.vertex(out, b[j], ub, v0, rgb, alpha, bn[j]);
            ProximaCosmos.vertex(out, b[j + 1], ub, v1, rgb, alpha, bn[j + 1]);
            ProximaCosmos.vertex(out, a[j + 1], ua, v1, rgb, alpha, an[j + 1]);
        }
    }

    // ---- 2026-12-17 (Fable, C3, round 3): SA-04A's gate with what the CME puts on it, for the film near Earth and the sky over the land
    //      alike (Adam: "use the same model for everything ... especially the gate"). {@code space} is proxima_space. (2026-12-18, round 4,
    //      the integrator: SA-04A's beam, beam() and softBand(), is gone: nothing calls it since the mass replaced every beam.) ----

    /** This cast's gate at film or plan tick {@code t}: at {@code centre}, facing {@code facing} (a unit vector), {@code size} big (its ring is 0.34 of it). */
    static ProximaCosmos.Gate gateAt(ProximaCmeClock at, double t, Vec3 centre, Vec3 facing, double size) {
        Vec3 x = ProximaCosmos.UP.cross(facing);
        x = x.lengthSqr() < 1.0E-8 ? new Vec3(1.0, 0.0, 0.0) : x.normalize();
        return new ProximaCosmos.Gate(centre, x, facing.cross(x).normalize(), facing, size, t / 20.0 * 0.15, (t - at.GATE) / 20.0, at.gateOpen(t), at.gateKeep(t));
    }

    /** Its plates, drawn solid, going from their dark metal to white-hot with {@code heat} (0 to 1); gives back their seams for {@link #gateLight}. */
    static Vec3[][] gateSolid(ShaderInstance space, ProximaCosmos.Pass p, ProximaCosmos.Gate g, double heat) {
        ProximaCosmos.set(space, p, ProximaCosmos.SOLID, 0.0F, 0.0F, 0.0F, 0.0F);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        Vec3[][] seams = ProximaCosmos.gatePlates(b, g, plateRgb(heat));
        ProximaCosmos.draw(space, p, b);
        return seams;
    }

    /**
     * Its light, added on: the seams (brighter as it heats), the ring (SA-04A's own brightening, by {@code hold} 0 to 1) and, at {@code disc}
     * 0 to 1, the disc of plasma. The caller has set the blending (its own painting of a card may need another).
     */
    static void gateLight(ShaderInstance space, ProximaCosmos.Pass p, ProximaCosmos.Gate g, Vec3[][] seams, double heat, double hold, double disc) {
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.gateSeams(b, p, g, seams);
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) (2.0 + 3.0 * heat), 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.gateRing(b, p, g, (float) (g.open() * g.keep() * (0.55 + 0.45 * hold)));
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) (1.3 + 1.7 * hold), 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        if (disc > 0.002) {
            b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.gateDisc(b, g);
            // (2026-12-18, round 5: the disc behind the wound helix brightens as the gate loads, 0.6 to 1.1; mode 8 itself is unchanged)
            ProximaCosmos.set(space, p, ProximaCosmos.GATE_DISC, (float) ((0.6 + 0.5 * hold) * disc), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(space, p, b);
        }
    }

    /** The plates' colour: SA-04A's dark metal, then dull red, orange, white-hot. */
    private static int plateRgb(double heat) {
        int[] ramp = {ProximaCosmos.GATE_PLATE, 0x7A1A1E, 0xFF7038, 0xFFEBD8};
        double k = Math.max(0.0, Math.min(1.0, heat)) * (ramp.length - 1);
        int i = Math.min(ramp.length - 2, (int) k);
        double f = k - i;
        int rgb = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            rgb |= (int) Math.round((ramp[i] >> shift & 255) * (1.0 - f) + (ramp[i + 1] >> shift & 255) * f) << shift;
        }
        return rgb;
    }

    // ---- 2026-12-18 (Fable, C3, round 5; Adam on CME 7: "i dont like that it genuinely looks like a part of the star, it should look more like
    //      energy but not a beam", "make it make sense and fit in the gates"; he picked the sketch "Helix: three ribbons of light twisting round
    //      each other like a drill"): the projectile is a flux rope, three ribbons of light wound round one axis, a white head at its front.
    //      One model for the film's deep space, the gate before Earth and the sky over the land. {@code space} is proxima_space (BAND, GLOW:
    //      its existing modes, unchanged). Round 4's ball of star surface, its prominences, corona and orange tail are gone. ------------------

    /** How long it is behind its head at {@code tail} 1, in its own radii (the ribbons thin out and fade to nothing over it). */
    static final double HELIX_LEN = 5.0;
    /**
     * Its radius against the gate's ring, the same at both gates (the one in orbit in the film, the one over the land): coming in (its widest,
     * 0.88 of it, is 0.53 of the ring as it passes the ring's plane); wound into the ring at the catch, tightening as the gate loads (its outer
     * edge 1.06 of it: 0.76 to 0.64 of the ring, inside the plates' inner edge at 0.956); unwinding out of the far face; landing. Never wider
     * than the gate it came out of (Adam: "make it make sense and fit in the gates").
     */
    // (2026-12-19, Adam on CME 8: "make it larger and thicker and maybe make it look more solid and the rings are just around it": a little
    // wider coming in (its outermost light is 0.98 of this: 0.63 of the ring through the plane), and it opens wider than the ring on the way
    // down, after it has squeezed through: he was told so before he said go)
    static final double HELIX_IN = 0.64;
    static final double HELIX_WOUND = 0.72;
    static final double HELIX_TIGHT = 0.60;
    static final double HELIX_LEAVES = 0.62;
    static final double HELIX_LANDS = 1.30;
    /** Ticks it takes to wind into the ring after the catch, and (over the land, from PILLAR) to unwind out of it. */
    static final double WIND_IN = 8.0;
    static final double UNWIND = 16.0;

    /** Wound in the ring: its radius against the ring's at gate load {@code hold} (0 to 1), and how far wound, {@code since} ticks after the catch. */
    static double woundRadius(double hold, double since) {
        double k = smooth01(since / WIND_IN);
        double wound = HELIX_WOUND + (HELIX_TIGHT - HELIX_WOUND) * Math.max(0.0, Math.min(1.0, hold));
        return HELIX_IN + (wound - HELIX_IN) * k;
    }

    static double woundCoil(double since) {
        return smooth01(since / WIND_IN);
    }
    /** Its three ribbons' colours: the gate's pink, violet, near-white. */
    static final int HELIX_PINK = 0xFF4D80;
    static final int HELIX_VIOLET = 0xA866FF;
    static final int HELIX_WHITE = 0xFFEEF6;
    private static final int[] HELIX_RGB = {HELIX_PINK, HELIX_VIOLET, HELIX_WHITE};
    /** Points along a ribbon (head to back). */
    private static final int HELIX_STEPS = 40;
    /** Flying: the widest the ribbons wind (radii, at about a sixth of the way back) and how many turns a radius of length takes. */
    private static final double FREE_R = 0.78;
    // (2026-12-19, Fable, after the first run of the helix: 0.45 showed about one turn before the ribbons faded, a knot of rings and not a
    // drill; 0.8 gives three to four turns along it)
    private static final double TURNS_PER_R = 0.8;
    /** Wound into a ring ({@code coil} 1): how long the coil is along its axis (radii) and how many turns each ribbon makes in it. */
    private static final double COIL_LEN = 0.7;
    private static final double COIL_TURNS = 3.0;
    /** How fast it turns as it flies, radians a second (the drill). */
    private static final double SPIN = 5.0;
    /** The free envelope's peak (of {@link #envelope}), so that FREE_R is the widest it really gets. */
    private static final double ENVELOPE_PEAK = 0.755;

    /** The free shape's radius along it ({@code q} 0 at the head, 1 at the back): nothing at the head, widest at about q 0.17, nothing at the back. */
    private static double envelope(double q) {
        return (1.0 - Math.exp(-q / 0.06)) * Math.pow(Math.max(0.0, 1.0 - q), 1.2) / ENVELOPE_PEAK;
    }

    private static double ends(double q) {
        return smooth01(q / 0.06) * smooth01((1.0 - q) / 0.06);
    }

    private static double smooth01(double x) {
        double k = Math.max(0.0, Math.min(1.0, x));
        return k * k * (3.0 - 2.0 * k);
    }

    /** How far its outermost light reaches from {@code centre}, in its radii, at {@code tail} (for the callers' far planes). */
    static double helixReach(double tail) {
        return Math.max(1.3, 0.2 + HELIX_LEN * tail);
    }

    /** One frame's helix: its middle, its axis and two unit vectors square to it, its radius, length (radii), how wound, how turned. */
    private record Frame(Vec3 centre, Vec3 way, Vec3 u, Vec3 v, double size, double length, double coil, double spin) {
        /**
         * A point {@code q} of the way along one winding (0 head, 1 back), starting {@code around} radians round, {@code out} times the
         * ribbons' radius from the axis, its turns {@code twist} times the ribbons' (negative: the other way round).
         */
        Vec3 at(double q, double around, double out, double twist) {
            double k = this.coil;
            double radius = (FREE_R * envelope(q) * (1.0 - k) + k) * out;
            double z = (1.0 - q * this.length) * (1.0 - k) + (0.5 - q) * COIL_LEN * k;
            double turns = TURNS_PER_R * this.length * (1.0 - k) + COIL_TURNS * k;
            double a = around + this.spin * twist + Math.PI * 2.0 * q * turns * twist;
            return this.centre.add(this.u.scale(Math.cos(a) * radius * this.size)).add(this.v.scale(Math.sin(a) * radius * this.size))
                .add(this.way.scale(z * this.size));
        }

        /** Its head: in front of the middle flying, in the middle of the ring wound. */
        Vec3 head() {
            return this.centre.add(this.way.scale(0.95 * this.size * (1.0 - this.coil)));
        }
    }

    private static Frame frame(Vec3 centre, Vec3 way, double size, double seconds, double tail, double coil) {
        // (2026-12-18, round 5 review P-R3: the switch to X was at |y| 0.9, which the land's way crossed twice while held, snapping the coil
        // round by up to 36 degrees in a frame; no path of the helix comes nearer upright than |y| 0.905, so UP holds everywhere but straight up)
        Vec3 u = way.cross(Math.abs(way.y) < 0.99 ? ProximaCosmos.UP : new Vec3(1.0, 0.0, 0.0)).normalize();
        Vec3 v = way.cross(u).normalize();
        double k = Math.max(0.0, Math.min(1.0, coil));
        return new Frame(centre, way, u, v, size, HELIX_LEN * Math.max(0.02, Math.min(1.0, tail)), k, seconds * SPIN);
    }

    /**
     * Main ribbon {@code i} (0 to 2) into {@code points} (head to back, {@link #HELIX_STEPS} + 1 of them), with its half-width there and how bright:
     * for {@link #helix} and the shader-pack path ({@code ProximaCmeHeavens.packedMass}), so that both draw the same thing.
     */
    static void helixRibbon(Vec3 centre, Vec3 way, double size, double seconds, double tail, double coil, int i, Vec3[] points, double[] half, float[] lit) {
        Frame f = frame(centre, way, size, seconds, tail, coil);
        ribbonOf(f, i, points, half, lit);
    }

    static int helixRgb(int i) {
        return HELIX_RGB[i % HELIX_RGB.length];
    }

    static Vec3[] helixPoints() {
        return new Vec3[HELIX_STEPS + 1];
    }

    private static void ribbonOf(Frame f, int i, Vec3[] points, double[] half, float[] lit) {
        double k = f.coil();
        for (int s = 0; s <= HELIX_STEPS; s++) {
            double q = (double) s / HELIX_STEPS;
            points[s] = f.at(q, i * Math.PI * 2.0 / 3.0, 1.0, 1.0);
            // flying: 0.2 radii across near the head, thinning to nothing at the back; wound: an even 0.12, its ends faded
            // (2026-12-19, after the first run: the ribbons began 35% wide at the head, a blunt square end seen in the close shot: they grow from
            // nothing inside the head's glow now, and stay lit further back so that the turns behind the head are seen)
            // (2026-12-19, Adam: "thicker": 0.36 flying and 0.2 wound; they were 0.2 and 0.12)
            double free = 0.36 * Math.pow(1.0 - q, 1.1) * smooth01(q / 0.06);
            half[s] = 0.5 * f.size() * (free * (1.0 - k) + 0.2 * ends(q) * k);
            lit[s] = (float) (Math.pow(1.0 - q, 1.05) * smooth01(q / 0.04) * (1.0 - k) + 0.9 * ends(q) * k);
        }
    }

    /**
     * A camera-facing strip through {@code points} with its own half-width and brightness at each, written from the last point to the first so
     * that uv.y grows toward the first (the head): proxima_space's BAND runs its flowing noise and its dashes that way.
     */
    private static void strip(BufferBuilder b, ProximaCosmos.Pass p, Vec3[] points, double[] half, float[] lit, double widthScale, int rgb, float alpha,
                              double perUnit) {
        if (alpha <= 0.002F) {
            return;
        }
        Vec3 lastA = null;
        Vec3 lastB = null;
        double along = 0.0;
        double lastAlong = 0.0;
        float lastLit = 0.0F;
        int n = points.length - 1;
        for (int i = n; i >= 0; i--) {
            Vec3 tangent = points[Math.max(i - 1, 0)].subtract(points[Math.min(i + 1, n)]);
            Vec3 side = tangent.cross(p.eye().subtract(points[i]));
            side = (side.lengthSqr() < 1.0E-18 ? p.right() : side.normalize()).scale(half[i] * widthScale);
            if (i < n) {
                along += points[i].distanceTo(points[i + 1]) * perUnit;
            }
            float a = alpha * lit[i];
            Vec3 left = points[i].subtract(side);
            Vec3 right = points[i].add(side);
            if (lastA != null) {
                ProximaCosmos.vertex(b, lastA, 0.0F, (float) lastAlong, rgb, lastLit, ProximaCosmos.UP);
                ProximaCosmos.vertex(b, lastB, 1.0F, (float) lastAlong, rgb, lastLit, ProximaCosmos.UP);
                ProximaCosmos.vertex(b, right, 1.0F, (float) along, rgb, a, ProximaCosmos.UP);
                ProximaCosmos.vertex(b, left, 0.0F, (float) along, rgb, a, ProximaCosmos.UP);
            }
            lastA = left;
            lastB = right;
            lastAlong = along;
            lastLit = a;
        }
    }

    /** The solid body the ribbons are wound round: its widest against the helix's radius (the ribbons wind at 0.78 of it), and its rings and sides. */
    private static final double BODY_R = 0.58;
    /** How far back along the helix it reaches (of its length); the ribbons trail on behind it. */
    private static final double BODY_ENDS = 0.62;
    private static final int BODY_RINGS = 26;
    private static final int BODY_SIDES = 16;
    /** Wound into the gate's ring: a lens of light in the ring's middle, this wide (of the helix's radius) and this thick along the axis. */
    private static final double BODY_WOUND_R = 0.5;
    private static final double BODY_WOUND_LEN = 0.42;

    /**
     * 2026-12-19 (Fable; Adam on CME 8's helix: "make it larger and thicker and maybe make it look more solid and the rings are just around it"):
     * a solid body of energy inside the winding, drawn opaque so that it hides the half of each ribbon that passes behind it (the rings are
     * seen going round it). Flying: a long drop of light, blunt at the head and thinning to nothing at the back, on the ribbons' own envelope;
     * wound into the gate: a lens in the middle of the ring. Its colour is worked out here for every corner (proxima_space's plain mode draws
     * the corner's colour as it is: SA-04A's modes are not touched): white-hot where it faces the camera, the gate's pink at its edge, a
     * little violet toward the back, bands of brighter light running along it toward the head. {@code bright} 0 draws it black (a gate card's
     * light pass, where its light must not count twice); {@code alpha} shrinks it (an opaque thing cannot fade).
     * It is drawn from inside the light pass: blending off and depth written for this one batch, then back to what the caller had set.
     */
    private static void body(ShaderInstance space, ProximaCosmos.Pass p, Frame f, double seconds, double bright, float alpha) {
        double k = f.coil();
        double grown = smooth01(alpha * 1.5);
        if (grown <= 0.01) {
            return;
        }
        double shine = Math.max(0.0, Math.min(1.0, bright));
        double hot = Math.max(0.0, Math.min(1.0, (bright - 1.0) / 1.0));
        Vec3[][] at = new Vec3[BODY_RINGS + 1][BODY_SIDES];
        int[][] rgb = new int[BODY_RINGS + 1][BODY_SIDES];
        // its outline first (how far out and how far along at each ring), so that each ring's true facing can be told from its neighbours
        double[] out = new double[BODY_RINGS + 1];
        double[] along = new double[BODY_RINGS + 1];
        double[] back = new double[BODY_RINGS + 1];
        for (int i = 0; i <= BODY_RINGS; i++) {
            // (2026-12-19, after its first run: it ran the helix's whole length, a long bare cone behind the last turns; it ends at 0.62 of
            // the length now and the ribbons' fading turns trail on behind it)
            double part = (double) i / BODY_RINGS;
            double q = BODY_ENDS * part;
            double lens = Math.sqrt(Math.max(0.0, 1.0 - (2.0 * part - 1.0) * (2.0 * part - 1.0)));
            double free = BODY_R * envelope(q) * smooth01((1.0 - part) / 0.45);
            out[i] = (free * (1.0 - k) + BODY_WOUND_R * lens * k) * grown;
            along[i] = (1.0 - q * f.length()) * (1.0 - k) + (0.5 - part) * BODY_WOUND_LEN * k;
            back[i] = Math.min(1.0, part * 1.2) * (1.0 - k);
        }
        for (int i = 0; i <= BODY_RINGS; i++) {
            Vec3 middle = f.centre().add(f.way().scale(along[i] * f.size()));
            // (after its first run: its facing was taken as straight out from the axis, so the lens in the gate, seen face on, and the blunt
            // head seen from the front were drawn as edges, dark pink: the surface's own slope now)
            int lo = Math.max(0, i - 1);
            int hi = Math.min(BODY_RINGS, i + 1);
            double dOut = out[hi] - out[lo];
            double dAlong = along[hi] - along[lo];
            double slope = Math.sqrt(dOut * dOut + dAlong * dAlong);
            double pulse = 0.8 + 0.2 * Math.sin(i * 1.9 + seconds * 11.0);
            for (int j = 0; j < BODY_SIDES; j++) {
                double a = Math.PI * 2.0 * j / BODY_SIDES;
                Vec3 radial = f.u().scale(Math.cos(a)).add(f.v().scale(Math.sin(a)));
                Vec3 point = middle.add(radial.scale(out[i] * f.size()));
                at[i][j] = point;
                Vec3 normal = slope < 1.0E-9 ? f.way() : radial.scale(-dAlong / slope).add(f.way().scale(dOut / slope));
                Vec3 toEye = p.eye().subtract(point);
                double facing = toEye.lengthSqr() < 1.0E-18 ? 1.0 : Math.abs(normal.dot(toEye.normalize()));
                // white-hot where it faces the camera, the gate's pink at its edge (violet toward the back), whiter as a whole when hotter
                double white = Math.pow(facing, 1.4) * (0.8 + 0.2 * hot);
                double r = 255.0;
                double g = (60.0 * (1.0 - back[i]) + 96.0 * back[i]) * (1.0 - white) + 246.0 * white;
                double bl = (125.0 * (1.0 - back[i]) + 255.0 * back[i]) * (1.0 - white) + 250.0 * white;
                double level = shine * pulse * (0.72 + 0.28 * facing);
                rgb[i][j] = (int) (r * level * (1.0 - 0.25 * back[i] * (1.0 - white))) << 16 | (int) (g * level) << 8 | (int) (bl * level);
            }
        }
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = 0; i < BODY_RINGS; i++) {
            for (int j = 0; j < BODY_SIDES; j++) {
                int n = (j + 1) % BODY_SIDES;
                ProximaCosmos.vertex(b, at[i][j], 0.0F, 0.0F, rgb[i][j], 1.0F, ProximaCosmos.UP);
                ProximaCosmos.vertex(b, at[i][n], 1.0F, 0.0F, rgb[i][n], 1.0F, ProximaCosmos.UP);
                ProximaCosmos.vertex(b, at[i + 1][n], 1.0F, 1.0F, rgb[i + 1][n], 1.0F, ProximaCosmos.UP);
                ProximaCosmos.vertex(b, at[i + 1][j], 0.0F, 1.0F, rgb[i + 1][j], 1.0F, ProximaCosmos.UP);
            }
        }
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        ProximaCosmos.set(space, p, ProximaCosmos.SOLID, 0.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
    }

    /**
     * The helix, all light added on (the caller has set the blending): {@code size} in radius (its widest, the envelope: the ribbons wind out to
     * 0.78 of it flying, to all of it wound), at {@code centre}, flying along {@code way} (a unit vector), its head 0.95 of a radius ahead of the
     * middle; {@code tail} 0 to 1 how much of its length there is; {@code coil} 0 flying, 1 wound into a ring square to {@code way} round the
     * middle (a spring being loaded); {@code bright} 1 as it flies, about 2 white-hot; {@code alpha} fades all of it.
     * Its three ribbons with light running along them toward the head, a thin white core on each with pulses running headward, three faint
     * field strands round them the other way, sparks shed from the turns, and a white head glow in a soft pink haze no wider than 2.4 radii.
     */
    static void helix(ShaderInstance space, ProximaCosmos.Pass p, Vec3 centre, Vec3 way, double size, double seconds, double bright, double tail,
                      double coil, float alpha) {
        if (alpha <= 0.002F || size <= 0.0) {
            return;
        }
        Frame f = frame(centre, way, size, seconds, tail, coil);
        double k = f.coil();
        double perUnit = 1.0 / size;
        body(space, p, f, seconds, bright, alpha);
        Vec3[] points = new Vec3[HELIX_STEPS + 1];
        double[] half = new double[HELIX_STEPS + 1];
        float[] lit = new float[HELIX_STEPS + 1];
        Vec3[][] all = new Vec3[3][];
        double[][] halves = new double[3][];
        float[][] lits = new float[3][];
        // the three ribbons, light flowing along them toward the head
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = 0; i < 3; i++) {
            ribbonOf(f, i, points, half, lit);
            strip(b, p, points, half, lit, 1.0, HELIX_RGB[i], alpha * (i == 2 ? 0.8F : 0.95F), perUnit);
            all[i] = points.clone();
            halves[i] = half.clone();
            lits[i] = lit.clone();
        }
        // (2026-12-19, after the first run: at 1.3 x bright all three ribbons burned out to white-yellow over the land's red sky, the light being
        // added on; held lower so that the pink and the violet are still seen there)
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) Math.min(1.7, 0.95 + 0.35 * bright), 3.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        // a thin white core in each, pulses of light running along it toward the head (BAND's dashes)
        b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = 0; i < 3; i++) {
            strip(b, p, all[i], halves[i], lits[i], 0.22, 0xFFFFFF, alpha * 0.55F, perUnit);
        }
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) Math.min(2.0, 1.1 + 0.3 * bright), 0.0F, 0.8F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        // three faint field strands round them, wound the other way, a little further out (still inside its radius when wound)
        b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        double out = 1.25 * (1.0 - k) + 0.88 * k;
        for (int j = 0; j < 3; j++) {
            for (int s = 0; s <= HELIX_STEPS; s++) {
                double q = (double) s / HELIX_STEPS;
                points[s] = f.at(q, j * Math.PI * 2.0 / 3.0 + 1.05, out, -0.6);
                half[s] = 0.5 * 0.035 * size;
                lit[s] = (float) (Math.pow(1.0 - q, 1.3) * Math.min(1.0, q / 0.1) * (1.0 - k) + ends(q) * k);
            }
            strip(b, p, points, half, lit, 1.0, j == 1 ? 0xFFB0D0 : 0xD0A8FF, alpha * 0.3F, perUnit);
        }
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, 1.2F, 2.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        // sparks shed from the turns, drifting a little outward as they fade; the head's glow and a soft haze round the whole
        b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int s = 0; s < 12; s++) {
            double age = (seconds * 1.3 + s / 12.0) % 1.0;
            double q = 0.08 + 0.6 * ((s * 0.618034) % 1.0);
            Vec3 on = f.at(q, (s % 3) * Math.PI * 2.0 / 3.0, 1.0 + 0.3 * age, 1.0);
            ProximaCosmos.glow(b, p, on, size * 0.08, s % 3 == 1 ? 0xE0C8FF : 0xFFE0EE, (float) (alpha * 0.8 * (1.0 - age)));
        }
        Vec3 head = f.head();
        ProximaCosmos.glow(b, p, head, size * 0.5, 0xFFFFFF, (float) (alpha * Math.min(1.0, 0.5 * bright)));
        ProximaCosmos.glow(b, p, head, size * 1.2, 0xFFD8EA, (float) (alpha * 0.4));
        // (along the body while flying: a little light inside the winding, so that it reads as one thing of energy, not three lines)
        for (int i = 1; i <= 2; i++) {
            Vec3 axisOf = f.at(0.18 * i, 0.0, 0.0, 1.0);
            ProximaCosmos.glow(b, p, axisOf, size * (1.5 - 0.3 * i), HELIX_PINK, (float) (alpha * 0.14 * (1.0 - k)));
        }
        ProximaCosmos.glow(b, p, f.centre().lerp(head, 0.5), size * 2.4, HELIX_PINK, (float) (alpha * (0.18 + 0.1 * k)));
        ProximaCosmos.set(space, p, ProximaCosmos.GLOW, 1.2F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
    }
}
