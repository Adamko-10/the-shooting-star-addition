package dev.ss05.halley.client.roche;

import com.mojang.blaze3d.vertex.BufferBuilder;
import dev.ss05.halley.RochePlan;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Vector3d;

/**
 * How SA-03A Roche comes apart in its film (Adam, 2026-12-21: plates lift along the glowing cracks, light inside, then the big
 * blast throws them; the moving sketch: previz ROCHE-BREAK). The world's shell is cut once into {@link #PLATES} solid plates,
 * exactly along the cracks its picture shows: they are the same cells that art/make_roche_textures.js draws them from. From
 * {@link #LIFT} the plates lift and tip, light from inside coming out between them; from {@link #BREATH} all draw in a little;
 * at {@link RochePlan#UNRAVEL} the blast throws them, and half a second to a second and a half later each breaks in two or three
 * along its finer cracks. They end as the biggest pieces of the ring.
 *
 * <p>Asked only by {@link RocheCosmos}, which draws what this puts together with the materials of roche_space. Everything is a
 * function of the film's clock, as all of Roche is; only the shapes are kept.
 */
final class RochePlates {
    /** From here to the blast the world is drawn as its plates (before it as one ball: they look alike while nothing has lifted). */
    static final int LIFT = 480;
    static final int BREATH = 560;

    /**
     * One way for the plates to lift. {@code core}: how bright the light inside; {@code breath}: how much of the lift the breath
     * before the blast takes back; {@code far}, {@code near}: how far a plate rises (in the world's radii) on the side away from
     * Earth and on the side facing it; {@code spread}: how much that differs from plate to plate; {@code lag}, {@code jitter}: how
     * many ticks later the far side starts, and by chance; {@code rise}, {@code over}: how many ticks it takes, and how far it
     * springs past its place first; {@code tip}, {@code tipping}: how far it tips (radians for each radius it rises) and how long
     * that takes; {@code lean}: 1, it opens away from Earth's side like a scale; 0, any way.
     */
    private record Lift(double core, double breath, double far, double near, double spread, double lag, double jitter, double rise,
                        double over, double tip, double tipping, double lean) {
    }

    /** The three ways of the moving sketch, in its order. */
    private static final Lift[] LIFTS = {
        // 1. It unzips from Earth's side: the plates nearest Earth pop first, the far side hardly moves until the blast
        new Lift(1.15, 0.45, 0.04, 0.27, 0.50, 24.0, 9.0, 30.0, 1.4, 1.5, 34.0, 1.0),
        // 2. Gentle: every plate a little, thin bright seams, still a world until the blast
        new Lift(0.75, 0.50, 0.055, 0.055, 0.40, 0.0, 18.0, 58.0, 0.0, 0.9, 58.0, 0.0),
        // 3. Strong: all plates far out and tipped, the light inside in full view
        new Lift(1.50, 0.35, 0.36, 0.36, 0.55, 0.0, 26.0, 40.0, 1.4, 1.2, 50.0, 0.0),
    };
    /** Which of the three it is: 1, 2 or 3 (Adam's to choose, from the sketch). */
    static final int CHOSEN = 1;
    private static final Lift HOW = LIFTS[CHOSEN - 1];

    /** How many plates, how thick they are (in the world's radii), and how many cells one of their later pieces has. */
    private static final int PLATES = 80;
    private static final double THICK = 0.18;
    private static final double LOW = 1.0 - THICK;
    private static final double MIDDLE = 1.0 - THICK / 2.0;
    private static final double SHARD_CELLS = 2.6;
    /** The cells per radius (worley(p * 5) in the textures' script). */
    private static final double SCALE = 5.0;
    private static final double R = RochePlan.BODY_RADIUS;
    /** What a face is, as the shader reads it. */
    private static final int SKIN = 0;
    private static final int SIDE = 1;
    private static final int UNDER = 2;

    /** Where everything is this frame. */
    private static Placed placed;

    private RochePlates() {
    }

    // ---- What moves. ------------------------------------------------------------------------------------------------

    /** How far plate {@code q} rises at most; {@code e}: -1 on the side away from Earth, 1 facing it. */
    private static double most(Plate q, double e) {
        return lerp(HOW.far, HOW.near, step(-0.75, 0.85, e)) * (1.0 - HOW.spread * 0.5 + HOW.spread * unit(q.number, 22));
    }

    /** The tick at which it lets go. */
    private static double start(Plate q, double e) {
        return LIFT + HOW.lag * (1.0 - e) + HOW.jitter * unit(q.number, 21);
    }

    private static double risen(Plate q, double e, double t) {
        double at = start(q, e);
        double k = clamp((t - at) / HOW.rise) - 1.0;
        double spring = 1.0 + (HOW.over + 1.0) * k * k * k + HOW.over * k * k;
        return most(q, e) * (0.15 * step(at - 6.0, at, t) + 0.85 * spring);
    }

    private static double tipped(Plate q, double e, double t) {
        double at = start(q, e);
        return HOW.tip * most(q, e) * step(at, at + HOW.tipping, t);
    }

