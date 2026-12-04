package dev.ss05.halley.client.jumbo;

import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.content.HalleyContent;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03B JuMBO, part 1, on a client: what is heard and felt on the land (docs/2.0.0-PLAN.md, stage 3). The giant is
 * drawn in the sky by {@link JumboSky}; here: a very low drone as it comes, the whole sky lurching (a rumble and a
 * shake), the deep thud as the sun stops, the wind from the west (its roar, dust and torn leaves flying east), the
 * jolts, the remote at its limit, the pale flash as JuMBO is locked in time. Its sounds are the addon's others (and the
 * game's wind), pitched down, until it has its own (stage 5). It talks to the remote through Luna's {@link MoonFx.Host}.
 */
public final class JumboFx {
    private static final List<JumboFx> ACTIVE = new ArrayList<>();
    /** The pale flash at the lock. */
    private static final int PALE = 0xDDE6F0;

    public final boolean mine;
    /** Where the caster stood: the wind front is measured from here. */
    public final Vec3 origin;
    private final MoonFx.Host host;
    /** JuMBOs ended before this one began (see keep). */
    private final int endsAtStart = JumboState.ends();
    private final RandomSource random;
    private final float particles;
    private int lastWindSound = -1000;
    private final int casterId;
    /** The next gust's kick, and whether the wind front has passed the camera yet. */
    private int nextGust;
    private boolean frontPassed;
    private boolean inhaled;
    /** The strike's seed (the storm's tornadoes and fissures are worked out from it, as on the server). */
    private final long seed;
    private final List<dev.ss05.halley.JumboWeather.Fissure> fissures;
    /** The plan tick of the last client tick. */
    private double nowT;

    public JumboFx(MoonFx.Host host, int casterId, Vec3 origin, long seed) {
        this.host = host;
        this.origin = origin;
        this.casterId = casterId;
        Minecraft minecraft = Minecraft.getInstance();
        this.mine = minecraft.player != null && minecraft.player.getId() == casterId;
        this.random = RandomSource.create(seed);
        this.seed = seed;
        this.fissures = new ArrayList<>(dev.ss05.halley.JumboWeather.fissures(seed, origin));
        ParticleStatus status = minecraft.options.particles().get();
        this.particles = status == ParticleStatus.ALL ? 1.0F : status == ParticleStatus.DECREASED ? 0.45F : 0.12F;
        ACTIVE.add(this);
    }

    public static List<JumboFx> active() {
        return ACTIVE;
    }

    /** The newest JuMBO on this client (one per server), or null. */
    @Nullable
    public static JumboFx current() {
        return ACTIVE.isEmpty() ? null : ACTIVE.get(ACTIVE.size() - 1);
    }

    public static void clearAll() {
        ACTIVE.clear();
        JumboState.clear();
        FarLandHold.want(false);
    }

    public void removed() {
        ACTIVE.remove(this);
        if (ACTIVE.isEmpty()) {
            FarLandHold.want(false);
        }
    }

    /** A fissure the server tore open next to a player (its own, or another's): drawn running like the others. */
    public static void fissureNear(dev.ss05.halley.JumboWeather.Fissure fissure) {
        JumboFx fx = current();
        if (fx != null) {
            fx.fissures.add(fissure);
        }
    }

    /** The strike's clock (ticks since the cast, at the remote's speed slider). */
    public float time(float partial) {
        return this.host.clock(partial);
    }

    /** Whether The Shooting Star should keep it: while JuMBO is held or passing, or its timeline isn't over. */
    public boolean keep() {
        // retired once the server says a JuMBO ended after this one began (Codex C7: it came back after LET IT PASS)
        if (JumboState.ends() != this.endsAtStart) {
            return false;
        }
        return JumboState.phase() != JumboState.NONE || this.time(0.0F) <= JumboPlan.DURATION;
    }

    public boolean finished(float partial) {
        return !this.keep();
    }

    /** The wind's strength here now (0 to 1), as the server works it out. */
    public double wind(double t, double x) {
        int phase = JumboState.skyPhase();
        if (phase == JumboState.HELD) {
            return JumboPlan.wind(JumboPlan.LOCK + JumboState.sinceLock(), Double.NEGATIVE_INFINITY);
        }
        if (phase == JumboState.PASSING) {
            return JumboPlan.BREEZE * Math.max(0.0, 1.0 - JumboState.sincePass() / JumboPlan.WIND_DIES);
        }
        return t > JumboPlan.LOCK + 60 ? 0.0 : JumboPlan.wind(t, x - this.origin.x);
    }

    // ---- Sounds and particles, tick by tick. ----------------------------------------------------------------------

