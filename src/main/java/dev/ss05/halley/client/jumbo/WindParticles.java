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

    // ---- Lumps of mountain torn off whole (2026-12-04, Adam: "It also still didnt tear a mountain apart"). ----------

    /** Pieces of torn-off lumps alive now (the particle engine holds at most 16,384 of a kind). */
    private static int lumpPieces;
    private static final int MOST_LUMP_PIECES = 9000;
    /** When the last lump came (the count is started again after a quiet spell, in case the engine dropped some). */
    private static long lastLump;

    /**
     * A lump of mountain the server tore off (and already took out of the world): drawn as one massive piece, hundreds of
     * block-sized bits in its shape (its skin, a few inside) flying off together on one arc and tumbling as one, trailing
     * dust; each bit stops where it hits the ground and crumbles away.
     */
    public static void lump(double x, double y, double z, float radius, double vx, double vy, double vz, BlockState state, int seed) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || state.isAir()) {
            return;
        }
        if (level.getGameTime() - lastLump > 300L || lastLump > level.getGameTime()) {
            lumpPieces = 0;
        }
        lastLump = level.getGameTime();
        Vec3d camera = new Vec3d(minecraft.gameRenderer.getMainCamera().getPosition().x, minecraft.gameRenderer.getMainCamera().getPosition().y,
            minecraft.gameRenderer.getMainCamera().getPosition().z);
        double d = Math.hypot(x - camera.x, z - camera.z);
        net.minecraft.client.ParticleStatus status = minecraft.options.particles().get();
        double quality = status == net.minecraft.client.ParticleStatus.ALL ? 1.0 : status == net.minecraft.client.ParticleStatus.DECREASED ? 0.5 : 0.2;
        int n = (int) Math.round(Math.min(340.0, 5.0 * radius * radius) * quality * Mth.clamp(1.3 - d / 400.0, 0.35, 1.0));
        n = Math.min(n, MOST_LUMP_PIECES - lumpPieces);
        if (n <= 0) {
            return;
        }
        java.util.Random random = new java.util.Random(seed);
        Lump group = new Lump(x, y, z, vx, vy, vz, random);
        for (int i = 0; i < n; i++) {
            // a point on (or, one in six, inside) the lump's squashed, ragged ball
            double u = random.nextDouble() * 2.0 - 1.0;
            double a = random.nextDouble() * Math.PI * 2.0;
            double s = Math.sqrt(1.0 - u * u);
            double rr = radius * (i % 6 == 0 ? Math.cbrt(random.nextDouble()) : 0.82 + 0.18 * random.nextDouble());
            double ox = Math.cos(a) * s * rr;
            double oy = u * rr * 0.77;
            double oz = Math.sin(a) * s * rr;
            Piece piece = new Piece(level, group, ox, oy, oz, state, 0.42F + random.nextFloat() * 0.22F, i == 0);
            minecraft.particleEngine.add(piece);
        }
    }

    /** A plain double vector (the client's camera position, without Minecraft's Vec3 import clash). */
    private record Vec3d(double x, double y, double z) {
    }

    /** The flight of one lump: its middle on a ballistic arc, turning as one. */
    static final class Lump {
        double x;
        double y;
        double z;
        double vx;
        double vy;
        double vz;
        final double ax;
        final double ay;
        final double az;
        final double spin;
        int lastTick = -1;
        int age;

        Lump(double x, double y, double z, double vx, double vy, double vz, java.util.Random random) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            double ax = random.nextDouble() - 0.5;
            double ay = random.nextDouble() - 0.5;
            double az = random.nextDouble() - 0.5;
            double len = Math.sqrt(ax * ax + ay * ay + az * az) + 1.0E-6;
            this.ax = ax / len;
            this.ay = ay / len;
            this.az = az / len;
            this.spin = (0.02 + random.nextDouble() * 0.05) * (random.nextBoolean() ? 1 : -1);
        }

        /** Moves the lump on once a tick (whichever of its pieces ticks first). */
        void step(int tick) {
            if (tick == this.lastTick) {
                return;
            }
            this.lastTick = tick;
            this.age++;
            this.x += this.vx;
            this.y += this.vy;
            this.z += this.vz;
            this.vy -= 0.04;
            this.vx *= 0.985;
            this.vz *= 0.985;
            this.vy *= 0.985;
            // the wind keeps pushing it east while it flies
            this.vx += 0.012 * Math.min(1.0, JumboFx.eastSpeed(this.x, this.z));
        }

        /** Where a piece {@code (ox, oy, oz)} from the middle is now (turned about the lump's axis). */
        double[] place(double ox, double oy, double oz) {
            double th = this.spin * this.age;
            double c = Math.cos(th);
            double s = Math.sin(th);
            double dot = this.ax * ox + this.ay * oy + this.az * oz;
            // Rodrigues: v cos + (k x v) sin + k (k.v)(1 - cos)
            double cx = this.ay * oz - this.az * oy;
            double cy = this.az * ox - this.ax * oz;
            double cz = this.ax * oy - this.ay * ox;
            return new double[]{this.x + ox * c + cx * s + this.ax * dot * (1.0 - c), this.y + oy * c + cy * s + this.ay * dot * (1.0 - c),
                this.z + oz * c + cz * s + this.az * dot * (1.0 - c)};
        }
    }

    static final class Piece extends TerrainParticle {
        private final Lump group;
        private final double ox;
        private final double oy;
        private final double oz;
        private final boolean leader;
        private final float size;
        /** Ticks since it hit the ground (-1: still flying with its lump). */
        private int landed = -1;

        Piece(ClientLevel level, Lump group, double ox, double oy, double oz, BlockState state, float size, boolean leader) {
            super(level, group.x + ox, group.y + oy, group.z + oz, 0.0, 0.0, 0.0, state);
            this.group = group;
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.leader = leader;
            this.size = size;
            this.quadSize = size;
            this.lifetime = 220;
            this.hasPhysics = false;
            this.gravity = 0.0F;
            this.xd = 0.0;
            this.yd = 0.0;
            this.zd = 0.0;
            lumpPieces++;
        }

        @Override
        public void remove() {
            if (!this.removed) {
                lumpPieces--;
            }
            super.remove();
        }

        @Override
        public void tick() {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            if (this.age++ >= this.lifetime) {
                this.remove();
                return;
            }
            if (this.landed >= 0) {
                // on the ground: it crumbles away
                this.landed++;
                this.quadSize = this.size * Math.max(0.0F, 1.0F - this.landed / 40.0F);
                if (this.landed >= 40) {
                    this.remove();
                }
                return;
            }
            this.group.step((int) (this.level.getGameTime() & 0x7FFFFFFF));
            double[] p = this.group.place(this.ox, this.oy, this.oz);
            net.minecraft.core.BlockPos at = net.minecraft.core.BlockPos.containing(p[0], p[1] - 0.4, p[2]);
            if (this.group.vy < 0.0 && !this.level.getBlockState(at).getCollisionShape(this.level, at).isEmpty()) {
                this.landed = 0;
                return;
            }
            this.setPos(p[0], p[1], p[2]);
            // the leading piece trails a plume of the lump's dust while it climbs and falls
            if (this.leader && this.group.age % 2 == 0 && this.group.age < 90) {
                Dust dust = WindParticles.dust(this.level, this.group.x, this.group.y, this.group.z, 6.0F + this.random.nextFloat() * 6.0F,
                    0x9C8E7E, 0.35F, 50 + this.random.nextInt(30));
                if (dust != null) {
                    dust.setParticleSpeed(this.group.vx * 0.3, 0.02, this.group.vz * 0.3);
                }
            }
        }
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
        private float grow;
        /** Storm scud high up: carried by {@link JumboFx#scudSpeed} (2026-12-04). */
        private boolean scud;
        /** In a funnel: round its axis, height above the ground under it. */
        private double angle;
        private double height;
        private double base;
        /** Rising instead of drifting (steam). */
        private double lift;
        /** Carried at this speed east whatever the wind (the wind front's wall), or NaN. */
        private double fixed = Double.NaN;
        /** Moving on its own whatever the wind (sea spray, a jet of dust: round 5), slowing a little, falling this much a tick. */
        private boolean carried;
        private double fall;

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

        /** Makes it a low storm cloud: it keeps its size and height, and is carried as the storm's scud. */
        public Dust scud() {
            this.scud = true;
            this.grow = 1.0F;
            return this;
        }

        /** Carried east at this speed for its whole life (the dust of the wind front's wall, racing with it). */
        public Dust fixedEast(double speed, double up) {
            this.fixed = speed;
            this.xd = speed;
            this.yd = up;
            return this;
        }

        /** Moves it on its own at this speed (sea spray, a jet of dust), slowing a little and falling by {@code fall} a tick. */
        public Dust carried(double vx, double vy, double vz, double fall) {
            this.carried = true;
            this.xd = vx;
            this.yd = vy;
            this.zd = vz;
            this.fall = fall;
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
            if (this.carried) {
                this.yd -= this.fall;
                this.xd *= 0.97;
                this.zd *= 0.97;
                this.x += this.xd;
                this.y += this.yd;
                this.z += this.zd;
                this.setPos(this.x, this.y, this.z);
                this.roll += this.spin;
                this.quadSize *= this.grow;
                this.fade();
                return;
            }
            boolean fixedNow = !Double.isNaN(this.fixed);
            double east = fixedNow ? this.fixed : this.scud ? JumboFx.scudSpeed(this.x, this.z) : JumboFx.eastSpeed(this.x, this.z);
            double grip = fixedNow ? 1.0 : this.scud ? 0.06 : this.lift > 0.0 ? 0.04 : 0.09;
            this.xd += (east * (fixedNow ? 1.0 : 0.92) - this.xd) * grip;
            this.zd += (east * (this.scud ? 0.05 : 0.22) * eddyZ(this.x, this.y, t, this.seed) - this.zd) * grip;
            if (!fixedNow && !this.scud) {
                this.yd += (this.lift + east * 0.05 * eddyY(this.x, this.z, t, this.seed) - this.yd) * 0.06;
            }
            this.x += this.xd;
            this.y += this.yd;
            this.z += this.zd;
            this.setPos(this.x, this.y, this.z);
            // (the scud's big puffs turn only slowly)
            this.roll += this.spin * (this.scud ? 0.15F : 1.0F + (float) Math.min(2.0, east));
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
            // 2026-12-18 (Fable, round 5; Adam: "make tornados a bit more frequent and a bit larger"): the funnel stands 70
            // high (was 55, JumboFx.stormTick), so its puffs go on up to 100 (was 80) before they are let go
            if (this.height > 100.0) {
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