    /** The light inside: up as they open, in with the breath, blazing for the four ticks after the blast in which it shrinks away. */
    static double core(double t) {
        double s = t - RochePlan.UNRAVEL;
        if (s >= 4.4) {
            return 0.0;
        }
        double held = HOW.core * (0.2 + 0.8 * step(LIFT, BREATH, t)) * (1.0 - 0.45 * step(BREATH, BREATH + 8.0, t));
        return s <= 0.0 ? held : held + 5.0;
    }

    /** How big the light inside is, in the world's radii. */
    static double coreSize(double t) {
        return 0.78 * (1.0 - smooth((t - RochePlan.UNRAVEL) / 4.5));
    }

    /** How strongly the light inside falls on the plates' broken sides. */
    static double light(double t) {
        double s = t - RochePlan.UNRAVEL;
        return s > 0.0 ? 7.0 * Math.exp(-s / 13.0)
            : HOW.core * 1.7 * step(LIFT, BREATH, t) * (1.0 - 0.45 * step(BREATH, BREATH + 8.0, t));
    }

    /** For each piece of a plate its turn and stretch, its turn alone (both row by row), its place and its heat; for each plate how open it is. */
    private static final class Placed {
        final double[] whole;
        final double[] turn;
        final double[] at;
        final double[] open;
        double heat;

        Placed(int shards, int plates) {
            this.whole = new double[shards * 9];
            this.turn = new double[shards * 9];
            this.at = new double[shards * 3];
            this.open = new double[plates];
        }
    }

    /**
     * Works out where every plate is at film tick {@code t}. {@code eye}: the camera (nothing comes nearer to it than a good half of
     * an Earth radius on the ride: pieces pass close by but never block the view); {@code atBreak}: where it is at the blast (no
     * plate is thrown straight into it).
     */
    static void place(RochePlan plan, RocheCosmos.Ring ring, double t, Vec3 eye, Vec3 atBreak) {
        Shape sh = shape();
        if (placed == null) {
            placed = new Placed(sh.shards, sh.plates.length);
        }
        Placed out = placed;
        double held = Math.min(t, RochePlan.UNRAVEL);
        double s = Math.max(0.0, t - RochePlan.UNRAVEL);
        Vec3 w = RocheCosmos.body(plan, held);
        Vec3 toe = w.scale(-1.0).normalize();
        Matrix3d pull = pulled(toe, plan.stretch(held));
        double breath = 1.0 - HOW.breath * step(BREATH, BREATH + 8.0, held);
        double least = least(t);
        Vec3 toLens = atBreak.subtract(w).normalize();
        out.heat = s > 0.0 ? Math.exp(-s / 16.0) : 0.0;
        for (Plate q : sh.plates) {
            int i = q.number;
            double e = q.way.dot(toe);
            double up = risen(q, e, held) * breath;
            if (up > 0.004) {
                // straining: a tremble once it has let go
                up += 0.004 * step(LIFT, RochePlan.UNRAVEL, held) * Math.sin(held * 2.3 + i * 1.7);
            }
            up = Math.max(0.0, up);
            out.open[i] = up;
            Vec3 chance = way(i, 23);
            Vec3 axis = safe(safe(q.way.cross(HOW.lean > 0.5 ? toe : chance)).add(chance.scale(0.18 * HOW.lean)));
            Matrix3d turned = turn(axis, tipped(q, e, held) * breath);
            Vec3 middle = mul(pull, q.way.scale(MIDDLE + up)).scale(R).add(w);
            double round = 0.0;
            double k = 0.0;
            if (s > 0.0) {
                // the blast: straight out, tumbling, but past the lens, not into it
                Vec3 to = q.way;
                double at = to.dot(toLens);
                boolean lens = at > 0.90;
                if (lens) {
                    Vec3 off = to.subtract(toLens.scale(at));
                    to = toLens.scale(0.90).add((off.lengthSqr() < 1.0E-6 ? ring.n() : off.normalize()).scale(0.436)).normalize();
                }
                to = safe(to.add(way(i, 51).scale(0.12)));
                double thrown = (lens ? 5.2 : 3.0 + 1.4 * unit(i, 58)) * R * (1.0 - Math.exp(-s / 10.0));
                Vec3 spin = safe(q.way.cross(way(i, 53)).add(way(i, 55).scale(0.4)));
                turned = turn(spin, (0.035 + 0.06 * unit(i, 57)) * (14.0 * (1.0 - Math.exp(-s / 14.0)) + s * 0.45)).mul(turned);
                // from where it was to its place on the ring: round Earth, never through it; the throw dies away on the way
                round = (to.dot(ring.v()) >= 0.0 ? 1.0 : -1.0) * (0.18 + 0.82 * unit(i, 59)) * Math.PI;
                k = smooth(s / (70.0 + 130.0 * Math.abs(round) / Math.PI));
                double radius = lerp(ring.radius(), ring.radius() * (1.0 + (unit(i, 60) - 0.5) * 0.20), k);
                double over = (unit(i, 61) * 2.0 - 1.0) * ring.radius() * 0.03 * k;
                middle = ring.at(round * k, radius, over).add(middle.subtract(w).add(to.scale(thrown)).scale(1.0 - k));
            }
            Matrix3d whole = new Matrix3d(turned).mul(pull).scale(R);
            double apart = Math.max(0.0, s - 10.0 - 22.0 * unit(i, 62));
            for (int c : q.shards) {
                Vec3 mid = sh.shardWay[c].scale(MIDDLE);
                Matrix3d here = whole;
                Matrix3d facing = turned;
                Vec3 at = middle.add(mul(whole, mid.subtract(q.way.scale(MIDDLE))));
                if (apart > 0.0 && q.shards.length > 1) {
                    Matrix3d own = turn(way(c, 71), (0.03 + 0.08 * unit(c, 73)) * apart * (1.0 - Math.exp(-apart / 12.0)));
                    here = new Matrix3d(own).mul(whole);
                    facing = new Matrix3d(own).mul(turned);
                    double slip = (unit(c, 77) - 0.5) * 0.5;
                    Vec3 part = safe(safe(mul(turned, sh.shardWay[c].subtract(q.way))).add(way(c, 75).scale(0.12)));
                    // on the way round they grind each other smaller: slabs like these would look like houses on the finished ring
                    here.scale(lerp(1.0, 0.42, smooth(apart / 150.0)));
                    at = at.add(part.scale(R * 0.75 * (1.0 - Math.exp(-apart / 26.0)) * (1.0 - 0.7 * k)))
                        .add(ring.at((round + slip) * k, ring.radius(), 0.0)).subtract(ring.at(round * k, ring.radius(), 0.0));
                }
                at = clear(at, eye, least);
                store(out.whole, c, here);
                store(out.turn, c, facing);
                Vec3 origin = at.subtract(mul(here, mid));
                out.at[c * 3] = origin.x;
                out.at[c * 3 + 1] = origin.y;
                out.at[c * 3 + 2] = origin.z;
            }
        }
    }

