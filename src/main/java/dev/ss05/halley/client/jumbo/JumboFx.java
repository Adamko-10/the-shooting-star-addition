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

    public JumboFx(MoonFx.Host host, int casterId, Vec3 origin, long seed) {
        this.host = host;
        this.origin = origin;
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
        BlockParticleOption leaf = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState());
        int n = this.count((int) Math.round(8.0 * w));
        for (int i = 0; i < n; i++) {
            Vec3 p = camera.add(-18.0 + this.random.nextDouble() * 22.0, -3.0 + this.random.nextDouble() * 9.0,
                -14.0 + this.random.nextDouble() * 28.0);
            double speed = (0.5 + this.random.nextDouble() * 0.6) * w;
            if (this.random.nextFloat() < 0.35F) {
                level.addParticle(leaf, true, p.x, p.y, p.z, speed * 1.4, 0.05 + this.random.nextDouble() * 0.1, (this.random.nextDouble() - 0.5) * 0.2);
            } else {
                level.addParticle(ParticleTypes.CLOUD, true, p.x, p.y, p.z, speed, 0.0, (this.random.nextDouble() - 0.5) * 0.05);
            }
        }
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

    private int count(int n) {
        return n <= 0 ? 0 : Math.max(1, Math.round(n * this.particles));
    }

    private static float window(float t, float in0, float in1, float out0, float out1) {
        return (float) (Mth.clamp((t - in0) / Math.max(in1 - in0, 0.001), 0.0, 1.0)
            * (1.0 - Mth.clamp((t - out0) / Math.max(out1 - out0, 0.001), 0.0, 1.0)));
    }
}
