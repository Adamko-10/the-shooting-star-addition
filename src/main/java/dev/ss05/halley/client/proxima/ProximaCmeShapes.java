package dev.ss05.halley.client.proxima;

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
}