    /** How near to the camera the debris may come at film tick {@code t}, in Earth radii (nothing is held off before the ride). */
    static double least(double t) {
        return 0.8 * step(RochePlan.UNRAVEL + 2.0, RochePlan.UNRAVEL + 34.0, t);
    }

    /** {@code at}, pushed away from the camera so that it stays at least {@code least} from it, without a jump. */
    static Vec3 clear(Vec3 at, Vec3 eye, double least) {
        if (least <= 0.0) {
            return at;
        }
        Vec3 d = at.subtract(eye);
        double l = Math.max(1.0E-6, d.length());
        return eye.add(d.scale(Math.sqrt(l * l + least * least) / l));
    }

    /**
     * The plates where {@link #place} put them, as triangles for roche_space's mode 1; those facing away from {@code eye} are left
     * out. {@code broken}: after the blast, when the walls between two pieces of one plate can show.
     */
    static void plates(BufferBuilder b, Vec3 eye, boolean broken) {
        Shape sh = shape();
        double[] whole = placed.whole;
        double[] turn = placed.turn;
        double[] origin = placed.at;
        double[] p = new double[9];
        int heat = (int) Math.round(placed.heat * 255.0);
        for (int f = 0; f < sh.faces; f++) {
            if (!broken && sh.inner[f]) {
                continue;
            }
            int kind = sh.kind[f];
            int c = sh.shard[f];
            int m = c * 9;
            for (int j = 0; j < 3; j++) {
                int v = sh.corner[f * 3 + j] * 3;
                double r = sh.low[f * 3 + j] ? LOW : 1.0;
                double x = sh.points[v] * r;
                double y = sh.points[v + 1] * r;
                double z = sh.points[v + 2] * r;
                for (int a = 0; a < 3; a++) {
                    p[j * 3 + a] = whole[m + a * 3] * x + whole[m + a * 3 + 1] * y + whole[m + a * 3 + 2] * z + origin[c * 3 + a];
                }
            }
            double ax = p[3] - p[0];
            double ay = p[4] - p[1];
            double az = p[5] - p[2];
            double bx = p[6] - p[0];
            double by = p[7] - p[1];
            double bz = p[8] - p[2];
            double nx = ay * bz - az * by;
            double ny = az * bx - ax * bz;
            double nz = ax * by - ay * bx;
            if (nx * (eye.x - p[0]) + ny * (eye.y - p[1]) + nz * (eye.z - p[2]) <= 0.0) {
                continue;
            }
            double length = Math.max(1.0E-12, Math.sqrt(nx * nx + ny * ny + nz * nz));
            nx /= length;
            ny /= length;
            nz /= length;
            boolean north = sh.north[f];
            for (int j = 0; j < 3; j++) {
                int v = sh.corner[f * 3 + j] * 3;
                double x = sh.points[v];
                double y = sh.points[v + 1];
                double z = sh.points[v + 2];
                if (kind == SKIN) {
                    // the skin is round, not faceted
                    nx = turn[m] * x + turn[m + 1] * y + turn[m + 2] * z;
                    ny = turn[m + 3] * x + turn[m + 4] * y + turn[m + 5] * z;
                    nz = turn[m + 6] * x + turn[m + 7] * y + turn[m + 8] * z;
                }
                // where on the world it was, flattened from the pole on the far side: two numbers that hardly bend the picture
                double flat = 1.0 + (north ? y : -y);
                b.addVertex((float) p[j * 3], (float) p[j * 3 + 1], (float) p[j * 3 + 2])
                    .setUv((float) (x / flat), (float) (z / flat))
                    .setColor((kind * 2 + (north ? 1 : 0)) * 32, sh.low[f * 3 + j] ? 255 : 0, heat, c * 53 & 0xFF)
                    .setNormal((float) nx, (float) ny, (float) nz);
            }
        }
    }

