package dev.ss05.halley;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche's timeline (ticks at speed 1, 20 a second) and shapes, shared by the server (what happens to the land)
 * and every client (what is seen and heard), so both follow the same strike. The ticks are the approved previz's
 * (`..\previz\previz-2.0.0\NOTES.md`, "Key ticks" and "The world version by tick"); change one here and everything
 * moves with it. See docs/2.0.0-PLAN.md.
 *
 * <p>Like the previz, every effect is a function of the clock alone (nothing builds up frame by frame), and the ice
 * world, its pieces and the ring live in Earth's orbit, measured in Earth radii, hung in the land's sky the previz's
 * way: Earth's centre {@link #EARTH_RADIUS} blocks under the land, so what anyone on the land sees is what the film
 * shows from orbit, at the right size and in the right place.
 */
public final class RochePlan {
    /** The remote's button. */
    public static final int PRESS = 7;
    /** The ice world shows as a pale point in the sky and grows from here. */
    public static final int VISIBLE = 20;
    /** The music comes in (stage 2) and a very low hum starts on the land. */
    public static final int HUM = 140;
    /** Its cracks light from inside. */
    public static final int CRACKS = 360;
    /** It is pulled long toward Earth: 1.0 to {@link #MAX_STRETCH} times its width. */
    public static final int STRETCH_FROM = 390;
    public static final int STRETCH_TO = 570;
    /** Its centre crosses Earth's Roche limit. */
    public static final int LIMIT = 420;
    /** Jets of vapour stand off its near side. */
    public static final int GEYSERS = 432;
    /** Pieces let go, the first plates first, the last at {@link #PIECES_TO}. */
    public static final int PIECES_FROM = 440;
    public static final int PIECES_TO = 730;
    /** It unravels: nothing of the world is left whole by {@link #GONE}. */
    public static final int UNRAVEL = 570;
    public static final int GONE = 700;
    /** The stream closes into a ring across the whole sky. */
    public static final int RING_FROM = 710;
    public static final int RING_CLOSED = 830;
    /**
     * The first small fireball lands, the farthest first, slowly at first, then faster and faster to the hush (2.0.0,
     * 2026-12-01: was 906, a rain of under three seconds; now it starts under the ring, before the rain shot).
     */
    public static final int FIRST_FALL = 852;
    /** Sound and music stop: a breath in. */
    public static final int HUSH = 968;
    /** The main piece lands: the main crater. */
    public static final int IMPACT = 980;
    /** Frost and snow spread from the mark in three jolts, out to a half, three quarters and all of the frost radius. */
    public static final int[] FROST = {1000, 1032, 1068};
    /** The film ends (stage 2). */
    public static final int FILM_END = 1100;
    /**
     * The film's shots (the previz's 11, 55 s): the uplink; the whip turn and pull up off the shoulder
     * ({@link #FILM_ASCENT}); the cut to Earth from orbit ({@link #FILM_ORBIT}, under a white punch); low over the ice
     * world ({@link #FILM_SURFACE}); wide beside Earth ({@link #FILM_WIDE}); the Roche limit ({@link #FILM_LINE});
     * pulled long ({@link #FILM_STRETCH}); unravelling ({@link #UNRAVEL}); the ring ({@link #FILM_RING}); back on the
     * land, the ring across the sky ({@link #FILM_LAND}); the debris rain ({@link #FILM_RAIN}); afterwards
     * ({@link #FILM_AFTER}) to {@link #FILM_END}. From FILM_ORBIT to FILM_LAND the screen is client/roche/RocheCosmos's.
     */
    public static final int FILM_ASCENT = 60;
    public static final int FILM_ORBIT = 89;
    public static final int FILM_SURFACE = 130;
    public static final int FILM_WIDE = 220;
    public static final int FILM_LINE = 320;
    public static final int FILM_STRETCH = 420;
    public static final int FILM_RING = 700;
    public static final int FILM_LAND = 810;
    public static final int FILM_RAIN = 900;
    public static final int FILM_AFTER = 1020;
    /** The title card (SA-03A ROCHE) and the scene card (A NEW RING), in film ticks. */
    public static final int TITLE_IN = 232;
    public static final int TITLE_OUT = 316;
    public static final int RING_CARD_IN = 724;
    public static final int RING_CARD_OUT = 804;
    /** The Roche limit for this ice world, in Earth radii (2.44 x the cube root of the density ratio: 4.3). */
    public static final double LIMIT_RADII = 4.3;

