package dev.ss05.halley.client.roche;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.jumbo.WindParticles;
import dev.ss05.halley.client.render.CometVisuals;
import dev.ss05.halley.client.render.GlowBatch;
import dev.ss05.halley.client.render.Shapes;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche's burning pieces on a client: coming down, landing (light, ice and rock thrown up); what goes on in
 * their bowls afterwards is {@link RocheAftermath}'s. Looks only. {@link RocheFx} says when: it calls {@link #tick} and {@link #landed} on the
 * strike's clock, {@link #cover} and {@link #render} every frame, and none of them in another world.
 *
 * <p>A piece is a solid boulder in a covering fire ({@link RocheStones}), with this class's light round it; it lands with one
 * flash, one column and one thin wall of air along the ground ({@link GroundWall}). All of it is gone in the first ticks of
 * the hush, so that only the main piece is left in the sky.
 */
final class RocheRain {
    /** A burning piece's head: white-hot, its edge orange; its trail of steam: blue-white. */
    private static final int HOT = 0xFFE6C2;
    private static final int FIRE = 0xFF9A4A;
    private static final int STEAM = 0xDDEEFF;
    static final int ICE = 0xA9D8F2;
    /** Waves running out over water. */
    private static final int WAVE = 0xE6F4FF;
    /** The fire painted under the light ({@link RocheStones}): its heart, its body, its tip. */
    private static final int FLAME_HEART = 0xFFC872;
    private static final int FLAME = 0xFF7420;
    private static final int FLAME_TIP = 0xC23A0E;
    /** Ice dust thrown up by a landing. */
    private static final int ICE_DUST = 0xCFE3F0;
    /** Particles further than this from the camera are not made: they would be smaller than a dot. */
    static final double SEEN = 140.0;
    /** The lumps thrown out of heavy craters are seen further, being whole blocks big; and how many bits of them there may be in all. */
    private static final double LUMPS_SEEN = 260.0;
    private static final int MOST_LUMP_BITS = 2600;
    /** The wall of air: how long it runs, and how far out, in the crater's radii. */
    private static final double WALL_TICKS = 18.0;
    private static final double WALL_REACH = 3.0;
    /** The rain's light is gone this many ticks into the hush. */
    private static final double HUSHED = 5.0;
    /** When the main piece starts down ({@link RochePlan#fireball}), and when its light is first seen in the ring before that. */
    private static final double MAIN_FALLS = RochePlan.IMPACT - RochePlan.FALL_TICKS;
    private static final double MAIN_LIGHT = MAIN_FALLS - 36.0;
    static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);

    private final RocheFx fx;
    private final RochePlan plan;
    private final RandomSource random;
    private final RocheAftermath aftermath;
    private int lumpBits;
    /** The plan's tick {@link #tick} was last called for. */
    private int before = Integer.MIN_VALUE;

    RocheRain(RocheFx fx) {
        this.fx = fx;
        this.plan = fx.plan;
        this.random = fx.random;
        this.aftermath = new RocheAftermath(this, fx);
    }

    // ---- Sizes and times, for all of its looks. ----------------------------------------------------------------------

    /** How big a piece's fire is drawn coming down, in blocks (half its width). */
    static double fireSize(RochePlan.Impact c) {
        return c.main() ? 14.0 + c.radius() * 0.3 : 5.0 + c.radius() * 0.6;
    }

    /** Its solid boulder's radius inside that fire. */
    static double bodyRadius(RochePlan.Impact c) {
        return fireSize(c) * (c.main() ? 0.8 : 0.55);
    }

    private static double trail(RochePlan.Impact c) {
        return fireSize(c) * (c.main() ? 14.0 : 18.0);
    }

    /** What the hush leaves of the light of a piece that landed at {@code landed}: nothing after its first ticks. */
    static float hushed(int landed, double t) {
        return landed >= RochePlan.HUSH ? 1.0F : 1.0F - (float) Mth.clamp((t - RochePlan.HUSH) / HUSHED, 0.0, 1.0);
    }

    /** How a piece comes in where it is first seen (the main one is there already, {@link #mainLight}). */
    private static float in(RochePlan.Impact c, double t) {
        return c.main() ? 1.0F : (float) Mth.clamp((t - c.tick() + RochePlan.FALL_TICKS) / 6.0, 0.0, 1.0);
    }

    /**
     * The same for a far fireball: those that land after the main piece only light up after it (they are on their way through
     * the hush, which has to be empty).
     */
    private static float farIn(RochePlan.Impact c, double t) {
        double from = c.tick() - RochePlan.FALL_TICKS;
        if (c.tick() > RochePlan.HUSH) {
            from = Math.max(from, RochePlan.IMPACT);
        }
        return (float) Mth.clamp((t - from) / 6.0, 0.0, 1.0);
    }

    /** How far out a landing's wall of air is {@code since} ticks after it: fast at first, slowing. */
    private static double wallRadius(double r, double since) {
        double k = 1.0 - Mth.clamp(since / WALL_TICKS, 0.0, 1.0);
        return r * (1.0 + (WALL_REACH - 1.0) * (1.0 - k * k));
    }

    // ---- Particles, tick by tick. ----------------------------------------------------------------------------------

    /** What goes on after the landings: the walls of air passing the camera, and all of {@link RocheAftermath}. */
    void tick(ClientLevel level, int t) {
        int from = this.before == Integer.MIN_VALUE ? t - 1 : this.before;
        this.before = t;
        this.passing(level, from, t);
        this.aftermath.tick(level, t);
    }

    /** A landing's wall of air passing the camera: a jolt, and a gust of ice dust along with it. */
    private void passing(ClientLevel level, int from, int t) {
        // (nor in the hush: a wall whose light is out already would still jolt the camera; none is left by the main hit)
        if (RocheFx.filmInSpace(0.0F) || t >= RochePlan.HUSH && t < RochePlan.IMPACT) {
            return;
        }
        Vec3 camera = camera();
        for (RochePlan.Impact c : this.plan.impacts()) {
            if (c.main() || c.water() || t <= c.tick() || from - c.tick() > WALL_TICKS || !this.fx.arrival.seen(c.tick())
                || Math.abs(camera.y - c.y()) > c.radius()) {
                continue;
            }
            double away = Math.hypot(camera.x - c.x(), camera.z - c.z());
            if (away <= wallRadius(c.radius(), from - c.tick()) || away > wallRadius(c.radius(), t - c.tick())) {
                continue;
            }
            // (weaker the further out it has run)
            float k = (float) (1.0 - 0.7 * Math.min(1.0, (t - c.tick()) / WALL_TICKS)) * (this.plan.heavy(c) ? 1.0F : 0.6F);
            this.fx.host.shake(camera, 0.35F * k, 60.0);
            double ox = (camera.x - c.x()) / Math.max(1.0, away);
            double oz = (camera.z - c.z()) / Math.max(1.0, away);
            for (int i = 0; i < this.count(Math.round(14 * k)); i++) {
                Vec3 p = camera.add(this.gauss(7.0), this.gauss(1.2) - 1.0, this.gauss(7.0));
                // (right before the lens a puff would fill the screen)
                if (p.distanceToSqr(camera) > 12.0) {
                    double fling = 0.5 + this.random.nextDouble() * 0.6;
                    this.dust(level, p, 1.6F, 0.2F, 22, ox * fling, 0.04, oz * fling, 0.0);
                }
            }
        }
    }

    /** A piece lands: the ice and rock thrown up, ice dust, lumps out of the heavy ones. */
    void landed(ClientLevel level, RochePlan.Impact c) {
        if (c.main()) {
            this.mainLanded(level, c);
            return;
        }
        if (this.plan.heavy(c) && !c.water()) {
            this.lumps(c);
        }
        if (camera().distanceTo(c.at()) > SEEN + c.radius() * 1.5) {
            return;
        }
        if (c.water()) {
            this.splash(level, c);
            return;
        }
        Vec3 at = c.at();
        double r = c.radius();
        BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
        BlockParticleOption blue = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState());
        BlockParticleOption rock = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState());
        // chips of ice and rock (half as many again as there were: only those near the camera are made now)
        int n = this.count((int) (60 + r * 9));
        for (int i = 0; i < n; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = this.random.nextDouble() * r;
            Vec3 p = at.add(Math.cos(a) * d, 1.0, Math.sin(a) * d);
            double out = 0.3 + this.random.nextDouble() * 0.9;
            float pick = this.random.nextFloat();
            this.particle(level, pick < 0.5F ? ice : pick < 0.7F ? blue : rock, p, Math.cos(a) * out, 0.6 + this.random.nextDouble() * 1.5,
                Math.sin(a) * out);
        }
        // ice dust in place of the game's white puffs: a low skirt running out along the ground, a little thrown up in the middle
        int skirt = this.count((int) (12 + r * 0.8));
        for (int i = 0; i < skirt; i++) {
            double a = Math.PI * 2.0 * (i + this.random.nextDouble()) / skirt;
            Vec3 p = at.add(Math.cos(a) * r * 0.95, 0.8 + this.random.nextDouble() * 1.4, Math.sin(a) * r * 0.95);
            double out = r * (0.045 + this.random.nextDouble() * 0.02);
            this.dust(level, p, (float) (3.0 + r * 0.12), 0.26F, 26 + this.random.nextInt(14), Math.cos(a) * out, 0.05, Math.sin(a) * out, 0.001);
        }
        int up = this.count((int) (5 + r * 0.35));
        for (int i = 0; i < up; i++) {
            Vec3 p = at.add(this.gauss(r * 0.25), 1.0 + this.random.nextDouble() * 2.0, this.gauss(r * 0.25));
            this.dust(level, p, (float) (3.0 + r * 0.16), 0.24F, 30 + this.random.nextInt(18), this.gauss(0.12),
                0.5 + this.random.nextDouble() * 0.7, this.gauss(0.12), 0.02);
        }
    }

    /** The main piece's landing: every number as it was before the polish (Adam, 2026-12-01: the main one can stay the same). */
    private void mainLanded(ClientLevel level, RochePlan.Impact c) {
        Vec3 at = c.at();
        double r = c.radius();
        BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
        BlockParticleOption rock = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState());
        int n = this.count((int) (40 + r * 6));
        for (int i = 0; i < n; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = this.random.nextDouble() * r;
            Vec3 p = at.add(Math.cos(a) * d, 1.0, Math.sin(a) * d);
            double out = 0.3 + this.random.nextDouble() * 0.8;
            this.anywhere(level, this.random.nextFloat() < 0.7F ? ice : rock, p, Math.cos(a) * out, 0.6 + this.random.nextDouble() * 1.4,
                Math.sin(a) * out);
        }
        int m = this.count((int) (20 + r * 3));
        for (int i = 0; i < m; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = this.random.nextDouble() * r * 1.3;
            Vec3 p = at.add(Math.cos(a) * d, 0.5 + this.random.nextDouble() * 3.0, Math.sin(a) * d);
            this.anywhere(level, this.random.nextFloat() < 0.5F ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, p,
                Math.cos(a) * 0.15, 0.1 + this.random.nextDouble() * 0.3, Math.sin(a) * 0.15);
        }
        for (int i = 0; i < this.count(60); i++) {
            Vec3 p = at.add(this.gauss(r * 0.4), 2.0 + this.random.nextDouble() * 8.0, this.gauss(r * 0.4));
            this.anywhere(level, ParticleTypes.EXPLOSION, p, 0.0, 0.0, 0.0);
        }
    }

    /**
     * A piece coming down in water (2026-12-01, his pick "water hits"): a roar of steam and a spray of water thrown high,
     * the water boiling where it went in (its waves are drawn, {@link #waterBlast}).
     */
    private void splash(ClientLevel level, RochePlan.Impact c) {
        Vec3 at = c.at();
        double r = c.radius();
        // the spray: soft white puffs thrown up and falling back, as JuMBO's sea spray (the game's own drops are too small to see)
        int spray = this.count((int) (24 + r * 1.6));
        for (int i = 0; i < spray; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = Math.sqrt(this.random.nextDouble()) * r * 0.8;
            Vec3 p = at.add(Math.cos(a) * d, 0.5, Math.sin(a) * d);
            double out = 0.15 + this.random.nextDouble() * 0.5;
            this.dust(level, p, (float) (1.6 + r * 0.09), 0.42F, 34 + this.random.nextInt(18), Math.cos(a) * out,
                0.9 + this.random.nextDouble() * (0.6 + r * 0.03), Math.sin(a) * out, 0.06);
        }
        int steam = this.count((int) (12 + r * 0.8));
        for (int i = 0; i < steam; i++) {
            Vec3 p = at.add(this.gauss(r * 0.35), 0.5 + this.random.nextDouble() * r * 0.4, this.gauss(r * 0.35));
            this.dust(level, p, (float) (3.0 + r * 0.16), 0.22F, 50 + this.random.nextInt(30), this.gauss(0.06),
                0.15 + this.random.nextDouble() * 0.35, this.gauss(0.06), 0.0);
        }
        for (int i = 0; i < this.count((int) (20 + r * 2)); i++) {
            Vec3 p = at.add(this.gauss(r * 0.5), 0.2, this.gauss(r * 0.5));
            this.particle(level, ParticleTypes.BUBBLE_POP, p, 0.0, 0.1, 0.0);
        }
    }

    /**
     * Whole lumps of ice and rock thrown out of a heavy piece's crater, turning as they fly and crumbling where they come down
     * (JuMBO's torn-off mountains, {@link WindParticles#lump}): one to three each, kept well under what those may take.
     */
    private void lumps(RochePlan.Impact c) {
        if (camera().distanceTo(c.at()) > LUMPS_SEEN) {
            return;
        }
        // down again before the hush, which has to be empty: the later the piece, the lower they are thrown (they fly on the game's own
        // ticks: 1.0 up is 49 of them, 1.3 is 61, 0.5 is 29), and none at all in the rain's last second and a half
        double air = (RochePlan.HUSH - 8 - c.tick()) / (double) Math.max(0.1F, this.fx.host.speed());
        if (air < 29.0) {
            return;
        }
        double highest = 0.5 + (air - 29.0) * 0.025;
        double r = c.radius();
        int n = 1 + Math.floorMod(c.index(), 3);
        for (int i = 0; i < n; i++) {
            float size = (float) (2.0 + r / 20.0 + this.plan.noise(c.index(), i, 101) * 0.8);
            // (as many bits as WindParticles makes of one this size, near by and with all particles on)
            int bits = Math.round(5.0F * size * size);
            if (this.lumpBits + bits > MOST_LUMP_BITS) {
                return;
            }
            this.lumpBits += bits;
            double a = (i + this.plan.noise(c.index(), i, 103)) / n * Math.PI * 2.0;
            double out = 0.45 + 0.5 * this.plan.noise(c.index(), i, 105);
            WindParticles.lump(c.x() + Math.cos(a) * r * 0.4, c.y() + 2.0, c.z() + Math.sin(a) * r * 0.4, size, Math.cos(a) * out,
                Math.min(highest, 1.0 + 0.6 * this.plan.noise(c.index(), i, 107)), Math.sin(a) * out,
                (i == 0 ? Blocks.PACKED_ICE : i == 1 ? Blocks.DEEPSLATE : Blocks.BLUE_ICE).defaultBlockState(), (int) this.plan.seed + c.index() * 8 + i);
        }
    }

    // ---- What covers: the boulders and the painted fire. -------------------------------------------------------------

    /**
     * What has to cover what is behind it, drawn before any of {@link #render}'s light (which only ever adds): the solid
     * boulders, and the fire's orange, which light alone turns white over a day sky. {@link RocheStones} draws it at once,
     * in a pass of its own; with a shader pack on there is none of it.
     */
    void cover(LevelRenderContext frame, float partial, CometVisuals.Land land) {
        ClientLevel level = Minecraft.getInstance().level;
        float t = this.fx.time(partial);
        if (level == null || t < RochePlan.FAR_FROM - RochePlan.FALL_TICKS || !RocheStones.shown() || this.beyond(frame.levelState().cameraRenderState.pos)) {
            return;
        }
        float day = RocheStones.day(level, partial);
        RocheStones.draw(frame, level, partial, out -> {
            Vec3 eye = frame.levelState().cameraRenderState.pos;
            this.stones(out, eye, t, day);
            this.aftermath.floes(out, level, eye, t);
        });
    }

    /**
     * Whether the camera is so far from the mark that the rain is under its horizon: the effect is told to the whole world for its sky,
     * and the brightest of the rain's lights show through whatever is before them, so they would shine through the walls of a cave
     * thousands of blocks away. The far pieces come down to 1,800 blocks out, times the root of the power.
     */
    private boolean beyond(Vec3 eye) {
        return Math.hypot(eye.x - this.plan.target.x, eye.z - this.plan.target.z) > 3000.0 * Math.max(1.0, Math.sqrt(this.plan.params.power()));
    }

    private void stones(RocheStones out, Vec3 eye, float t, float day) {
        // at night the light alone makes the fire; by day the paint under it does
        float paint = 0.25F + 0.65F * day;
        for (int i = 0; i < RochePlan.FAR_FALLS; i++) {
            RochePlan.Impact far = this.fx.far(i);
            double size = far.radius();
            Vec3 head = this.plan.fireball(far, t);
            float in = farIn(far, t) * hushed(far.tick(), t);
            if (head != null && in > 0.0F) {
                Vec3 dir = this.plan.fallDirection(far);
                // (a solid thing can't fade: it goes as its fire does, by shrinking)
                out.boulder(far.index(), t, 1.0, head, size * 0.45 * in, dir.scale(-1.0), 1.0F);
                out.ball(head, size * 1.1, FLAME_HEART, FLAME, paint * in);
                out.tongue(head, head.add(dir.scale(size * 8.0)), size * 0.8, far.index(), t, FLAME, FLAME_TIP, paint * in);
            }
            if (this.fx.arrival.seen(far.tick()) && !far.water()) {
                fireball(out, far.at(), size * 1.6, t - far.tick(), paint * day * hushed(far.tick(), t));
            }
        }
        for (RochePlan.Impact c : this.plan.impacts()) {
            Vec3 head = this.plan.fireball(c, t);
            if (head != null) {
                Vec3 dir = this.plan.fallDirection(c);
                double body = bodyRadius(c);
                float in = in(c, t);
                // (the main one is a mountain: it turns slowly)
                out.boulder(c.index(), t, c.main() ? 0.35 : 1.0, head, body * in, dir.scale(-1.0), 1.0F);
                float fire = paint * in * clear(eye, head, dir, fireSize(c), trail(c));
                out.ball(head, body * 1.9, FLAME_HEART, FLAME, fire);
                out.tongue(head, head.add(dir.scale(trail(c) * 0.42)), body * 1.45, c.index(), t, FLAME, FLAME_TIP, fire);
            }
            if (!c.main() && !c.water() && this.fx.arrival.seen(c.tick())) {
                fireball(out, c.at(), c.radius(), t - c.tick(), paint * day * hushed(c.tick(), t));
            }
        }
    }

    /** The ball of fire a landing swells up into, and the foot of its column: only painted by day. */
    private static void fireball(RocheStones out, Vec3 at, double r, double since, float alpha) {
        if (since < 0.0 || since > 16.0 || alpha <= 0.004F) {
            return;
        }
        float f = (float) (1.0 - since / 16.0);
        out.tongue(at, at.add(0.0, r * 2.4 * Math.min(1.0, since / 6.0) + 0.1, 0.0), r * 0.45, Mth.floor(at.x), since, FLAME_HEART, FLAME_TIP,
            alpha * f);
        out.ball(at.add(0.0, r * 0.35, 0.0), r * (0.7 + since / 18.0), FLAME_HEART, FLAME, alpha * f);
    }

    /**
     * How much of a piece's trail and halo is drawn for a camera close to it (1: all): one that rides along with a piece stands
     * inside them, and would see nothing but white.
     */
    private static float clear(Vec3 eye, Vec3 head, Vec3 dir, double size, double trail) {
        Vec3 from = eye.subtract(head);
        double along = Mth.clamp(from.dot(dir), 0.0, trail);
        double off = from.subtract(dir.scale(along)).length();
        return (float) Mth.clamp((off / size - 0.8) / 5.0, 0.12, 1.0);
    }

    // ---- Their light (drawn by client/render/CometRenderer). ---------------------------------------------------------

    /**
     * Each piece as it comes down: a white-hot head with an orange edge and a long blue-white trail of steam, then a
     * flash, a column and a wall of white air where it lands. Far off, things are pulled in along their line of sight (see
     * GlowBatch), so they are seen at any render distance. {@code land}: which land this game knows (for what has to stand
     * on it).
     */
    void render(GlowBatch world, GlowBatch glare, float partial, CometVisuals.Land land) {
        ClientLevel level = Minecraft.getInstance().level;
        float t = this.fx.time(partial);
        if (level == null || t < RochePlan.FAR_FROM - RochePlan.FALL_TICKS || this.beyond(world.camera())) {
            return;
        }
        boolean stones = RocheStones.shown();
        // how much of the added light the painted fire takes over
        float day = stones ? RocheStones.day(level, partial) : 0.0F;
        // the far ones first: long steam trails, landing far off: a flash and a column on the horizon (looks only)
        for (int i = 0; i < RochePlan.FAR_FALLS; i++) {
            this.farPiece(world, glare, level, this.fx.far(i), t, stones, day, land);
        }
        for (RochePlan.Impact c : this.plan.impacts()) {
            Vec3 head = this.plan.fireball(c, t);
            if (c.main()) {
                this.mainLight(world, glare, c, t);
            }
            if (head != null) {
                this.burning(world, glare, c, head, t, stones, day);
            }
            if (!this.fx.arrival.seen(c.tick())) {
                continue;
            }
            double since = t - c.tick();
            if (c.water() && since >= 0.0 && since < 70.0) {
                this.waterBlast(world, glare, c.at(), c.radius(), since, hushed(c.tick(), t));
            } else if (!c.main() && !c.water() && since >= 0.0 && since < 40.0) {
                this.blast(world, glare, level, c, since, hushed(c.tick(), t), day);
            } else if (c.main() && since >= 0.0 && since < 30.0) {
                mainBlast(world, glare, c, since);
            }
        }
        this.aftermath.render(world, level, t);
    }

    private void farPiece(GlowBatch world, GlowBatch glare, ClientLevel level, RochePlan.Impact far, float t, boolean stones, float day,
                          CometVisuals.Land land) {
        Vec3 head = this.plan.fireball(far, t);
        double size = far.radius();
        float left = hushed(far.tick(), t);
        float in = farIn(far, t) * left;
        if (head != null && in > 0.0F) {
            Vec3 dir = this.plan.fallDirection(far);
            world.ribbon(head.add(dir.scale(stones ? size * 5.0 : 0.0)), head.add(dir.scale(size * 26.0)), Vec3.ZERO, size * 1.2, size * 3.6, 6,
                Shapes.STREAK, 0, STEAM, 0.55F * in);
            world.ribbon(head, head.add(dir.scale(size * 9.0)), Vec3.ZERO, size * 0.8, size * 0.3, 6, Shapes.STREAK, 0, FIRE,
                0.7F * in * (1.0F - 0.6F * day));
            glare.billboard(head, size * 1.4, Shapes.GLOW, 0, HOT, 0.9F * in * (1.0F - 0.45F * day), 0.0);
            glare.billboard(head, size * 4.0, Shapes.GLOW, 0, FIRE, 0.2F * in, 0.0);
        }
        double since = t - far.tick();
        if (since < 0.0 || !this.fx.arrival.seen(far.tick())) {
            return;
        }
        if (far.water()) {
            if (since < 70.0) {
                this.waterBlast(world, glare, far.at(), size * 1.6, since, left);
            }
        } else if (since < 40.0) {
            float k = (float) (1.0 - since / 40.0);
            Vec3 at = far.at().add(0.0, 1.0, 0.0);
            // a low flash, hidden behind any hill before it, and its column
            world.billboard(at.add(0.0, size * 1.2, 0.0), size * 5.0 * (0.6 + 0.4 * (1.0 - k)), Shapes.GLOW, 0, HOT, k * k * left, 0.0);
            double rise = size * 11.0 * Math.min(1.0, since / 8.0);
            world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, size * 1.3, size * 2.6, 6, Shapes.STREAK, 0, HOT, 0.7F * k * left);
            // nothing on the ground past the loaded land: its rings hung in the sky there
            if (land.has(far.x(), far.z())) {
                wall(world, level, far.at(), size * 1.6, since, false, left);
            }
        }
    }

    /** The light of one piece in the air: round its boulder, or with a shader pack on (no boulder) all there is of it. */
    private void burning(GlowBatch world, GlowBatch glare, RochePlan.Impact c, Vec3 head, float t, boolean stones, float day) {
        Vec3 dir = this.plan.fallDirection(c);
        double size = fireSize(c);
        double trail = trail(c);
        float in = in(c, t);
        float air = clear(world.camera(), head, dir, size, trail);
        // from near by the boulder is what is seen; from far off its light is, as a point
        float near = stones ? 1.0F - (float) Mth.clamp((world.camera().distanceTo(head) / size - 8.0) / 30.0, 0.0, 1.0) : 0.0F;
        if (stones) {
            // the steam begins behind the fire: over it, it would wash it white
            world.ribbon(head.add(dir.scale(trail * 0.22)), head.add(dir.scale(trail)), Vec3.ZERO, size * 1.2, size * 3.6, 8, Shapes.STREAK, 0,
                STEAM, 0.6F * in * air);
        } else {
            world.ribbon(head, head.add(dir.scale(trail)), Vec3.ZERO, size * 1.6, size * 4.5, 8, Shapes.STREAK, 0, STEAM, 0.75F * in * air);
        }
        float fire = in * air * (1.0F - 0.6F * day);
        world.ribbon(head, head.add(dir.scale(trail * 0.35)), Vec3.ZERO, size * 0.9, size * 0.3, 6, Shapes.STREAK, 0, FIRE, 0.9F * fire);
        // a longer tongue of fire
        world.ribbon(head, head.add(dir.scale(trail * 0.6)), Vec3.ZERO, size * 1.3, size * 0.5, 6, Shapes.STREAK, 0, FIRE, 0.35F * fire);
        world.billboard(head, size * 2.2, Shapes.GLOW, 0, FIRE, 0.8F * fire, 0.0);
        glare.billboard(head, size * 1.1, Shapes.GLOW, 0, HOT, in * (1.0F - 0.92F * near) * (1.0F - 0.35F * day), 0.0);
        // a soft halo round each burning piece, like Halley's coma but dimmer
        glare.billboard(head, size * 4.5, Shapes.GLOW, stones ? Shapes.HAZE : 0, FIRE, 0.22F * in * air, 0.0);
        double left = c.tick() - t;
        if (left < 10.0 && this.plan.heavy(c) && !c.main()) {
            // the land under a heavy one lights up just before it hits
            float k = (float) (1.0 - left / 10.0);
            world.flat(c.at().add(0.0, 0.8, 0.0), EAST, c.radius() * 1.8, c.radius() * 1.8, Shapes.GLOW, Shapes.HAZE, FIRE, 0.6F * k * k);
        }
    }

    /**
     * The main piece before it lands, for whoever is on the land: a light that kindles in the ring and swells for nearly two
     * seconds before it starts down ({@link RochePlan#fireball}, the one way it goes); then a wide glow round it, and its light
     * on the ground at the mark, growing through the hush. Nothing here outlives {@link RochePlan#IMPACT}: the hit is as it was.
     */
    private void mainLight(GlowBatch world, GlowBatch glare, RochePlan.Impact c, float t) {
        if (t < MAIN_LIGHT || t >= RochePlan.IMPACT) {
            return;
        }
        Vec3 head = this.plan.fireball(c, Math.max(t, MAIN_FALLS));
        if (head == null) {
            return;
        }
        double size = fireSize(c);
        float kindled = (float) Mth.clamp((t - MAIN_LIGHT) / (MAIN_FALLS - MAIN_LIGHT), 0.0, 1.0);
        kindled = kindled * kindled * (3.0F - 2.0F * kindled);
        if (t < MAIN_FALLS) {
            glare.billboard(head, size * 1.1 * (0.4 + 0.6 * kindled), Shapes.GLOW, 0, HOT, kindled, 0.0);
            glare.billboard(head, size * 4.5 * kindled, Shapes.GLOW, Shapes.HAZE, FIRE, 0.22F * kindled, 0.0);
        }
        float air = clear(world.camera(), head, this.plan.fallDirection(c), size, trail(c));
        glare.billboard(head, size * 9.0, Shapes.GLOW, Shapes.HAZE, FIRE, 0.16F * kindled * air, 0.0);
        double k = Mth.clamp((t - MAIN_FALLS) / RochePlan.FALL_TICKS, 0.0, 1.0);
        double r = c.radius();
        Vec3 ground = c.at().add(0.0, 1.0, 0.0);
        world.flat(ground, EAST, r * (0.8 + 1.8 * k), r * (0.8 + 1.8 * k), Shapes.GLOW, Shapes.HAZE, FIRE, (float) (0.6 * k * k));
        world.flat(ground, EAST, r * (0.3 + 0.7 * k), r * (0.3 + 0.7 * k), Shapes.GLOW, Shapes.HAZE, HOT, (float) (0.6 * Math.pow(k, 5.0)));
    }

    /** The main hit's light: every number as it was before the polish. */
    private static void mainBlast(GlowBatch world, GlowBatch glare, RochePlan.Impact c, double since) {
        float k = (float) (1.0 - since / 30.0);
        Vec3 at = c.at().add(0.0, 1.0, 0.0);
        glare.billboard(at.add(0.0, c.radius() * 0.3, 0.0), c.radius() * 2.2 * (0.6 + 0.4 * (1.0 - k)), Shapes.GLOW, 0, HOT, k * k, 0.0);
        // the ring of white air running out from it
        double ring = c.radius() * (1.0 + since * 0.35);
        world.flat(at, EAST, ring, ring, Shapes.SHOCK, 0, ICE, 0.7F * k);
        // a column of white-hot rock and steam thrown up, and a second, slower ring of burning dust
        double rise = c.radius() * 3.5 * Math.min(1.0, since / 6.0);
        world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, c.radius() * 0.5, c.radius() * 0.9, 6, Shapes.STREAK, 0, HOT, 0.8F * k);
        double ring2 = c.radius() * (0.8 + since * 0.2);
        world.flat(at.add(0.0, 0.5, 0.0), EAST, ring2, ring2, Shapes.SHOCK, 0, FIRE, 0.45F * k);
    }

    /**
     * A piece in water: a short white flash, a tower of steam boiling up and spreading, and three waves running out over
     * the water one after another, slowing and fading (looks only: the water itself stays as it is). {@code left}: what the
     * hush leaves of it.
     */
    private void waterBlast(GlowBatch world, GlowBatch glare, Vec3 water, double r, double since, float left) {
        Vec3 at = water.add(0.0, 0.2, 0.0);
        if (since < 10.0) {
            float f = (float) (1.0 - since / 10.0);
            glare.billboard(at.add(0.0, r * 0.4, 0.0), r * 1.6, Shapes.GLOW, 0, HOT, f * f * left, 0.0);
        }
        float k = (float) (1.0 - since / 70.0) * left;
        double rise = r * 6.0 * Math.min(1.0, since / 12.0);
        world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, r * 0.8, r * (1.2 + since / 25.0), 6, Shapes.STREAK, 0, STEAM, 0.75F * k);
        glare.billboard(at.add(0.0, rise, 0.0), r * (1.5 + since / 20.0), Shapes.GLOW, 0, STEAM, 0.35F * k, 0.0);
        for (int w = 0; w < 3; w++) {
            double s = since - w * 9.0;
            if (s < 0.0 || s > 55.0) {
                continue;
            }
            double ring = r * (0.6 + s * 0.32);
            world.flat(at, EAST, ring, ring, Shapes.SHOCK, 0, WAVE, 0.6F * (float) (1.0 - s / 55.0) * left);
        }
    }

    /**
     * A smaller piece's landing (2026-12-01, bigger after his test: "the explosions should also be larger ... more
     * shockwaves"): a white flash and a ball of fire swelling up, a column of white-hot rock and steam, and one wall of white
     * air racing out along the ground. (2026-12-22: that wall was three flat rings, up to 84 of them over the land at once.)
     */
    private void blast(GlowBatch world, GlowBatch glare, ClientLevel level, RochePlan.Impact c, double since, float left, float day) {
        float k = (float) (1.0 - since / 40.0);
        boolean heavy = this.plan.heavy(c);
        double r = c.radius();
        Vec3 at = c.at().add(0.0, 1.0, 0.0);
        glare.billboard(at.add(0.0, r * 0.3, 0.0), r * (heavy ? 2.6 : 2.0) * (0.6 + 0.4 * (1.0 - k)), Shapes.GLOW, 0, HOT, k * k * left, 0.0);
        if (since < 16.0) {
            float f = (float) (1.0 - since / 16.0);
            world.billboard(at.add(0.0, r * 0.5, 0.0), r * (heavy ? 2.4 : 1.8) * (0.5 + since / 16.0), Shapes.GLOW, 0, FIRE,
                0.85F * f * left * (1.0F - 0.5F * day), 0.0);
        }
        double rise = r * (heavy ? 5.0 : 3.4) * Math.min(1.0, since / 6.0);
        world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, r * 0.6, r * 1.1, 6, Shapes.STREAK, 0, HOT, 0.8F * k * left * (1.0F - 0.35F * day));
        wall(world, level, c.at(), r, since, heavy, left);
    }

    /** A landing's one wall of air: {@link #WALL_TICKS} long, out to {@link #WALL_REACH} of its radii, taller for a heavy piece. */
    private static void wall(GlowBatch world, ClientLevel level, Vec3 at, double r, double since, boolean heavy, float left) {
        if (since < WALL_TICKS) {
            float k = (float) (1.0 - since / WALL_TICKS);
            GroundWall.draw(world, level, at.x, at.z, wallRadius(r, since), r * (heavy ? 0.5 : 0.35), 40, 0xFFFFFF,
                (heavy ? 0.85F : 0.65F) * k * left);
        }
    }

    // ---- Helpers. --------------------------------------------------------------------------------------------------

    static double smooth(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    static Vec3 camera() {
        return Minecraft.getInstance().gameRenderer.mainCamera().position();
    }

    int count(int n) {
        return n <= 0 ? 0 : Math.max(1, Math.round(n * this.fx.particles));
    }

    double next() {
        return this.random.nextDouble();
    }

    double gauss(double scale) {
        return this.random.nextGaussian() * scale;
    }

    /** One of the game's particles, unless it is too far off to be seen. */
    void particle(ClientLevel level, ParticleOptions options, Vec3 at, double vx, double vy, double vz) {
        if (at.distanceToSqr(camera()) < SEEN * SEEN) {
            this.anywhere(level, options, at, vx, vy, vz);
        }
    }

    private void anywhere(ClientLevel level, ParticleOptions options, Vec3 at, double vx, double vy, double vz) {
        level.addParticle(options, true, false, at.x, at.y, at.z, vx, vy, vz);
    }

    /** A soft puff of ice dust going its own way (JuMBO's, {@link WindParticles}), {@code fall} faster down each tick; not too far off. */
    void dust(ClientLevel level, Vec3 at, float size, float alpha, int life, double vx, double vy, double vz, double fall) {
        if (at.distanceToSqr(camera()) < SEEN * SEEN) {
            WindParticles.Dust dust = WindParticles.dust(level, at.x, at.y, at.z, size, ICE_DUST, alpha, life);
            if (dust != null) {
                dust.carried(vx, vy, vz, fall);
            }
        }
    }
}