    /**
     * The light standing out of the cracks between two plates until the blast: a thin sheet along each, as high as it has opened
     * (roche_space's mode 3, added).
     */
    static void sheets(BufferBuilder b, RochePlan plan, double t, Vec3 eye) {
        double gain = 1.7 * HOW.core * (t > RochePlan.UNRAVEL ? 1.0 - (t - RochePlan.UNRAVEL) / 4.0 : 1.0 - 0.5 * step(BREATH, BREATH + 8.0, t));
        if (gain <= 0.0) {
            return;
        }
        Shape sh = shape();
        double held = Math.min(t, RochePlan.UNRAVEL);
        Vec3 w = RocheCosmos.body(plan, held);
        Matrix3d pull = pulled(w.scale(-1.0).normalize(), plan.stretch(held));
        for (int i = 0; i < sh.seams.length; i += 4) {
            double open = Math.max(placed.open[sh.seams[i + 2]], placed.open[sh.seams[i + 3]]);
            double on = gain * step(0.0, 0.05, open);
            if (on < 0.02) {
                continue;
            }
            Vec3 p = sh.point(sh.seams[i]);
            Vec3 q = sh.point(sh.seams[i + 1]);
            double top = 0.84 + 0.46 * (0.35 + open * 4.0);
            Vec3 p0 = mul(pull, p.scale(0.84)).scale(R).add(w);
            Vec3 q0 = mul(pull, q.scale(0.84)).scale(R).add(w);
            Vec3 p1 = mul(pull, p.scale(top)).scale(R).add(w);
            Vec3 q1 = mul(pull, q.scale(top)).scale(R).add(w);
            float a = sheen(on, p1, w, eye);
            float c = sheen(on, q1, w, eye);
            float along = (float) (p.x * 1.7 + p.y * 2.3 + p.z);
            float next = (float) (q.x * 1.7 + q.y * 2.3 + q.z);
            int seed = i * 37 & 0xFF;
            sheet(b, p0, along, 0.0F, seed, a);
            sheet(b, q0, next, 0.0F, seed, c);
            sheet(b, q1, next, 1.0F, seed, c);
            sheet(b, p1, along, 1.0F, seed, a);
        }
    }

    /** Light seen along its sheet is brighter than seen through it (half of it: the shader doubles it again). */
    private static float sheen(double on, Vec3 at, Vec3 middle, Vec3 eye) {
        double facing = Math.abs(at.subtract(middle).normalize().dot(eye.subtract(at).normalize()));
        return (float) clamp(on * (0.35 + 0.65 * (1.0 - facing)) * 0.5);
    }

    private static void sheet(BufferBuilder b, Vec3 at, float u, float v, int seed, float alpha) {
        b.addVertex((float) at.x, (float) at.y, (float) at.z).setUv(u, v).setColor(seed, 255, 255, Math.round(alpha * 255.0F)).setNormal(0.0F, 1.0F, 0.0F);
    }

    // ---- What stays: the shell cut into plates, once. ---------------------------------------------------------------

    private static final class Plate {
        final int number;
        final List<Integer> cells = new ArrayList<>();
        double area;
        double want;
        Vec3 way;
        int[] shards;

        Plate(int number) {
            this.number = number;
        }
    }

    /** One cell of the crack net on the unit sphere: its corners in order, and the cell across the edge that starts at each (-1: none). */
    private static final class Cell {
        final int[] corners;
        final int[] across;
        final Vec3 way;
        final double area;
        int plate = -1;
        int shard = -1;

        Cell(int[] corners, int[] across, Vec3 way, double area) {
            this.corners = corners;
            this.across = across;
            this.way = way;
            this.area = area;
        }
    }

    private static final class Shape {
        Plate[] plates;
        /** The pieces the plates break into later, and the way each lies from the world's middle. */
        int shards;
        Vec3[] shardWay;
        /** Points on the unit sphere, three numbers each. */
        double[] points;
        /** The faces: their three corners each, and which of those lie on the underside; what they are; whose they are. */
        int faces;
        int[] corner;
        boolean[] low;
        int[] kind;
        int[] shard;
        /** The pole each is nearest to, and whether it only shows once its plate has broken. */
        boolean[] north;
        boolean[] inner;
        /** The cracks between two plates, four numbers each: two corners, then the two plates. */
        int[] seams;

        Vec3 point(int i) {
            return new Vec3(this.points[i * 3], this.points[i * 3 + 1], this.points[i * 3 + 2]);
        }
    }

    /** Everything that never changes, worked out once, by whichever thread asks first (the others wait for it). */
    private static final class Kept {
        static final Shape SHAPE = cut();
    }

    private static Shape shape() {
        return Kept.SHAPE;
    }

    /** Works the shapes out now: asked for off the game's thread as the game loads, so that no frame of a film waits for it. */
    static void prepare() {
        shape();
    }