    public void tick(Minecraft minecraft, ClientLevel level, int t) {
        this.nowT = t;
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        Vec3 sky = camera.add(JumboPlan.direction(Math.min(t, JumboPlan.LOCK)).scale(60.0));
        if (t == JumboPlan.PRESS && this.mine) {
            SoundEvent press = this.host.remoteSound(true);
            if (press != null) {
                this.play(press, camera, 0.06F, 1.0F);
            }
        }
        // the far drone as it comes (and animals going quiet: nothing to do for that, it is how it feels)
        if (t == JumboPlan.DRONE || t == JumboPlan.DRONE + 150 || t == JumboPlan.DRONE + 300) {
            this.play(HalleyContent.ROCHE_HUM.get(), sky, 0.7F, 0.5F);
        }
        if (t == JumboPlan.BRAKE) {
            this.play(HalleyContent.ROCHE_GROAN.get(), sky, 0.7F, 0.55F);
        }
        // the whole sky lurches, then stops dead
        if (t == JumboPlan.LURCH) {
            this.play(HalleyContent.MOON_RUMBLE.get(), camera, 0.9F, 0.6F);
        }
        // the hard hits (2.0.0, Adam: "kinda too little screenshake"; his pick "Hard hits + steady rumble"): The Shooting
        // Star's own camera kick at the sky stopping, each jolt and the lock, on top of the screen shake in screen()
        if (t == JumboPlan.IMPACT) {
            this.play(HalleyContent.ROCHE_IMPACT.get(), camera.add(0.0, 30.0, 0.0), 1.2F, 0.55F);
            this.play(HalleyContent.MOON_SHOCKWAVE.get(), camera, 0.6F, 0.6F);
            this.host.shake(camera, 0.6F, 1.0E9);
        }
        for (int jolt : JumboPlan.JOLTS) {
            if (t == jolt) {
                this.play(HalleyContent.MOON_DEBRIS.get(), camera.add(-12.0, 2.0, 0.0), 0.7F, 0.7F + this.random.nextFloat() * 0.1F);
                this.play(HalleyContent.ROCHE_GROAN.get(), sky, 0.5F, 0.7F);
                // 2.0.0 round 2 (Adam: "more explosive"): each later blast a boom of its own (the first is the shockwave)
                if (jolt != JumboPlan.JOLTS[0]) {
                    this.play(HalleyContent.ROCHE_IMPACT.get(), camera.add(-30.0, 6.0, 0.0), 0.7F, 0.6F + this.random.nextFloat() * 0.08F);
                }
                this.host.shake(camera, 0.5F, 1.0E9);
            }
        }
        if (t == JumboPlan.LOCK) {
            this.host.shake(camera, 0.5F, 1.0E9);
        }
        // the remote at its limit (for the caster): crackles coming faster
        if (this.mine && t >= JumboPlan.OVERLOAD && t < JumboPlan.LOCK) {
            int every = Math.max(3, 20 - (t - JumboPlan.OVERLOAD) / 9);
            if (t % every == 0) {
                this.play(HalleyContent.ROCHE_CRACK.get(), camera, 0.25F, 1.4F + this.random.nextFloat() * 0.4F);
            }
        }
        // the lock: a clunk, a held chime
        if (t == JumboPlan.LOCK) {
            this.play(HalleyContent.MOON_SETTLE.get(), camera, 0.8F, 0.7F);
            this.play(HalleyContent.ROCHE_RING.get(), sky, 0.9F, 0.6F);
        }
        // 2.0.0 (Adam: "an indicator that the remote froze jumbo"): a stream of pale light from the caster's remote up to
        // the giant as the lock takes hold
        if (t >= JumboPlan.LOCK - 6 && t < JumboPlan.LOCK + 26) {
            net.minecraft.world.entity.Entity caster = level.getEntity(this.casterId);
            Vec3 from = caster != null ? caster.getEyePosition().add(caster.getLookAngle().scale(0.6)).add(0.0, -0.3, 0.0) : this.origin.add(0.0, 1.4, 0.0);
            Vec3 up = JumboPlan.direction(JumboPlan.LOCK);
            int n = this.count(t < JumboPlan.LOCK ? 2 : 7);
            for (int i = 0; i < n; i++) {
                double s = 2.2 + this.random.nextDouble() * 0.8;
                Vec3 jitter = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).scale(0.04);
                level.addParticle(ParticleTypes.END_ROD, true, from.x, from.y, from.z, up.x * s + jitter.x, up.y * s + jitter.y, up.z * s + jitter.z);
            }
            if (t == JumboPlan.LOCK) {
                level.addParticle(ParticleTypes.FLASH, true, from.x, from.y, from.z, 0.0, 0.0, 0.0);
            }
        }
        this.stormTick(level, camera, t);
        this.quakeTick(level, camera, t);
        this.cloudsTick(camera, t);
        this.scudTick(level, camera, t);
        if (this == current()) {
            // the setting (on by default): Distant Horizons' far land held back while the land is torn up
            FarLandHold.want(t >= JumboPlan.LURCH && t < JumboPlan.FULL_WIND_END && JumboState.skyPhase() != JumboState.PASSING);
        }
        this.windTick(minecraft, level, camera, t);
    }

    /**
     * The wind: its roar, and what it carries east past the camera when it is out in the open. 2.0.0 (Adam, 2026-11-29:
     * "the wind should visibly be powerful and the particles are too simple", his picks "Debris sheets in the sky" and
     * "Shockwave on the front"): four layers, each faster than the last: near (leaves, grass, snow or sand, dust), debris
     * (chunks of wood, ground and stone), far haze (big slow-fading dust clouds racing across), and sheets (tight streams
     * of leaves and dirt shooting across the sky together, read as streaks); plus the wall of the wind front itself.
     */
    private void windTick(Minecraft minecraft, ClientLevel level, Vec3 camera, int t) {
        this.frontTick(minecraft, level, camera, t);
        double w = this.wind(t, camera.x);
        if (w <= 0.03) {
            return;
        }
        if (t - this.lastWindSound >= 90) {
            this.lastWindSound = t;
            this.play(SoundEvents.ELYTRA_FLYING, camera.add(-14.0, 3.0, 0.0), (float) (1.0 * w), 0.6F);
            this.play(SoundEvents.ELYTRA_FLYING, camera.add(-30.0, 8.0, 6.0), (float) (0.8 * w), 0.45F);
        }
        // gusts: a kick of the camera and a howl now and then while the wind is strong (his pick "Hard hits + steady rumble")
        if (w > 0.4 && t >= this.nextGust) {
            this.nextGust = t + 22 + this.random.nextInt(50);
            this.host.shake(camera, (float) (0.22 * w), 1.0E9);
            this.play(HalleyContent.MOON_RUMBLE.get(), camera.add(-20.0, 4.0, 0.0), (float) (0.35 * w), 0.8F + this.random.nextFloat() * 0.2F);
        }
        // the steady rumble of it, felt through the ground
        this.host.shake(camera, (float) (0.035 * w), 1.0E9);
        if (!level.canSeeSky(BlockPos.containing(camera))) {
            return;
        }
        // 2026-12-03, the rework (Adam: "the particles feel vanilla but i want the wind to be more realistic like pmweather"):
        // our own dust in sheets rolling over the land, thickest in the gusts (bands of harder wind rolling east), the land's
        // own bits tumbling along in it (lifted and dropped by the gusts), fine dust close by, and streaks (drawn, render)
        BlockPos at = BlockPos.containing(camera);
        boolean cold = level.getBiome(at).value().coldEnoughToSnow(at);
        int groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()) - 1;
        net.minecraft.world.level.block.state.BlockState under = level.getBlockState(new BlockPos(at.getX(), groundY, at.getZ()));
        boolean sandy = under.is(net.minecraft.tags.BlockTags.SAND);
        int tint = cold ? 0xE2E7EC : sandy ? 0xD8C18F : 0xB39A7C;
        net.minecraft.world.level.block.state.BlockState soil = under.isAir() || !under.getFluidState().isEmpty()
            ? Blocks.DIRT.defaultBlockState() : under;
        net.minecraft.world.level.block.state.BlockState[] bits = {Blocks.OAK_LEAVES.defaultBlockState(), Blocks.BIRCH_LEAVES.defaultBlockState(),
            Blocks.SHORT_GRASS.defaultBlockState(), soil, soil, Blocks.DIRT.defaultBlockState(), Blocks.OAK_LOG.defaultBlockState(),
            Blocks.SPRUCE_PLANKS.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), Blocks.GRAVEL.defaultBlockState(),
            cold ? Blocks.SNOW_BLOCK.defaultBlockState() : sandy ? Blocks.SAND.defaultBlockState() : Blocks.OAK_LEAVES.defaultBlockState()};
        double top = dev.ss05.halley.JumboWeather.TOP_SPEED;
        // 1. sheets: banks of big faint puffs set down upwind and low, kept where the gusts are (so they come in bands)
        for (int i = 0; i < this.count((int) Math.round(14.0 * w)); i++) {
            double px = camera.x - 80.0 + this.random.nextDouble() * 70.0;
            double pz = camera.z - 70.0 + this.random.nextDouble() * 140.0;
            double g = dev.ss05.halley.JumboWeather.gust(t, px, pz);
            if (this.random.nextDouble() > g - 0.45) {
                continue;
            }
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, Mth.floor(px), Mth.floor(pz));
            double up = this.random.nextDouble();
            WindParticles.Dust d = WindParticles.dust(level, px, gy + up * up * 16.0, pz, 5.0F + this.random.nextFloat() * 7.0F,
                this.shade(tint), 0.1F + 0.16F * (float) w, 80 + this.random.nextInt(60));
            if (d != null) {
                d.setParticleSpeed(top * w * g * 0.85, 0.0, 0.0);
            }
        }
        // 2. fine dust right round the camera
        for (int i = 0; i < this.count((int) Math.round(12.0 * w)); i++) {
            Vec3 p = camera.add(-24.0 + this.random.nextDouble() * 30.0, -2.5 + this.random.nextDouble() * 8.0, -16.0 + this.random.nextDouble() * 32.0);
            WindParticles.Dust d = WindParticles.dust(level, p.x, p.y, p.z, 1.0F + this.random.nextFloat() * 1.8F, this.shade(tint),
                0.18F + 0.15F * (float) w, 30 + this.random.nextInt(25));
            if (d != null) {
                d.setParticleSpeed(top * w, 0.0, 0.0);
            }
        }
        // 3. the land's own bits tumbling past (leaves fluttering, soil, splinters, stones)
        for (int i = 0; i < this.count((int) Math.round(20.0 * w)); i++) {
            Vec3 p = camera.add(-34.0 + this.random.nextDouble() * 36.0, -2.0 + this.random.nextDouble() * 10.0, -22.0 + this.random.nextDouble() * 44.0);
            net.minecraft.world.level.block.state.BlockState bit = bits[this.random.nextInt(bits.length)];
            WindParticles.debris(level, p.x, p.y, p.z, bit, 0.07F + this.random.nextFloat() * 0.13F, top * w, 0.1, 0.0, -1);
        }
        // 4. in the hardest gusts, bigger chunks lifted off the ground and thrown along
        if (dev.ss05.halley.JumboWeather.gust(t, camera.x, camera.z) > 1.1) {
            for (int i = 0; i < this.count((int) Math.round(4.0 * w)); i++) {
                Vec3 p = camera.add(-30.0 + this.random.nextDouble() * 24.0, 0.0, -18.0 + this.random.nextDouble() * 36.0);
                int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, Mth.floor(p.x), Mth.floor(p.z));
                WindParticles.debris(level, p.x, gy + 0.3, p.z, bits[3 + this.random.nextInt(bits.length - 3)], 0.22F + this.random.nextFloat() * 0.2F,
                    top * w * 0.7, 0.45 + this.random.nextDouble() * 0.4, (this.random.nextDouble() - 0.5) * 0.2, -1);
            }
        }
        // spray and foam whipped off water near the camera
        for (int i = 0; i < this.count((int) Math.round(6.0 * w)); i++) {
            int x = at.getX() - 20 + this.random.nextInt(32);
            int z = at.getZ() - 16 + this.random.nextInt(32);
            int wy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            if (!level.getFluidState(new BlockPos(x, wy, z)).is(net.minecraft.tags.FluidTags.WATER)) {
                continue;
            }
            WindParticles.Dust d = WindParticles.dust(level, x + this.random.nextDouble(), wy + 1.2, z + this.random.nextDouble(),
                1.5F + this.random.nextFloat() * 2.0F, 0xF2F7FA, 0.3F, 30 + this.random.nextInt(20));
            if (d != null) {
                d.setParticleSpeed(top * w, 0.1, 0.0);
            }
        }
        this.streaksTick(camera, w);
    }

    // ---- The rework's storm (2026-12-03): tornadoes, the quake's fissures, the flung moon, the surge. --------------

    /** A tint a little lighter or darker, so the dust is never all one colour. */
    private int shade(int rgb) {
        float k = 0.88F + this.random.nextFloat() * 0.2F;
        int r = Math.min(255, Math.round((rgb >> 16 & 0xFF) * k));
        int g = Math.min(255, Math.round((rgb >> 8 & 0xFF) * k));
        int b = Math.min(255, Math.round((rgb & 0xFF) * k));
        return r << 16 | g << 8 | b;
    }

    private void stormTick(ClientLevel level, Vec3 camera, int t) {
        if (JumboState.skyPhase() == JumboState.PASSING) {
            return;
        }
        // tornadoes: a funnel of dust spiralling up from its foot, the land's bits whirling round it, its roar (2026-12-04:
        // on past the freeze, as long as the wind)
        for (int i = 0; i < dev.ss05.halley.JumboWeather.TWISTERS; i++) {
            dev.ss05.halley.JumboWeather.Twister tw = dev.ss05.halley.JumboWeather.twister(this.seed, this.origin, i, t);
            if (tw == null) {
                continue;
            }
            double d = Math.hypot(tw.x() - camera.x, tw.z() - camera.z);
            if (d > 340.0) {
                continue;
            }
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, Mth.floor(tw.x()), Mth.floor(tw.z()));
            for (int n = 0; n < this.count((int) Math.round(18.0 * tw.strength()) + 3); n++) {
                double a = this.random.nextDouble() * Math.PI * 2.0;
                double h = this.random.nextDouble();
                h = h * h * 55.0;
                double r = tw.radius() * (0.45 + h / 38.0) * (0.8 + 0.3 * this.random.nextDouble());
                WindParticles.funnel(level, tw.x() + Math.cos(a) * r, gy + h, tw.z() + Math.sin(a) * r, 3.5F + this.random.nextFloat() * 5.0F,
                    this.shade(0x6F655A), 0.12F + 0.38F * (float) tw.strength(), i, gy);
            }
            net.minecraft.world.level.block.state.BlockState soil = level.getBlockState(new BlockPos(Mth.floor(tw.x()), gy - 1, Mth.floor(tw.z())));
            if (soil.isAir() || !soil.getFluidState().isEmpty()) {
                soil = Blocks.DIRT.defaultBlockState();
            }
            for (int n = 0; n < this.count((int) Math.round(7.0 * tw.strength()) + 1); n++) {
                double a = this.random.nextDouble() * Math.PI * 2.0;
                double r = tw.radius() * (0.6 + 0.5 * this.random.nextDouble());
                WindParticles.debris(level, tw.x() + Math.cos(a) * r, gy + 0.5, tw.z() + Math.sin(a) * r,
                    n % 3 == 0 ? Blocks.OAK_LEAVES.defaultBlockState() : soil, 0.15F + this.random.nextFloat() * 0.2F, 0.0, 0.3, 0.0, i);
            }
            if ((t + i * 13) % 40 == 0 && d < 220.0) {
                Vec3 foot = new Vec3(tw.x(), gy + 4.0, tw.z());
                float near = (float) (1.0 - d / 220.0);
                this.play(SoundEvents.ELYTRA_FLYING, foot, 1.8F * near * (float) tw.strength(), 0.32F);
                this.play(HalleyContent.MOON_RUMBLE.get(), foot, 0.9F * near, 0.45F + this.random.nextFloat() * 0.1F);
            }
            if (d < 45.0) {
                this.host.shake(camera, (float) (0.08 * (1.0 - d / 45.0) * tw.strength()), 1.0E9);
            }
        }
        // the quake: fissures tearing open with a crack, a roar and a jolt, running out from their middle across the land
        // (2026-12-04, Adam: "make the fissures more noticeable and arrive more clearly"): at each running tip the ground
        // bursts, its blocks thrown up, dust rolling off, a grinding crack every few ticks; steam pouring out behind
        for (dev.ss05.halley.JumboWeather.Fissure f : this.fissures) {
            Vec3 mid = f.at(0.5);
            double d = Math.hypot(mid.x - camera.x, mid.z - camera.z);
            if (t == f.opens() && d < 500.0) {
                float near = (float) (1.0 - d / 500.0);
                Vec3 sound = new Vec3(mid.x, camera.y, mid.z);
                this.play(HalleyContent.MOON_TEAR.get(), sound, 1.8F * near + 0.4F, 0.45F + this.random.nextFloat() * 0.1F);
                this.play(HalleyContent.MOON_AFTERSHOCK.get(), camera, 1.0F * near + 0.25F, 0.55F);
                this.play(HalleyContent.ROCHE_GROAN.get(), sound, 0.9F * near + 0.2F, 0.45F);
                this.host.shake(camera, 0.3F + 0.6F * near, 1.0E9);
            }
            double open = f.open(t);
            if (open <= 0.0 || d > 320.0) {
                continue;
            }
            if (open < 1.0) {
                // the ground shaking under the camera while one tears open near it
                if (d < 160.0 && t % 6 == 0) {
                    this.host.shake(camera, (float) (0.12 * (1.0 - d / 160.0)), 1.0E9);
                }
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 tip = f.at(0.5 + side * open * 0.5);
                    int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(tip.x), Mth.floor(tip.z));
                    net.minecraft.world.level.block.state.BlockState ground = level.getBlockState(new BlockPos(Mth.floor(tip.x), gy - 1, Mth.floor(tip.z)));
                    if (!ground.getFluidState().isEmpty()) {
                        continue;
                    }
                    if (ground.isAir()) {
                        ground = Blocks.DIRT.defaultBlockState();
                    }
                    for (int n = 0; n < this.count(9); n++) {
                        WindParticles.debris(level, tip.x + this.random.nextGaussian() * 1.5, gy + 0.3, tip.z + this.random.nextGaussian() * 1.5, ground,
                            0.18F + this.random.nextFloat() * 0.25F, this.random.nextGaussian() * 0.25, 0.55 + this.random.nextDouble() * 0.6,
                            this.random.nextGaussian() * 0.25, -1);
                    }
                    for (int n = 0; n < this.count(3); n++) {
                        WindParticles.Dust puff = WindParticles.dust(level, tip.x + this.random.nextGaussian() * 2.0, gy + 0.5 + this.random.nextDouble() * 2.0,
                            tip.z + this.random.nextGaussian() * 2.0, 4.0F + this.random.nextFloat() * 5.0F, this.shade(0x8F8170), 0.45F, 50 + this.random.nextInt(40));
                        if (puff != null) {
                            puff.rising(0.06 + this.random.nextDouble() * 0.06);
                        }
                    }
                    if ((t + side) % 5 == 0 && d < 300.0) {
                        this.play(HalleyContent.MOON_DEBRIS.get(), new Vec3(tip.x, gy, tip.z), 0.6F, 0.5F + this.random.nextFloat() * 0.15F);
                    }
                }
            }
            // steam for a minute after it opens
            if (d > 160.0 || t - f.opens() > 1200) {
                continue;
            }
            for (int n = 0; n < this.count(5); n++) {
                Vec3 p = f.at(0.5 + (this.random.nextDouble() - 0.5) * open);
                int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, Mth.floor(p.x), Mth.floor(p.z));
                BlockPos below = new BlockPos(Mth.floor(p.x), gy - 1, Mth.floor(p.z));
                // never off water (the fissure isn't cut there: 2026-12-04, the "glowing stuff" over the sea)
                net.minecraft.world.level.material.FluidState fluid = level.getFluidState(below);
                if (fluid.is(net.minecraft.tags.FluidTags.WATER)) {
                    continue;
                }
                boolean lava = fluid.is(net.minecraft.tags.FluidTags.LAVA);
                WindParticles.Dust steam = WindParticles.dust(level, p.x, gy - 1.0, p.z, 2.5F + this.random.nextFloat() * 3.5F,
                    lava ? 0xE6DFD8 : 0xF3F6F8, 0.3F, 60 + this.random.nextInt(40));
                if (steam != null) {
                    steam.rising(0.12 + this.random.nextDouble() * 0.14);
                }
                if (lava && this.random.nextFloat() < 0.35F) {
                    level.addParticle(ParticleTypes.LAVA, p.x, gy - 0.5, p.z, 0.0, 0.0, 0.0);
                }
            }
        }
        // one of JuMBO's moons flung past: a whistle as it comes, a roar and a jolt as it passes closest
        if (t == dev.ss05.halley.JumboWeather.FLING_FROM + 30) {
            this.play(HalleyContent.ROCHE_WHISTLE.get(), camera.add(-40.0, 60.0, 0.0), 1.0F, 0.45F);
        }
        if (t == dev.ss05.halley.JumboWeather.FLING_CLOSEST - 18) {
            this.play(HalleyContent.ROCHE_GROAN.get(), camera.add(0.0, 60.0, 20.0), 1.2F, 0.4F);
            this.play(HalleyContent.MOON_RUMBLE.get(), camera, 1.0F, 0.45F);
        }
        if (t == dev.ss05.halley.JumboWeather.FLING_CLOSEST) {
            this.host.shake(camera, 0.7F, 1.0E9);
        }
        // the surge (2026-12-04, Adam: "the tsunamis and stuff are barely visible"): a roar from the sea, then the water
        // thrown up in walls of spray along every shore near the camera and over the open water, as the server floods the land
        int surge = dev.ss05.halley.JumboWeather.SURGE;
        int surgeEnd = surge + dev.ss05.halley.JumboWeather.SURGE_TICKS;
        if (t == surge - 24) {
            this.play(HalleyContent.MOON_RUMBLE.get(), camera.add(-40.0, 0.0, 0.0), 1.2F, 0.4F);
            this.play(SoundEvents.ELYTRA_FLYING, camera.add(-30.0, 0.0, 0.0), 1.5F, 0.35F);
        }
        // 2026-12-04 round 3 (Adam: "i dont see ... tsunamis and tides"): the wave itself, a wall of white water racing east
        // across the open water near the camera for three seconds before it breaks on the shores
        if (t >= surge - 60 && t < surge + 10) {
            double crest = camera.x - 150.0 + (t - (surge - 60)) * 2.8;
            if (t % 10 == 0) {
                this.play(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, new Vec3(crest, camera.y, camera.z), 1.6F, 0.4F + this.random.nextFloat() * 0.1F);
                this.play(HalleyContent.MOON_RUMBLE.get(), new Vec3(crest, camera.y, camera.z), 1.0F, 0.35F);
            }
            for (int n = 0; n < this.count(70); n++) {
                double z = camera.z - 120.0 + this.random.nextDouble() * 240.0;
                double x = crest - this.random.nextDouble() * 6.0;
                int bx = Mth.floor(x);
                int bz = Mth.floor(z);
                int wy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
                if (!level.getFluidState(new BlockPos(bx, wy, bz)).is(net.minecraft.tags.FluidTags.WATER)) {
                    continue;
                }
                double up = this.random.nextDouble();
                WindParticles.Dust wave = WindParticles.dust(level, x, wy + 0.8 + up * 5.0, z, 5.0F + this.random.nextFloat() * 6.0F,
                    up > 0.6 ? 0xF6FAFC : 0xBFD6E2, 0.55F, 25 + this.random.nextInt(20));
                if (wave != null) {
                    wave.fixedEast(2.8, 0.12 + up * 0.15);
                }
                if (this.random.nextFloat() < 0.4F) {
                    level.addParticle(ParticleTypes.SPLASH, x, wy + 1.1, z, 1.0, 1.0, 0.0);
                }
            }
        }
        if (t >= surge - 10 && t < surgeEnd + 30) {
            BlockPos at = BlockPos.containing(camera);
            float k = t < surge ? 0.3F : t < surgeEnd ? 1.0F : (float) (surgeEnd + 30 - t) / 30.0F;
            for (int n = 0; n < this.count(Math.round(90 * k)); n++) {
                int x = at.getX() - 64 + this.random.nextInt(128);
                int z = at.getZ() - 64 + this.random.nextInt(128);
                int wy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                if (!level.getFluidState(new BlockPos(x, wy, z)).is(net.minecraft.tags.FluidTags.WATER)) {
                    continue;
                }
                // at a shore (land within a few blocks): a tall wall of spray; out on the water: lower, wind-blown
                boolean shore = false;
                for (int dir = 0; dir < 4 && !shore; dir++) {
                    int sx = x + (dir == 0 ? 3 : dir == 1 ? -3 : 0);
                    int sz = z + (dir == 2 ? 3 : dir == 3 ? -3 : 0);
                    int sy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, sx, sz) - 1;
                    shore = sy >= wy && level.getFluidState(new BlockPos(sx, sy, sz)).isEmpty();
                }
                double rise = shore ? 0.25 + this.random.nextDouble() * 0.3 : 0.08 + this.random.nextDouble() * 0.12;
                WindParticles.Dust spray = WindParticles.dust(level, x + this.random.nextDouble(), wy + 1.0, z + this.random.nextDouble(),
                    (shore ? 4.0F : 2.5F) + this.random.nextFloat() * (shore ? 6.0F : 3.0F), 0xF4F8FB, shore ? 0.55F : 0.35F, 40 + this.random.nextInt(30));
                if (spray != null) {
                    spray.rising(rise).setParticleSpeed(0.5 + this.random.nextDouble() * 0.6, rise, (this.random.nextDouble() - 0.5) * 0.3);
                }
                for (int m = 0; m < (shore ? 3 : 1); m++) {
                    level.addParticle(ParticleTypes.SPLASH, x + this.random.nextDouble(), wy + 1.1, z + this.random.nextDouble(), 0.6, 0.8, 0.0);
                }
                if (shore && this.random.nextFloat() < 0.15F) {
                    level.addParticle(ParticleTypes.CLOUD, x + 0.5, wy + 1.5 + this.random.nextDouble() * 2.0, z + 0.5, 0.3, 0.15, 0.0);
                }
            }
            if (t % 8 == 0 && t < surgeEnd) {
                this.play(SoundEvents.GENERIC_SPLASH, camera.add(-12.0 + this.random.nextDouble() * 24.0, 0.0, -12.0 + this.random.nextDouble() * 24.0),
                    1.2F, 0.45F + this.random.nextFloat() * 0.2F);
            }
            if (t == surge || t == surge + 30) {
                this.play(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, camera.add(-20.0, 0.0, 0.0), 1.4F, 0.5F);
                this.play(HalleyContent.MOON_SHOCKWAVE.get(), camera.add(-30.0, 0.0, 0.0), 0.5F, 0.5F);
            }
        }
    }

    // ---- Streaks: the wind itself, thin pale lines racing east, bending in the eddies (drawn). ----------------------

    /** Each: x, y, z, the last x, y, z, age, life, length, width, seed. */
    private final List<double[]> streaks = new ArrayList<>();

    private void streaksTick(Vec3 camera, double w) {
        double t = this.nowT;
        for (java.util.Iterator<double[]> it = this.streaks.iterator(); it.hasNext(); ) {
            double[] s = it.next();
            s[3] = s[0];
            s[4] = s[1];
            s[5] = s[2];
            double east = eastSpeed(s[0], s[2]) * 1.2 + 0.4;
            s[0] += east;
            s[2] += east * 0.25 * WindParticles.eddyZ(s[0], s[1], t, s[10]);
            s[1] += 0.1 * WindParticles.eddyY(s[0], s[2], t, s[10]);
            if (++s[6] > s[7]) {
                it.remove();
            }
        }
        int want = (int) Math.round(90.0 * w * this.particles);
        for (int n = 0; n < 10 && this.streaks.size() < want; n++) {
            Vec3 p = camera.add(-55.0 + this.random.nextDouble() * 60.0, -3.0 + this.random.nextDouble() * 22.0, -45.0 + this.random.nextDouble() * 90.0);
            this.streaks.add(new double[]{p.x, p.y, p.z, p.x, p.y, p.z, 0.0, 14.0 + this.random.nextInt(24), 5.0 + this.random.nextDouble() * 10.0,
                0.03 + this.random.nextDouble() * 0.05, this.random.nextDouble() * 100.0});
        }
    }

    private void streaks(dev.ss05.halley.client.render.GlowBatch world, float partial) {
        for (double[] s : this.streaks) {
            double k = Mth.clamp((s[6] + partial) / s[7], 0.0, 1.0);
            float a = (float) (Math.sin(Math.PI * k) * 0.3);
            Vec3 head = new Vec3(Mth.lerp(partial, s[3], s[0]), Mth.lerp(partial, s[4], s[1]), Mth.lerp(partial, s[5], s[2]));
            Vec3 tail = head.add(-s[8], 0.0, 0.0);
            Vec3 bend = new Vec3(0.0, 0.5 * Math.sin(s[10] + k * 3.0), 0.9 * Math.cos(s[10] + k * 2.0));
            world.ribbon(head, tail, bend, s[9], s[9] * 0.2, 5, dev.ss05.halley.client.render.Shapes.STREAK, 0, 0xEEF3F8, a);
        }
    }

    // ---- Shared with the wind's particles, the clouds and the land's light. ------------------------------------------

    /** The newest JuMBO's plan tick, as of its last client tick. */
    public static double clock() {
        JumboFx fx = current();
        return fx == null ? 0.0 : fx.nowT;
    }

    /** How fast the wind carries things east here (blocks a tick), gusts included; 0 with no JuMBO. */
    public static double eastSpeed(double x, double z) {
        JumboFx fx = current();
        if (fx == null) {
            return 0.0;
        }
        double w = fx.wind(fx.nowT, x);
        return w <= 0.0 ? 0.0 : w * dev.ss05.halley.JumboWeather.TOP_SPEED * dev.ss05.halley.JumboWeather.gust(fx.nowT, x, z);
    }

    /** Tornado {@code i} of the newest JuMBO now, or null. */
    @Nullable
    public static dev.ss05.halley.JumboWeather.Twister twister(int i) {
        JumboFx fx = current();
        return fx == null || JumboState.skyPhase() == JumboState.PASSING ? null
            : dev.ss05.halley.JumboWeather.twister(fx.seed, fx.origin, i, fx.nowT);
    }

    /**
     * How far the wind has pushed the game's clouds east (blocks; 2026-12-03, Adam: "it should push clouds in a realistic
     * way aswell"): they speed up as the wind reaches the camera, race east in its gusts, and slow with the breeze. Read
     * by the cloud drawing ({@code LevelRendererCloudMixin}); shader packs that draw clouds of their own aren't moved.
     */
    public static double cloudShift(float partial) {
        return Mth.lerp(partial, cloudPrev, cloudShift);
    }

    private static double cloudShift;
    private static double cloudPrev;
    private static double cloudSpeed;

    private void cloudsTick(Vec3 camera, int t) {
        if (this != current()) {
            return;
        }
        // 2026-12-04 (Adam: "clouds arent noticeably different, make them race faster"): up to about 8 blocks a tick in
        // the gusts (was 3), picking up speed in two or three seconds (was eight), and shoved hard as the shockwave passes
        double target = 2.6 * dev.ss05.halley.JumboWeather.TOP_SPEED * this.wind(t, camera.x) * dev.ss05.halley.JumboWeather.gust(t, camera.x, camera.z);
        cloudSpeed += (target - cloudSpeed) * 0.05;
        cloudPrev = cloudShift;
        cloudShift += cloudSpeed;
    }

    /**
     * The earthquake as the sky stops (2026-12-04, Adam: "i dont see fissures cracks earthquakes"): for four seconds the
     * ground heaves under the camera (a hard shake, deep rumbles), and all round it the ground bursts, its own blocks thrown
     * up and dust rolling off; a shorter one with the second blast.
     */
    private void quakeTick(ClientLevel level, Vec3 camera, int t) {
        if (JumboState.skyPhase() != JumboState.NONE) {
            return;
        }
        int since = t - (JumboPlan.IMPACT + 4);
        int since2 = t - JumboPlan.JOLTS[1];
        double k = since >= 0 && since < 80 ? 1.0 - since / 80.0 : since2 >= 0 && since2 < 40 ? 0.6 * (1.0 - since2 / 40.0) : 0.0;
        if (k <= 0.0) {
            return;
        }
        if (since == 0 || since2 == 0) {
            this.play(HalleyContent.MOON_AFTERSHOCK.get(), camera, 1.4F, 0.45F);
            this.play(HalleyContent.MOON_TEAR.get(), camera.add(0.0, -6.0, 0.0), 1.2F, 0.4F);
        }
        if (t % 9 == 0) {
            this.play(HalleyContent.MOON_RUMBLE.get(), camera.add(this.random.nextGaussian() * 8.0, -4.0, this.random.nextGaussian() * 8.0),
                (float) (0.6 + 0.6 * k), 0.4F + this.random.nextFloat() * 0.15F);
        }
        if (t % 3 == 0) {
            this.host.shake(camera, (float) (0.25 * k), 1.0E9);
        }
        BlockPos at = BlockPos.containing(camera);
        for (int n = 0; n < this.count((int) Math.round(14.0 * k)); n++) {
            int x = at.getX() - 26 + this.random.nextInt(52);
            int z = at.getZ() - 26 + this.random.nextInt(52);
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            net.minecraft.world.level.block.state.BlockState ground = level.getBlockState(new BlockPos(x, gy - 1, z));
            if (ground.isAir() || !ground.getFluidState().isEmpty() || Math.abs(gy - camera.y) > 30.0) {
                continue;
            }
            for (int m = 0; m < 3; m++) {
                WindParticles.debris(level, x + this.random.nextDouble(), gy + 0.2, z + this.random.nextDouble(), ground,
                    0.15F + this.random.nextFloat() * 0.25F, this.random.nextGaussian() * 0.1, 0.35 + this.random.nextDouble() * 0.45,
                    this.random.nextGaussian() * 0.1, -1);
            }
            if (this.random.nextFloat() < 0.5F) {
                WindParticles.Dust puff = WindParticles.dust(level, x + 0.5, gy + 0.6, z + 0.5, 2.5F + this.random.nextFloat() * 3.0F,
                    this.shade(0x9A8C7A), 0.35F, 40 + this.random.nextInt(30));
                if (puff != null) {
                    puff.rising(0.04 + this.random.nextDouble() * 0.05);
                }
            }
        }
    }

    /**
     * Low storm clouds (scud) racing east under the cloud deck, the storm's own so that they move with any shader pack
     * (2026-12-04, Adam: "make them race faster and make the initial shockwave visibly push them in the distance"): from a
     * little before the sky stops they drift slowly; as the shockwave crosses the sky the ones it reaches are flung east
     * with it (seen sweeping across them from far in the west), and behind it they race with the wind's gusts.
     */
    private void scudTick(ClientLevel level, Vec3 camera, int t) {
        if (this != current() || t < JumboPlan.LURCH - 100 || JumboState.skyPhase() == JumboState.PASSING || level.dimensionType().hasCeiling()) {
            return;
        }
        double calm = JumboState.skyPhase() == JumboState.HELD
            ? JumboPlan.wind(JumboPlan.LOCK + JumboState.sinceLock(), Double.NEGATIVE_INFINITY) : 1.0;
        if (calm < 0.2) {
            return;
        }
        double base = Math.max(150.0, camera.y + 55.0);
        for (int i = 0; i < this.count(4); i++) {
            double x = camera.x - 420.0 + this.random.nextDouble() * 680.0;
            double z = camera.z - 340.0 + this.random.nextDouble() * 680.0;
            // in banks, where the gust bands are
            if (this.random.nextDouble() > dev.ss05.halley.JumboWeather.gust(t, x, z) - 0.35) {
                continue;
            }
            WindParticles.Dust scud = WindParticles.dust(level, x, base + this.random.nextDouble() * 30.0, z, 18.0F + this.random.nextFloat() * 18.0F,
                this.shade(0x86827C), 0.4F + 0.18F * this.random.nextFloat(), 170 + this.random.nextInt(110));
            if (scud != null) {
                scud.scud();
            }
        }
    }

    /** How fast the storm's scud is carried east at {@code x} (blocks a tick): fastest just behind the shockwave. */
    public static double scudSpeed(double x, double z) {
        JumboFx fx = current();
        if (fx == null) {
            return 0.12;
        }
        double t = fx.nowT;
        double w = fx.wind(t, x);
        double shove = 0.0;
        if (JumboState.skyPhase() == JumboState.NONE && t >= JumboPlan.IMPACT) {
            double behind = fx.origin.x + JumboPlan.front(t) - x;
            if (behind > 0.0 && behind < 500.0) {
                shove = 7.0 * Math.exp(-behind / 110.0);
            }
        }
        return 0.12 + 2.6 * dev.ss05.halley.JumboWeather.TOP_SPEED * w * dev.ss05.halley.JumboWeather.gust(t, x, z) + shove;
    }

    /**
     * How strongly JuMBO's night side lights the land red now (0 to 1; 2026-12-03, Adam: "the night side lights the land
     * red while held"): only while it is held (fading as it is let pass), faint by day, strong at night, flickering with
     * the storms on its dark side.
     */
    public static float landRed(float partial) {
        int phase = JumboState.skyPhase();
        float held = phase == JumboState.HELD ? 1.0F
            : phase == JumboState.PASSING ? (float) Math.max(0.0, 1.0 - JumboState.sincePass() / (JumboPlan.DRIFT * 0.6)) : 0.0F;
        ClientLevel level = Minecraft.getInstance().level;
        if (held <= 0.0F || level == null || level.dimensionType().hasCeiling()) {
            return 0.0F;
        }
        double a = level.getTimeOfDay(partial) * Math.PI * 2.0;
        double night = 1.0 - Mth.clamp((Math.cos(a) + 0.15) / 0.35, 0.0, 1.0);
        double time = level.getGameTime() + partial;
        float flicker = (float) (0.88 + 0.08 * Math.sin(time * 0.31) + 0.04 * Math.sin(time * 1.7));
        return held * (float) (0.22 + 0.78 * night) * flicker;
    }

    /** A tan dust particle of this size (0.01 to 4), its shade varying a little. */
    private net.minecraft.core.particles.DustParticleOptions dust(float size) {
        float tone = 0.85F + this.random.nextFloat() * 0.3F;
        return new net.minecraft.core.particles.DustParticleOptions(
            new org.joml.Vector3f(Math.min(1.0F, 0.66F * tone), Math.min(1.0F, 0.56F * tone), Math.min(1.0F, 0.43F * tone)), Math.min(4.0F, size));
    }

    /** The plan's tick the wind front reaches this x (the clock at speed 1). */
    private double frontReaches(double x) {
        return JumboPlan.IMPACT + (x - this.origin.x + JumboPlan.FRONT_START) / JumboPlan.FRONT_SPEED;
    }

    /**
     * The wind front (his pick "Shockwave on the front"): a wall of dust racing in from the west with the ground's own
     * blocks thrown up along its foot, a boom and a hard jolt as it reaches the camera.
     */
    private void frontTick(Minecraft minecraft, ClientLevel level, Vec3 camera, int t) {
        if (JumboState.skyPhase() != JumboState.NONE || t < JumboPlan.IMPACT || t > JumboPlan.LOCK) {
            return;
        }
        double front = this.origin.x + JumboPlan.front(t);
        double ahead = camera.x - front;
        // 2.0.0 round 2, the shockwave (Adam: "i need something epic with a shockwave", his pick "Full cinematic"): a
        // breath drawn in just before it reaches the camera, then the boom, a deep hit under it, and the hardest kick
        if (!this.inhaled && ahead <= 13.0 * JumboPlan.FRONT_SPEED) {
            this.inhaled = true;
            this.play(HalleyContent.MOON_INHALE.get(), camera, 1.0F, 0.7F);
        }
        if (!this.frontPassed && ahead <= 0.0) {
            this.frontPassed = true;
            this.play(HalleyContent.MOON_SHOCKWAVE.get(), camera, 1.2F, 0.5F);
            this.play(HalleyContent.ROCHE_IMPACT.get(), camera.add(-20.0, 2.0, 0.0), 1.2F, 0.5F);
            this.play(HalleyContent.MOON_IMPACT.get(), camera, 1.0F, 0.5F);
            this.host.shake(camera, 1.6F, 1.0E9);
            this.play(HalleyContent.MOON_IMPACT.get(), camera.add(10.0, 0.0, 0.0), 1.0F, 0.4F);
            this.play(HalleyContent.ROCHE_GROAN.get(), camera.add(0.0, 40.0, 0.0), 1.0F, 0.4F);
            // the shockwave shoves the clouds over the camera east
            if (this == current()) {
                cloudSpeed += 9.0;
            }
        }
        // 2026-12-04 (Adam: "make the shockwave take a little longer to arrive and make it more epic"): its roar heard
        // coming for the whole five seconds, louder and deeper as it nears
        if (ahead > 0.0 && ahead < 760.0 && t % 16 == 0) {
            float near = (float) (1.0 - ahead / 760.0);
            Vec3 from = camera.add(-Math.min(ahead, 60.0), 4.0, 0.0);
            this.play(HalleyContent.MOON_RUMBLE.get(), from, 0.35F + 0.9F * near, 0.4F + 0.25F * near);
            this.play(SoundEvents.ELYTRA_FLYING, from, 0.4F + 1.2F * near, 0.35F + 0.2F * near);
            if (near > 0.5F) {
                this.host.shake(camera, 0.1F + 0.25F * near, 1.0E9);
            }
        }
        if (ahead < -40.0 || ahead > 300.0) {
            return;
        }
        // the wall: dust thick at the foot, thinning upwards, moving with the front
        for (int i = 0; i < this.count(110); i++) {
            double z = camera.z - 90.0 + this.random.nextDouble() * 180.0;
            if (!level.getChunkSource().hasChunk(Mth.floor(front) >> 4, Mth.floor(z) >> 4)) {
                continue;
            }
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, Mth.floor(front), Mth.floor(z));
            double up = this.random.nextDouble();
            Vec3 p = new Vec3(front - this.random.nextDouble() * 10.0, gy + up * up * 60.0, z);
            // 2026-12-03 (the rework): our own dust, racing with the front; 2026-12-04 twice as tall, bigger
            WindParticles.Dust wall = WindParticles.dust(level, p.x, p.y, p.z, 8.0F + this.random.nextFloat() * 10.0F, this.shade(0xB8A184),
                0.32F, 40 + this.random.nextInt(30));
            if (wall != null) {
                wall.fixedEast(JumboPlan.FRONT_SPEED * (0.75 + this.random.nextDouble() * 0.25), 0.05 + this.random.nextDouble() * 0.2);
            }
        }
        // its foot: the ground's own blocks thrown up, a ripple running across the land
        for (int i = 0; i < this.count(55); i++) {
            double z = camera.z - 70.0 + this.random.nextDouble() * 140.0;
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, Mth.floor(front), Mth.floor(z));
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(new BlockPos(Mth.floor(front), gy - 1, Mth.floor(z)));
            if (state.isAir() || !state.getFluidState().isEmpty()) {
                continue;
            }
            WindParticles.debris(level, front, gy + 0.2, z, state, 0.15F + this.random.nextFloat() * 0.3F,
                2.5 + this.random.nextDouble() * 2.5, 0.55 + this.random.nextDouble() * 0.7, (this.random.nextDouble() - 0.5) * 0.3, -1);
        }
    }

    // ---- The dust storm (2.0.0, Adam's pick): the air thick and brown while the wind is full. ----------------------

    private static final Vec3 DUST = new Vec3(0.62, 0.53, 0.42);

    /** How thick the dust is here now (0 to 1), from the newest JuMBO in this world. */
    public static double haze() {
        JumboFx fx = current();
        Minecraft mc = Minecraft.getInstance();
        if (fx == null || mc.level == null || fx.finished(0.0F)) {
            return 0.0;
        }
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        double w = fx.wind(fx.time(0.0F), camera.x);
        // 2.0.0 (Adam, 2026-11-29: thicker): up to 0.85 (was 0.7), the far fog drawn in closer; round 2 ("a bit more
        // visibility over time"): thickest as the shockwave passes, clearing steadily after it (and gone once the wind dies)
        double since = fx.time(0.0F) - fx.frontReaches(camera.x);
        // 2026-12-04 (the wind lasts twice as long): clearing by half over 20 s
        double clear = since <= 0.0 ? 1.0 : 1.0 - 0.5 * Mth.clamp(since / 400.0, 0.0, 1.0);
        return Mth.clamp((w - 0.2) / 0.55, 0.0, 1.0) * 0.85 * clear;
    }

    public static void fogColor(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor event) {
        // held: the air lit red by JuMBO's night side (2026-12-03, the rework)
        float red = landRed((float) event.getPartialTick()) * 0.4F;
        if (red > 0.0F && event.getCamera().getFluidInCamera() == net.minecraft.world.level.material.FogType.NONE) {
            event.setRed(Mth.lerp(red, event.getRed(), 0.62F));
            event.setGreen(Mth.lerp(red, event.getGreen(), 0.13F));
            event.setBlue(Mth.lerp(red, event.getBlue(), 0.09F));
        }
        double h = haze();
        if (h <= 0.0 || event.getCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) {
            return;
        }
        event.setRed((float) Mth.lerp(h, event.getRed(), DUST.x));
        event.setGreen((float) Mth.lerp(h, event.getGreen(), DUST.y));
        event.setBlue((float) Mth.lerp(h, event.getBlue(), DUST.z));
    }

    public static void fogDistance(net.neoforged.neoforge.client.event.ViewportEvent.RenderFog event) {
        double h = haze();
        if (h <= 0.0 || event.getType() != net.minecraft.world.level.material.FogType.NONE) {
            return;
        }
        float far = event.getFarPlaneDistance();
        float near = (float) Mth.lerp(h, event.getNearPlaneDistance(), 0.0F);
        event.setFarPlaneDistance((float) Mth.lerp(h, far, Math.max(28.0F, far * 0.22F)));
        event.setNearPlaneDistance(near);
        event.setCanceled(true);
    }

    // ---- The screen, frame by frame. ------------------------------------------------------------------------------

    public void screen(MoonFx.Screen screen, float partial) {
        float t = this.host.clock(partial);
        // 2.0.0 (Adam, 2026-11-29: "kinda too little screenshake", his pick "Hard hits + steady rumble"): about half as
        // strong again at every moment, plus the front's hit, the jolts', the lock's, and a steady rumble while the wind is
        // full (the camera kicks are in tick())
        float shake = 0.0F;
        // the lurch: the whole sky slides; a deep shake as it stops dead
        if (t >= JumboPlan.LURCH && t < JumboPlan.IMPACT + 40) {
            shake = Math.max(shake, 0.7F * window(t, JumboPlan.LURCH, JumboPlan.LURCH + 20, JumboPlan.IMPACT, JumboPlan.IMPACT + 40));
        }
        if (t >= JumboPlan.IMPACT && t < JumboPlan.IMPACT + 40) {
            float since = (t - JumboPlan.IMPACT) / 40.0F;
            shake = Math.max(shake, 1.3F * (1.0F - since));
            screen.vignette(0x302018, 0.3F * (1.0F - since));
            // round 2, the sky ring (his pick "Full cinematic"): the sky darkens in a flash as the ring bursts out of it
            screen.flash(0x0A0C14, 0.55F * (1.0F - since) * (1.0F - since));
        }
        // the wind front reaching the camera
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float sinceFront = (float) (t - this.frontReaches(camera.x)) / 30.0F;
        if (JumboState.skyPhase() == JumboState.NONE && sinceFront >= 0.0F && sinceFront < 1.0F) {
            shake = Math.max(shake, 2.4F * (1.0F - sinceFront) * (1.0F - sinceFront));
        }
        // round 2, the shockwave reaching the camera (his pick "Full cinematic"): the hush as it comes (the colour drains,
        // the view pulls in), then a beat of stopped time, impact frames and a white flash as it hits
        float toFront = (float) (this.frontReaches(camera.x) - t) / 20.0F;
        if (JumboState.skyPhase() == JumboState.NONE && toFront > 0.0F && toFront < 0.9F) {
            float k = 1.0F - toFront / 0.9F;
            screen.desaturate(0.5F * k);
            screen.zoomBlur(0.45F * k * k);
            screen.aberration(0.3F * k);
        }
        float hit = (float) (t - this.frontReaches(camera.x)) / 20.0F;
        if (JumboState.skyPhase() == JumboState.NONE && hit >= 0.0F && hit < 1.2F) {
            screen.stoppedWorld(window(hit, 0.0F, 0.03F, 0.7F, 1.1F), 8.0F);
            impactSequence(screen, hit, camera.add(-20.0, 2.0, 0.0), 1.0F, 0.05F, 3, 1, 3, 1, 3, 0, 1, 3);
            screen.flash(0xFFF6E8, 0.85F * Math.max(0.0F, 1.0F - hit / 0.7F));
            screen.aberration(0.5F * Math.max(0.0F, 1.0F - hit));
        }
        for (int jolt : JumboPlan.JOLTS) {
            float since = (t - jolt) / 20.0F;
            if (since >= 0.0F && since < 1.0F) {
                shake = Math.max(shake, 1.0F * (1.0F - since) * (1.0F - since));
            }
        }
        // the remote at its limit, for the caster
        if (this.mine && t >= JumboPlan.OVERLOAD && t < JumboPlan.LOCK) {
            shake = Math.max(shake, 0.08F + 0.3F * (t - JumboPlan.OVERLOAD) / (JumboPlan.LOCK - JumboPlan.OVERLOAD));
        }
        // the lock: a hard stop, a pale flash, the colour drained for a moment
        if (t >= JumboPlan.LOCK && t < JumboPlan.LOCK + 30) {
            float since = (t - JumboPlan.LOCK) / 30.0F;
            shake = Math.max(shake, 1.0F * (1.0F - since) * (1.0F - since));
            screen.flash(PALE, (this.mine ? 0.85F : 0.5F) * (1.0F - since) * (1.0F - since));
            screen.desaturate(0.45F * (1.0F - since));
        }
        // the earthquake as the sky stops (and a shorter one with the second blast)
        if (JumboState.skyPhase() == JumboState.NONE) {
            float quake = t - (JumboPlan.IMPACT + 4);
            float quake2 = t - JumboPlan.JOLTS[1];
            if (quake >= 0.0F && quake < 80.0F) {
                shake = Math.max(shake, 0.9F * (1.0F - quake / 80.0F));
            }
            if (quake2 >= 0.0F && quake2 < 40.0F) {
                shake = Math.max(shake, 0.55F * (1.0F - quake2 / 40.0F));
            }
        }
        // the steady rumble while the wind blows here
        double w = this.wind(t, camera.x);
        if (w > 0.05) {
            shake = Math.max(shake, (float) (0.12 + 0.18 * w));
        }
        if (shake > 0.0F) {
            screen.shake(shake);
        }
    }

    // ---- The shockwave, drawn with the comet's glow shapes (client/render/CometRenderer). ---------------------------

    /**
     * 2.0.0 round 2 (Adam, 2026-11-29: "i need something epic with a shockwave", his pick "Full cinematic"): as the sky
     * stops, a ring of light bursts out across the whole sky from under JuMBO; then the pressure wall, a towering pale wall
     * of compressed air with a shimmering edge, races in from the west across the land to the horizon and on past the
     * camera, a band of churned dust low behind it. Far parts are pulled in along their line of sight (GlowBatch).
     */
    public void render(dev.ss05.halley.client.render.GlowBatch world, dev.ss05.halley.client.render.GlowBatch glare, float partial, ClientLevel level) {
        float t = this.host.clock(partial);
        this.streaks(world, partial);
        // (the lava's glow billboards are no longer drawn: 2026-12-04, they showed through the ground as "random glowing
        // stuff" (his words); the fissures' real lava lights itself)
        if (JumboState.skyPhase() != JumboState.NONE || t < JumboPlan.IMPACT) {
            return;
        }
        Vec3 camera = world.camera();
        float since = t - JumboPlan.IMPACT;
        if (since < 50.0F) {
            this.skyRing(world, camera, since / 50.0F);
        }
        double front = this.origin.x + JumboPlan.front(t);
        // seen from its start far in the west until it is well past the camera
        double past = front - camera.x;
        if (past < 480.0) {
            float fade = Math.min(1.0F, since / 8.0F) * (float) Mth.clamp(1.0 - (past - 180.0) / 240.0, 0.0, 1.0);
            this.wall(world, front, t, fade, level, camera);
        }
    }

    /** The ring of light bursting across the sky from under JuMBO, {@code k} 0 to 1 over two and a half seconds. */
    private void skyRing(dev.ss05.halley.client.render.GlowBatch world, Vec3 camera, float k) {
        Vec3 d = JumboPlan.direction(JumboPlan.IMPACT);
        Vec3 u = d.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 v = u.cross(d).normalize();
        double angle = Math.toRadians(4.0 + 150.0 * (1.0 - (1.0 - k) * (1.0 - k)));
        double width = Math.toRadians(3.0 + 9.0 * k);
        float strength = 0.9F * (1.0F - k) * (1.0F - k * 0.5F);
        double far = 700.0;
        int sectors = 72;
        for (int j = 0; j < sectors; j++) {
            double a0 = Math.PI * 2.0 * j / sectors;
            double a1 = Math.PI * 2.0 * (j + 1) / sectors;
            Vec3 in0 = onSky(camera, d, u, v, angle - width, a0, far);
            Vec3 in1 = onSky(camera, d, u, v, angle - width, a1, far);
            Vec3 mid0 = onSky(camera, d, u, v, angle, a0, far);
            Vec3 mid1 = onSky(camera, d, u, v, angle, a1, far);
            Vec3 out0 = onSky(camera, d, u, v, angle + width * 0.4, a0, far);
            Vec3 out1 = onSky(camera, d, u, v, angle + width * 0.4, a1, far);
            // a soft inner side, a hard bright outer edge
            world.corner(in0, 0xC8DCFF, 0.0F);
            world.corner(in1, 0xC8DCFF, 0.0F);
            world.corner(mid1, 0xF4F8FF, strength);
            world.corner(mid0, 0xF4F8FF, strength);
            world.corner(mid0, 0xF4F8FF, strength);
            world.corner(mid1, 0xF4F8FF, strength);
            world.corner(out1, 0xFFFFFF, 0.0F);
            world.corner(out0, 0xFFFFFF, 0.0F);
        }
    }

    private static Vec3 onSky(Vec3 camera, Vec3 d, Vec3 u, Vec3 v, double angle, double around, double far) {
        Vec3 side = u.scale(Math.cos(around)).add(v.scale(Math.sin(around)));
        return camera.add(d.scale(Math.cos(angle)).add(side.scale(Math.sin(angle))).scale(far));
    }

    /** The pressure wall at {@code x}: pale and bright at its foot, a shimmering crest, churned dust on the ground behind. */
    private void wall(dev.ss05.halley.client.render.GlowBatch world, double x, float t, float fade, ClientLevel level, Vec3 camera) {
        if (fade <= 0.003F) {
            return;
        }
        // 2026-12-04 (more epic): taller and wider (was 150 high, 1,440 wide)
        double height = 240.0;
        int segments = 64;
        double span = 900.0;
        double[] zs = new double[segments + 1];
        double[] ground = new double[segments + 1];
        double[] groundBehind = new double[segments + 1];
        // its foot well down into the ground (the land hides what is under it), so seen from high up it stands on the land
        // all the way to the horizon (2026-12-04, Adam: "if im high up the shockwave is visibly the same level i am rather
        // then also below me": where the land wasn't loaded its foot was set at the caster's height)
        for (int j = 0; j <= segments; j++) {
            zs[j] = camera.z - span + 2.0 * span * j / segments;
            ground[j] = this.groundAt(level, x, zs[j]) - 40.0;
            groundBehind[j] = this.groundAt(level, x - 70.0, zs[j]);
        }
        for (int j = 0; j < segments; j++) {
            double z0 = zs[j];
            double z1 = zs[j + 1];
            // the shimmer: the wall's brightness ripples along it, and its crest wavers
            float r0 = 0.75F + 0.25F * Mth.sin((float) (z0 * 0.045 + t * 0.9));
            float r1 = 0.75F + 0.25F * Mth.sin((float) (z1 * 0.045 + t * 0.9));
            double c0 = height * (0.85 + 0.15 * Math.sin(z0 * 0.02 + t * 0.35));
            double c1 = height * (0.85 + 0.15 * Math.sin(z1 * 0.02 + t * 0.35));
            Vec3 b0 = new Vec3(x, ground[j], z0);
            Vec3 b1 = new Vec3(x, ground[j + 1], z1);
            // (its height above where its foot was)
            c0 += 40.0;
            c1 += 40.0;
            // the wall: dust-white at its foot, pale blue up its middle, gone at its crest
            world.corner(b0, 0xFFF0D8, 0.55F * fade * r0);
            world.corner(b1, 0xFFF0D8, 0.55F * fade * r1);
            world.corner(b1.add(0.0, c1 * 0.4, 0.0), 0xCFE0FF, 0.32F * fade * r1);
            world.corner(b0.add(0.0, c0 * 0.4, 0.0), 0xCFE0FF, 0.32F * fade * r0);
            world.corner(b0.add(0.0, c0 * 0.4, 0.0), 0xCFE0FF, 0.32F * fade * r0);
            world.corner(b1.add(0.0, c1 * 0.4, 0.0), 0xCFE0FF, 0.32F * fade * r1);
            world.corner(b1.add(0.0, c1, 0.0), 0xFFFFFF, 0.0F);
            world.corner(b0.add(0.0, c0, 0.0), 0xFFFFFF, 0.0F);
            // its leading edge: a thin bright skin a few blocks ahead, flickering (the heat shimmer)
            float flick = 0.5F + 0.5F * Mth.sin((float) (z0 * 0.21 + t * 2.7));
            Vec3 e0 = b0.add(4.0, 0.0, 0.0);
            Vec3 e1 = b1.add(4.0, 0.0, 0.0);
            world.corner(e0, 0xFFFFFF, 0.3F * fade * flick);
            world.corner(e1, 0xFFFFFF, 0.3F * fade * flick);
            world.corner(e1.add(0.0, c1 * 0.7, 0.0), 0xE8F0FF, 0.0F);
            world.corner(e0.add(0.0, c0 * 0.7, 0.0), 0xE8F0FF, 0.0F);
            // churned dust on the ground behind it, a rolling band
            Vec3 h0 = new Vec3(x - 70.0, groundBehind[j] + 0.3, z0);
            Vec3 h1 = new Vec3(x - 70.0, groundBehind[j + 1] + 0.3, z1);
            world.corner(h0, 0xC8A878, 0.0F);
            world.corner(h1, 0xC8A878, 0.0F);
            world.corner(b1.add(0.0, 40.3, 0.0), 0xE0C090, 0.45F * fade);
            world.corner(b0.add(0.0, 40.3, 0.0), 0xE0C090, 0.45F * fade);
        }
    }

    /** The ground's height here, or where JuMBO was called from where the land is not loaded. */
    private double groundAt(ClientLevel level, double x, double z) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        if (!level.getChunkSource().hasChunk(bx >> 4, bz >> 4)) {
            // land not loaded here: about sea level, never the caster's own height (they may be up a mountain)
            return Math.min(this.origin.y - 2.0, level.getSeaLevel());
        }
        return level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, bx, bz);
    }

    // ---- Helpers. --------------------------------------------------------------------------------------------------

    private void play(SoundEvent event, Vec3 at, float volume, float pitch) {
        float speed = Mth.clamp(this.host.speed(), 0.5F, 2.0F);
        SoundInstance sound = new SimpleSoundInstance(event.getLocation(), SoundSource.PLAYERS, volume * 16.0F, Mth.clamp(pitch * speed, 0.5F, 2.0F),
            SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR, at.x, at.y, at.z, false);
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    /** One particle carried by the wind: made by the game's particle engine, then given the wind's speed as it is. */
    private void blow(Minecraft minecraft, net.minecraft.core.particles.ParticleOptions options, Vec3 p, double vx, double vy,
        double vz) {
        net.minecraft.client.particle.Particle particle = minecraft.particleEngine.createParticle(options, p.x, p.y, p.z, vx, vy, vz);
        if (particle != null) {
            particle.setParticleSpeed(vx, vy, vz);
        }
    }

    private int count(int n) {
        return n <= 0 ? 0 : Math.max(1, Math.round(n * this.particles));
    }

    /** Impact frames, a step every {@code frameSeconds} (the plate's F switch: full, fainter or none; as Luna's). */
    private static void impactSequence(MoonFx.Screen screen, float since, Vec3 focus, float strength, float frameSeconds, int... modes) {
        strength *= dev.ss05.halley.client.HalleyClientConfig.impactFrames().strength;
        if (since < 0.0F || strength <= 0.0F) {
            return;
        }
        int step = (int) (since / frameSeconds);
        if (step < modes.length && modes[step] >= 0) {
            screen.impact(strength, modes[step], focus);
        }
    }

    private static float window(float t, float in0, float in1, float out0, float out1) {
        return (float) (Mth.clamp((t - in0) / Math.max(in1 - in0, 0.001), 0.0, 1.0)
            * (1.0 - Mth.clamp((t - out0) / Math.max(out1 - out0, 0.001), 0.0, 1.0)));
    }
}