    /** The effects end (the steam thins out); the ring stays for days (stage 2). */
    public static final int DURATION = 1400;
    /**
     * From here on the ring is no longer the strike's own but one of those that stay in the sky (client/roche/RocheRings).
     * Just before the effects end, so that no frame is without it.
     */
    public static final int RING_KEPT = DURATION - 2;
    /** How long a fireball is seen coming down before it lands. */
    public static final int FALL_TICKS = 44;

    /** Blocks to one Earth radius in the land's sky (the previz's scale). */
    public static final double EARTH_RADIUS = 6000.0;
    /** The ice world's radius, in Earth radii (2.0.0 after his tests: 1.5, then 1.0, then 0.72, now half of Earth's). */
    // 2026-12-10 (Fable, Adam 12-04 "a bit smaller ... a bigger explosion"; his click on 12-10: "0.50"): 0.72 -> 0.50.
    // Still the ONE number for its size: the sky (angularRadius), the film (client/roche/RocheCosmos) and the film's
    // card (client/roche/RocheHud, "HALF EARTH'S WIDTH, 1/24 OF ITS MASS") all work from it. Only the client reads it.
    // The menu texts in lang/en_us.json ("half as wide as Earth (with about 1/24 of its mass)") are plain words: if
    // this number changes again, change them too.
    public static final double BODY_RADIUS = 0.50;
    /**
     * 2026-12-10 (Fable, Adam 12-04 "a bigger explosion when roche gets stretched and torn apart both 3rd person and
     * cutscene"; his click on 12-10: "2x"): how big the break-up explosion is drawn, in the land's sky
     * (client/roche/RocheSky) and in the film's space shots (client/roche/RocheCosmos) alike. 1 = exactly the look
     * before today; 2 = about twice as big (flash, shock ring) and brighter, with sparks, a longer fade and pieces
     * thrown further. Only a look: no world tick reads it, and nothing the strike does to the land.
     */
    public static final float BURST_SCALE = 2.0F;
    /**
     * The radius Roche had when the explosion's look was tuned (before 2026-12-10). The explosion is sized in Roche's
     * own radii, so a smaller Roche alone would make it smaller in the sky; {@link #burstSkyGain} uses this to undo that.
     */
    public static final double BURST_TUNED_RADIUS = 0.72;
    /** Where it is first seen, and where it hovers while it unravels (inside the Roche limit, 4.3 Earth radii for it). */
    private static final double FAR = 400.0;
    private static final double HOLD = 4.1;
    /** How far round from overhead it comes in (at Earth's centre): low at first, climbing as it nears. */
    private static final double POLAR_FROM = Math.toRadians(58.0);
    private static final double POLAR_TO = Math.toRadians(28.0);
    public static final double MAX_STRETCH = 1.25;
    /** The ring's band, in degrees across. */
    public static final double RING_WIDTH = 9.0;

    public final Vec3 target;
    public final long seed;
    public final RocheParams params;
    private final List<Impact> impacts;
    /** Which way round the sky it comes from (radians, the game's east = 0, south = +90). */
    private final double azimuth;
    /** The main crater's edge wanders in and out round the circle (its rough edge). */
    private final float wobbleA;
    private final float wobbleB;

    /**
     * One fireball's landing: where (x, z, the ground's height), its crater's radius, depth and raised rim, when it
     * lands, whether it is the main piece, and whether it comes down in water (2026-12-01, his pick "water hits": no
     * crater, a blast of steam and waves running out; its height is the water's surface).
     */
    public record Impact(double x, double y, double z, double radius, double depth, double rim, int tick, boolean main, int index,
                         boolean water) {
        public Vec3 at() {
            return new Vec3(this.x, this.y, this.z);
        }
    }