    /** One cell's point in the crack net, and every other one that can have an edge with it. */
    private static final class Seed {
        final int number;
        final Vec3 at;
        final List<Seed> near = new ArrayList<>();
        /** The edges its outline is made of on the sphere, by the corner each starts at. */
        final Map<Integer, Edge> edges = new TreeMap<>();

        Seed(int number, Vec3 at) {
            this.number = number;
            this.at = at;
        }

        /** Whether no other point is nearer to {@code p} than this one and those as near as it. */
        boolean owns(Vec3 p) {
            double mine = this.at.distanceToSqr(p) - 1.0E-9;
            for (Seed other : this.near) {
                if (other.at.distanceToSqr(p) < mine) {
                    return false;
                }
            }
            return true;
        }
    }

    /** One edge as one of its two cells goes along it: its points from corner to corner (without the last), where it ends, the cell across. */
    private record Edge(int[] points, int end, Seed across) {
    }

    /** A corner where three cells meet: its number, and where it lies on a circle ({@link #edges}). */
    private record Corner(int point, double angle) {
    }

    /**
     * Cuts the unit sphere into the cells of the crack net. Where three cells meet follows from their three points alone; the edge
     * between two of them is a circle on the sphere (seldom a great one: some cracks bend), from corner to corner.
     */
    private static Shape cut() {
        List<Seed> seeds = new ArrayList<>();
        int reach = (int) SCALE + 3;
        for (int x = -reach + 2; x <= reach + 2; x++) {
            for (int y = -reach; y <= reach; y++) {
                for (int z = -reach; z <= reach; z++) {
                    Vec3 at = new Vec3((x + hash(x, y, z) - 2.0) / SCALE, (y + hash(x + 17, y, z)) / SCALE, (z + hash(x, y + 31, z)) / SCALE);
                    // (no spot on the sphere is further than this from the nearest point)
                    if (Math.abs(at.length() - 1.0) < 0.30) {
                        seeds.add(new Seed(seeds.size(), at));
                    }
                }
            }
        }
        for (Seed a : seeds) {
            for (Seed b : seeds) {
                if (a != b && a.at.distanceToSqr(b.at) < 0.60 * 0.60) {
                    a.near.add(b);
                }
            }
            a.near.sort(Comparator.comparingDouble(o -> o.at.distanceToSqr(a.at)));
        }
        List<Vec3> points = new ArrayList<>();
        Map<Long, List<Integer>> shared = new TreeMap<>();
        for (Seed a : seeds) {
            for (Seed b : a.near) {
                if (b.number < a.number) {
                    continue;
                }
                for (Seed c : a.near) {
                    if (c.number < b.number || c == b || c.at.distanceToSqr(b.at) > 0.60 * 0.60) {
                        continue;
                    }
                    for (Vec3 p : meet(a.at, b.at, c.at)) {
                        if (a.owns(p)) {
                            points.add(p);
                            for (Seed[] two : new Seed[][] {{a, b}, {a, c}, {b, c}}) {
                                shared.computeIfAbsent((long) two[0].number << 32 | two[1].number, k -> new ArrayList<>()).add(points.size() - 1);
                            }
                        }
                    }
                }
            }
        }
        shared.forEach((two, corners) -> edges(seeds.get((int) (two >> 32)), seeds.get(two.intValue()), corners, points));

        List<Cell> cells = new ArrayList<>();
        Map<Seed, Integer> number = new HashMap<>();
        for (Seed seed : seeds) {
            // (a cell that shows in two places is two; each of its neighbours takes it for the first of them)
            while (!seed.edges.isEmpty()) {
                number.putIfAbsent(seed, cells.size());
                cells.add(cell(seed, points));
            }
        }
        Cell[] all = cells.toArray(new Cell[0]);
        for (Cell c : all) {
            for (int k = 0; k < c.across.length; k++) {
                c.across[k] = number.getOrDefault(seeds.get(c.across[k]), -1);
            }
        }
        Shape out = new Shape();
        out.plates = plates(all);
        shards(out, all);
        mesh(out, all, points);
        return out;
    }

    /** The two points on the unit sphere as far from {@code a} as from {@code b} and {@code c} (none: they do not reach it). */
    private static List<Vec3> meet(Vec3 a, Vec3 b, Vec3 c) {
        Vec3 n = b.subtract(a);
        Vec3 m = c.subtract(a);
        Vec3 along = n.cross(m);
        double l = along.lengthSqr();
        if (l < 1.0E-12) {
            return List.of();
        }
        double p = (b.lengthSqr() - a.lengthSqr()) * 0.5;
        double q = (c.lengthSqr() - a.lengthSqr()) * 0.5;
        Vec3 foot = m.cross(along).scale(p).add(along.cross(n).scale(q)).scale(1.0 / l);
        double left = 1.0 - foot.lengthSqr();
        if (left <= 0.0) {
            return List.of();
        }
        Vec3 step = along.scale(Math.sqrt(left / l));
        return List.of(foot.add(step), foot.subtract(step));
    }

