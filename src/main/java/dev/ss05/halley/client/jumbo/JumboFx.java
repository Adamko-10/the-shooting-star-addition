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
        if (t == JumboPlan.IMPACT) {
            this.play(HalleyContent.ROCHE_IMPACT.get(), camera.add(0.0, 30.0, 0.0), 1.2F, 0.55F);
            this.play(HalleyContent.MOON_SHOCKWAVE.get(), camera, 0.6F, 0.6F);
        }
        for (int jolt : JumboPlan.JOLTS) {
            if (t == jolt) {
                this.play(HalleyContent.MOON_DEBRIS.get(), camera.add(-12.0, 2.0, 0.0), 0.7F, 0.7F + this.random.nextFloat() * 0.1F);
                this.play(HalleyContent.ROCHE_GROAN.get(), sky, 0.5F, 0.7F);
            }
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

    /** The wind: its roar now and then, dust and torn leaves flying east past the camera when it is out in the open. */
    private void windTick(Minecraft minecraft, ClientLevel level, Vec3 camera, int t) {
        double w = this.wind(t, camera.x);
        if (w <= 0.03) {
            return;
        }
        if (t - this.lastWindSound >= 150) {
            this.lastWindSound = t;
            this.play(SoundEvents.ELYTRA_FLYING, camera.add(-14.0, 3.0, 0.0), (float) (0.7 * w), 0.7F);
        }
        if (!level.canSeeSky(BlockPos.containing(camera))) {
            return;
        }
        // 2.0.0 (Adam: the wind "more powerful and stronger"): more of it, faster, and what it carries depends on the land:
        // torn leaves and grass everywhere, snow where it is cold, sand where there's sand, spray off water
        BlockPos at = BlockPos.containing(camera);
        boolean cold = level.getBiome(at).value().coldEnoughToSnow(at);
        BlockParticleOption leaf = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState());
        BlockParticleOption grass = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SHORT_GRASS.defaultBlockState());
        BlockParticleOption sand = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
        int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()) - 1;
        boolean sandy = level.getBlockState(new BlockPos(at.getX(), ground, at.getZ())).is(net.minecraft.tags.BlockTags.SAND);
        int n = this.count((int) Math.round(16.0 * w));
        for (int i = 0; i < n; i++) {
            Vec3 p = camera.add(-22.0 + this.random.nextDouble() * 26.0, -3.0 + this.random.nextDouble() * 10.0,
                -16.0 + this.random.nextDouble() * 32.0);
            double speed = (0.8 + this.random.nextDouble() * 0.9) * w;
            float roll = this.random.nextFloat();
            double vz = (this.random.nextDouble() - 0.5) * 0.2;
            // (test 44: the game slows most particles it makes down to a crawl, so each one's speed is set after it is
            // made, or they hang in the air; and the rest is tan dust now, not the game's white cloud puffs, which read
            // as snow drifting past the camera)
            if (roll < 0.25F) {
                this.blow(minecraft, leaf, p, speed * 1.4, 0.05 + this.random.nextDouble() * 0.15, vz);
            } else if (roll < 0.38F) {
                this.blow(minecraft, grass, p, speed * 1.3, 0.08 + this.random.nextDouble() * 0.1, vz);
            } else if (roll < 0.55F && cold) {
                this.blow(minecraft, ParticleTypes.SNOWFLAKE, p, speed * 1.2, -0.02, vz);
            } else if (roll < 0.6F && sandy) {
                this.blow(minecraft, sand, p, speed * 1.2, 0.02, vz);
            } else {
                float tone = 0.85F + this.random.nextFloat() * 0.3F;
                net.minecraft.core.particles.DustParticleOptions dust = new net.minecraft.core.particles.DustParticleOptions(
                    new org.joml.Vector3f(Math.min(1.0F, 0.66F * tone), Math.min(1.0F, 0.56F * tone), Math.min(1.0F, 0.43F * tone)),
                    1.2F + this.random.nextFloat() * 1.6F);
                this.blow(minecraft, dust, p, speed, (this.random.nextDouble() - 0.4) * 0.04, vz * 0.25);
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
        return Mth.clamp((w - 0.25) / 0.6, 0.0, 1.0) * 0.7;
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
        event.setFarPlaneDistance((float) Mth.lerp(h, far, Math.max(40.0F, far * 0.3F)));
        event.setNearPlaneDistance(near);
        event.setCanceled(true);
    }

    // ---- The screen, frame by frame. ------------------------------------------------------------------------------

    public void screen(MoonFx.Screen screen, float partial) {
        float t = this.host.clock(partial);
        // the lurch: the whole sky slides; a deep shake as it stops dead
        if (t >= JumboPlan.LURCH && t < JumboPlan.IMPACT + 40) {
            float k = window(t, JumboPlan.LURCH, JumboPlan.LURCH + 20, JumboPlan.IMPACT, JumboPlan.IMPACT + 40);
            screen.shake(0.45F * k);
        }
        if (t >= JumboPlan.IMPACT && t < JumboPlan.IMPACT + 40) {
            float since = (t - JumboPlan.IMPACT) / 40.0F;
            screen.shake(0.8F * (1.0F - since));
            screen.vignette(0x302018, 0.3F * (1.0F - since));
        }
        // the remote at its limit, for the caster
        if (this.mine && t >= JumboPlan.OVERLOAD && t < JumboPlan.LOCK) {
            screen.shake(0.05F + 0.2F * (t - JumboPlan.OVERLOAD) / (JumboPlan.LOCK - JumboPlan.OVERLOAD));
        }
        // the lock: a pale flash, the colour drained for a moment
        if (t >= JumboPlan.LOCK && t < JumboPlan.LOCK + 30) {
            float since = (t - JumboPlan.LOCK) / 30.0F;
            screen.flash(PALE, (this.mine ? 0.85F : 0.5F) * (1.0F - since) * (1.0F - since));
            screen.desaturate(0.45F * (1.0F - since));
        }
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

    private static float window(float t, float in0, float in1, float out0, float out1) {
        return (float) (Mth.clamp((t - in0) / Math.max(in1 - in0, 0.001), 0.0, 1.0)
            * (1.0 - Mth.clamp((t - out0) / Math.max(out1 - out0, 0.001), 0.0, 1.0)));
    }
}
