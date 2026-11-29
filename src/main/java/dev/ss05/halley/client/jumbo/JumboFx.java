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

    public JumboFx(MoonFx.Host host, int casterId, Vec3 origin, long seed) {
        this.host = host;
        this.origin = origin;
        this.casterId = casterId;
        Minecraft minecraft = Minecraft.getInstance();
        this.mine = minecraft.player != null && minecraft.player.getId() == casterId;
        this.random = RandomSource.create(seed);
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
    }

    public void removed() {
        ACTIVE.remove(this);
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
        // what it carries depends on the land: torn leaves and grass everywhere, snow where it is cold, sand where there's
        // sand, the ground's own blocks, spray off water
        BlockPos at = BlockPos.containing(camera);
        boolean cold = level.getBiome(at).value().coldEnoughToSnow(at);
        BlockParticleOption leaf = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState());
        BlockParticleOption grass = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SHORT_GRASS.defaultBlockState());
        BlockParticleOption sand = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
        int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()) - 1;
        net.minecraft.world.level.block.state.BlockState under = level.getBlockState(new BlockPos(at.getX(), ground, at.getZ()));
        boolean sandy = under.is(net.minecraft.tags.BlockTags.SAND);
        BlockParticleOption soil = new BlockParticleOption(ParticleTypes.BLOCK,
            under.isAir() || !under.getFluidState().isEmpty() ? Blocks.DIRT.defaultBlockState() : under);
        BlockParticleOption[] debris = {
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LOG.defaultBlockState()),
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_LOG.defaultBlockState()),
            soil, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()),
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()),
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GRAVEL.defaultBlockState()), leaf};
        // 1. near: leaves, grass, snow or sand, dust, all round the camera and fast
        int n = this.count((int) Math.round(28.0 * w));
        for (int i = 0; i < n; i++) {
            Vec3 p = camera.add(-26.0 + this.random.nextDouble() * 30.0, -3.0 + this.random.nextDouble() * 12.0,
                -18.0 + this.random.nextDouble() * 36.0);
            double speed = (1.2 + this.random.nextDouble() * 1.4) * w;
            float roll = this.random.nextFloat();
            double vz = (this.random.nextDouble() - 0.5) * 0.25;
            // (test 44: the game slows most particles it makes down to a crawl, so each one's speed is set after it is
            // made, or they hang in the air; and the rest is tan dust, not the game's white cloud puffs, which read as snow)
            if (roll < 0.25F) {
                this.blow(minecraft, leaf, p, speed * 1.3, 0.05 + this.random.nextDouble() * 0.2, vz);
            } else if (roll < 0.38F) {
                this.blow(minecraft, grass, p, speed * 1.2, 0.08 + this.random.nextDouble() * 0.12, vz);
            } else if (roll < 0.55F && cold) {
                this.blow(minecraft, ParticleTypes.SNOWFLAKE, p, speed * 1.2, -0.02, vz);
            } else if (roll < 0.6F && sandy) {
                this.blow(minecraft, sand, p, speed * 1.2, 0.02, vz);
            } else {
                this.blow(minecraft, this.dust(1.0F + this.random.nextFloat() * 1.8F), p, speed, (this.random.nextDouble() - 0.4) * 0.05, vz * 0.25);
            }
        }
        // 2. debris: chunks of wood, ground and stone thrown past, lifted and tumbling
        for (int i = 0; i < this.count((int) Math.round(7.0 * w)); i++) {
            Vec3 p = camera.add(-30.0 + this.random.nextDouble() * 26.0, -2.0 + this.random.nextDouble() * 9.0,
                -20.0 + this.random.nextDouble() * 40.0);
            this.blow(minecraft, debris[this.random.nextInt(debris.length)], p, (1.8 + this.random.nextDouble() * 1.6) * w,
                0.15 + this.random.nextDouble() * 0.35, (this.random.nextDouble() - 0.5) * 0.3);
        }
        // 3. far haze: big dust clouds racing across further out and higher up
        for (int i = 0; i < this.count((int) Math.round(10.0 * w)); i++) {
            double side = (this.random.nextBoolean() ? 1.0 : -1.0) * (26.0 + this.random.nextDouble() * 44.0); // (test 44: closer ones showed as big blocky splats)
            Vec3 p = camera.add(-60.0 + this.random.nextDouble() * 50.0, -4.0 + this.random.nextDouble() * 40.0, side);
            this.blow(minecraft, this.dust(2.4F + this.random.nextFloat()), p, (2.4 + this.random.nextDouble() * 1.6) * w,
                (this.random.nextDouble() - 0.5) * 0.08, 0.0);
        }
        // 4. sheets: a tight stream of leaves, dirt and dust shooting across the sky together (reads as a streak)
        if (this.random.nextFloat() < 0.45F * w * this.particles + 0.05F) {
            Vec3 base = camera.add(-70.0 + this.random.nextDouble() * 40.0, 4.0 + this.random.nextDouble() * 42.0,
                -55.0 + this.random.nextDouble() * 110.0);
            double v = (2.8 + this.random.nextDouble() * 1.2) * w;
            double vy = (this.random.nextDouble() - 0.35) * 0.12;
            BlockParticleOption what = this.random.nextFloat() < 0.5F ? leaf : debris[this.random.nextInt(debris.length)];
            int pieces = this.count(14 + this.random.nextInt(14));
            for (int i = 0; i < pieces; i++) {
                Vec3 p = base.add(-this.random.nextDouble() * 12.0, (this.random.nextDouble() - 0.5) * 2.0, (this.random.nextDouble() - 0.5) * 4.0);
                double jitter = 0.85 + this.random.nextDouble() * 0.3;
                this.blow(minecraft, i % 3 == 0 ? this.dust(2.0F + this.random.nextFloat() * 1.5F) : what, p, v * jitter, vy + 0.06, 0.0);
            }
        }
        // spray and foam blown off water near the camera
        for (int i = 0; i < this.count((int) Math.round(6.0 * w)); i++) {
            int x = at.getX() - 20 + this.random.nextInt(32);
            int z = at.getZ() - 16 + this.random.nextInt(32);
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            if (!level.getFluidState(new BlockPos(x, top, z)).is(net.minecraft.tags.FluidTags.WATER)) {
                continue;
            }
            double px = x + this.random.nextDouble();
            double pz = z + this.random.nextDouble();
            level.addParticle(ParticleTypes.SPLASH, true, px, top + 1.05, pz, 0.6 * w, 0.25, 0.0);
            level.addParticle(ParticleTypes.CLOUD, true, px, top + 1.3, pz, 0.7 * w, 0.03, 0.0);
        }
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
            this.host.shake(camera, 1.1F, 1.0E9);
        }
        if (ahead < -40.0 || ahead > 180.0) {
            return;
        }
        // the wall: dust thick at the foot, thinning upwards, moving with the front
        for (int i = 0; i < this.count(70); i++) {
            double z = camera.z - 60.0 + this.random.nextDouble() * 120.0;
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, Mth.floor(front), Mth.floor(z));
            double up = this.random.nextDouble();
            Vec3 p = new Vec3(front - this.random.nextDouble() * 8.0, gy + up * up * 30.0, z);
            this.blow(minecraft, this.dust(2.5F + this.random.nextFloat() * 1.5F), p, JumboPlan.FRONT_SPEED * (0.75 + this.random.nextDouble() * 0.25),
                0.05 + this.random.nextDouble() * 0.2, 0.0);
        }
        // its foot: the ground's own blocks thrown up, a ripple running across the land
        for (int i = 0; i < this.count(30); i++) {
            double z = camera.z - 50.0 + this.random.nextDouble() * 100.0;
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, Mth.floor(front), Mth.floor(z));
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(new BlockPos(Mth.floor(front), gy - 1, Mth.floor(z)));
            if (state.isAir() || !state.getFluidState().isEmpty()) {
                continue;
            }
            this.blow(minecraft, new BlockParticleOption(ParticleTypes.BLOCK, state), new Vec3(front, gy + 0.2, z),
                2.0 + this.random.nextDouble() * 2.0, 0.45 + this.random.nextDouble() * 0.5, (this.random.nextDouble() - 0.5) * 0.3);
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
        double clear = since <= 0.0 ? 1.0 : 1.0 - 0.45 * Mth.clamp(since / 240.0, 0.0, 1.0);
        return Mth.clamp((w - 0.2) / 0.55, 0.0, 1.0) * 0.85 * clear;
    }

    public static void fogColor(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor event) {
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
            shake = Math.max(shake, 1.8F * (1.0F - sinceFront) * (1.0F - sinceFront));
        }
        // round 2, the shockwave reaching the camera (his pick "Full cinematic"): the hush as it comes (the colour drains,
        // the view pulls in), then a beat of stopped time, impact frames and a white flash as it hits
        float toFront = (float) (this.frontReaches(camera.x) - t) / 20.0F;
        if (JumboState.skyPhase() == JumboState.NONE && toFront > 0.0F && toFront < 0.65F) {
            float k = 1.0F - toFront / 0.65F;
            screen.desaturate(0.5F * k);
            screen.zoomBlur(0.45F * k * k);
            screen.aberration(0.3F * k);
        }
        float hit = (float) (t - this.frontReaches(camera.x)) / 20.0F;
        if (JumboState.skyPhase() == JumboState.NONE && hit >= 0.0F && hit < 1.2F) {
            screen.stoppedWorld(window(hit, 0.0F, 0.03F, 0.5F, 0.85F), 9.0F);
            impactSequence(screen, hit, camera.add(-20.0, 2.0, 0.0), 1.0F, 0.05F, 3, 1, 3, 1, 0, 3);
            screen.flash(0xFFF6E8, 0.75F * Math.max(0.0F, 1.0F - hit / 0.6F));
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
        if (past < 420.0) {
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
        double height = 150.0;
        int segments = 48;
        double span = 720.0;
        double[] zs = new double[segments + 1];
        double[] ground = new double[segments + 1];
        double[] groundBehind = new double[segments + 1];
        for (int j = 0; j <= segments; j++) {
            zs[j] = camera.z - span + 2.0 * span * j / segments;
            ground[j] = this.groundAt(level, x, zs[j]);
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
            world.corner(b1.add(0.0, 0.3, 0.0), 0xE0C090, 0.45F * fade);
            world.corner(b0.add(0.0, 0.3, 0.0), 0xE0C090, 0.45F * fade);
        }
    }

    /** The ground's height here, or where JuMBO was called from where the land is not loaded. */
    private double groundAt(ClientLevel level, double x, double z) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        if (!level.getChunkSource().hasChunk(bx >> 4, bz >> 4)) {
            return this.origin.y - 2.0;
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