    /**
     * The edges between two cells, given the corners both have: on the circle half way between them, the parts from one corner to the
     * next that belong to no third cell. Each gets points in between, so that it looks curved, and is handed to both.
     */
    private static void edges(Seed a, Seed b, List<Integer> corners, List<Vec3> points) {
        Vec3 n = b.at.subtract(a.at).normalize();
        Vec3 middle = n.scale((b.at.lengthSqr() - a.at.lengthSqr()) * 0.5 / b.at.distanceTo(a.at));
        double radius = Math.sqrt(Math.max(0.0, 1.0 - middle.lengthSqr()));
        Vec3 x = safe(points.get(corners.get(0)).subtract(middle));
        Vec3 y = n.cross(x);
        List<Corner> round = new ArrayList<>();
        for (int c : corners) {
            Vec3 d = points.get(c).subtract(middle);
            round.add(new Corner(c, Math.atan2(d.dot(y), d.dot(x))));
        }
        round.sort(Comparator.comparingDouble(Corner::angle));
        for (int i = 0; i < round.size(); i++) {
            Corner from = round.get(i);
            Corner to = round.get((i + 1) % round.size());
            double turn = to.angle - from.angle + (i + 1 == round.size() ? Math.PI * 2.0 : 0.0);
            double half = from.angle + turn * 0.5;
            if (from == to || !a.owns(middle.add(x.scale(Math.cos(half) * radius)).add(y.scale(Math.sin(half) * radius)))) {
                continue;
            }
            int parts = Math.max(1, (int) Math.ceil(Math.max(turn * radius / 0.20, turn / 0.9)));
            int[] there = new int[parts];
            int[] back = new int[parts];
            there[0] = from.point;
            back[0] = to.point;
            for (int k = 1; k < parts; k++) {
                double at = from.angle + turn * k / parts;
                there[k] = points.size();
                back[parts - k] = points.size();
                points.add(middle.add(x.scale(Math.cos(at) * radius)).add(y.scale(Math.sin(at) * radius)));
            }
            // seen from outside, a cell goes round against the clock: b, which n points to, along the circle as it turns, a the other way
            b.edges.put(from.point, new Edge(there, to.point, a));
            a.edges.put(to.point, new Edge(back, from.point, b));
        }
    }

    /** One round of a seed's outline, taken off its edges: a cell. (Until all are known, {@code across} holds seeds' numbers.) */
    private static Cell cell(Seed seed, List<Vec3> points) {
        List<Integer> corners = new ArrayList<>();
        List<Integer> across = new ArrayList<>();
        int next = seed.edges.keySet().iterator().next();
        for (Edge edge = seed.edges.remove(next); edge != null; edge = seed.edges.remove(edge.end)) {
            for (int p : edge.points) {
                corners.add(p);
                across.add(edge.across.number);
            }
        }
        Vec3 sum = Vec3.ZERO;
        for (int c : corners) {
            sum = sum.add(points.get(c));
        }
        Vec3 middle = sum.normalize();
        double area = 0.0;
        Vec3 weight = Vec3.ZERO;
        for (int k = 0; k < corners.size(); k++) {
            Vec3 a = points.get(corners.get(k));
            Vec3 b = points.get(corners.get((k + 1) % corners.size()));
            double part = a.subtract(middle).cross(b.subtract(middle)).dot(middle) * 0.5;
            area += part;
            weight = weight.add(a.add(b).add(middle).scale(part / 3.0));
        }
        return new Cell(corners.stream().mapToInt(Integer::intValue).toArray(), across.stream().mapToInt(Integer::intValue).toArray(),
            area < 1.0E-6 ? middle : weight.normalize(), Math.max(0.0, area));
    }

    /**
     * The cells joined into plates: first cells spread out over the world, then, time after time, the plate furthest behind the size
     * it should have takes the free cell it shares the most edge with.
     */
    private static Plate[] plates(Cell[] cells) {
        Plate[] plates = new Plate[PLATES];
        double[] away = new double[cells.length];
        Arrays.fill(away, 9.0);
        int next = 0;
        for (int k = 0; k < PLATES; k++) {
            Plate q = new Plate(k);
            q.want = 0.55 + 0.9 * unit(k, 5);
            plates[k] = q;
            Vec3 first = cells[next].way;
            take(q, cells, next);
            double best = -1.0;
            for (int i = 0; i < cells.length; i++) {
                away[i] = Math.min(away[i], cells[i].way.distanceTo(first));
                double far = away[i] * Math.sqrt(cells[i].area);
                if (cells[i].plate < 0 && far > best) {
                    best = far;
                    next = i;
                }
            }
        }
        boolean[] full = new boolean[PLATES];
        while (true) {
            Plate q = null;
            for (Plate p : plates) {
                if (!full[p.number] && (q == null || p.area / p.want < q.area / q.want)) {
                    q = p;
                }
            }
            if (q == null) {
                break;
            }
            int cell = neighbour(q.cells, cells, -1);
            if (cell < 0) {
                full[q.number] = true;
            } else {
                take(q, cells, cell);
            }
        }
        // a splinter none of its neighbours knows of goes with one of them
        for (int i = 0; i < cells.length; i++) {
            if (cells[i].plate < 0) {
                int with = 0;
                for (int o : cells[i].across) {
                    with = o >= 0 && cells[o].plate >= 0 ? cells[o].plate : with;
                }
                take(plates[with], cells, i);
            }
        }
        for (Plate q : plates) {
            q.way = middle(q.cells, cells);
        }
        return plates;
    }

