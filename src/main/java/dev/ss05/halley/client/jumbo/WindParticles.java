package dev.ss05.halley.client.jumbo;

import dev.ss05.halley.JumboWeather;
import dev.ss05.halley.content.HalleyContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/**
 * JuMBO's wind particles (2026-12-03, the rework; Adam: "the particles feel vanilla but i want the wind to be more
 * realistic like pmweather"): soft dust our own, big and faint, carried by the wind with its gusts and eddies (sheets of
 * it rolling over the land), spiralling up the tornadoes, rising as steam from the fissures; and torn-off bits of the
 * land itself (leaves, grass, soil, wood, stone) tumbling along in it, lifted and dropped by the gusts. None of the
 * game's own slowing down: every one follows the wind tick by tick ({@link JumboFx#eastSpeed}).
 */
public final class WindParticles {
    private static SpriteSet sprites;

    private WindParticles() {
    }

    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(HalleyContent.JUMBO_DUST.get(), set -> {
            sprites = set;
            return (type, level, x, y, z, dx, dy, dz) -> new Dust(level, x, y, z, 3.0F, 0xC9B49A, 0.3F, 60, -1);
        });
    }

    /** A dust (or steam, or spray) puff of this size and colour, carried by the wind; null when it can't be made. */
    public static Dust dust(ClientLevel level, double x, double y, double z, float size, int rgb, float alpha, int life) {
        return add(level, x, y, z, size, rgb, alpha, life, -1);
    }

    /** A puff of a tornado's funnel: it spirals up round tornado {@code twister}. */
    public static Dust funnel(ClientLevel level, double x, double y, double z, float size, int rgb, float alpha, int twister, double ground) {
        Dust dust = add(level, x, y, z, size, rgb, alpha, 200, twister);
        if (dust != null) {
            dust.base = ground;
        }
        return dust;
    }

    private static Dust add(ClientLevel level, double x, double y, double z, float size, int rgb, float alpha, int life, int twister) {
        if (sprites == null) {
            return null;
        }
        Dust dust = new Dust(level, x, y, z, size, rgb, alpha, life, twister);
        Minecraft.getInstance().particleEngine.add(dust);
        return dust;
    }

    /** A bit of the land torn off and tumbling along in the wind. */
    public static void debris(ClientLevel level, double x, double y, double z, BlockState state, float size, double vx, double vy,
                              double vz, int twister) {
        Debris debris = new Debris(level, x, y, z, state, size, twister);
        debris.setParticleSpeed(vx, vy, vz);
        Minecraft.getInstance().particleEngine.add(debris);
    }

    /** Eddies in the wind: a little sideways and up-and-down sway, slowly changing. */
    static double eddyZ(double x, double y, double t, double seed) {
        return Math.sin(x * 0.07 + t * 0.05 + seed) * Math.cos(y * 0.11 - t * 0.03) + 0.5 * Math.sin(x * 0.19 - t * 0.09 + seed * 2.0);
    }

    static double eddyY(double x, double z, double t, double seed) {
        return Math.sin(z * 0.09 - t * 0.06 + seed) * 0.6 + 0.4 * Math.sin(x * 0.13 + t * 0.04);
    }

    // ---- Dust. -------------------------------------------------------------------------------------------------------

    public static final class Dust extends TextureSheetParticle {
        private final float peak;
        private final float spin;
        private final double seed;
        private final int twister;
        private final float grow;
        /** In a funnel: round its axis, height above the ground under it. */
        private double angle;
        private double height;
        private double base;
        /** Rising instead of drifting (steam). */
        private double lift;
        /** Carried at this speed east whatever the wind (the wind front's wall), or NaN. */
        private double fixed = Double.NaN;

        Dust(ClientLevel level, double x, double y, double z, float size, int rgb, float alpha, int life, int twister) {
            super(level, x, y, z);
            this.pickSprite(sprites);
            this.quadSize = size * 0.5F;
            this.setColor((rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F);
            this.peak = alpha;
            this.alpha = 0.0F;
            this.lifetime = life;
            this.hasPhysics = false;
            this.gravity = 0.0F;
            this.friction = 1.0F;
            this.spin = (this.random.nextFloat() - 0.5F) * 0.05F;
            this.roll = this.random.nextFloat() * Mth.TWO_PI;
            this.oRoll = this.roll;
            this.seed = this.random.nextDouble() * 100.0;
            this.twister = twister;
            this.grow = 1.0F + this.random.nextFloat() * 0.012F;
            this.base = y;
        }

        /** Makes it rise slowly instead of drifting along the ground (steam, the spray of the surge). */
        public Dust rising(double speed) {
            this.lift = speed;
            return this;
        }

        /** Carried east at this speed for its whole life (the dust of the wind front's wall, racing with it). */
        public Dust fixedEast(double speed, double up) {
            this.fixed = speed;
            this.xd = speed;
            this.yd = up;
            return this;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        @Override
        public void tick() {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            this.oRoll = this.roll;
            if (this.age++ >= this.lifetime) {
                this.remove();
                return;
            }
            double t = JumboFx.clock();
            if (this.twister >= 0 && this.funnelTick(t)) {
                return;
            }
            boolean fixedNow = !Double.isNaN(this.fixed);
            double east = fixedNow ? this.fixed : JumboFx.eastSpeed(this.x, this.z);
            double grip = fixedNow ? 1.0 : this.lift > 0.0 ? 0.04 : 0.09;
            this.xd += (east * (fixedNow ? 1.0 : 0.92) - this.xd) * grip;
            this.zd += (east * 0.22 * eddyZ(this.x, this.y, t, this.seed) - this.zd) * grip;
            if (!fixedNow) {
                this.yd += (this.lift + east * 0.05 * eddyY(this.x, this.z, t, this.seed) - this.yd) * 0.06;
            }
            this.x += this.xd;
            this.y += this.yd;
            this.z += this.zd;
            this.setPos(this.x, this.y, this.z);
            this.roll += this.spin * (1.0F + (float) Math.min(2.0, east));
            this.quadSize *= this.grow;
            this.fade();
        }

        /** Round and up the funnel; false once the tornado is gone (it then drifts off like any dust). */
        private boolean funnelTick(double t) {
            JumboWeather.Twister tw = JumboFx.twister(this.twister);
            if (tw == null) {
                return false;
            }
            if (this.age == 1) {
                this.angle = Math.atan2(this.z - tw.z(), this.x - tw.x());
                this.height = this.y - this.base;
            }
            double r = tw.radius() * (0.45 + this.height / 38.0);
            this.angle += 0.32 / Math.sqrt(Math.max(1.0, r * 0.5));
            this.height += 0.28 + this.height * 0.008;
            this.x = tw.x() + Math.cos(this.angle) * r;
            this.z = tw.z() + Math.sin(this.angle) * r;
            this.y = this.base + this.height;
            this.setPos(this.x, this.y, this.z);
            this.xd = this.x - this.xo;
            this.zd = this.z - this.zo;
            this.roll += 0.08F;
            if (this.height > 80.0) {
                this.remove();
            }
            this.fade();
            return true;
        }

        private void fade() {
            float k = (float) this.age / this.lifetime;
            this.alpha = this.peak * Math.min(1.0F, k * 6.0F) * Math.min(1.0F, (1.0F - k) * 3.0F);
        }
    }

    // ---- Torn-off bits of the land. -----------------------------------------------------------------------------------

    static final class Debris extends TerrainParticle {
        private final float spin;
        private final double seed;
        private final double weight;
        private final int twister;
        private double angle;
        private double height;
        private double base;

        Debris(ClientLevel level, double x, double y, double z, BlockState state, float size, int twister) {
            super(level, x, y, z, 0.0, 0.0, 0.0, state);
            this.quadSize = size;
            this.lifetime = 70 + this.random.nextInt(70);
            this.hasPhysics = true;
            this.spin = (this.random.nextFloat() - 0.5F) * 0.6F;
            this.seed = this.random.nextDouble() * 100.0;
            // leaves and grass flutter and ride the wind; stone and wood are heavier
            this.weight = state.is(net.minecraft.tags.BlockTags.LEAVES) || !state.isSolid() ? 0.4 : 1.0;
            this.twister = twister;
            this.base = y;
        }

        @Override
        public void tick() {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            this.oRoll = this.roll;
            if (this.age++ >= this.lifetime) {
                this.remove();
                return;
            }
            double t = JumboFx.clock();
            JumboWeather.Twister tw = this.twister >= 0 ? JumboFx.twister(this.twister) : null;
            if (tw != null && this.height < 34.0) {
                if (this.age == 1) {
                    this.angle = Math.atan2(this.z - tw.z(), this.x - tw.x());
                    this.height = this.y - this.base;
                }
                double r = tw.radius() * (0.7 + this.height / 30.0);
                this.angle += 0.38 / Math.sqrt(Math.max(1.0, r * 0.5));
                this.height += 0.35;
                double nx = tw.x() + Math.cos(this.angle) * r;
                double nz = tw.z() + Math.sin(this.angle) * r;
                this.setPos(nx, this.base + this.height, nz);
                this.xd = nx - this.xo;
                this.zd = nz - this.zo;
                this.yd = 0.35;
                this.roll += this.spin;
                return;
            }
            double east = JumboFx.eastSpeed(this.x, this.z) * (1.15 - 0.35 * this.weight);
            double grip = 0.11 - 0.05 * this.weight;
            this.xd += (east - this.xd) * grip;
            this.zd += (east * 0.3 * eddyZ(this.x, this.y, t, this.seed) - this.zd) * grip;
            // the gusts lift it, its weight pulls it down
            this.yd += -0.045 * this.weight + east * 0.03 * (1.2 + eddyY(this.x, this.z, t, this.seed));
            this.yd = Math.max(-1.2, Math.min(0.8, this.yd));
            this.roll += this.spin * (0.3F + (float) Math.abs(this.xd));
            this.move(this.xd, this.yd, this.zd);
            if (this.onGround) {
                this.xd *= 0.6;
                this.zd *= 0.6;
                if (east > 0.6 && this.random.nextFloat() < 0.3F) {
                    this.yd = 0.25 + this.random.nextDouble() * 0.3;
                }
            }
        }
    }
}
