package dev.ss05.halley.client.proxima;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.ProximaCmeClock;
import dev.ss05.halley.ProximaCmePlan;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> The solid shapes the Proxima CME's scenes are built of (2026-12-17, task C3), as quads in the space shaders' vertex
 * format ({@link ProximaCosmos#vertex}: place, uv, colour, normal), into a batch begun with {@code VertexFormat.Mode.QUADS}. The gate is
 * here because it is drawn twice, over the land and in the film near Earth, and must be one and the same thing.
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

    /** A ring round {@code centre} in the plane of the unit vectors {@code u} and {@code v}; uv.x runs round it, uv.y round the tube. */
    public static void torus(BufferBuilder out, Vec3 centre, Vec3 u, Vec3 v, double radius, double tube, int segments, int sides, int rgb, float alpha) {
        Vec3 axis = u.cross(v).normalize();
        Vec3[] last = null;
        Vec3[] lastNormal = null;
        for (int i = 0; i <= segments; i++) {
            double a = Math.PI * 2.0 * i / segments;
            Vec3 outward = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
            Vec3 middle = centre.add(outward.scale(radius));
            Vec3[] now = new Vec3[sides + 1];
            Vec3[] normal = new Vec3[sides + 1];
            for (int j = 0; j <= sides; j++) {
                double b = Math.PI * 2.0 * j / sides;
                normal[j] = outward.scale(Math.cos(b)).add(axis.scale(Math.sin(b)));
                now[j] = middle.add(normal[j].scale(tube));
            }
            if (last != null) {
                strip(out, last, lastNormal, now, normal, (i - 1.0F) / segments, (float) i / segments, rgb, alpha);
            }
            last = now;
            lastNormal = normal;
        }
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

    /**
     * An open cylinder (or cone) from {@code from} to {@code to}, cut into {@code rings} along it; uv.x runs round it, uv.y from 0 at
     * {@code from} to 1.
     */
    public static void cylinder(BufferBuilder out, Vec3 from, Vec3 to, double fromRadius, double toRadius, int sides, int rings, int rgb, float alpha) {
        Vec3 axis = to.subtract(from).normalize();
        Vec3 u = axis.cross(Math.abs(axis.y) < 0.9 ? ProximaCosmos.UP : new Vec3(1.0, 0.0, 0.0)).normalize();
        Vec3 v = axis.cross(u).normalize();
        for (int j = 0; j < sides; j++) {
            double a0 = Math.PI * 2.0 * j / sides;
            double a1 = Math.PI * 2.0 * (j + 1) / sides;
            Vec3 n0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 n1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            for (int i = 0; i < rings; i++) {
                double k0 = (double) i / rings;
                double k1 = (i + 1.0) / rings;
                Vec3 p0 = from.lerp(to, k0);
                Vec3 p1 = from.lerp(to, k1);
                double r0 = fromRadius + (toRadius - fromRadius) * k0;
                double r1 = fromRadius + (toRadius - fromRadius) * k1;
                ProximaCosmos.vertex(out, p0.add(n0.scale(r0)), (float) j / sides, (float) k0, rgb, alpha, n0);
                ProximaCosmos.vertex(out, p0.add(n1.scale(r0)), (j + 1.0F) / sides, (float) k0, rgb, alpha, n1);
                ProximaCosmos.vertex(out, p1.add(n1.scale(r1)), (j + 1.0F) / sides, (float) k1, rgb, alpha, n1);
                ProximaCosmos.vertex(out, p1.add(n0.scale(r1)), (float) j / sides, (float) k1, rgb, alpha, n0);
            }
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

    /**
     * The gate, solid parts only: two rings and 32 panels on them, unfolding one after the other (the previz's buildGate, space.js).
     * {@code x}, {@code y}: unit vectors in its plane, {@code z} the way it faces; {@code radius}: its inner ring's; {@code open} 0 to 1;
     * {@code shake} 0 to 1 rattles them. Its plasma disc fills the inner ring to 0.97 of the radius and is the caller's, as is its heat
     * (a material: dark metal with lit seams near uv's edges, then dull red, orange, white).
     */
    public static void gate(BufferBuilder out, Vec3 centre, Vec3 x, Vec3 y, Vec3 z, double radius, double open, double shake, double seconds) {
        double grown = ProximaCmePlan.smooth(open / 0.35);
        if (grown <= 0.001) {
            return;
        }
        torus(out, centre, x, y, radius * grown, radius * 0.035, 96, 8, 0xFFFFFF, 1.0F);
        torus(out, centre, x, y, radius * 1.46 * grown, radius * 0.024, 96, 8, 0xFFFFFF, 1.0F);
        for (int i = 0; i < 32; i++) {
            boolean outer = i >= 16;
            int n = i % 16;
            double k = ProximaCmePlan.smooth((open * 1.6 - (outer ? 0.55 : 0.0) - n * 0.012) / 0.5);
            if (k <= 0.001) {
                continue;
            }
            double a = (n + (outer ? 0.5 : 0.0)) / 16.0 * Math.PI * 2.0;
            Vec3 way = x.scale(Math.cos(a)).add(y.scale(Math.sin(a)));
            Vec3 along = y.scale(Math.cos(a)).subtract(x.scale(Math.sin(a)));
            double jitter = shake * radius * 0.02 * Math.sin(seconds * (37.0 + n * 3.1) + n);
            Vec3 at = centre.add(way.scale(radius * (outer ? 1.66 : 1.22) + radius * 0.3 * (1.0 - k) + jitter)).add(along.scale(jitter * 0.6));
            // turned about the ring: folded over while it opens, the outer ones leaning in for good
            double lean = (1.0 - k) * 1.5 + (outer ? -0.35 : 0.0) + shake * 0.06 * Math.sin(seconds * 29.0 + n * 2);
            Vec3 wide = way.scale(Math.cos(lean)).subtract(z.scale(Math.sin(lean)));
            Vec3 deep = z.scale(Math.cos(lean)).add(way.scale(Math.sin(lean)));
            box(out, at, wide.scale(radius * (outer ? 0.17 : 0.2) * k), along.scale(radius * (outer ? 0.15 : 0.11) * k),
                deep.scale(radius * 0.0175 * k), 0xFFFFFF, 1.0F);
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
        if (alpha <= 0.002F || from.distanceToSqr(to) < 1.0E-10) {
            return;
        }
        Vec3[] line = new Vec3[25];
        for (int k = 0; k <= 24; k++) {
            line[k] = from.lerp(to, k / 24.0);
        }
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.band(b, p, line, sheath, 0xB31A33, alpha, 1.0);
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) gain, 3.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.band(b, p, line, core, 0xFFE0EE, alpha, 1.0);
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) (1.5 * gain), 3.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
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
