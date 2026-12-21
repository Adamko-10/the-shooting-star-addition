package dev.ss05.halley.client.roche;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.render.CometVisuals;
import dev.ss05.halley.client.render.GlowBatch;
import dev.ss05.halley.client.render.Shapes;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03A Roche's burning pieces on a client: coming down, landing (light, ice and rock thrown up, steam) and the steam that
 * vents from their bowls afterwards. Looks only. {@link RocheFx} says when: it calls {@link #tick} and {@link #landed} on the
 * strike's clock, {@link #cover} and {@link #render} every frame, and none of them in another world.
 */
final class RocheRain {
    /** A burning piece's head: white-hot, its edge orange; its trail of steam: blue-white. */
    private static final int HOT = 0xFFE6C2;
    private static final int FIRE = 0xFF9A4A;
    private static final int STEAM = 0xDDEEFF;
    static final int ICE = 0xA9D8F2;
    /** Waves running out over water. */
    private static final int WAVE = 0xE6F4FF;
    /** The rings of dust running out along the ground. */
    private static final int DUST = 0xC9B49A;

    private final RocheFx fx;
    private final RochePlan plan;
    private final RandomSource random;

    RocheRain(RocheFx fx) {
        this.fx = fx;
        this.plan = fx.plan;
        this.random = fx.random;
    }

    // ---- Particles, tick by tick. ----------------------------------------------------------------------------------

    /** What goes on after the landings: steam venting from the bowls. */
    void tick(ClientLevel level, int t) {
        if (this.fx.beat(5) < 0) {
            return;
        }
        for (RochePlan.Impact c : this.plan.impacts()) {
            int since = t - c.tick();
            if (since > 0 && since < 300) {
                this.steam(level, c, since);
            }
        }
    }

    /** A piece lands: the ice and rock thrown up, the steam. */
    void landed(ClientLevel level, RochePlan.Impact c) {
        if (c.water()) {
            this.splash(level, c);
            return;
        }
        Vec3 at = c.at();
        double r = c.radius();
        BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
        BlockParticleOption rock = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState());
        int n = this.count((int) (40 + r * (c.main() ? 6 : 6)));
        for (int i = 0; i < n; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = this.random.nextDouble() * r;
            Vec3 p = at.add(Math.cos(a) * d, 1.0, Math.sin(a) * d);
            double out = 0.3 + this.random.nextDouble() * 0.8;
            this.particle(level, this.random.nextFloat() < 0.7F ? ice : rock, p, Math.cos(a) * out, 0.6 + this.random.nextDouble() * 1.4,
                Math.sin(a) * out);
        }
        int m = this.count((int) (20 + r * 3));
        for (int i = 0; i < m; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = this.random.nextDouble() * r * 1.3;
            Vec3 p = at.add(Math.cos(a) * d, 0.5 + this.random.nextDouble() * 3.0, Math.sin(a) * d);
            this.particle(level, this.random.nextFloat() < 0.5F ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, p,
                Math.cos(a) * 0.15, 0.1 + this.random.nextDouble() * 0.3, Math.sin(a) * 0.15);
        }
        if (c.main()) {
            for (int i = 0; i < this.count(60); i++) {
                Vec3 p = at.add(this.gauss(r * 0.4), 2.0 + this.random.nextDouble() * 8.0, this.gauss(r * 0.4));
                this.particle(level, ParticleTypes.EXPLOSION, p, 0.0, 0.0, 0.0);
            }
            return;
        }
        // (2026-12-01, his words: "the explosions should also be larger ... more screenshake and shockwaves") a burst of
        // explosions over the bigger pieces, and a ring of dust running out along the ground from every one
        if (this.plan.middling(c)) {
            for (int i = 0; i < this.count((int) (6 + r * 0.6)); i++) {
                Vec3 p = at.add(this.gauss(r * 0.35), 1.0 + this.random.nextDouble() * r * 0.3, this.gauss(r * 0.35));
                this.particle(level, ParticleTypes.EXPLOSION, p, 0.0, 0.0, 0.0);
            }
        }
        int dust = this.count((int) (24 + r * 2.5));
        for (int i = 0; i < dust; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            Vec3 p = at.add(Math.cos(a) * r * 0.9, 0.4 + this.random.nextDouble() * 1.2, Math.sin(a) * r * 0.9);
            double out = 0.55 + this.random.nextDouble() * 0.5;
            this.particle(level, ParticleTypes.CLOUD, p, Math.cos(a) * out, 0.02 + this.random.nextDouble() * 0.08, Math.sin(a) * out);
        }
    }

    /**
     * A piece coming down in water (2026-12-01, his pick "water hits"): a roar of steam and a spray of water thrown high,
     * the water boiling where it went in (its waves are drawn, {@link #waterBlast}).
     */
    private void splash(ClientLevel level, RochePlan.Impact c) {
        Vec3 at = c.at();
        double r = c.radius();
        int spray = this.count((int) (60 + r * 8));
        for (int i = 0; i < spray; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = this.random.nextDouble() * r;
            Vec3 p = at.add(Math.cos(a) * d, 0.5, Math.sin(a) * d);
            double out = 0.2 + this.random.nextDouble() * 0.6;
            this.particle(level, ParticleTypes.SPLASH, p, Math.cos(a) * out, 0.8 + this.random.nextDouble() * 1.6, Math.sin(a) * out);
        }
        int steam = this.count((int) (50 + r * 5));
        for (int i = 0; i < steam; i++) {
            Vec3 p = at.add(this.gauss(r * 0.4), 0.5 + this.random.nextDouble() * r * 0.5, this.gauss(r * 0.4));
            this.particle(level, ParticleTypes.CLOUD, p, this.gauss(0.08), 0.3 + this.random.nextDouble() * 0.7, this.gauss(0.08));
        }
        for (int i = 0; i < this.count((int) (20 + r * 2)); i++) {
            Vec3 p = at.add(this.gauss(r * 0.5), 0.2, this.gauss(r * 0.5));
            this.particle(level, ParticleTypes.BUBBLE_POP, p, 0.0, 0.1, 0.0);
        }
    }

    /** Steam venting from a bowl for about fifteen seconds after its landing, then thinning out. */
    private void steam(ClientLevel level, RochePlan.Impact c, int since) {
        float k = since < 300 ? 1.0F - since / 300.0F : 0.0F;
        int n = this.count((int) (k * (c.main() ? 6 : 2)));
        for (int i = 0; i < n; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = Math.sqrt(this.random.nextDouble()) * c.radius() * 0.8;
            Vec3 p = c.at().add(Math.cos(a) * d, -c.depth() * 0.5, Math.sin(a) * d);
            this.particle(level, ParticleTypes.CLOUD, p, 0.0, 0.08 + this.random.nextDouble() * 0.12, 0.0);
        }
    }

    // ---- The burning pieces coming down (drawn by client/render/CometRenderer). -----------------------------------

    /**
     * What has to cover what is behind it, drawn before any of {@link #render}'s light (which only ever adds): nothing yet.
     * This is where the fire's orange by day and the pieces' solid ice belong; whoever draws here sets its own render state
     * and puts it back.
     */
    void cover(net.neoforged.neoforge.client.event.RenderLevelStageEvent event, float partial, CometVisuals.Land land) {
    }

    /**
     * Each piece as it comes down: a white-hot head with an orange edge and a long blue-white trail of steam, then a
     * flash and a ring of white air where it lands. Far off, things are pulled in along their line of sight (see
     * GlowBatch), so they are seen at any render distance. {@code land}: the ground's height where this game knows it (for
     * what has to stand on it).
     */
    void render(GlowBatch world, GlowBatch glare, float partial, CometVisuals.Land land) {
        float t = this.fx.time(partial);
        // the far ones first: long steam trails, landing far off: a flash, a column and a ring on the horizon (looks only)
        for (int i = 0; i < RochePlan.FAR_FALLS; i++) {
            RochePlan.Impact far = this.fx.far(i);
            Vec3 head = this.plan.fireball(far, t);
            double size = far.radius();
            if (head != null) {
                Vec3 dir = this.plan.fallDirection(far);
                world.ribbon(head, head.add(dir.scale(size * 26.0)), Vec3.ZERO, size * 1.4, size * 4.0, 6, Shapes.STREAK, 0, STEAM, 0.6F);
                world.ribbon(head, head.add(dir.scale(size * 9.0)), Vec3.ZERO, size * 0.8, size * 0.3, 6, Shapes.STREAK, 0, FIRE, 0.7F);
                glare.billboard(head, size * 1.4, Shapes.GLOW, 0, HOT, 0.9F, 0.0);
                glare.billboard(head, size * 4.0, Shapes.GLOW, 0, FIRE, 0.2F, 0.0);
            }
            if (!this.fx.arrival.seen(far.tick())) {
                continue;
            }
            double since = t - far.tick();
            if (far.water() && since >= 0.0 && since < 70.0) {
                this.waterBlast(world, glare, far.at(), size * 1.6, since);
            } else if (since >= 0.0 && since < 40.0) {
                float k = (float) (1.0 - since / 40.0);
                Vec3 at = far.at().add(0.0, 1.0, 0.0);
                glare.billboard(at.add(0.0, size * 1.5, 0.0), size * 6.0 * (0.6 + 0.4 * (1.0 - k)), Shapes.GLOW, 0, HOT, k * k, 0.0);
                double rise = size * 11.0 * Math.min(1.0, since / 8.0);
                world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, size * 1.3, size * 2.6, 6, Shapes.STREAK, 0, HOT, 0.7F * k);
                double ring = size * (2.0 + since * 0.55);
                world.flat(at, new Vec3(1.0, 0.0, 0.0), ring, ring, Shapes.SHOCK, 0, ICE, 0.55F * k);
                double dust = size * (1.5 + since * 0.4);
                world.flat(at.add(0.0, 0.3, 0.0), new Vec3(1.0, 0.0, 0.0), dust, dust, Shapes.SHOCK, 0, DUST, 0.3F * k);
            }
        }
        for (RochePlan.Impact c : this.plan.impacts()) {
            Vec3 head = this.plan.fireball(c, t);
            double size = c.main() ? 14.0 + c.radius() * 0.3 : 5.0 + c.radius() * 0.6;
            if (head != null) {
                Vec3 dir = this.plan.fallDirection(c);
                double left = c.tick() - t;
                float in = (float) Mth.clamp((RochePlan.FALL_TICKS - left) / 6.0, 0.0, 1.0);
                double trail = size * (c.main() ? 14.0 : 18.0);
                world.ribbon(head, head.add(dir.scale(trail)), Vec3.ZERO, size * 1.6, size * 4.5, 8, Shapes.STREAK, 0, STEAM, 0.75F * in);
                world.ribbon(head, head.add(dir.scale(trail * 0.35)), Vec3.ZERO, size * 0.9, size * 0.3, 6, Shapes.STREAK, 0, FIRE, 0.9F * in);
                world.billboard(head, size * 2.2, Shapes.GLOW, 0, FIRE, 0.8F * in, 0.0);
                glare.billboard(head, size * 1.1, Shapes.GLOW, 0, HOT, in, 0.0);
                // a soft halo round each burning piece, like Halley's coma but dimmer, and a longer tongue of fire
                glare.billboard(head, size * 4.5, Shapes.GLOW, 0, FIRE, 0.22F * in, 0.0);
                world.ribbon(head, head.add(dir.scale(trail * 0.6)), Vec3.ZERO, size * 1.3, size * 0.5, 6, Shapes.STREAK, 0, FIRE, 0.35F * in);
            }
            if (!this.fx.arrival.seen(c.tick())) {
                continue;
            }
            double since = t - c.tick();
            if (c.water() && since >= 0.0 && since < 70.0) {
                this.waterBlast(world, glare, c.at(), c.radius(), since);
            } else if (!c.main() && !c.water() && since >= 0.0 && since < 40.0) {
                this.blast(world, glare, c, since);
            } else if (since >= 0.0 && since < 30.0) {
                float k = (float) (1.0 - since / 30.0);
                Vec3 at = c.at().add(0.0, 1.0, 0.0);
                glare.billboard(at.add(0.0, c.radius() * 0.3, 0.0), c.radius() * (c.main() ? 2.2 : 1.6) * (0.6 + 0.4 * (1.0 - k)),
                    Shapes.GLOW, 0, HOT, k * k, 0.0);
                // the ring of white air running out from it
                double ring = c.radius() * (1.0 + since * (c.main() ? 0.35 : 0.22));
                world.flat(at, new Vec3(1.0, 0.0, 0.0), ring, ring, Shapes.SHOCK, 0, ICE, 0.7F * k);
                // a column of white-hot rock and steam thrown up, and a second, slower ring of burning dust
                double rise = c.radius() * (c.main() ? 3.5 : 2.6) * Math.min(1.0, since / 6.0);
                world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, c.radius() * 0.5, c.radius() * 0.9, 6, Shapes.STREAK, 0, HOT, 0.8F * k);
                double ring2 = c.radius() * (0.8 + since * (c.main() ? 0.2 : 0.12));
                world.flat(at.add(0.0, 0.5, 0.0), new Vec3(1.0, 0.0, 0.0), ring2, ring2, Shapes.SHOCK, 0, FIRE, 0.45F * k);
            }
        }
    }

    /**
     * A piece in water: a short white flash, a tower of steam boiling up and spreading, and three waves running out over
     * the water one after another, slowing and fading (looks only: the water itself stays as it is).
     */
    private void waterBlast(GlowBatch world, GlowBatch glare, Vec3 water, double r, double since) {
        Vec3 at = water.add(0.0, 0.2, 0.0);
        if (since < 10.0) {
            float f = (float) (1.0 - since / 10.0);
            glare.billboard(at.add(0.0, r * 0.4, 0.0), r * 1.6, Shapes.GLOW, 0, HOT, f * f, 0.0);
        }
        float k = (float) (1.0 - since / 70.0);
        double rise = r * 6.0 * Math.min(1.0, since / 12.0);
        world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, r * 0.8, r * (1.2 + since / 25.0), 6, Shapes.STREAK, 0, STEAM, 0.75F * k);
        glare.billboard(at.add(0.0, rise, 0.0), r * (1.5 + since / 20.0), Shapes.GLOW, 0, STEAM, 0.35F * k, 0.0);
        for (int w = 0; w < 3; w++) {
            double s = since - w * 9.0;
            if (s < 0.0 || s > 55.0) {
                continue;
            }
            double ring = r * (0.6 + s * 0.32);
            world.flat(at, new Vec3(1.0, 0.0, 0.0), ring, ring, Shapes.SHOCK, 0, WAVE, 0.6F * (float) (1.0 - s / 55.0));
        }
    }

    /**
     * A smaller piece's landing (2026-12-01, bigger after his test: "the explosions should also be larger ... more
     * shockwaves"): a white flash and a ball of fire swelling up, a column of white-hot rock and steam, a ring of white air
     * racing out, a slower ring of burning dust and a wide brown ring of dust along the ground.
     */
    private void blast(GlowBatch world, GlowBatch glare, RochePlan.Impact c, double since) {
        float k = (float) (1.0 - since / 40.0);
        boolean heavy = this.plan.heavy(c);
        double r = c.radius();
        Vec3 at = c.at().add(0.0, 1.0, 0.0);
        glare.billboard(at.add(0.0, r * 0.3, 0.0), r * (heavy ? 2.6 : 2.0) * (0.6 + 0.4 * (1.0 - k)), Shapes.GLOW, 0, HOT, k * k, 0.0);
        if (since < 16.0) {
            float f = (float) (1.0 - since / 16.0);
            world.billboard(at.add(0.0, r * 0.5, 0.0), r * (heavy ? 2.4 : 1.8) * (0.5 + since / 16.0), Shapes.GLOW, 0, FIRE, 0.85F * f, 0.0);
        }
        // (sizes held back after the first look from above: forty-odd rings at once washed the screen white)
        double ring = r * (1.0 + since * 0.28);
        world.flat(at, new Vec3(1.0, 0.0, 0.0), ring, ring, Shapes.SHOCK, 0, ICE, 0.65F * k);
        double rise = r * (heavy ? 5.0 : 3.4) * Math.min(1.0, since / 6.0);
        world.ribbon(at, at.add(0.0, rise, 0.0), Vec3.ZERO, r * 0.6, r * 1.1, 6, Shapes.STREAK, 0, HOT, 0.8F * k);
        double ring2 = r * (0.8 + since * 0.16);
        world.flat(at.add(0.0, 0.5, 0.0), new Vec3(1.0, 0.0, 0.0), ring2, ring2, Shapes.SHOCK, 0, FIRE, 0.45F * k);
        double dust = r * (0.6 + since * 0.4);
        world.flat(at.add(0.0, 0.3, 0.0), new Vec3(1.0, 0.0, 0.0), dust, dust, Shapes.SHOCK, 0, DUST, 0.3F * k);
    }

    // ---- Helpers. --------------------------------------------------------------------------------------------------

    private int count(int n) {
        return n <= 0 ? 0 : Math.max(1, Math.round(n * this.fx.particles));
    }

    private double gauss(double scale) {
        return this.random.nextGaussian() * scale;
    }

    private void particle(ClientLevel level, ParticleOptions options, Vec3 at, double vx, double vy, double vz) {
        level.addParticle(options, true, at.x, at.y, at.z, vx, vy, vz);
    }
}