    private static void take(Plate q, Cell[] cells, int cell) {
        cells[cell].plate = q.number;
        q.cells.add(cell);
        q.area += cells[cell].area;
    }

    private static Vec3 middle(List<Integer> group, Cell[] cells) {
        Vec3 sum = Vec3.ZERO;
        for (int c : group) {
            sum = sum.add(cells[c].way.scale(cells[c].area));
        }
        return sum.normalize();
    }

    /**
     * The free cell that shares the most edges with {@code group} (of those, the biggest), or -1. Free: of any plate, or, with a
     * {@code plate} of 0 or more, one of that plate's that is in no piece yet.
     */
    private static int neighbour(List<Integer> group, Cell[] cells, int plate) {
        Map<Integer, Double> shared = new TreeMap<>();
        for (int c : group) {
            for (int o : cells[c].across) {
                if (o >= 0 && cells[o].plate == plate && (plate < 0 || cells[o].shard < 0)) {
                    shared.merge(o, 1.0 + cells[o].area, Double::sum);
                }
            }
        }
        int best = -1;
        double most = 0.0;
        for (Map.Entry<Integer, Double> e : shared.entrySet()) {
            if (e.getValue() > most) {
                most = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }

    /** Each plate's cells joined into the pieces it breaks into later. */
    private static void shards(Shape out, Cell[] cells) {
        List<Vec3> ways = new ArrayList<>();
        for (Plate q : out.plates) {
            int parts = Math.max(1, (int) Math.round(q.cells.size() / SHARD_CELLS));
            int most = (int) Math.ceil(q.cells.size() / (double) parts);
            List<Integer> mine = new ArrayList<>();
            for (int first : q.cells) {
                if (cells[first].shard >= 0) {
                    continue;
                }
                List<Integer> group = new ArrayList<>();
                for (int next = first; next >= 0 && group.size() < most; next = neighbour(group, cells, q.number)) {
                    cells[next].shard = ways.size();
                    group.add(next);
                }
                mine.add(ways.size());
                ways.add(middle(group, cells));
            }
            q.shards = mine.stream().mapToInt(Integer::intValue).toArray();
        }
        out.shards = ways.size();
        out.shardWay = ways.toArray(new Vec3[0]);
    }

    /** The faces: each cell's skin and underside, and a wall along every crack where two pieces part. All look outward. */
    private static void mesh(Shape out, Cell[] cells, List<Vec3> points) {
        List<int[]> faces = new ArrayList<>();
        List<Integer> seams = new ArrayList<>();
        for (int i = 0; i < cells.length; i++) {
            Cell c = cells[i];
            int n = c.corners.length;
            // {what, whose, only once broken, three corners, which of them are low (1, 2, 4)}
            List<int[]> flat = triangles(c, points);
            for (int[] t : flat) {
                faces.add(new int[] {UNDER, c.shard, 0, t[0], t[2], t[1], 7});
            }
            for (int[] t : round(c, points, flat)) {
                faces.add(new int[] {SKIN, c.shard, 0, t[0], t[1], t[2], 0});
            }
            for (int k = 0; k < n; k++) {
                int a = c.corners[k];
                int b = c.corners[(k + 1) % n];
                int o = c.across[k];
                if (o >= 0 && cells[o].shard == c.shard) {
                    continue;
                }
                boolean inner = o >= 0 && cells[o].plate == c.plate;
                faces.add(new int[] {SIDE, c.shard, inner ? 1 : 0, a, a, b, 2 | 4});
                faces.add(new int[] {SIDE, c.shard, inner ? 1 : 0, a, b, b, 2});
                if (o > i && !inner) {
                    seams.addAll(List.of(a, b, c.plate, cells[o].plate));
                }
            }
        }
        out.points = points.stream().flatMapToDouble(p -> Arrays.stream(new double[] {p.x, p.y, p.z})).toArray();
        out.seams = seams.stream().mapToInt(Integer::intValue).toArray();
        out.faces = faces.size();
        out.kind = new int[out.faces];
        out.shard = new int[out.faces];
        out.inner = new boolean[out.faces];
        out.north = new boolean[out.faces];
        out.corner = new int[out.faces * 3];
        out.low = new boolean[out.faces * 3];
        for (int i = 0; i < out.faces; i++) {
            int[] f = faces.get(i);
            out.kind[i] = f[0];
            out.shard[i] = f[1];
            out.inner[i] = f[2] == 1;
            double y = 0.0;
            for (int j = 0; j < 3; j++) {
                out.corner[i * 3 + j] = f[3 + j];
                out.low[i * 3 + j] = (f[6] >> j & 1) == 1;
                y += points.get(f[3 + j]).y;
            }
            out.north[i] = y >= 0.0;
        }
    }

    /** The skin's triangles: from the cell's middle to each of its edges, so that it bulges as the world does ({@code flat}, where that cannot be). */
    private static List<int[]> round(Cell c, List<Vec3> points, List<int[]> flat) {
        int n = c.corners.length;
        List<int[]> out = new ArrayList<>();
        int middle = points.size();
        points.add(c.way);
        for (int k = 0; k < n; k++) {
            int a = c.corners[k];
            int b = c.corners[(k + 1) % n];
            if (turn(points.get(middle), points.get(a), points.get(b)) <= 0.0) {
                return flat;
            }
            out.add(new int[] {middle, a, b});
        }
        return out;
    }

    /** A cell's outline cut into triangles, ear by ear (it may be hollow on one side: some of its edges bend inward). */
    private static List<int[]> triangles(Cell c, List<Vec3> points) {
        List<Integer> left = new ArrayList<>();
        for (int corner : c.corners) {
            left.add(corner);
        }
        List<int[]> out = new ArrayList<>();
        if (left.size() < 3) {
            return out;
        }
        while (left.size() > 3) {
            int best = -1;
            double round = -9.0;
            for (int i = 0; i < left.size(); i++) {
                int a = left.get((i + left.size() - 1) % left.size());
                int b = left.get(i);
                int d = left.get((i + 1) % left.size());
                Vec3 p = points.get(a);
                Vec3 q = points.get(b);
                Vec3 r = points.get(d);
                double area = turn(p, q, r);
                boolean ear = area > 0.0;
                for (int o : left) {
                    if (ear && o != a && o != b && o != d) {
                        Vec3 v = points.get(o);
                        ear = !(turn(p, q, v) >= 0.0 && turn(q, r, v) >= 0.0 && turn(r, p, v) >= 0.0);
                    }
                }
                // of the ears the roundest first, so that no long splinters are left
                double shape = area / Math.max(1.0E-9, p.distanceToSqr(r) + p.distanceToSqr(q) + q.distanceToSqr(r)) - (ear ? 0.0 : 5.0);
                if (shape > round) {
                    round = shape;
                    best = i;
                }
            }
            out.add(new int[] {left.get((best + left.size() - 1) % left.size()), left.get(best), left.get((best + 1) % left.size())});
            left.remove(best);
        }
        out.add(new int[] {left.get(0), left.get(1), left.get(2)});
        return out;
    }

    /** Whether three points on the sphere go round against the clock, seen from outside (over 0), and how much. */
    private static double turn(Vec3 a, Vec3 b, Vec3 c) {
        return b.subtract(a).cross(c.subtract(a)).dot(a.add(b).add(c));
    }

    // ---- Small maths. -----------------------------------------------------------------------------------------------

    /** hash3 of art/make_roche_textures.js, number for number. */
    private static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 2147483647;
        h = (h ^ h >>> 13) * 1274126177;
        return Integer.toUnsignedLong(h ^ h >>> 16) / 4294967296.0;
    }

    /** A steady random number in [0, 1) for a plate or a piece of one: the same in every cast. */
    private static double unit(int number, int salt) {
        int h = number * 374761393 + salt * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        h = (h ^ h >>> 16) * 0x5BD1E995;
        return Integer.toUnsignedLong(h ^ h >>> 15) / 4294967296.0;
    }

    /** A steady random way, length 1. */
    private static Vec3 way(int number, int salt) {
        double y = unit(number, salt) * 2.0 - 1.0;
        double a = unit(number, salt + 1) * Math.PI * 2.0;
        double r = Math.sqrt(Math.max(0.0, 1.0 - y * y));
        return new Vec3(r * Math.cos(a), y, r * Math.sin(a));
    }

    private static Matrix3d turn(Vec3 axis, double angle) {
        return new Matrix3d().rotation(angle, axis.x, axis.y, axis.z);
    }

    /** Pulled {@code times} as long along {@code axis}. */
    private static Matrix3d pulled(Vec3 axis, double times) {
        double k = times - 1.0;
        return new Matrix3d(new Vector3d(1.0 + k * axis.x * axis.x, k * axis.x * axis.y, k * axis.x * axis.z),
            new Vector3d(k * axis.x * axis.y, 1.0 + k * axis.y * axis.y, k * axis.y * axis.z),
            new Vector3d(k * axis.x * axis.z, k * axis.y * axis.z, 1.0 + k * axis.z * axis.z));
    }

    private static Vec3 mul(Matrix3d m, Vec3 v) {
        return new Vec3(m.m00 * v.x + m.m10 * v.y + m.m20 * v.z, m.m01 * v.x + m.m11 * v.y + m.m21 * v.z, m.m02 * v.x + m.m12 * v.y + m.m22 * v.z);
    }

    /** A matrix into {@code out}, row by row. */
    private static void store(double[] out, int at, Matrix3d m) {
        int i = at * 9;
        out[i] = m.m00;
        out[i + 1] = m.m10;
        out[i + 2] = m.m20;
        out[i + 3] = m.m01;
        out[i + 4] = m.m11;
        out[i + 5] = m.m21;
        out[i + 6] = m.m02;
        out[i + 7] = m.m12;
        out[i + 8] = m.m22;
    }

    private static Vec3 safe(Vec3 v) {
        return v.lengthSqr() < 1.0E-12 ? new Vec3(0.0, 1.0, 0.0) : v.normalize();
    }

    /** 0 up to {@code from}, 1 from {@code to} on, smooth between. */
    private static double step(double from, double to, double x) {
        return smooth((x - from) / (to - from));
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
