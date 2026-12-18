package dev.ss05.halley.client.proxima;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.ProximaCmeClock;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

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

    // ---- 2026-12-17 (Fable, C3, round 3): SA-04A's gate and beam with what the CME puts on them, for the film near Earth and the sky
    //      over the land alike (Adam: "use the same model for everything ... especially the gate"). {@code space} is proxima_space. ----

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
            ProximaCosmos.set(space, p, ProximaCosmos.GATE_DISC, (float) (0.6 * disc), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(space, p, b);
        }
    }

    /**
     * SA-04A's shot: a crimson sheath and a white core, two bands that face the camera, from {@code from} to {@code to}. {@code sheath} and
     * {@code core} are their widths, {@code gain} how bright the sheath is (SA-04A: 2 in space with a core of 3, 1 and 1.5 at the gate, 1.6 and
     * 2.4 down onto the spot: the core is always 1.5 of the sheath). Its head is {@link ProximaCosmos#bolt}'s.
     */
    static void beam(ShaderInstance space, ProximaCosmos.Pass p, Vec3 from, Vec3 to, double sheath, double core, double gain, float alpha) {
        beam(space, p, from, to, sheath, core, gain, alpha, 0xFFE0EE);
    }

    /** The same with its core in {@code coreRgb} (2026-12-17, C3, round 3, the integrator: SA-04A's beam arriving at its gate has a 0xFFD5E6 core). */
    static void beam(ShaderInstance space, ProximaCosmos.Pass p, Vec3 from, Vec3 to, double sheath, double core, double gain, float alpha, int coreRgb) {
        if (alpha <= 0.002F || from.distanceToSqr(to) < 1.0E-10) {
            return;
        }
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        softBand(b, p, from, to, sheath, 0xB31A33, alpha);
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) gain, 3.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        softBand(b, p, from, to, core, coreRgb, alpha);
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) (1.5 * gain), 3.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
    }

    /**
     * {@link ProximaCosmos#band} along a straight line, fading out at both ends over half its width, a quarter of it past each end
     * (2026-12-18, Fable, C3, round 3, first run: cut off square, as SA-04A's thin ones are, a wide one drew a straight edge across the gate).
     */
    private static void softBand(BufferBuilder b, ProximaCosmos.Pass p, Vec3 from, Vec3 to, double width, int rgb, float alpha) {
        double length = from.distanceTo(to);
        Vec3 way = to.subtract(from).scale(1.0 / length);
        double soft = width * 0.25;
        int n = 24;
        Vec3 lastA = null;
        Vec3 lastB = null;
        double lastAt = 0.0;
        float lastLit = 0.0F;
        for (int i = -2; i <= n + 2; i++) {
            // the two ends, then the fade's far side, then evenly between (never back over what is drawn)
            double inner = Math.max(0.0, length - 2.0 * soft);
            double s = i == -2 ? -soft : i == n + 2 ? length + soft : Math.min(soft, length * 0.5) + inner * ((i + 1.0) / (n + 2.0));
            Vec3 at = from.add(way.scale(s));
            Vec3 side = way.cross(p.eye().subtract(at));
            side = (side.lengthSqr() < 1.0E-18 ? p.right() : side.normalize()).scale(width * 0.5);
            float lit = i == -2 || i == n + 2 ? 0.0F : alpha;
            Vec3 a = at.subtract(side);
            Vec3 c = at.add(side);
            if (lastA != null) {
                ProximaCosmos.vertex(b, lastA, 0.0F, (float) lastAt, rgb, lastLit, ProximaCosmos.UP);
                ProximaCosmos.vertex(b, lastB, 1.0F, (float) lastAt, rgb, lastLit, ProximaCosmos.UP);
                ProximaCosmos.vertex(b, c, 1.0F, (float) s, rgb, lit, ProximaCosmos.UP);
                ProximaCosmos.vertex(b, a, 0.0F, (float) s, rgb, lit, ProximaCosmos.UP);
            }
            lastA = a;
            lastB = c;
            lastAt = s;
            lastLit = lit;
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

    // ---- 2026-12-18 (Fable, C3, round 4; Adam picked "A piece of the star" for "the whole shot"): the coronal mass itself. One model for the
    //      film's deep space, the gate before Earth and the sky over the land. {@code space} is proxima_space. ---------------------------

    private static VertexBuffer ball;

    /** How far its tail reaches back, in its own radii, at {@code tail} 1. */
    static final double MASS_TAIL = 9.0;

    /**
     * The mass's body: a ball of Proxima's own boiling surface (SA-04A's star material), {@code size} in radius at {@code centre}, drawn solid.
     * {@code bright}: 1 as the star, more as it burns hotter (white-hot near 2).
     */
    static void massSolid(ShaderInstance space, ProximaCosmos.Pass p, Vec3 centre, double size, double seconds, double bright) {
        if (ball == null) {
            ball = ProximaCosmos.upload(ProximaCosmos.sphere(1.0, 48, 96, 0.0));
        }
        Matrix4f view = new Matrix4f(p.view()).translate((float) centre.x, (float) centre.y, (float) centre.z).scale((float) size);
        ProximaCosmos.Pass placed = new ProximaCosmos.Pass(view, p.proj(), p.eye().subtract(centre).scale(1.0 / size), p.right(), p.up(), p.time());
        ProximaCosmos.set(space, placed, ProximaCosmos.STAR, (float) (2.4 * bright), (float) seconds, 0.0F, 0.0F);
        ProximaCosmos.draw(space, placed, ball);
    }

    /**
     * The mass's light, added on (the caller has set the blending): its corona, the star's own prominences arcing off it, three loops of the
     * field it tore away with it turning round it, and its tail of plasma streaming back against {@code way} (the unit vector it flies along),
     * {@code tail} 0 to 1 how much of it there is yet. {@code alpha} fades all of it.
     */
    static void massLight(ShaderInstance space, ProximaCosmos.Pass p, Vec3 centre, Vec3 way, double size, double seconds, double bright, double tail, float alpha) {
        if (alpha <= 0.002F) {
            return;
        }
        Vec3 u = way.cross(Math.abs(way.y) < 0.9 ? ProximaCosmos.UP : new Vec3(1.0, 0.0, 0.0)).normalize();
        Vec3 v = way.cross(u).normalize();
        // the tail: strands of plasma waving back from its sides, thinning out, and the glow they hang in
        if (tail > 0.01) {
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            int strands = 7;
            for (int i = 0; i < strands; i++) {
                double around = i * 2.39996 + 0.4;
                double out = 0.55 + 0.4 * ((i * 37) % 10) / 10.0;
                double length = MASS_TAIL * tail * (0.55 + 0.45 * ((i * 53) % 10) / 10.0);
                Vec3 side = u.scale(Math.cos(around)).add(v.scale(Math.sin(around)));
                Vec3[] line = new Vec3[25];
                for (int k = 0; k <= 24; k++) {
                    double q = k / 24.0;
                    double sway = 0.22 * q * Math.sin(q * 7.0 - seconds * 9.0 + i * 1.7);
                    Vec3 across = side.scale(out * (1.0 - 0.45 * q) + sway).add(side.cross(way).scale(0.5 * sway));
                    line[k] = centre.add(across.scale(size)).subtract(way.scale((0.2 + q * length) * size));
                }
                ProximaCosmos.band(b, p, line, size * (0.34 - 0.02 * i), i % 2 == 0 ? 0xFF5A2A : 0xFFB070, (float) (alpha * (0.75 - 0.05 * i)), 1.0 / size);
            }
            ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) (1.5 * bright), 2.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(space, p, b);
            b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            for (int i = 1; i <= 9; i++) {
                double q = i / 9.0;
                ProximaCosmos.glow(b, p, centre.subtract(way.scale(q * MASS_TAIL * tail * 0.8 * size)), size * (3.2 - 1.9 * q), 0xFF4A22, (float) (alpha * 0.32 * (1.0 - q)));
            }
            // sparks shed behind it
            for (int i = 0; i < 16; i++) {
                double age = (seconds * 1.6 + i / 16.0) % 1.0;
                double around = i * 2.39996;
                Vec3 at = centre.subtract(way.scale((0.8 + MASS_TAIL * tail * age) * size)).add(u.scale(Math.cos(around) * (0.6 + age) * size))
                    .add(v.scale(Math.sin(around) * (0.6 + age) * size));
                ProximaCosmos.glow(b, p, at, size * 0.16, 0xFFD9B0, (float) (alpha * (1.0 - age)));
            }
            ProximaCosmos.set(space, p, ProximaCosmos.GLOW, 1.4F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(space, p, b);
        }
        // the star's own prominences, arcing off it (SA-04A's, in the ball's size), and the loops of field turning round it
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = 0; i < ProximaCosmos.PROMINENCES.length; i++) {
            double phase = ProximaCosmos.PROMINENCE_PHASE[i];
            double scale = 1.0 + 0.08 * Math.sin(seconds * 1.3 + phase);
            Vec3[] from = ProximaCosmos.PROMINENCES[i];
            Vec3[] arc = new Vec3[25];
            for (int k = 0; k <= 24; k++) {
                double q = k / 24.0;
                arc[k] = centre.add(from[0].scale((1.0 - q) * (1.0 - q)).add(from[1].scale(2.0 * q * (1.0 - q))).add(from[2].scale(q * q)).scale(scale * size));
            }
            ProximaCosmos.band(b, p, arc, ProximaCosmos.PROMINENCE_WIDTH[i] * scale * size, 0xFF431D, (float) (alpha * (0.55 + 0.25 * Math.sin(seconds * 0.9 + phase))), 1.0);
        }
        for (int i = 0; i < 3; i++) {
            double turn = seconds * (0.9 + 0.35 * i) + i * 2.1;
            Vec3 a = u.scale(Math.cos(turn)).add(way.scale(Math.sin(turn) * (i == 1 ? 0.8 : 0.35))).normalize();
            Vec3 c = a.cross(i == 2 ? v.add(way.scale(0.6)).normalize() : v).normalize();
            ProximaCosmos.band(b, p, ProximaCosmos.circle(centre, a, c, size * (1.45 + 0.22 * i), 96), size * 0.05, 0xFFC090, alpha * 0.85F, 1.0);
        }
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) (1.6 * bright), 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        // its corona: white-hot close in, then orange, then a wide red haze
        b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.glow(b, p, centre, size * 2.9, 0xFFE2C0, (float) (alpha * Math.min(1.0, 0.45 * bright)));
        ProximaCosmos.glow(b, p, centre, size * 5.0, 0xFF7A36, alpha * 0.4F);
        ProximaCosmos.glow(b, p, centre, size * 9.0, 0xFF3A20, alpha * 0.16F);
        ProximaCosmos.glow(b, p, centre.add(way.scale(size * 0.9)), size * 2.2, 0xFFF0E0, (float) (alpha * 0.35 * bright));
        ProximaCosmos.set(space, p, ProximaCosmos.GLOW, 1.4F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
    }
}
