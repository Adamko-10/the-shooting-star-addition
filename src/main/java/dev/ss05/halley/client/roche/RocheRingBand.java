package dev.ss05.halley.client.roche;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.RochePlan;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The band of Roche's ring in the land's sky: pale ice in bands with one dark gap, an arch from horizon to horizon through
 * where the world came apart ({@link RochePlan#ringDirection}). The pieces and the dust {@link RocheSky} draws lie on it; on
 * their own they read as loose sparkles, not as a ring, and were almost gone by day. It covers a share of the sky behind it
 * instead of adding light, so it shows against a bright sky too. It runs out both ways from the break as the stream does and is
 * whole at {@link RochePlan#RING_CLOSED}.
 *
 * <p>One and the same for the running strike and for the rings that stay ({@link RocheRings}). Small quads and a real texture:
 * a shader pack (Complementary) drew JuMBO's day/night line, big quads of one white texture, as flat triangles. Should a pack
 * draw this wrong too, {@code roche_ring_band} in the client's config leaves it out.
 */
final class RocheRingBand {
    /** Made by art/make_roche_ring.js: round the ring from left to right (it repeats), the inner edge at the top. */
    static final ResourceLocation TEXTURE = HalleyAddon.id("textures/roche/ring.png");
    /** How far round it is drawn each way from its highest point: a little under the horizon, for whoever stands high up. */
    static final double SPAN = Math.toRadians(106.0);
    /** How far from Earth's centre it is, in Earth radii: where the ice world broke up (RochePlan's HOLD). */
    private static final double RADIUS = 4.1;
    /** Half its width in the sky. */
    static final double HALF = Math.toRadians(RochePlan.RING_WIDTH) * 0.5;
    /** The band starts to show with the break, not before it. */
    private static final double FROM = RochePlan.UNRAVEL + 5.0;
    /** How much of the sky its densest part covers at night and by day (by day a fainter ring looks like part of the sky). */
    private static final double NIGHT = 0.55;
    private static final double DAY = 0.28;
    private static final int COLUMNS = 128;
    private static final int ROWS = 8;
    /** How many times the texture goes along it (a whole number: the drift comes round without a jump). */
    private static final double REPEATS = 2.0;
    /** The running end of it is this soft, as a share of the way to the horizon. */
    private static final double SOFT = 0.32;
    /**
     * How dense it is from its inner edge (0) to its outer one (1): pairs of place and density. The texture is made from the same
     * list (keep the two in step); the Sun's light through the ring follows it ({@link RocheRings#shade}).
     */
    private static final double[] PROFILE = {0.0, 0.0, 0.05, 0.22, 0.12, 0.34, 0.22, 0.42, 0.26, 0.8, 0.36, 1.0, 0.43, 0.8, 0.5, 1.0, 0.58, 0.94,
        0.63, 0.86, 0.65, 0.07, 0.69, 0.05, 0.71, 0.7, 0.8, 0.76, 0.855, 0.62, 0.87, 0.2, 0.885, 0.58, 0.95, 0.4, 1.0, 0.0};

    private RocheRingBand() {
    }

    /**
     * How a ring is seen this frame.
     *
     * @param sun   the Sun's way from the land
     * @param day   how much of a day sky is behind it, 0 to 1
     * @param thin  how much of it has gone, from its inner edge (0: whole)
     * @param keep  its strength on top of all that (fading in, out, or behind rain)
     * @param small megalophobia mode: 1 is the narrow, faint ring
     * @param drift how far it has gone round, in radians
     * @param dark  how much of Earth's shadow shows on it: none while the strike still runs (a ring must not close with a hole over
     *              the land that made it)
     * @param clock the world's clock, for the pieces' glints
     */
    record Look(Vec3 sun, double day, double thin, float keep, double small, double drift, double dark, double clock) {
        /** Across the band the narrow ring is this much of the whole one. */
        double narrow() {
            return 1.0 - 0.6 * this.small;
        }

        /** The low ends of the arch turn gold while the Sun is near the horizon, as clouds do. */
        double gold(double height) {
            return (1.0 - Math.min(1.0, Math.abs(this.sun.y + 0.05) / 0.3)) * (1.0 - Mth.clamp(height / 0.6, 0.0, 1.0));
        }

        /**
         * How deep a spot of the ring (the way to it from the land) is in Earth's shadow, 0 to 1: a gap that goes along the arch
         * once a night, opposite the Sun. The ring is {@link #RADIUS} Earth radii from Earth's centre, the land one.
         */
        double shadow(double x, double y, double z) {
            if (this.dark <= 0.0 || this.sun.y > 0.3) {
                return 0.0;
            }
            double far = Math.sqrt(y * y + RADIUS * RADIUS - 1.0) - y;
            double along = far * (x * this.sun.x + y * this.sun.y + z * this.sun.z) + this.sun.y;
            if (along >= 0.0) {
                return 0.0;
            }
            double off = Math.sqrt(Math.max(0.0, RADIUS * RADIUS - along * along));
            // (truly its edge is sharper still, but it looked as if the ring had been cut off there: some ten degrees of the sky now)
            return this.dark * (1.0 - smooth((off - 0.58) / 0.7));
        }
    }

    /** How dense the band is at {@code v}, 0 at its inner edge to 1 at its outer one (nothing beyond them). */
    static double density(double v) {
        for (int i = 2; i < PROFILE.length; i += 2) {
            if (v <= PROFILE[i]) {
                return v <= 0.0 ? 0.0 : Mth.lerp((v - PROFILE[i - 2]) / (PROFILE[i] - PROFILE[i - 2]), PROFILE[i - 1], PROFILE[i + 1]);
            }
        }
        return 0.0;
    }

    /** The band at plan tick {@code t}, {@code sky} blocks off. */
    static void draw(RochePlan plan, double t, Look look, double sky, VertexConsumer out) {
        double grown = Mth.clamp((t - FROM) / (RochePlan.RING_CLOSED - FROM), 0.0, 1.0);
        double strength = Mth.lerp(look.day(), NIGHT, DAY) * look.keep() * (1.0 - 0.5 * look.small());
        if (grown <= 0.0 || strength <= 0.003) {
            return;
        }
        // its two running ends, and how much hotter it still is just behind them (all of it the same once it is closed)
        double front = Math.pow(grown, 1.3) * (1.0 + SOFT);
        double heat = 0.7 * (1.0 - smooth((grown - 0.7) / 0.3));
        Vec3 top = plan.ringDirection(0.0, 0.0);
        Vec3 side = plan.ringSide();
        Vec3 normal = top.cross(side).normalize();
        double wide = HALF * look.narrow();
        // what has thinned away is left out from the inner edge on, and what is left ends softly there
        double inner = Mth.clamp(look.thin(), 0.0, 0.98);
        float open = (float) (1.0 - Math.min(1.0, inner * 20.0));
        float[][] row = new float[2][(ROWS + 1) * 9];
        for (int i = 0; i <= COLUMNS; i++) {
            double at = 2.0 * i / COLUMNS - 1.0;
            double far = Math.abs(at);
            double fill = smooth((front - far) / SOFT) * smooth((1.0 - far) / 0.05);
            double hot = heat * (1.0 - smooth((front - far - SOFT * 0.5) / 0.3));
            // (its running ends are thin tongues, not the ends of a plank)
            double tongue = wide * (0.25 + 0.75 * smooth((front - far) / (SOFT * 1.4)));
            Vec3 on = top.scale(Math.cos(at * SPAN)).add(side.scale(Math.sin(at * SPAN)));
            double u = (at * SPAN - look.drift()) / (2.0 * SPAN) * REPEATS;
            float[] now = row[i & 1];
            for (int j = 0; j <= ROWS; j++) {
                double v = inner + (1.0 - inner) * j / ROWS;
                double across = (v * 2.0 - 1.0) * tongue;
                Vec3 dir = on.scale(Math.cos(across)).add(normal.scale(Math.sin(across)));
                double alpha = strength * fill * (1.0 + hot) * (j == 0 ? open : 1.0);
                double shadow = look.shadow(dir.x, dir.y, dir.z);
                alpha *= 1.0 - 0.82 * shadow;
                // (what light there is in the shadow came through Earth's air: copper red, as the Moon is in an eclipse)
                double gold = Math.max(look.gold(dir.y), Math.min(1.0, 1.6 * shadow));
                double red = smooth(shadow * 1.25);
                int k = j * 9;
                now[k] = (float) (dir.x * sky);
                now[k + 1] = (float) (dir.y * sky);
                now[k + 2] = (float) (dir.z * sky);
                now[k + 3] = (float) u;
                now[k + 4] = (float) v;
                // at night a colder white, lit by the Sun alone; by day as pale as the sky lets it
                double cold = 1.0 - look.day();
                now[k + 5] = (float) Mth.lerp(gold, 1.0 - 0.1 * cold, 1.0);
                now[k + 6] = (float) (Mth.lerp(gold, 1.0 - 0.03 * cold, 0.82) * (1.0 - 0.3 * red));
                now[k + 7] = (float) ((1.0 - 0.36 * gold) * (1.0 - 0.4 * red));
                now[k + 8] = (float) Mth.clamp(alpha, 0.0, 1.0);
            }
            if (i == 0) {
                continue;
            }
            float[] before = row[i - 1 & 1];
            for (int j = 0; j < ROWS; j++) {
                corner(out, before, j);
                corner(out, now, j);
                corner(out, now, j + 1);
                corner(out, before, j + 1);
            }
        }
    }

    private static void corner(VertexConsumer out, float[] row, int j) {
        int k = j * 9;
        out.vertex(row[k], row[k + 1], row[k + 2]).uv(row[k + 3], row[k + 4])
            .color(Math.round(row[k + 5] * 255.0F), Math.round(row[k + 6] * 255.0F), Math.round(row[k + 7] * 255.0F),
                Math.round(row[k + 8] * 255.0F)).endVertex();
    }

    private static double smooth(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }
}