    public RochePlan(Vec3 target, long seed, RocheParams params) {
        this.target = target;
        this.seed = seed;
        this.params = params;
        this.azimuth = (seed >>> 20 & 0xFFFF) / 65535.0 * Math.PI * 2.0;
        this.wobbleA = (float) ((seed & 0xFFFF) / 65535.0 * Math.PI * 2.0);
        this.wobbleB = (float) ((seed >>> 40 & 0xFFFF) / 65535.0 * Math.PI * 2.0);
        List<Impact> list = new ArrayList<>();
        int n = params.smallCount();
        // the small ones land from the farthest to the nearest, then the main piece
        List<int[]> small = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int[] c = params.craters();
            small.add(new int[] {c[i * 4], c[i * 4 + 1], c[i * 4 + 2], c[i * 4 + 3]});
        }
        small.sort((a, b) -> Double.compare(Math.hypot(b[0], b[2]), Math.hypot(a[0], a[2])));
        // a small bowl's depth and rim from its size at power 1, times the square root of the power, as the main one's
        // (Codex C24: at 0.1x they were too shallow to dig a block, at 10x three times too deep)
        double root = Math.sqrt(Math.max(0.01, params.power()));
        for (int i = 0; i < small.size(); i++) {
            int[] c = small.get(i);
            // a piece coming down in water has its radius stored negative
            boolean water = c[3] < 0;
            double r = Math.abs(c[3]) / 10.0;
            list.add(new Impact(target.x + c[0], c[1], target.z + c[2], r, water ? 0.0 : 0.36 * r / root, water ? 0.0 : 0.12 * r / root,
                fallTick(i, small.size()), false, i, water));
        }
        double main = params.mainRadius();
        list.add(new Impact(target.x, target.y, target.z, main, params.mainDepth(), 5.0 * Math.sqrt(params.power()), IMPACT, true, n, false));
        this.impacts = List.copyOf(list);
    }

    /**
     * When the {@code i}th of {@code n} smaller pieces lands: all of them between FIRST_FALL and the hush, a few at
     * first and then a barrage (the gaps shrink as it goes on).
     */
    static int fallTick(int i, int n) {
        return FIRST_FALL + (n <= 1 ? 0 : (int) Math.round(Math.pow(i / (n - 1.0), 0.72) * (HUSH - 6.0 - FIRST_FALL)));
    }

    /** A heavy piece: one of the biggest smaller ones, landing with a boom, impact frames and a harder jolt. */
    public boolean heavy(Impact c) {
        return !c.main() && c.radius() >= 25.0 * this.params.power();
    }

    /** A middling piece: impact frames too when it lands near the camera. */
    public boolean middling(Impact c) {
        return !c.main() && c.radius() >= 16.0 * this.params.power();
    }

    /** Every landing, in the order they land (the main piece last). */
    public List<Impact> impacts() {
        return this.impacts;
    }

    public Impact main() {
        return this.impacts.get(this.impacts.size() - 1);
    }

    // ---- The small craters' places (the server picks them when it is cast). ------------------------------------

    /**
     * Picks up to {@link RocheParams#SMALL} small craters round {@code target}: radius 11 to 40 (most 11 to 17, a third up
     * to 29, a few heavy ones 28 to 40; 2026-12-01, his words: "the explosions should also be larger"), 95 to 455 blocks
     * out (times the power), never within 30 blocks of the caster ({@code spared}), never overlapping each other
     * or the main crater; {@code spot} says what a spot is (0: no good, 1: dry land, 2: water: the piece comes down in it,
     * stored with its radius negative) and {@code ground} gives its height (the water's surface there).
     */
    public static int[] pickCraters(Vec3 target, Vec3 spared, long seed, RocheParams params, java.util.function.ToIntFunction<int[]> spot,
                                    java.util.function.ToIntBiFunction<Integer, Integer> ground) {
        RandomSource random = RandomSource.create(seed ^ 0x52_6F_63_68_65L);
        double p = params.power();
        double mainReach = params.mainRadius() * 1.45;
        List<double[]> picked = new ArrayList<>();
        List<Integer> out = new ArrayList<>();
        for (int tries = 0; tries < 1600 && picked.size() < RocheParams.SMALL; tries++) {
            float kind = random.nextFloat();
            double r = (kind < 0.14F ? 28.0 + 12.0 * random.nextDouble()
                : 11.0 + 6.0 * random.nextDouble() + (kind < 0.45F ? 12.0 * random.nextDouble() : 0.0)) * p;
            double d = (95.0 + 360.0 * random.nextDouble()) * p;
            double a = random.nextDouble() * Math.PI * 2.0;
            double x = target.x + Math.cos(a) * d;
            double z = target.z + Math.sin(a) * d;
            if (Math.hypot(x - spared.x, z - spared.z) < 30.0 * Math.max(1.0, p) + r * 1.45 || d < mainReach + r * 1.45 + 4.0) {
                continue;
            }
            boolean clear = true;
            for (double[] o : picked) {
                if (Math.hypot(o[0] - x, o[1] - z) < (o[2] + r) * 1.45 + 6.0) {
                    clear = false;
                    break;
                }
            }
            int bx = Mth.floor(x);
            int bz = Mth.floor(z);
            int kindOfSpot = clear ? spot.applyAsInt(new int[] {bx, bz}) : 0;
            if (kindOfSpot == 0) {
                continue;
            }
            picked.add(new double[] {x, z, r});
            out.add(bx - Mth.floor(target.x));
            out.add(ground.applyAsInt(bx, bz));
            out.add(bz - Mth.floor(target.z));
            out.add((int) Math.round(r * 10.0) * (kindOfSpot == 2 ? -1 : 1));
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    // ---- The craters' shapes. -----------------------------------------------------------------------------------

    public double horizontal(Impact c, double x, double z) {
        return Math.hypot(x - c.x, z - c.z);
    }

    /** A crater's rough edge: this column's radius is the crater's times this (about ±1.6 blocks on the main one). */
    public double edge(Impact c, double x, double z) {
        double a = Math.atan2(z - c.z, x - c.x) + c.index * 1.7;
        double rough = Math.min(0.08, 1.6 / Math.max(4.0, c.radius));
        return 1.0 + rough * (0.6 * Math.sin(3.0 * a + this.wobbleA) + 0.4 * Math.sin(7.0 * a + this.wobbleB));
    }

    /** How deep the bowl is under the ground at this column: the crater's depth in the middle, 0 at its edge. */
    public double bowlDepth(Impact c, double x, double z) {
        double k = this.horizontal(c, x, z) / (c.radius * this.edge(c, x, z));
        return k >= 1.0 ? 0.0 : c.depth * (1.0 - k * k);
    }

    /** How high the rim is raised at this column: its height at the edge, nothing past 1.45 radii. */
    public double rimHeight(Impact c, double x, double z) {
        double edge = c.radius * this.edge(c, x, z);
        double r = this.horizontal(c, x, z);
        if (r < edge || r > edge * 1.45) {
            return 0.0;
        }
        double k = 1.0 - (r - edge) / (edge * 0.45);
        return c.rim * k * k * (0.75 + 0.5 * this.noise(Mth.floor(x), 7, Mth.floor(z)));
    }

    /** How far frost has spread from the mark by tick {@code t} (frost round each crater comes with its landing). */
    public double frostReach(double t) {
        double f = this.params.frostRadius();
        if (t < FROST[0]) {
            return 0.0;
        }
        return t < FROST[1] ? f * 0.5 : t < FROST[2] ? f * 0.75 : f;
    }

    // ---- The sky: the ice world and its pieces, in the land's sky. ---------------------------------------------

    private static double smooth(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    /** How far its centre is from Earth's, in Earth radii: far off at first, closing faster and faster, then held. */
    public double distance(double t) {
        double k = Mth.clamp((t - VISIBLE) / (double) (LIMIT - VISIBLE), 0.0, 1.0);
        return HOLD + (FAR - HOLD) * Math.pow(1.0 - k, 3.6);
    }

    /** Where it is from the land, in Earth radii (the land at the origin, Earth's centre one radius below it). */
    public Vec3 bodyFromLand(double t) {
        double k = smooth((t - VISIBLE) / (double) (LIMIT - VISIBLE));
        double polar = Mth.lerp(k, POLAR_FROM, POLAR_TO);
        double d = this.distance(t);
        return new Vec3(d * Math.sin(polar) * Math.cos(this.azimuth), d * Math.cos(polar) - 1.0, d * Math.sin(polar) * Math.sin(this.azimuth));
    }

    /** The way to look from the land to see it. */
    public Vec3 bodyDirection(double t) {
        return this.bodyFromLand(t).normalize();
    }

    /** How wide it looks from the land: its angular radius, in radians. */
    public double angularRadius(double t) {
        return Math.asin(Math.min(0.999, BODY_RADIUS / this.bodyFromLand(t).length()));
    }

    /** From the ice world toward Earth's centre (the way it is pulled long). */
    public Vec3 earthward(double t) {
        return new Vec3(0.0, -1.0, 0.0).subtract(this.bodyFromLand(t)).normalize();
    }

    /** How long it is pulled: 1 (round) to {@link #MAX_STRETCH}. */
    public double stretch(double t) {
        return 1.0 + (MAX_STRETCH - 1.0) * smooth((t - STRETCH_FROM) / (double) (STRETCH_TO - STRETCH_FROM));
    }

    /** How much of it is still whole: 1 until it unravels, 0 once it has all come apart. */
    public double intact(double t) {
        return 1.0 - smooth((t - UNRAVEL + 4.0) / 28.0);
    }

    /** The explosion as it comes apart: 0 to 1, flashing up at {@link #UNRAVEL} and fading over two seconds. */
    public double explosion(double t) {
        double s = t - UNRAVEL;
        return s < -3.0 || s > 44.0 ? 0.0 : s < 0.0 ? (s + 3.0) / 3.0 : Math.pow(1.0 - s / 44.0, 1.6);
    }

    /**
     * 2026-12-10 (Fable, Adam 12-04 "a bigger explosion"): a multiplier for one part of the explosion's look. 1 when
     * {@link #BURST_SCALE} is 1 (so the look is exactly the old one); otherwise {@code share} of the way to BURST_SCALE:
     * share 1 for sizes (the whole of it), less for what should grow more gently (brightness, how long it lasts, how far
     * the pieces are thrown).
     */
    public static double burstGain(double share) {
        return 1.0 + (BURST_SCALE - 1.0) * share;
    }

    /**
     * 2026-12-10 (Fable, Adam's click "2x today's on screen", asked because Roche also shrank to 0.50 that day): how
     * many times wider the explosion is drawn in the land's sky (client/roche/RocheSky). {@link #BURST_SCALE} times
     * what it was BEFORE today as the player sees it: the sky's flash is sized from Roche's own disc, which got
     * smaller, so the old size is first put back ({@link #BURST_TUNED_RADIUS} / {@link #BODY_RADIUS}: 1.44 at 0.50)
     * and then scaled (2 x 1.44 = 2.88). Exactly 1 at BURST_SCALE 1 with the old radius 0.72.
     * The film (client/roche/RocheCosmos) does not use this: its close camera stands a set number of Roche radii
     * away, so there BURST_SCALE alone is already "twice what it was on screen".
     */
    public static double burstSkyGain() {
        return burstGain(1.0) * BURST_TUNED_RADIUS / BODY_RADIUS;
    }

    /**
     * 2026-12-10 (Fable, Adam 12-04 "a bigger explosion"): the explosion's flash as it is DRAWN: {@link #explosion}
     * with its fade made longer by {@link #BURST_SCALE} (44 ticks at 1, 66 at 2). A new method so that explosion(t)
     * itself keeps its meaning for whoever else reads it.
     */
    public double burstFlash(double t) {
        double s = t - UNRAVEL;
        double fade = 44.0 * burstGain(0.5);
        return s < -3.0 || s > fade ? 0.0 : s < 0.0 ? (s + 3.0) / 3.0 : Math.pow(1.0 - s / fade, 1.6);
    }

    /** How bright its cracks glow from inside (0 to 1). */
    public double crackGlow(double t) {
        return smooth((t - CRACKS) / 80.0) * (0.75 + 0.25 * Math.sin(t * 0.37)) * (1.0 - smooth((t - GONE) / 40.0));
    }

    /**
     * A point on the ring's band in the land's sky: {@code along} radians round from the ice world's place (0 at its
     * highest point, ±π/2 at the horizon), {@code across} radians off the band's middle line. The ring arches from
     * horizon to horizon through where the world came apart.
     */
    public Vec3 ringDirection(double along, double across) {
        Vec3 b = this.bodyDirection(UNRAVEL);
        Vec3 side = new Vec3(-Math.sin(this.azimuth), 0.0, Math.cos(this.azimuth));
        Vec3 normal = b.cross(side).normalize();
        Vec3 onBand = b.scale(Math.cos(along)).add(side.scale(Math.sin(along)));
        return onBand.scale(Math.cos(across)).add(normal.scale(Math.sin(across))).normalize();
    }

    /** The ring's other axis in the land's sky: level, across the way the ice world came from. */
    public Vec3 ringSide() {
        return new Vec3(-Math.sin(this.azimuth), 0.0, Math.cos(this.azimuth));
    }

    /** Where fireball {@code i} comes down from: up the sky toward the ring near where the world came apart. */
    public Vec3 fallDirection(Impact c) {
        double along = (this.noise(c.index, 11, 3) - 0.5) * 0.5;
        Vec3 d = this.ringDirection(along, (this.noise(c.index, 13, 5) - 0.5) * 0.08);
        // never straight down nor skimming the land
        double up = Mth.clamp(d.y, 0.55, 0.85);
        Vec3 flat = new Vec3(d.x, 0.0, d.z);
        flat = flat.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize();
        return flat.scale(Math.sqrt(1.0 - up * up)).add(0.0, up, 0.0);
    }

    /** Where fireball {@code c} is at tick {@code t} (it lands at its tick), or null while it isn't in the air. */
    public Vec3 fireball(Impact c, double t) {
        double left = c.tick - t;
        if (left < 0.0 || left > FALL_TICKS) {
            return null;
        }
        // fast, and faster as it comes down: about 2,400 blocks out when first seen
        double k = left / FALL_TICKS;
        double out = 2400.0 * k * (0.55 + 0.45 * k);
        return c.at().add(this.fallDirection(c).scale(out));
    }

    /**
     * How many far fireballs fall out of the ring (looks only: no crater, a flash, a column and rings where they land).
     * 2026-12-01: 36, out to 1,400 blocks, most of them during the rain (were 12, 320 to 820 out, after it); then 140,
     * 150 to 1,800 out (his words after that: "more comets/meteors like way more tbh").
     */
    public static final int FAR_FALLS = 140;
    /** The far fireballs land from here to {@link #FAR_TO}, a few still falling after the main piece (none in the hush). */
    public static final int FAR_FROM = 840;
    public static final int FAR_TO = 1070;

    /** Far fireball {@code i}: where it lands (150 to 1,800 blocks from the mark; the ground's height is the client's) and when. */
    public Impact far(int i) {
        double a = this.noise(i, 61, 7) * Math.PI * 2.0;
        double d = (150.0 + 1650.0 * Math.pow(this.noise(i, 63, 9), 1.3)) * Math.max(1.0, Math.sqrt(this.params.power()));
        double when = (i + this.noise(i, 65, 11)) / FAR_FALLS;
        int tick = FAR_FROM + (int) (Math.pow(when, 0.85) * (FAR_TO - FAR_FROM));
        if (tick >= HUSH && tick < IMPACT + 4) {
            tick = IMPACT + 4 + (tick - HUSH);
        }
        double size = this.noise(i, 67, 13);
        return new Impact(this.target.x + Math.cos(a) * d, this.target.y, this.target.z + Math.sin(a) * d, 4.0 + 10.0 * size * size,
            0.0, 0.0, tick, false, 100 + i, false);
    }

    /** A steady random number in [0, 1) for a block or a piece. */
    public float noise(int x, int y, int z) {
        long h = Mth.getSeed(x, y, z) ^ this.seed;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 40) / (float) (1L << 24);
    }
}
