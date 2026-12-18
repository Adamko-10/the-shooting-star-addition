package dev.ss05.halley.client.proxima;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.ProximaCmeClock;
import dev.ss05.halley.ProximaCmeParams;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.ProximaParams;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.StrikeMusic;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.render.GlowBatch;
import dev.ss05.halley.client.render.Shapes;
import dev.ss05.halley.client.sky.SkyLook;
import dev.ss05.halley.content.HalleyContent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * <b>FABLE'S FILE.</b> SA-04B Proxima CME on a client: what everyone near it sees on the land, hears and feels (2026-12-17, task C3). Its
 * things in the sky are {@link ProximaCmeHeavens}', the film's space shots {@link ProximaCmeCosmos}' and {@link ProximaCmeOrbit}'s.
 *
 * <p>Built after the previz Adam approved ({@code RETURN/previz/C2b}, story.js's cmeLand, the shot lists' sounds and cameras.js's
 * filmFrame): every moment is a tick of the plan's clock ({@link ProximaCmePlan#at}: the 59 s film's, or the extended one's when the
 * caster has "Extended cutscenes" on; the whole strike runs on it). There are no sound files of its own: each sound is one of the addon's others or the game's, pitched and
 * layered, and kept ({@link Layer}) so that it can be faded, bent and cut on the strike's clock, whatever the remote's speed slider.
 * The film's space shots get their own layers, heard only while that film plays; the land's own sounds give way to them.
 */
public final class ProximaCmeFx {
    private static final List<ProximaCmeFx> ACTIVE = new ArrayList<>();
    /** The flash's light: white with a red edge, as the Flare's. */
    private static final int FLASH_RGB = 0xFFD8C8;
    private static final int CRIMSON = 0xB3122E;
    /** The impact frames, one tick each: SA-04A's five (ProximaFx.screen; 2026-12-17, C3, round 3: it was its first three, 1.5 ticks each). */
    private static final int[] FRAMES = {9, 15, 10, 17, 2};
    private static final float FRAME_TICKS = 1.0F;
    private static final String MUSIC = "proxima_cme_music";
    private static final int MUSIC_AT = 60;
    private static final double MUSIC_RANGE = 1500.0;
    /** The land's sounds while the caster's film shows space: a breath of them, as if heard from outside. */
    private static final float DUCKED = 0.12F;
    private static final int GLINTS = 26;
    private static boolean afterFailed;

    public final ProximaCmePlan plan;
    public final boolean mine;
    /**
     * The caster's entity id (2026-12-17, C3, round 3, the integrator): so that one caster's older gate goes the moment a newer strike of theirs
     * shows its own, for every caster, not only this client's player ({@link ProximaCmeAfter#gate}).
     */
    public final int casterId;
    /**
     * In which order this client was told of the strikes (2026-12-17, C3, round 3, review): a newer cast has a larger one. The gate rule compares
     * these, not the strikes' clocks, which run at each strike's own speed, so a newer, faster strike can pass an older one's tick.
     */
    public final long serial = ++casts;
    private static long casts;
    private final MoonFx.Host host;
    private final RandomSource random;
    private final float particles;
    /** The sounds' pitch: the remote's speed slider, as far as the game lets a sound go. */
    private final float speedPitch;
    /** Ticks to wind the sky's clock on to sunset: with a shader pack on, the red sky is the pack's own sunset (as the Flare's). */
    private final long toSunset;
    /** The orange glints over the bowl's floor: angle, share of the radius, size and phase, four to one. */
    private final double[] glints = new double[GLINTS * 4];
    private final List<Layer> layers = new ArrayList<>();
    @Nullable
    private StrikeMusic music;
    /** The last tick of the strike's clock and of the film's that were seen (MIN_VALUE: none yet). */
    private int last = Integer.MIN_VALUE;
    private int lastFilm = Integer.MIN_VALUE;
    private double lastAir;
    private double lastWave;
    private boolean roared;
    private int nextRumble;
    private boolean removed;
    private boolean broken;

    public ProximaCmeFx(MoonFx.Host host, int casterId, Vec3 target, long seed, int[] data) {
        this.host = host;
        this.plan = new ProximaCmePlan(target, seed, ProximaCmeParams.decode(data));
        Minecraft minecraft = Minecraft.getInstance();
        this.mine = minecraft.player != null && minecraft.player.getId() == casterId;
        this.casterId = casterId;
        this.random = RandomSource.create(seed ^ 0x434D4546L);
        this.particles = particleShare(minecraft);
        this.speedPitch = Mth.clamp(host.speed(), 0.5F, 2.0F);
        long day = minecraft.level == null ? 6000L : Math.floorMod(minecraft.level.getDayTime(), 24000L);
        this.toSunset = day >= 12200L && day < 13200L ? 0L : Math.floorMod(12700L - day, 24000L);
        RandomSource shape = RandomSource.create(seed ^ 0x676C696EL);
        for (int i = 0; i < GLINTS; i++) {
            this.glints[i * 4] = shape.nextDouble() * Math.PI * 2.0;
            this.glints[i * 4 + 1] = 0.75 * Math.sqrt(shape.nextDouble());
            this.glints[i * 4 + 2] = 3.5 + 3.0 * shape.nextDouble();
            this.glints[i * 4 + 3] = i;
        }
        ACTIVE.add(this);
    }

    public static List<ProximaCmeFx> active() {
        return ACTIVE;
    }

    public static void clearAll() {
        for (ProximaCmeFx fx : List.copyOf(ACTIVE)) {
            fx.removed();
        }
        ACTIVE.clear();
    }

    public void removed() {
        ProximaCmeAfter.goOn(this.plan, this.time(0.0F));
        ACTIVE.remove(this);
        this.removed = true;
        Minecraft minecraft = Minecraft.getInstance();
        for (Layer layer : this.layers) {
            minecraft.getSoundManager().stop(layer);
        }
        this.layers.clear();
        if (this.music != null) {
            minecraft.getSoundManager().stop(this.music);
            this.music = null;
        }
    }

    /** The strike's clock (ticks since the cast, at the remote's speed slider). */
    public float time(float partial) {
        return this.host.clock(partial);
    }

    /** How much of the screen the film has (0: none). */
    public float filmWeight() {
        return this.host.filmWeight();
    }

    /** The film's clock, or NaN when no film plays. */
    public float filmTime(float partial) {
        return this.host.filmTime(partial);
    }

    public boolean finished(float partial) {
        return this.host.clock(partial) > this.plan.at.DURATION;
    }

    /** The film's shots that are not on the land: from Earth seen from orbit to the gate firing, and (long only) the impact seen from orbit. */
    private boolean spaceShot(double filmTick) {
        ProximaCmeClock at = this.plan.at;
        return filmTick >= at.ORBIT_VIEW && filmTick < at.FLASH || filmTick >= at.ORBIT && filmTick < at.WAVE_SHOT;
    }

    /** Whether this client's film holds the view and shows space now (the land is hidden behind it; nothing of it is drawn then). */
    boolean inSpace(float partial) {
        float ft = this.filmTime(partial);
        return this.filmWeight() > 0.5F && !Float.isNaN(ft) && this.spaceShot(ft);
    }

    private void fail(String what, RuntimeException failed) {
        if (!this.broken) {
            HalleyAddon.LOG.error("The Proxima CME's {} failed; its effects on this client are switched off", what, failed);
        }
        this.broken = true;
    }

    // ---- Sounds and particles, tick by tick. -------------------------------------------------------------------------------

    /** From the strike's effect, once for every tick of its clock. */
    public void tick(Minecraft minecraft, ClientLevel level, int t) {
        if (this.broken || this.removed) {
            return;
        }
        try {
            this.layers.removeIf(Layer::done);
            Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
            // a player who joins while it runs starts here: what has been is not played again
            if (this.last == Integer.MIN_VALUE) {
                this.last = t - 1;
                this.lastAir = this.plan.airRadius(t - 1);
                this.lastWave = this.plan.waveRadius(t - 1);
                this.roared = t > this.plan.at.IMPACT + ProximaCmePlan.WAVE_DELAY;
            }
            int from = this.last;
            this.last = Math.max(this.last, t);
            if (t > from) {
                this.landSounds(minecraft, level, camera, from, t);
                this.shockPassing(level, camera, from, t);
            }
            this.filmSounds();
            this.landParticles(level, camera, t);
        } catch (RuntimeException failed) {
            this.fail("sounds and particles", failed);
        }
    }

    private void landSounds(Minecraft minecraft, ClientLevel level, Vec3 camera, int from, int t) {
        ProximaCmePlan p = this.plan;
        ProximaCmeClock at = p.at;
        double scorch = p.params.scorchRadius();
        double away = p.horizontal(camera.x, camera.z);
        // what comes out of the sky is heard everywhere in range, the ground's things fall off past the scorch
        float sky = (float) (1.0 - 0.5 * ProximaCmePlan.smooth((away - 1800.0) / 1400.0));
        float near = (float) (1.0 - 0.75 * ProximaCmePlan.smooth((away - scorch * 1.5) / 2400.0));
        Vec3 gate = p.gatePosition();
        Vec3 mark = p.target;
        if (this.mine && at(from, t, ProximaCmePlan.PRESS)) {
            SoundEvent press = this.host.remoteSound(true);
            if (press != null) {
                this.play(press, camera, 0.06F, 1.0F);
            }
        }
        if (at(from, t, MUSIC_AT) && HalleyClientConfig.lunaMusic() && (this.mine || camera.distanceTo(mark) <= MUSIC_RANGE)
            && minecraft.getSoundManager().getSoundEvent(HalleyAddon.id(MUSIC)) != null) {
            this.music = StrikeMusic.play(MUSIC, this.host, MUSIC_AT, () -> this.time(0.0F), () -> !ACTIVE.contains(this));
        }
        this.windupFar(camera, from, t, sky);
        // the gate: heavy panels unfolding far up, the bolt caught, a strained groan while it holds, the thump, the release
        // 2026-12-17 (Fable, C3, round 3, review): on the gate's new unfolding (SA-04A's speed, GATE+7..GATE+19, ProximaCmeClock.gateOpen), not
        // the old 44 ticks: the settle ends as it has opened, four clanks 3 ticks apart while the plates swing out (the sound step replaces both)
        if (at(from, t, at.GATE + 7)) {
            this.land(HalleyContent.MOON_SETTLE.get(), at.GATE + 7, at.GATE + 20, 0.4F * sky, 0.5F, gate).fade(0, 8).start();
        }
        for (int k = 0; k < 4; k++) {
            if (at(from, t, at.GATE + 7 + 3 * k)) {
                this.shot(SoundEvents.IRON_DOOR_OPEN, 0.3F * sky, 0.5F + 0.04F * (k % 3), gate);
            }
        }
        if (at(from, t, at.CATCH)) {
            this.shot(HalleyContent.ROCHE_CRACK.get(), 0.6F * sky, 0.7F, gate);
            this.land(HalleyContent.ROCHE_GROAN.get(), at.CATCH, at.SHOCK, 0.8F * sky, 0.5F, gate)
                .looping().fade(10, 0)
                .swell(s -> 0.3 + 0.7 * at.gateHold(s)).bend(s -> 1.0 + 0.7 * at.gateHold(s)).start();
        }
        // its shock wave: a deep "whump" from the sky, all highs cut, then a second of nothing (it hits as it passes: shockPassing)
        if (at(from, t, at.SHOCK)) {
            this.land(HalleyContent.PROXIMA_IMPACT.get(), at.SHOCK, at.SHOCK + 26, 0.85F * sky, 0.5F, gate).fade(0, 12).start();
            this.land(HalleyContent.MOON_SHOCKWAVE.get(), at.SHOCK, at.SHOCK + 20, 0.5F * sky, 0.5F, gate).fade(0, 10).start();
        }
        if (at(from, t, at.GATE_FIRES)) {
            this.land(HalleyContent.ROCHE_TEAR.get(), at.GATE_FIRES, at.FLASH + 10, 0.6F * sky, 1.3F, gate).fade(0, 10).start();
        }
        // the flash: a searing white rush
        if (at(from, t, at.FLASH)) {
            this.shot(HalleyContent.PROXIMA_FLASH.get(), sky, 1.0F, null);
        }
        // the mass leaving the gate (was the pillar; the sounds are remade next): a roar coming down from above, lower and louder, the radio's whine in it, the ground starting
        // to hum; all cut at the hush
        if (at(from, t, at.PILLAR)) {
            Vec3 above = mark.add(0.0, 150.0, 0.0);
            this.land(HalleyContent.PROXIMA_FRONT.get(), at.PILLAR, at.HUSH, 0.9F * sky, 1.0F, gate).start();
            this.land(HalleyContent.MOON_FALL.get(), at.PILLAR, at.HUSH, sky, 0.85F, above).fade(20, 0)
                .swell(s -> 0.4 + 0.6 * ProximaCmePlan.ramp(s, at.PILLAR, at.HUSH))
                .bend(s -> 1.1 - 0.3 * ProximaCmePlan.ramp(s, at.PILLAR, at.HUSH)).start();
        }
        int hum = at.PILLAR + (at.HUSH - at.PILLAR) * 3 / 8;
        if (at(from, t, hum)) {
            this.land(HalleyContent.ROCHE_HUM.get(), hum, at.HUSH, 0.7F * near, 0.6F, mark).looping().fade((at.HUSH - hum) * 3 / 4, 0).start();
        }
        // the breath drawn in, ending on the impact
        if (at(from, t, at.IMPACT - 13)) {
            this.shot(HalleyContent.PROXIMA_INHALE.get(), 0.9F * near, 1.0F, null);
        }
        if (at(from, t, at.IMPACT)) {
            this.impact(level, near);
        }
        // the air's shock passing the camera: a hard slap, a jolt, dust and leaves thrown outward
        double air = p.airRadius(t);
        if (t > at.IMPACT && this.lastAir < away && air >= away && away < scorch * 4.0) {
            this.shot(HalleyContent.PROXIMA_WAVE.get(), near, 1.25F, null);
            this.shot(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6F * near, 0.6F, null);
            this.host.shake(camera, away < scorch * 2.0 ? 0.6F : 0.35F, 60.0);
            this.slap(level, camera, new Vec3(camera.x - mark.x, 0.0, camera.z - mark.z), 1.0F, true);
        }
        this.lastAir = air;
        // the wall of fire: its roar as it nears (arriving high, leaving low), a jolt as it reaches the camera
        double wave = p.waveRadius(t);
        boolean rolling = this.rolling(t);
        if (rolling && !this.roared && away >= wave - 2.0 && away - wave < 120.0) {
            this.roared = true;
            Vec3 front = this.toward(camera, wave);
            this.land(HalleyContent.MOON_SHOCKWAVE.get(), t, t + 260, 1.0F, 1.0F, front).fade(0, 40)
                .bend(s -> 1.15 - 0.45 * ProximaCmePlan.ramp(s, t, t + 200)).start();
        }
        if (rolling && this.lastWave < away && wave >= away) {
            this.shot(HalleyContent.PROXIMA_WAVE.get(), 1.0F, 0.9F, null);
            this.host.shake(camera, 0.5F, 60.0);
        }
        this.lastWave = wave;
        // afterwards: far rumbles, glass ticking in the bowl as it cools
        if (t > at.IMPACT + 80 && t >= this.nextRumble) {
            this.nextRumble = t + 100 + this.random.nextInt(80);
            this.shot(HalleyContent.MOON_AFTERSHOCK.get(), 0.45F * near, 0.7F + 0.2F * this.random.nextFloat(), mark);
        }
        if (t > at.IMPACT + 40 && away < p.params.bowlRadius() * 1.3) {
            if (this.random.nextFloat() < 0.08F) {
                this.play(SoundEvents.GLASS_HIT, camera.add(this.gauss(6.0), -1.0, this.gauss(6.0)), 0.03F,
                    1.5F + 0.5F * this.random.nextFloat());
            }
            if (this.random.nextFloat() < 0.01F) {
                this.play(HalleyContent.ROCHE_STEAM.get(), camera.add(this.gauss(8.0), -1.0, this.gauss(8.0)), 0.04F, 1.2F);
            }
        }
    }

    /**
     * 2026-12-17 (Fable, C3): the windup as the land hears it, far off and quiet, from the red star's way (the previz's reel cme_ground: "a faint
     * high tone; far, dull clangs with the jolts", then "cracks, far off, faster and faster; silence as it goes out; two far booms"): the
     * star's tone swelling with its throbs and climbing with the winding, a clang and a groan on every jolt (each a step higher), a thin
     * whine while it is held, a whip crack on every snap, the suck-in of the implosion and its silence, then the bounce.
     */
    private void windupFar(Vec3 camera, int from, int t, float sky) {
        ProximaCmeClock at = this.plan.at;
        Vec3 star = camera.add(this.plan.starDirection().scale(1000.0));
        int kindle = Math.max(20, at.STAR - 40);
        if (at(from, t, kindle)) {
            this.land(HalleyContent.HUM.get(), kindle, at.POINT, 0.35F * sky, 1.5F, star).looping()
                .swell(s -> Math.min(1.0, at.starBright(s) * 1.4))
                .bend(s -> 1.0 + 0.22 * ProximaCmePlan.smooth(at.wound(s)) + 0.1 * at.strain(s)).start();
        }
        for (int i = 0; i < at.jolts(); i++) {
            int jolt = (int) Math.ceil(at.jolt(i));
            float step = i / (float) (at.jolts() - 1);
            if (at(from, t, jolt)) {
                this.shot(SoundEvents.ANVIL_LAND, 0.14F * sky, 0.5F + 0.1F * step, star);
            }
            if (at(from, t, jolt + 3)) {
                this.land(HalleyContent.ROCHE_GROAN.get(), jolt + 3, jolt + 28, 0.16F * sky, 0.5F + 0.3F * step, star).fade(2, 12).start();
            }
        }
        if (at(from, t, at.HOLD)) {
            this.land(SoundEvents.BEACON_AMBIENT, at.HOLD, at.SNAP, 0.1F * sky, 1.6F, star).looping().fade(20, 6).start();
        }
        for (int n = 0; n < ProximaCmeClock.LINES; n++) {
            if (at(from, t, (int) Math.ceil(at.snap(n)))) {
                this.shot(HalleyContent.ROCHE_CRACK.get(), 0.22F * sky, 1.35F, star);
            }
        }
        if (at(from, t, at.IMPLOSION)) {
            this.land(HalleyContent.PROXIMA_INHALE.get(), at.IMPLOSION, at.POINT, 0.35F * sky, 0.6F, star).start();
        }
        // eight ticks of silence, then two far booms, the second lower
        if (at(from, t, at.BOUNCE)) {
            this.shot(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.55F * sky, 0.5F, star);
        }
        if (at(from, t, at.BOUNCE + 4)) {
            this.shot(HalleyContent.BOOM.get(), 0.6F * sky, 0.5F, star);
        }
    }

    /**
     * 2026-12-17 (Fable, C3): the gate's shock wave passing the camera ({@link ProximaCmePlan#shockPasses}), wherever it is, film or not: a slap, a
     * gust of wind, leaves, a jolt, and dust and leaves thrown away from the gate. Looks only: nothing is hurt or moved. Weaker the further
     * out it has run, gone when it has.
     */
    private void shockPassing(ClientLevel level, Vec3 camera, int from, int t) {
        ProximaCmePlan p = this.plan;
        // 2026-12-17 (Fable, C3, integration): not while this client's film shows space: it shows the shock wave from out there, and the
        // jolt, gust and dust at the waiting film camera would land on the gate's shot (it has passed by the time the film is back on the land)
        if (t < p.at.SHOCK || this.inSpace(0.0F)) {
            return;
        }
        double passes = p.shockPasses(camera);
        float k = (float) Math.min(1.0, 2.5 * p.shockShown(passes));
        if (k < 0.05F || !at(from, t, (int) Math.ceil(passes))) {
            return;
        }
        Vec3 gate = p.gatePosition();
        this.shot(HalleyContent.PROXIMA_WAVE.get(), 0.8F * k, 1.1F, gate);
        this.land(SoundEvents.ELYTRA_FLYING, t, t + 44, 0.55F * k, 0.8F, null).looping().fade(3, 32).start();
        for (int i = 0; i < 3; i++) {
            this.play(SoundEvents.GRASS_BREAK, camera.add(this.gauss(5.0), this.gauss(1.0), this.gauss(5.0)), 0.04F * k,
                0.6F + 0.3F * this.random.nextFloat());
        }
        this.host.shake(camera, 0.4F * k, 60.0);
        this.slap(level, camera, new Vec3(camera.x - gate.x, 0.0, camera.z - gate.z), k, false);
    }

    /** IMPACT: a falling sub thump and a crack, the explosion, fire thrown out of the bowl, a hard shake reaching far. */
    private void impact(ClientLevel level, float near) {
        ProximaCmePlan p = this.plan;
        Vec3 mark = p.target;
        double bowl = p.params.bowlRadius();
        this.land(HalleyContent.PROXIMA_IMPACT.get(), p.at.IMPACT, p.at.IMPACT + 140, near, 1.0F, mark).start();
        this.land(HalleyContent.ROCHE_IMPACT.get(), p.at.IMPACT, p.at.IMPACT + 320, 0.8F * near, 0.7F, mark)
            .fade(0, 60).start();
        this.host.shake(mark, 0.9F, p.params.scorchRadius() * 4.0);
        // (2026-12-18, Fable, C3, round 4 review: SA-04A's one explosion at the mark (ProximaFx), no longer a ring of six more round the bowl: each
        // threw vanilla's grey puffs for about eight ticks, the smoke Adam turned down ("too much smoke"; his pick: no smoke at all))
        level.addParticle(ParticleTypes.EXPLOSION_EMITTER, true, mark.x, mark.y + 1.0, mark.z, 0.0, 0.0, 0.0);
        for (int i = 0; i < this.count(300); i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            Vec3 out = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            Vec3 at = mark.add(out.scale(bowl * (0.2 + 0.6 * this.random.nextDouble()))).add(0.0, 1.0 + this.random.nextDouble() * 3.0, 0.0);
            Vec3 v = out.scale(1.2 + this.random.nextDouble() * 2.0).add(0.0, 0.1 + this.random.nextDouble() * 0.4, 0.0);
            this.particle(level, this.random.nextFloat() < 0.7F ? ParticleTypes.FLAME : ParticleTypes.LAVA, at, v.x, v.y, v.z);
        }
    }

    /**
     * A blast of air at the camera: dust and the leaves of trees near it, flung along {@code away} (level), {@code k} as hard. {@code clean}: the
     * impact's air shock (round 4 review, the clean blast): a few specks of white ash instead of 40 white puffs.
     */
    private void slap(ClientLevel level, Vec3 camera, Vec3 away, float k, boolean clean) {
        Vec3 out = away.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
        for (int i = 0; i < this.count(Math.round((clean ? 15 : 40) * k)); i++) {
            Vec3 at = camera.add(this.gauss(6.0), this.gauss(1.5) - 1.0, this.gauss(6.0));
            if (at.distanceToSqr(camera) < 9.0) {
                // (right before the lens a puff is a handful of huge squares)
                continue;
            }
            double fling = (0.5 + this.random.nextDouble() * 0.6) * (0.5 + 0.5 * k);
            this.particle(level, clean ? ParticleTypes.WHITE_ASH : this.random.nextFloat() < 0.6F ? ParticleTypes.CLOUD : ParticleTypes.POOF, at,
                out.x * fling, 0.05 + this.random.nextDouble() * 0.15, out.z * fling);
        }
        for (int i = 0; i < 8; i++) {
            double x = camera.x + this.gauss(10.0);
            double z = camera.z + this.gauss(10.0);
            double ground = ground(level, x, z, camera.y);
            BlockState tree = treeTop(level, x, z, ground);
            if (tree == null || !tree.is(BlockTags.LEAVES)) {
                continue;
            }
            BlockParticleOption leaf = new BlockParticleOption(ParticleTypes.BLOCK, tree);
            for (int n = 0; n < this.count(Math.round(5 * k)); n++) {
                double fling = 0.6 + this.random.nextDouble() * 0.8;
                this.particle(level, leaf, new Vec3(x, ground + 2.0 + this.random.nextDouble() * 4.0, z), out.x * fling, 0.1, out.z * fling);
            }
        }
    }

    /** The film's own sounds, a set for each of its shots the land does not cover; each heard only while the film plays. */
    private void filmSounds() {
        float now = this.filmTime(0.0F);
        if (Float.isNaN(now)) {
            this.lastFilm = Integer.MIN_VALUE;
            return;
        }
        int ft = Mth.floor(now);
        if (this.lastFilm == Integer.MIN_VALUE) {
            this.lastFilm = ft < 20 ? -1 : ft - 1;
        }
        int from = this.lastFilm;
        if (ft <= from) {
            return;
        }
        this.lastFilm = ft;
        ProximaCmeClock at = this.plan.at;
        this.filmOpening(from, ft);
        this.filmStar(from, ft);
        this.filmWindup(from, ft);
        this.filmBolt(from, ft);
        // long only: seen from orbit: nearly silent, the thump felt rather than heard, a faint crackle as the auroras light
        if (at(from, ft, at.ORBIT)) {
            this.film(HalleyContent.PROXIMA_IMPACT.get(), at.ORBIT, at.WAVE_SHOT, 0.35F, 0.5F).fade(0, 30).start();
        }
        if (every(from, ft, at.ORBIT + 18, at.WAVE_SHOT - 10, 18)) {
            this.filmShot(HalleyContent.MOON_SIZZLE.get(), ft, 0.12F, 1.6F, 40);
        }
        // the wave, from in front of it: trees bursting like gunfire, debris
        if (at(from, ft, at.WAVE_SHOT + 10)) {
            this.film(HalleyContent.MOON_DEBRIS.get(), at.WAVE_SHOT + 10, at.AFTER, 0.6F, 0.8F).fade(0, 20).start();
        }
        // afterwards: the wind coming back
        if (at(from, ft, at.AFTER)) {
            this.film(SoundEvents.ELYTRA_FLYING, at.AFTER, at.FILM_END, 0.3F, 0.5F).looping().fade(40, 30).start();
        }
    }

    /** The uplink, leaving Earth, the transit. */
    private void filmOpening(int from, int ft) {
        ProximaCmeClock at = this.plan.at;
        // the uplink: the Flare's hum an octave lower, a second tone under it
        if (at(from, ft, 9)) {
            this.film(HalleyContent.HUM.get(), 9, at.LEAVE, 0.6F, 0.5F).fade(10, 10).start();
            this.film(HalleyContent.ROCHE_HUM.get(), 9, at.LEAVE, 0.45F, 0.75F).fade(14, 10).start();
        }
        // leaving Earth: wind rushing past, cut at the white punch to near silence and a deep drone for space
        if (at(from, ft, at.LEAVE)) {
            this.film(SoundEvents.ELYTRA_FLYING, at.LEAVE, at.ORBIT_VIEW, 0.8F, 1.2F).looping().fade(6, 0)
                .swell(s -> 0.4 + 0.6 * ProximaCmePlan.ramp(s, at.LEAVE, at.ORBIT_VIEW)).start();
        }
        if (at(from, ft, at.ORBIT_VIEW - 3)) {
            this.filmShot(HalleyContent.EVAC.get(), ft, 0.6F, 0.7F, 30);
        }
        if (at(from, ft, at.ORBIT_VIEW)) {
            this.film(HalleyContent.ROCHE_HUM.get(), at.ORBIT_VIEW, at.TRANSIT + 4, 0.7F, 0.55F).fade(12, 6).start();
        }
        // the transit: a long rising rush, stopped hard into silence at the white (the short film's runs straight on into the star)
        if (at(from, ft, at.TRANSIT)) {
            int end = at.STAR - 2;
            this.film(HalleyContent.APPROACH.get(), at.TRANSIT, end, 0.9F, 1.9F).start();
            this.film(SoundEvents.ELYTRA_FLYING, at.TRANSIT, end, 0.7F, 0.6F).looping().fade(20, 0)
                .swell(s -> 0.3 + 0.7 * ProximaCmePlan.ramp(s, at.TRANSIT, end))
                .bend(s -> 1.0 + 1.6 * ProximaCmePlan.ramp(s, at.TRANSIT, end)).start();
        }
    }

    /**
     * At Proxima. The long film: the star's surface (a huge low roar, close, that echoes on lower inside the sphere; crackle and hiss; the
     * arch's hum passing overhead), the inside, servos by the thousand as the iris opens, falling away as it leaves. The short film comes out
     * of the streaks upon the sphere already being wound: the rush breaks off into a deep hum, and a clang at once.
     */
    private void filmStar(int from, int ft) {
        ProximaCmeClock at = this.plan.at;
        if (!at.extended) {
            if (at(from, ft, at.STAR)) {
                this.filmShot(SoundEvents.ANVIL_LAND, ft, 0.6F, 0.5F, 40);
                this.filmShot(HalleyContent.ROCHE_GROAN.get(), ft, 0.5F, 0.55F, 30);
            }
            return;
        }
        if (at(from, ft, at.STAR)) {
            this.film(HalleyContent.MOON_FALL.get(), at.STAR, at.OUT + 20, 1.0F, 0.5F).fade(4, 40)
                .swell(s -> s < at.INSIDE ? 1.0 : 0.6).start();
        }
        if (at(from, ft, at.STAR + 6) || at(from, ft, at.STAR + 72)) {
            this.film(HalleyContent.MOON_SIZZLE.get(), ft, at.INSIDE, 0.45F, 0.8F).fade(0, 6).start();
        }
        if (at(from, ft, at.STAR + 24)) {
            int arch = at.STAR + 24;
            this.film(HalleyContent.ROCHE_HUM.get(), arch, at.INSIDE, 0.8F, 0.5F)
                .swell(s -> 0.2 + 0.8 * Math.sin(Math.PI * ProximaCmePlan.ramp(s, arch, at.INSIDE))).start();
        }
        if (ft >= at.IRIS && ft < at.OUT && this.random.nextFloat() < 0.3F) {
            this.filmShot(this.random.nextBoolean() ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, ft,
                0.08F + 0.1F * this.random.nextFloat(), 0.5F + 0.5F * this.random.nextFloat(), 20);
        }
        if (every(from, ft, at.IRIS + 2, at.OUT, 3)) {
            this.filmShot(SoundEvents.IRON_DOOR_CLOSE, ft, 0.4F, (ft - at.IRIS) % 6 < 3 ? 0.5F : 0.62F, 30);
        }
    }

    /**
     * 2026-12-17 (Fable, C3): THE WINDUP ("wind and snap", his pick), as the film's shot lists hear it. The rings take hold: two enormous
     * bearings beginning to turn, one low, one lower, and a rising hum as each line catches. Each jolt: a ratchet the size of a moon, a
     * clang, a groan of metal after it; the hum climbs a step with every one. Held: almost nothing, a wire-thin whine, metal ticking, one
     * long creak. The snaps: a crack like a whip, a falling twang, an echo off the sphere, at the end run together into one tearing roar.
     * The implosion: every sound sucked backwards into one point (all of these are cut there), eight ticks of true silence, then a double
     * boom, the second one lower, and glass.
     */
    private void filmWindup(int from, int ft) {
        ProximaCmeClock at = this.plan.at;
        // (the short film comes upon it already wound a little: nothing of it before the film is there)
        int bed = Math.max(at.RINGS, at.STAR);
        // 2026-12-17 (Fable, C3, integration): the long film's hum comes in as it backs out of the iris (its shot "the rings take hold"
        // starts at OUT), under the surface's roar falling away, so the pull back to the whole sphere is not two seconds of silence
        int hum = at.extended ? at.OUT : bed;
        if (at(from, ft, hum)) {
            this.film(HalleyContent.ROCHE_HUM.get(), hum, at.POINT, 0.7F, 0.5F).looping().fade(at.extended ? 40 : 6, 0)
                .swell(s -> s < at.HOLD ? 1.0 : s < at.SNAP ? 0.4 : 0.8)
                .bend(s -> 1.0 + 0.9 * at.wound(s) + 1.2 * at.cave(s)).start();
        }
        if (at(from, ft, bed) && at.JOLT0 - bed > 20) {
            this.film(HalleyContent.MOON_SETTLE.get(), bed, at.JOLT0, 0.6F, 0.5F).fade(10, 20).start();
            this.film(HalleyContent.ROCHE_GROAN.get(), bed, at.JOLT0, 0.45F, 0.5F).looping().fade(30, 20)
                .bend(s -> 1.0 + 0.2 * at.align(s)).start();
        }
        for (int k = 0; k < ProximaCmeClock.LINES; k++) {
            int caught = at.RINGS + 24 + (int) ((at.JOLT0 - at.RINGS - 26) * (k + 0.5) / ProximaCmeClock.LINES);
            if (caught >= bed && at(from, ft, caught)) {
                this.filmShot(SoundEvents.BEACON_POWER_SELECT, ft, 0.3F, 0.5F + 0.04F * k, 40);
            }
        }
        for (int i = 0; i < at.jolts(); i++) {
            int jolt = (int) Math.ceil(at.jolt(i));
            if (jolt < bed) {
                continue;
            }
            float step = i / (float) (at.jolts() - 1);
            if (at(from, ft, jolt)) {
                this.filmShot(SoundEvents.IRON_DOOR_CLOSE, ft, 0.8F, 0.5F, 20);
                this.filmShot(SoundEvents.ANVIL_LAND, ft, 0.6F, 0.5F + 0.15F * step, 40);
                this.filmShot(HalleyContent.ROCHE_CRACK.get(), ft, 0.35F, 0.55F, 30);
            }
            if (at(from, ft, jolt + 3)) {
                this.film(HalleyContent.ROCHE_GROAN.get(), jolt + 3, jolt + 30, 0.55F, 0.55F + 0.35F * step).fade(2, 14).start();
            }
        }
        if (at(from, ft, at.HOLD)) {
            this.film(SoundEvents.BEACON_AMBIENT, at.HOLD, at.SNAP, 0.35F, 1.7F).looping().fade(20, 0).start();
            this.film(HalleyContent.MOON_SETTLE.get(), at.HOLD + 10, at.SNAP, 0.5F, 0.5F).fade(10, 20).start();
        }
        if (ft >= at.HOLD && ft < at.SNAP && this.random.nextFloat() < 0.12F) {
            this.filmShot(SoundEvents.CHAIN_HIT, ft, 0.1F + 0.08F * this.random.nextFloat(), 1.4F + 0.5F * this.random.nextFloat(), 10);
        }
        for (int n = 0; n < ProximaCmeClock.LINES; n++) {
            int snap = (int) Math.ceil(at.snap(n));
            if (at(from, ft, snap)) {
                this.filmShot(HalleyContent.ROCHE_CRACK.get(), ft, 0.9F, 1.3F + 0.02F * n, 30);
                this.film(HalleyContent.ROCHE_RING.get(), snap, snap + 24, 0.5F, 1.4F).fade(0, 8)
                    .bend(s -> 1.0 - 0.45 * ProximaCmePlan.ramp(s, snap, snap + 20)).start();
            }
            // the echo off the sphere, until they come too fast for one
            if (n < 8 && at(from, ft, snap + 6)) {
                this.filmShot(HalleyContent.ROCHE_CRACK.get(), ft, 0.3F, 0.9F, 30);
            }
        }
        int roar = (int) Math.ceil(at.snap(6));
        if (at(from, ft, roar)) {
            this.film(HalleyContent.MOON_TEAR.get(), roar, at.POINT, 0.85F, 0.8F).fade(8, 0)
                .swell(s -> 0.4 + 0.6 * ProximaCmePlan.ramp(s, roar, at.IMPLOSION)).start();
        }
        if (at(from, ft, at.IMPLOSION)) {
            this.film(HalleyContent.PROXIMA_INHALE.get(), at.IMPLOSION, at.POINT, 1.0F, 0.5F).start();
        }
        int suck = at.IMPLOSION + (at.POINT - at.IMPLOSION) / 4;
        if (at(from, ft, suck)) {
            this.film(HalleyContent.MOON_INHALE.get(), suck, at.POINT, 0.9F, 0.75F).start();
        }
        if (at(from, ft, at.BOUNCE)) {
            this.film(HalleyContent.PROXIMA_IMPACT.get(), at.BOUNCE, at.FIRE + 6, 1.0F, 0.9F).fade(0, 6).start();
        }
        if (at(from, ft, at.BOUNCE + 2)) {
            this.filmShot(SoundEvents.GLASS_BREAK, ft, 0.8F, 0.5F, 30);
        }
        if (at(from, ft, at.BOUNCE + 4)) {
            this.film(HalleyContent.BOOM.get(), at.BOUNCE + 4, at.FIRE + 20, 1.0F, 0.6F).fade(0, 12).start();
        }
        if (at(from, ft, at.BOUNCE + 5)) {
            this.filmShot(SoundEvents.GLASS_BREAK, ft, 0.6F, 0.7F, 30);
        }
        if (at(from, ft, at.BOUNCE + 6)) {
            this.film(HalleyContent.ROCHE_RING.get(), at.BOUNCE + 6, at.RIDE, 0.5F, 1.0F).fade(0, 10).start();
        }
    }

    /** It fires, the relay (long only), the gate. */
    private void filmBolt(int from, int ft) {
        ProximaCmeClock at = this.plan.at;
        // the bolt's scream runs on to the relay, or in the short film all the way to the gate
        int ride = at.extended ? at.RELAY_SHOT : at.GATE;
        // a crack, a falling sub, a roar with a metal ring; then beside the bolt its steady scream
        if (at(from, ft, at.FIRE)) {
            this.film(HalleyContent.ROCHE_CRACK.get(), at.FIRE, at.RIDE + 20, 1.0F, 1.0F).start();
            this.film(HalleyContent.PROXIMA_IMPACT.get(), at.FIRE, ride, 0.9F, 0.6F).fade(0, 20).start();
        }
        if (at(from, ft, at.FIRE + 2)) {
            this.film(HalleyContent.MOON_TEAR.get(), at.FIRE + 2, ride, 0.8F, 0.9F).fade(0, 10).start();
        }
        if (at(from, ft, at.RIDE)) {
            this.film(HalleyContent.ROCHE_WHISTLE.get(), at.RIDE, ride, 0.55F, 0.9F).looping().fade(8, 4).start();
            this.film(SoundEvents.ELYTRA_FLYING, at.RIDE, ride, 0.6F, 1.5F).looping().fade(8, 4).start();
        }
        // long only: the bolt arriving as a rising scream, a deep gong as it hits the relay, the narrower bolt's hum after
        if (at(from, ft, at.RELAY_SHOT)) {
            this.film(HalleyContent.ROCHE_WHISTLE.get(), at.RELAY_SHOT, at.RELAY_HIT + 1, 0.8F, 2.0F)
                .swell(s -> 0.3 + 0.7 * ProximaCmePlan.ramp(s, at.RELAY_SHOT, at.RELAY_HIT)).start();
        }
        if (at(from, ft, at.RELAY_HIT)) {
            this.filmShot(SoundEvents.BELL_BLOCK, ft, 1.0F, 0.5F, 60);
            this.filmShot(SoundEvents.BELL_RESONATE, ft, 0.6F, 0.5F, at.GATE - ft);
            this.film(HalleyContent.ROCHE_RING.get(), at.RELAY_HIT, at.GATE, 0.6F, 0.5F).fade(0, 24).start();
        }
        if (at(from, ft, at.RELAY_HIT + 4)) {
            this.film(SoundEvents.BEACON_AMBIENT, at.RELAY_HIT + 4, at.GATE, 0.3F, 1.6F).looping().fade(10, 10).start();
        }
        // the gate: heavy panels unfolding over a low, tense bed; a strained, rising groan and rattling as it holds; the whump
        // with all highs cut as it vents; the release
        if (at(from, ft, at.GATE)) {
            this.film(HalleyContent.ROCHE_HUM.get(), at.GATE, at.SHOCK, 0.45F, 0.5F).looping().fade(20, 0).start();
        }
        if (at(from, ft, at.GATE + 8)) {
            this.film(HalleyContent.MOON_SETTLE.get(), at.GATE + 8, at.CATCH, 0.6F, 0.6F).fade(0, 8).start();
        }
        if (every(from, ft, at.GATE + 8, at.CATCH - 4, 3)) {
            this.filmShot(SoundEvents.IRON_DOOR_OPEN, ft, 0.45F, (ft - at.GATE) / 3 % 2 == 0 ? 0.5F : 0.56F, 30);
        }
        if (at(from, ft, at.CATCH)) {
            this.filmShot(HalleyContent.ROCHE_CRACK.get(), ft, 0.8F, 0.7F, 80);
            this.filmShot(HalleyContent.PROXIMA_WAVE.get(), ft, 0.7F, 0.7F, 80);
            this.film(HalleyContent.ROCHE_GROAN.get(), at.CATCH, at.SHOCK, 1.0F, 0.5F).looping().fade(10, 0)
                .swell(s -> 0.35 + 0.65 * at.gateHold(s)).bend(s -> 1.0 + 0.8 * at.gateHold(s)).start();
        }
        double shake = at.gateShake(ft);
        if (ft > at.CATCH && this.random.nextFloat() < 0.6 * shake * shake) {
            this.filmShot(SoundEvents.CHAIN_HIT, ft, 0.25F, 0.6F + 0.4F * this.random.nextFloat(), 10);
        }
        if (at(from, ft, at.SHOCK)) {
            this.film(HalleyContent.PROXIMA_IMPACT.get(), at.SHOCK, at.FLASH, 1.0F, 0.5F).fade(0, 8).start();
            this.film(HalleyContent.MOON_SHOCKWAVE.get(), at.SHOCK, at.FLASH, 0.7F, 0.55F).fade(0, 8).start();
        }
        if (at(from, ft, at.GATE_FIRES)) {
            this.film(HalleyContent.MOON_TEAR.get(), at.GATE_FIRES, at.FLASH + 2, 0.9F, 1.3F).start();
            this.filmShot(HalleyContent.ROCHE_CRACK.get(), ft, 0.7F, 1.2F, 40);
        }
    }

    /** Whether the wall of fire is rolling out at {@code t}. */
    private boolean rolling(double t) {
        double since = t - this.plan.at.IMPACT - ProximaCmePlan.WAVE_DELAY;
        return since > 0.0 && since < ProximaCmePlan.WAVE_TICKS;
    }

    private void landParticles(ClientLevel level, Vec3 camera, int t) {
        ProximaCmePlan p = this.plan;
        ProximaCmeClock at = p.at;
        Vec3 mark = p.target;
        double scorch = p.params.scorchRadius();
        double bowl = p.params.bowlRadius();
        double away = p.horizontal(camera.x, camera.z);
        // the flash: what stands under the open sky throws up embers round the camera (2026-12-18, Fable, C3, round 4: no smoke any more)
        this.shockDust(level, camera, t);
        if (t > at.FLASH && t < at.FLASH + 70 && away < scorch * 1.5
            && level.canSeeSky(BlockPos.containing(camera))) {
            for (int i = 0; i < this.count(3); i++) {
                Vec3 spot = camera.add(this.gauss(14.0), this.gauss(4.0) - 2.0, this.gauss(14.0));
                this.particle(level, ParticleTypes.SMALL_FLAME, spot, 0.0, 0.03 + this.random.nextFloat() * 0.05, 0.0);
            }
        }
        double wave = p.waveRadius(t);
        boolean rolling = this.rolling(t);
        // water under the open sky steams in the flash and as the wall of fire passes
        boolean steaming = t >= at.FLASH && t < at.FLASH + 80 && away < scorch * 1.5
            || rolling && Math.abs(wave - away) < 40.0;
        if (steaming) {
            this.steam(level, camera);
        }
        // the wall of fire: fire and dust along its front, the trees it reaches bursting; in the film's wide shot of it, all along
        // the front in view, and the land rumbling under the camera
        boolean wide = this.filmWeight() > 0.5F && t >= at.WAVE_SHOT && t < at.AFTER;
        if (wide && rolling && t % 4 == 0) {
            this.host.shake(camera, 0.18F, 400.0);
        }
        if (rolling && (wide || Math.abs(wave - away) < 90.0)) {
            this.front(level, camera, wave, wide);
        }
        // afterwards: small embers popping out of the glowing bowl and off the charred land, ash drifting near the camera. 2026-12-18 (Fable, C3,
        // round 4; Adam: "too much smoke", his pick "Clean blast like SA-04A"): the columns of smoke over the bowl and off the char are gone
        if (t > at.IMPACT + 30 && t < at.IMPACT + 400) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double r = bowl * 0.9 * Math.sqrt(this.random.nextDouble());
            double x = mark.x + Math.cos(a) * r;
            double z = mark.z + Math.sin(a) * r;
            if (Math.hypot(x - camera.x, z - camera.z) < 160.0) {
                double y = ground(level, x, z, mark.y - p.params.depth() * 0.5);
                this.particle(level, this.random.nextFloat() < 0.5F ? ParticleTypes.LAVA : ParticleTypes.SMALL_FLAME, new Vec3(x, y + 0.5, z),
                    0.0, 0.05, 0.0);
            }
            if (t % 3 == 0) {
                double b = this.random.nextDouble() * Math.PI * 2.0;
                double rr = bowl + this.random.nextDouble() * (p.params.charRadius() - bowl);
                double cx = mark.x + Math.cos(b) * rr;
                double cz = mark.z + Math.sin(b) * rr;
                if (Math.hypot(cx - camera.x, cz - camera.z) < 160.0) {
                    this.particle(level, ParticleTypes.SMALL_FLAME, new Vec3(cx, ground(level, cx, cz, mark.y) + 0.5, cz), 0.0, 0.04, 0.0);
                }
            }
        }
        if (t > at.IMPACT + 20 && away < scorch * 1.25) {
            for (int i = 0; i < this.count(4); i++) {
                Vec3 spot = camera.add(this.gauss(10.0), this.random.nextDouble() * 6.0, this.gauss(10.0));
                float pick = this.random.nextFloat();
                this.particle(level, pick < 0.55F ? ParticleTypes.WHITE_ASH : pick < 0.9F ? ParticleTypes.ASH : ParticleTypes.SMALL_FLAME, spot,
                    0.0, -0.02, 0.0);
            }
        }
    }

    /**
     * 2026-12-17 (Fable, C3): the gate's wall of white air where it runs over the land near the camera (within 160 blocks of it, either way):
     * dust thrown up along its foot and carried out with it, away from the gate (the previz: "a wall of white air with the dust behind it").
     */
    private void shockDust(ClientLevel level, Vec3 camera, int t) {
        ProximaCmePlan p = this.plan;
        double since = t - p.at.SHOCK;
        if (since <= 0.0 || since > 64.0) {
            return;
        }
        Vec3 gate = p.gatePosition();
        double ring = p.shockRing(t, p.target.y);
        double away = Math.hypot(camera.x - gate.x, camera.z - gate.z);
        float k = (float) (1.0 - ProximaCmePlan.smooth((since - 32.0) / 32.0));
        if (ring <= 1.0 || Math.abs(ring - away) > 160.0) {
            return;
        }
        double facing = Math.atan2(camera.z - gate.z, camera.x - gate.x);
        double spread = Math.min(1.2, 90.0 / Math.max(1.0, ring));
        for (int i = 0; i < this.count(Math.round(18 * k)); i++) {
            double a = facing + this.gauss(spread);
            double r = ring + this.gauss(3.0);
            double x = gate.x + Math.cos(a) * r;
            double z = gate.z + Math.sin(a) * r;
            Vec3 at = new Vec3(x, ground(level, x, z, camera.y) + 0.4 + this.random.nextDouble() * 3.0, z);
            double fling = 0.8 + this.random.nextDouble() * 0.9;
            this.particle(level, this.random.nextFloat() < 0.55F ? ParticleTypes.CLOUD : ParticleTypes.POOF, at,
                Math.cos(a) * fling, 0.04 + this.random.nextDouble() * 0.12, Math.sin(a) * fling);
        }
    }

    private void steam(ClientLevel level, Vec3 camera) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 24; i++) {
            int x = Mth.floor(camera.x + this.gauss(14.0));
            int z = Mth.floor(camera.z + this.gauss(14.0));
            at.set(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
            if (level.getFluidState(at).is(FluidTags.WATER) && level.canSeeSky(at.above())) {
                this.particle(level, ParticleTypes.CLOUD, Vec3.atCenterOf(at).add(0.0, 0.6, 0.0), this.gauss(0.02),
                    0.06 + this.random.nextDouble() * 0.08, this.gauss(0.02));
                if (this.random.nextFloat() < 0.04F) {
                    this.play(SoundEvents.FIRE_EXTINGUISH, Vec3.atCenterOf(at), 0.02F, 0.6F + this.random.nextFloat() * 0.4F);
                }
            }
        }
    }

    /** Along the wall of fire's front at {@code wave} blocks out, facing the camera. */
    private void front(ClientLevel level, Vec3 camera, double wave, boolean wide) {
        Vec3 mark = this.plan.target;
        double facing = Math.atan2(camera.z - mark.z, camera.x - mark.x);
        double spread = wide ? 1.1 : Math.min(1.0, 60.0 / Math.max(1.0, wave));
        boolean heard = false;
        for (int i = 0; i < this.count(wide ? 36 : 14); i++) {
            double a = facing + this.gauss(spread);
            double x = mark.x + Math.cos(a) * (wave + 3.0);
            double z = mark.z + Math.sin(a) * (wave + 3.0);
            double ground = ground(level, x, z, mark.y);
            BlockState tree = treeTop(level, x, z, ground);
            if (tree != null) {
                BlockParticleOption bits = new BlockParticleOption(ParticleTypes.BLOCK, tree);
                Vec3 top = new Vec3(x, ground + 1.0 + this.random.nextDouble() * 5.0, z);
                for (int k = 0; k < 6; k++) {
                    double fling = 0.6 + this.random.nextDouble() * 0.9;
                    this.particle(level, bits, top.add(this.gauss(1.5), this.gauss(1.0), this.gauss(1.5)), Math.cos(a) * fling,
                        0.25 + this.random.nextDouble() * 0.5, Math.sin(a) * fling);
                }
                // (2026-12-18, C3, round 4: a flame, no smoke)
                this.particle(level, ParticleTypes.FLAME, top, Math.cos(a) * 0.4, 0.2, Math.sin(a) * 0.4);
                // a tree bursting: like gunfire, one at a time; heard from the film's camera far off too, along its line
                if (!heard && this.random.nextFloat() < (wide ? 0.4F : 0.3F)) {
                    heard = true;
                    if (top.distanceTo(camera) < 48.0) {
                        this.play(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, top, 0.12F, 0.5F + 0.3F * this.random.nextFloat());
                    } else if (wide) {
                        this.shot(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 0.25F + 0.25F * this.random.nextFloat(),
                            0.5F + 0.3F * this.random.nextFloat(), top);
                    }
                }
                continue;
            }
            Vec3 at = new Vec3(x, ground + 0.5, z);
            float pick = this.random.nextFloat();
            // (2026-12-18, C3, round 4: sparks and embers along the wall, no smoke)
            this.particle(level, pick < 0.45F ? ParticleTypes.ELECTRIC_SPARK : pick < 0.8F ? ParticleTypes.FLAME : ParticleTypes.LAVA,
                at, Math.cos(a) * 0.3, 0.15 + this.random.nextDouble() * 0.35, Math.sin(a) * 0.3);
        }
    }

    // ---- After the strike, every client tick: the storm, the hot bowl. --------------------------------------------------------

    /** From the client tick, also long after a strike: the storm, the hot bowl. */
    public static void tickAfter() {
        if (afterFailed) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.isPaused()) {
            return;
        }
        ProximaCmeAfter.Sight sight = ProximaCmeAfter.sight(0.0F);
        if (sight == null) {
            return;
        }
        try {
            boolean first = true;
            for (ProximaCmeAfter.Sight each : ProximaCmeAfter.sights(0.0F)) {
                after(minecraft, level, each, first);
                first = false;
            }
        } catch (RuntimeException failed) {
            afterFailed = true;
            HalleyAddon.LOG.error("The Proxima CME's storm and hot bowl failed; they are switched off on this client", failed);
        }
    }

    /** {@code first}: the storm and the auroras are one for all the CMEs in the sky, each bowl is its own. */
    private static void after(Minecraft minecraft, ClientLevel level, ProximaCmeAfter.Sight sight, boolean first) {
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        RandomSource random = level.getRandom();
        double storm = first ? ProximaCmeAfter.storm(0.0F, camera) : 0.0;
        if (storm > 0.03) {
            sparks(level, camera, random, storm);
            // the radio out: a faint static crackle now and then
            if (sight.since() < ProximaCmePlan.Sky.RADIO_LASTS && random.nextFloat() < 0.025F * storm) {
                minecraft.getSoundManager().play(new SimpleSoundInstance(SoundEvents.FIRE_AMBIENT.getLocation(), SoundSource.AMBIENT,
                    (float) (0.25 * storm), 1.6F + 0.4F * random.nextFloat(), SoundInstance.createUnseededRandom(), false, 0,
                    SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true));
            }
        }
        double since = sight.since();
        // a faint crackle now and then while the auroras burn overhead
        if (first && since > 0.0 && random.nextFloat() < 0.004F) {
            SkyLook aurora = aurora(0.0F, camera);
            if (aurora != null && random.nextFloat() < aurora.aurora()) {
                minecraft.getSoundManager().play(new SimpleSoundInstance(SoundEvents.FIRE_AMBIENT.getLocation(), SoundSource.AMBIENT,
                    0.08F, 1.9F, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true));
            }
        }
        int radiation = sight.plan().params.radiationTicks();
        if (radiation != 0 && since >= 0.0 && (radiation == ProximaParams.PERMANENT || since < radiation)) {
            float left = radiation == ProximaParams.PERMANENT ? 1.0F : (float) (1.0 - since / radiation);
            hotBowl(minecraft, level, camera, random, sight.plan(), left * sight.left());
        }
    }

    /** The magnetic storm: redstone near the camera sparks. */
    private static void sparks(ClientLevel level, Vec3 camera, RandomSource random, double storm) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int tries = (int) Math.ceil(30 * storm);
        for (int i = 0; i < tries; i++) {
            at.set(camera.x + random.nextGaussian() * 10.0, camera.y + random.nextGaussian() * 4.0, camera.z + random.nextGaussian() * 10.0);
            BlockState state = level.getBlockState(at);
            boolean wire = state.is(Blocks.REDSTONE_WIRE);
            if ((wire || state.is(Blocks.REDSTONE_LAMP) || state.is(Blocks.REDSTONE_TORCH) || state.is(Blocks.REDSTONE_WALL_TORCH)
                || state.is(Blocks.REDSTONE_BLOCK)) && random.nextFloat() < 0.6F) {
                Vec3 spark = Vec3.atCenterOf(at).add(0.0, wire ? -0.4 : 0.0, 0.0);
                for (int k = 0; k < 3; k++) {
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, spark.x, spark.y, spark.z, random.nextGaussian() * 0.15,
                        random.nextDouble() * 0.15, random.nextGaussian() * 0.15);
                }
                level.addParticle(new DustParticleOptions(new Vector3f(1.0F, 0.1F, 0.05F), 1.2F), spark.x, spark.y, spark.z, 0.0, 0.05, 0.0);
            }
        }
    }

    /** The bowl while it stays dangerous: crimson motes and sparks shimmering up near the camera (about 12 a tick), a hum at its edge. */
    private static void hotBowl(Minecraft minecraft, ClientLevel level, Vec3 camera, RandomSource random, ProximaCmePlan plan, float left) {
        double radius = plan.params.bowlRadius() + 40.0;
        double away = plan.horizontal(camera.x, camera.z);
        if (away > radius + 48.0 || left <= 0.0F) {
            return;
        }
        int n = Math.round(12 * particleShare(minecraft) * (0.35F + 0.65F * left));
        for (int i = 0; i < n; i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = Math.sqrt(random.nextDouble()) * 40.0;
            double x = camera.x + Math.cos(a) * r;
            double z = camera.z + Math.sin(a) * r;
            if (plan.horizontal(x, z) > radius * plan.edge(x, z)) {
                continue;
            }
            double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) + 0.2;
            level.addParticle(random.nextFloat() < 0.8F ? new DustParticleOptions(new Vector3f(0.95F, 0.15F, 0.35F), 0.9F)
                : ParticleTypes.END_ROD,
                x, y, z, 0.0, 0.03 + random.nextDouble() * 0.04, 0.0);
        }
        if (Math.abs(away - radius) < 12.0 && level.getGameTime() % 50 == 0) {
            minecraft.getSoundManager().play(new SimpleSoundInstance(HalleyContent.HUM.get().getLocation(), SoundSource.AMBIENT,
                0.5F * left, 0.5F, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true));
        }
    }

    // ---- The sky (drawn by client/sky/HalleySky). ---------------------------------------------------------------------------

    /**
     * How red the sky is: crimson from the flash, a quarter of it left by the film's end, clear at the strike's end (the previz's
     * {@code red}).
     */
    private static double red(ProximaCmeClock at, double t) {
        return ProximaCmePlan.smooth((t - at.FLASH) / 16.0)
            * (1.0 - 0.75 * ProximaCmePlan.smooth((t - (at.AFTER - 20.0)) / (at.FILM_END - at.AFTER + 20.0)))
            * (1.0 - ProximaCmePlan.smooth((t - at.FILM_END) / (double) (at.DURATION - at.FILM_END)));
    }

    /** How much of the sky's colour reaches the camera: all of it out to 1,800 blocks (more for a stronger cast), none past 3,200. */
    private float skyWeight(Vec3 camera) {
        double reach = 1800.0 + Math.max(0.0, this.plan.params.scorchRadius() - ProximaCmeParams.SCORCH);
        return (float) (1.0 - ProximaCmePlan.smooth((this.plan.horizontal(camera.x, camera.z) - reach) / 1400.0));
    }

    /** What the strike makes of the sky's colour (client/sky/HalleySky draws it); null: nothing. */
    @Nullable
    public SkyLook sky(float partial, Vec3 camera) {
        if (this.broken) {
            return null;
        }
        try {
            return this.skyLook(partial, camera);
        } catch (RuntimeException failed) {
            this.fail("sky", failed);
            return null;
        }
    }

    @Nullable
    private SkyLook skyLook(float partial, Vec3 camera) {
        ProximaCmePlan p = this.plan;
        ProximaCmeClock at = p.at;
        double t = Math.min(this.time(partial), at.DURATION);
        float w = this.skyWeight(camera);
        if (t < at.FIRE || w <= 0.002F) {
            return null;
        }
        float flashes = HalleyClientConfig.worldFlashes() ? 1.0F : 1.0F / 3.0F;
        double red = red(at, t);
        // while the star blazes before the flash: a faint red tint only
        double blaze = 0.12 * Math.min(1.0, at.starBright(t)) * (1.0 - ProximaCmePlan.smooth((t - at.FLASH) / 16.0));
        float night = (float) Math.max(0.85 * red, blaze);
        float flash = (float) (1.6 * ProximaCmePlan.pulse(t, at.FLASH, 12.0)
            + 1.5 * ProximaCmePlan.pulse(t, at.IMPACT, 10.0))
            * flashes;
        float veil = (float) (0.6 * ProximaCmePlan.smooth((t - (at.IMPACT + 10.0)) / 40.0)
            * (1.0 - ProximaCmePlan.smooth((t - (at.DURATION - 60.0)) / 60.0)));
        // the glow: round the gate as it heats, then with the mass as it falls, brighter as it nears, then the burning mark (2026-12-18, Fable,
        // C3, round 4: the mass, ProximaCmeHeavens.massCentre, where the pillar's head was)
        Vec3 head = ProximaCmeHeavens.massCentre(p, Math.max(t, at.CATCH));
        double fall = t < at.PILLAR || t >= at.IMPACT ? 0.0 : ProximaCmePlan.ramp(t, at.PILLAR, at.IMPACT);
        double impactGlow = t < at.IMPACT ? 0.9 * fall * fall : 1.8 * Math.exp(-(t - at.IMPACT) / 30.0);
        // (2026-12-17, C3, round 3, the integrator: the gate's heat only while there is a gate; it stayed at 0.2 to the end, a glow toward
        // a gate long gone)
        double gateGlow = 0.5 * red + 0.6 * at.gateHeat(t) * (at.gateThere(t) ? at.gateKeep(t) : 0.0);
        Vec3 toGate = unit(head.subtract(camera));
        Vec3 toMark = unit(p.target.add(0.0, 20.0, 0.0).subtract(camera));
        Vec3 toward = t < at.IMPACT ? toGate : unit(toGate.lerp(toMark, impactGlow / (impactGlow + gateGlow + 1.0E-6)));
        float glow = (float) (impactGlow + gateGlow);
        double since = t - at.IMPACT;
        ClientLevel level = Minecraft.getInstance().level;
        float aurora = since <= 0.0 || level == null ? 0.0F
            : (float) (0.9 * ProximaCmePlan.Sky.aurora(since) * auroraLight(level, partial, since) * auroraReach(p, camera));
        // with a shader pack on, the red sky is the pack's sunset: wound on at the flash, and on round to the same time of day (or
        // back) at the end
        double held = ProximaCmePlan.smooth((t - at.FLASH) / 16.0);
        double wound = this.toSunset * held * w;
        double rise = ProximaCmePlan.smooth((t - (at.AFTER - 20.0)) / (at.DURATION - at.AFTER + 20.0));
        double shift = wound >= 12000.0 ? wound + (24000.0 - wound) * rise : wound * (1.0 - rise);
        return new SkyLook(night * w, 0.0F, aurora, veil * w, 0.0F, flash * w, toward, glow * w, 1.0F, Vec3.ZERO, (float) (0.4 * red) * w,
            (float) (p.seed & 1023L), (float) shift, SkyLook.PALETTE_PROXIMA);
    }

    /** The auroras after it, as {@link ProximaFx#aurora}; null: none now. */
    @Nullable
    public static SkyLook aurora(float partial, Vec3 camera) {
        ProximaCmeAfter.Sight sight = ProximaCmeAfter.sight(partial);
        ClientLevel level = Minecraft.getInstance().level;
        if (sight == null || level == null || sight.since() <= 0.0) {
            return null;
        }
        float strength = (float) (ProximaCmePlan.Sky.aurora(sight.since()) * sight.left() * auroraReach(sight.plan(), camera)
            * auroraLight(level, partial, sight.since()));
        if (!(strength > 0.002F)) {
            return null;
        }
        return new SkyLook(0.0F, 0.0F, 0.9F * strength, 0.0F, 0.0F, 0.0F, ProximaCosmos.UP, 0.0F, 0.0F, Vec3.ZERO, 0.0F,
            (float) (sight.plan().seed & 1023L), 0.0F, SkyLook.PALETTE_PROXIMA);
    }

    /** Red over green curtains by night; by day only a trace of them, and only in the first hour after the strike (as the previz). */
    private static double auroraLight(ClientLevel level, float partial, double since) {
        double night = Mth.clamp(level.getStarBrightness(partial) * 2.0F, 0.0F, 1.0F);
        double day = 0.12 * (1.0 - ProximaCmePlan.smooth((since - 1200.0) / 1200.0));
        return day + (1.0 - day) * night;
    }

    /** Everywhere in that world within 6,000 blocks of the mark. */
    private static double auroraReach(ProximaCmePlan plan, Vec3 camera) {
        return 1.0 - ProximaCmePlan.smooth((plan.horizontal(camera.x, camera.z) - 5400.0) / 600.0);
    }

    // ---- Its light on the land (drawn by client/render/CometRenderer). ---------------------------------------------------------

    /** Its light on the land, in the comet's glow shapes (client/render/CometRenderer). */
    public void render(GlowBatch world, GlowBatch glare, float partial, ClientLevel level) {
        if (this.broken) {
            return;
        }
        try {
            this.light(world, glare, Math.min(this.time(partial), this.plan.at.DURATION), level);
        } catch (RuntimeException failed) {
            this.fail("light on the land", failed);
        }
    }

    private void light(GlowBatch world, GlowBatch glare, float t, ClientLevel level) {
        float since = t - this.plan.at.IMPACT;
        if (since < 0.0F) {
            this.underMass(world, t, level);
            return;
        }
        ProximaCmePlan p = this.plan;
        double bowl = p.params.bowlRadius();
        double size = bowl / ProximaCmeParams.BOWL;
        float flashes = HalleyClientConfig.worldFlashes() ? 1.0F : 1.0F / 3.0F;
        // the white point at ground zero, swelling and fading in 1.4 s, and its flash over the whole bowl
        if (since < 28.0F) {
            float k = 1.0F - since / 28.0F;
            glare.billboard(p.target.add(0.0, 6.0, 0.0), (60.0 + since * 10.5) * size, Shapes.GLOW, 0, 0xFFFFFF, k, 0.0);
            glare.billboard(p.target.add(0.0, bowl * 0.3, 0.0), bowl * 3.2, Shapes.GLOW, Shapes.HAZE, 0xFFF2F6,
                (float) (0.9 * ProximaCmePlan.pulse(since, 0.0, 6.0)) * flashes, 0.0);
        }
        if (since < 80.0F) {
            this.cracks(world, since, level);
        }
        if (since < 52.0F) {
            this.airRing(world, t, since, level);
        }
        if (since >= 120.0F) {
            this.glints(world, t, since, level);
        }
    }

    /**
     * 2026-12-18 (Fable, C3, round 4): the mass's light on the land as it falls from the gate: a glow on the ground round the mark growing under
     * it, orange, then white-hot in its middle as it comes down (the sky's red and its glow toward the mass are {@link #skyLook}'s).
     */
    private void underMass(GlowBatch world, float t, ClientLevel level) {
        ProximaCmeClock at = this.plan.at;
        if (t < at.PILLAR) {
            return;
        }
        double k = ProximaCmePlan.ramp(t, at.PILLAR, at.IMPACT);
        double bowl = this.plan.params.bowlRadius();
        Vec3 mark = this.plan.target;
        Vec3 ground = new Vec3(mark.x, ground(level, mark.x, mark.z, mark.y) + 1.0, mark.z);
        Vec3 axis = new Vec3(1.0, 0.0, 0.0);
        world.flat(ground, axis, bowl * (1.0 + 2.0 * k), bowl * (1.0 + 2.0 * k), Shapes.GLOW, 0, 0xFF7A36, (float) (0.7 * k * k));
        world.flat(ground, axis, bowl * (0.4 + 0.8 * k), bowl * (0.4 + 0.8 * k), Shapes.GLOW, 0, 0xFFE6D0, (float) (0.8 * Math.pow(k, 4.0)));
    }

    /** Cracks of light racing out over the ground from the bowl at the impact, glowing white-orange, cooling over four seconds. */
    private void cracks(GlowBatch world, float since, ClientLevel level) {
        float fade = (float) Math.pow(1.0 - since / 80.0, 1.5);
        float reach = Math.min(1.0F, since / 10.0F);
        double bowl = this.plan.params.bowlRadius();
        RandomSource shape = RandomSource.create(this.plan.seed ^ 0x5EEDL);
        for (int c = 0; c < 9; c++) {
            double a = (c + shape.nextDouble() * 0.6) / 9.0 * Math.PI * 2.0;
            double length = bowl * (1.6 + shape.nextDouble()) * reach;
            int pieces = 8;
            Vec3 last = null;
            Vec3 lastSide = null;
            for (int i = 0; i <= pieces; i++) {
                double r = bowl * 0.4 + (length - bowl * 0.4) * i / pieces;
                double bend = a + (shape.nextDouble() - 0.5) * 0.25;
                double x = this.plan.target.x + Math.cos(bend) * r;
                double z = this.plan.target.z + Math.sin(bend) * r;
                Vec3 at = new Vec3(x, ground(level, x, z, this.plan.target.y) + 0.15, z);
                Vec3 side = new Vec3(-Math.sin(bend), 0.0, Math.cos(bend))
                    .scale(1.4 * (1.0 - 0.7 * i / (double) pieces) * Math.max(1.0, bowl / 60.0));
                if (last != null) {
                    float s = fade * (1.0F - 0.6F * i / pieces);
                    world.corner(last.subtract(lastSide), 0xFFE0A0, s);
                    world.corner(last.add(lastSide), 0xFFE0A0, s);
                    world.corner(at.add(side), 0xFF9A50, s);
                    world.corner(at.subtract(side), 0xFF9A50, s);
                }
                last = at;
                lastSide = side;
            }
        }
    }

    /** The ring of white air racing out along the ground: a low wall 18 blocks high, fading over 52 ticks. */
    private void airRing(GlowBatch world, float t, float since, ClientLevel level) {
        double radius = this.plan.airRadius(t);
        float strength = 0.5F * (1.0F - since / 52.0F);
        if (radius < 1.0 || strength <= 0.003F) {
            return;
        }
        int segments = 128;
        Vec3 first = null;
        Vec3 last = null;
        for (int j = 0; j <= segments; j++) {
            Vec3 base;
            if (j == segments) {
                base = first;
            } else {
                double a = Math.PI * 2.0 * j / segments;
                double x = this.plan.target.x + Math.cos(a) * radius;
                double z = this.plan.target.z + Math.sin(a) * radius;
                base = new Vec3(x, ground(level, x, z, this.plan.target.y), z);
            }
            if (first == null) {
                first = base;
            }
            if (last != null) {
                world.corner(last, 0xFFFFFF, strength);
                world.corner(base, 0xFFFFFF, strength);
                world.corner(base.add(0.0, 18.0, 0.0), 0xFFFFFF, strength * 0.25F);
                world.corner(last.add(0.0, 18.0, 0.0), 0xFFFFFF, strength * 0.25F);
            }
            last = base;
        }
    }

    /** A few dozen soft orange glints over the bowl's floor, from six seconds after the impact (where Solar Residue may lie). */
    private void glints(GlowBatch world, float t, float since, ClientLevel level) {
        float in = (float) ProximaCmePlan.smooth((since - 120.0) / 20.0);
        double bowl = this.plan.params.bowlRadius();
        for (int i = 0; i < GLINTS; i++) {
            double a = this.glints[i * 4];
            double r = this.glints[i * 4 + 1] * bowl;
            double x = this.plan.target.x + Math.cos(a) * r;
            double z = this.plan.target.z + Math.sin(a) * r;
            double y = ground(level, x, z, this.plan.target.y - this.plan.bowlDepth(r)) + 1.4;
            float s = in * (float) (0.55 + 0.25 * Math.sin(t * 0.115 + this.glints[i * 4 + 3]));
            world.billboard(new Vec3(x, y, z), this.glints[i * 4 + 2] * 0.5, Shapes.GLOW, 0, 0xFFB24A, s, 0.0);
        }
    }

    // ---- The screen, frame by frame. ----------------------------------------------------------------------------------------

    /** The screen, frame by frame. */
    public void screen(MoonFx.Screen screen, float partial) {
        if (this.broken) {
            return;
        }
        try {
            float flashes = HalleyClientConfig.worldFlashes() ? 1.0F : 1.0F / 3.0F;
            // 2026-12-17 (Fable, C3 review): reduced flashes also drop the impact frames, as the brief and the previz's shot list ask
            // ("no frames, a softer flash"); the white after them then starts at once
            float frames = HalleyClientConfig.worldFlashes() ? HalleyClientConfig.impactFrames().strength : 0.0F;
            if (this.inSpace(partial)) {
                this.spaceScreen(screen, this.filmTime(partial), flashes, frames);
            } else {
                this.landScreen(screen, this.time(partial), flashes, frames);
            }
        } catch (RuntimeException failed) {
            this.fail("screen effects", failed);
        }
    }

    private void landScreen(MoonFx.Screen screen, float t, float flashes, float frames) {
        ProximaCmeClock at = this.plan.at;
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double scorch = this.plan.params.scorchRadius();
        // full within the scorch, 0.15 past four times it
        float near = (float) (1.0 - 0.85 * ProximaCmePlan.smooth((this.plan.horizontal(camera.x, camera.z) - scorch) / (scorch * 3.0)));
        float shake = 0.0F;
        // 2026-12-17 (Fable, C3): the gate's shock wave (the previz's cmeLand): the sky jumps as the gate vents, and as the shell passes the
        // eye a jolt, a shudder and a breath of white (its light itself is held back there: ProximaCmeHeavens)
        if (t > at.SHOCK) {
            float here = this.shockHere(t, camera);
            float jump = (float) ProximaCmePlan.pulse(t, at.SHOCK, 2.4) * this.skyWeight(camera);
            // (2026-12-17, C3, round 3: half as strong as it was: "fewer whites")
            screen.flash(0xFFFFFF, Math.max(0.14F * jump, 0.08F * here) * flashes);
            screen.aberration(0.45F * here);
            shake += 0.25F * here;
        }
        // the flash: white-red, searing, fading over two seconds
        if (t >= at.FLASH && t < at.FLASH + 40) {
            float k = 1.0F - (t - at.FLASH) / 40.0F;
            screen.flash(FLASH_RGB, k * k * 0.85F * flashes);
            screen.aberration(0.3F * k);
            // (2026-12-17, C3, round 3, review: no jolt with it, as SA-04A's flash: ProximaFx.screen)
        }
        // the mass's rumble, building until it lands (SA-04A's front's: through the hush too)
        if (t >= at.PILLAR && t < at.IMPACT) {
            shake += 0.12F * (float) ProximaCmePlan.ramp(t, at.PILLAR, at.IMPACT);
        }
        // the red sky: vignette and bloom. 2026-12-17 (Fable, C3, round 3, review): on the screen only in SA-04A's window (ProximaFx.screen:
        // in from the flash, out over the hush's first 8 ticks), so the hush drains to grey and the impact, the wave and the bowl carry no red
        // vignette; the sky's own red (skyLook) is left to carry the aftermath
        float red = (float) (red(at, t) * (1.0 - ProximaCmePlan.smooth((t - at.HUSH) / 8.0))) * this.skyWeight(camera);
        if (red > 0.002F) {
            screen.vignette(CRIMSON, 0.35F * red);
            screen.bloom(0.35F * red, 1.2F);
        }
        // the hush: the colour drains out, SA-04A's (0.5, linear over its 12 ticks); the camera goes on moving (ProximaCmeStoryboard)
        if (t >= at.HUSH && t < at.IMPACT) {
            screen.desaturate(0.5F * (t - at.HUSH) / (at.IMPACT - at.HUSH));
        }
        // the impact, SA-04A's (ProximaFx.screen): the white at once, gone linearly over 1.2 s; its five impact frames of a tick each over
        // it; the shake held 0.8 s and gone by 3 s
        if (t >= at.IMPACT) {
            float since = t - at.IMPACT;
            int step = (int) (since / FRAME_TICKS);
            if (frames > 0.0F && step < FRAMES.length) {
                screen.impact(frames * near, FRAMES[step], this.plan.target);
            }
            screen.flash(0xFFFFFF, Math.max(0.0F, 1.0F - since / 24.0F) * near * flashes);
            screen.zoomBlur(0.5F * (float) Math.exp(-since / 10.0) * near);
            shake += window(since, 0.0F, 1.0F, 16.0F, 60.0F) * 0.9F;
        }
        if (shake > 0.001F) {
            screen.shake(shake * near);
        }
    }

    /**
     * How hard the gate's shock wave is felt at the camera at {@code t}: 1 as its shell passes, dying away over the next 190 blocks it runs
     * (the previz's {@code here}), weaker the further out it has run when it gets there.
     */
    private float shockHere(float t, Vec3 camera) {
        ProximaCmePlan p = this.plan;
        double past = p.shockRadius(t) - p.gatePosition().distanceTo(camera);
        if (past < 0.0) {
            return 0.0F;
        }
        return (float) (Math.exp(-past / 190.0) * Math.min(1.0, 2.5 * p.shockShown(p.shockPasses(camera))));
    }

    /**
     * 2026-12-17 (Fable, C3): the film's space shots, after the previz's filmFrame. Every jolt of the winding shoves the picture, it trembles
     * more as it is wound and held, each snap kicks it with a little white; the implosion drags everything into the star (pulled in, darkened,
     * colours torn apart), the bounce throws it back on JuMBO's impact frames; the shot, the gate shuddering as it holds, and its shock wave.
     * The white cuts are the film's HUD's (ProximaCmeHud), so none of them is doubled here.
     */
    private void spaceScreen(MoonFx.Screen screen, float ft, float flashes, float frames) {
        ProximaCmeClock at = this.plan.at;
        float shake = 0.0F;
        // 2026-12-17 (Fable, C3, integration): only once the film is at the star: the short film's first jolts come during its transit,
        // which is ProximaCmeOrbit's Earth and streaks, and must not be shoved by a windup it does not show
        if (ft >= Math.max(at.JOLT0 - 10, at.STAR) && ft < at.BOUNCE) {
            float kick = (float) Math.min(1.0, at.kick(ft));
            float snaps = (float) Math.min(1.4, at.snapKick(ft));
            // (2026-12-17, C3, round 3, review: the jolts and the strain come in with the drift's join into the winding, STAR+36..+60, so they
            // do not shove SA-04A's drift past the star in the short film; in the long one the winding starts long after it)
            float drift = (float) ProximaCmePlan.smooth((ft - at.STAR - 36.0) / 24.0);
            shake += (0.16F * kick * (float) ProximaCmePlan.smooth((ft - at.JOLT0 + 10.0) / 80.0) + 0.05F * (float) at.strain(ft)) * drift
                + 0.2F * snaps;
            screen.flash(0xFFFFFF, 0.05F * Math.min(1.0F, snaps) * flashes);
        }
        if (ft >= at.IMPLOSION && ft < at.BOUNCE) {
            float cave = (float) at.cave(ft);
            screen.zoomBlur(0.6F * cave);
            screen.aberration(0.5F * cave);
            screen.vignette(0x000000, Math.min(0.95F, 0.15F + 0.8F * cave));
            screen.bloom(0.36F + 0.3F * cave, 1.2F);
            if (ft < at.POINT) {
                shake += 0.1F * (float) ProximaCmePlan.ramp(ft, at.IMPLOSION, at.POINT);
            }
        } else if (ft >= at.BOUNCE && ft < at.FIRE) {
            float b = ft - at.BOUNCE;
            int step = (int) (b / FRAME_TICKS);
            if (frames > 0.0F && step < FRAMES.length) {
                screen.impact(frames, FRAMES[step], ahead());
            }
            // (2026-12-17, C3, round 3, review: the white at once under the frames and gone linearly, as SA-04A's impact white: one model)
            screen.flash(0xFFFFFF, 0.24F * Math.max(0.0F, 1.0F - b / 24.0F) * flashes);
            // thrown back: what the implosion pulled in is pushed out again, as a ripple
            screen.zoomBlur(0.5F * (float) Math.exp(-b / 2.4));
            screen.aberration(0.6F * (float) Math.exp(-b / 8.0));
            screen.bloom(0.36F, 1.2F);
            shake += 0.5F * (float) Math.exp(-b / 6.0);
        } else if (ft >= at.FIRE && ft < at.GATE) {
            screen.flash(0xFFE6EC, 0.85F * (float) ProximaCmePlan.pulse(ft, at.FIRE, 3.2) * flashes);
            screen.bloom(0.34F, 1.2F);
            shake += 0.24F * (float) ProximaCmePlan.pulse(ft, at.FIRE, 10.0) + 0.06F * (float) ProximaCmePlan.pulse(ft, at.RELAY_HIT, 10.0);
        } else if (ft >= at.GATE && ft < at.FLASH) {
            double hold = at.gateShake(ft);
            shake += 0.05F * (float) (hold * hold) + 0.25F * (float) ProximaCmePlan.pulse(ft, at.SHOCK + 7, 8.0);
            if (ft > at.SHOCK) {
                screen.aberration(0.6F * (float) Math.exp(-(ft - at.SHOCK) / 16.0));
            }
        }
        if (shake > 0.001F) {
            screen.shake(shake);
        }
    }

    /** A point straight ahead of the camera: where the impact frames centre in space, which has no place in the world. */
    private static Vec3 ahead() {
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f look = camera.getLookVector();
        return camera.getPosition().add(look.x() * 64.0, look.y() * 64.0, look.z() * 64.0);
    }

    // ---- Sounds. --------------------------------------------------------------------------------------------------------------

    /**
     * One kept sound: on the strike's clock (the land's) or the film's, faded in and out, its volume and pitch bent by the clock, cut
     * at {@code until}. The land's come from {@code source}'s way (null: all round), at the volume given whatever the distance; they
     * give way to the film's space shots. The film's are heard only while the film plays, and stop when it is skipped.
     */
    private final class Layer extends AbstractTickableSoundInstance {
        private final boolean film;
        private final int from;
        private final int until;
        private final float gain;
        private final float tone;
        @Nullable
        private final Vec3 source;
        private DoubleUnaryOperator swell = s -> 1.0;
        private DoubleUnaryOperator bend = s -> 1.0;
        private int fadeIn;
        private int fadeOut;
        private int checks;

        Layer(SoundEvent event, boolean film, int from, int until, float gain, float tone, @Nullable Vec3 source) {
            super(event, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.film = film;
            this.from = from;
            this.until = until;
            this.gain = gain;
            this.tone = tone;
            this.source = source;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.relative = source == null;
            this.looping = false;
        }

        Layer looping() {
            this.looping = true;
            return this;
        }

        Layer fade(int in, int out) {
            this.fadeIn = in;
            this.fadeOut = out;
            return this;
        }

        Layer swell(DoubleUnaryOperator shape) {
            this.swell = shape;
            return this;
        }

        Layer bend(DoubleUnaryOperator shape) {
            this.bend = shape;
            return this;
        }

        void start() {
            this.update();
            if (!this.isStopped()) {
                ProximaCmeFx.this.layers.add(this);
                Minecraft.getInstance().getSoundManager().play(this);
            }
        }

        /** Whether it can be let go of: stopped, or done playing. */
        boolean done() {
            return this.isStopped() || ++this.checks > 4 && !Minecraft.getInstance().getSoundManager().isActive(this);
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            this.update();
        }

        private void update() {
            double t = this.film ? ProximaCmeFx.this.filmTime(0.0F) : ProximaCmeFx.this.time(0.0F);
            if (ProximaCmeFx.this.removed || Double.isNaN(t) || t >= this.until) {
                this.stop();
                return;
            }
            double v = this.gain * this.swell.applyAsDouble(t);
            if (this.fadeIn > 0) {
                v *= ProximaCmePlan.smooth((t - this.from) / this.fadeIn);
            }
            if (this.fadeOut > 0) {
                v *= 1.0 - ProximaCmePlan.smooth((t - (this.until - this.fadeOut)) / this.fadeOut);
            }
            v *= this.film ? Mth.clamp(ProximaCmeFx.this.filmWeight() * 1.5F, 0.0F, 1.0F) : ProximaCmeFx.this.inSpace(0.0F) ? DUCKED : 1.0F;
            this.volume = v > 0.0 ? (float) Math.min(1.0, v) : 0.0F;
            double p = this.tone * this.bend.applyAsDouble(t) * ProximaCmeFx.this.speedPitch;
            this.pitch = p > 0.5 ? (float) Math.min(2.0, p) : 0.5F;
            this.place();
        }

        private void place() {
            if (this.source == null) {
                this.x = 0.0;
                this.y = 0.0;
                this.z = 0.0;
                return;
            }
            Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            Vec3 way = this.source.subtract(camera);
            double d = way.length();
            // a few blocks off the way it comes from: heard from there, at the volume it was given
            Vec3 at = d < 6.0 ? this.source : camera.add(way.scale(6.0 / d));
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
        }
    }

    /** A land layer, on the strike's clock; call {@code start()}. */
    private Layer land(SoundEvent event, int from, int until, float volume, float pitch, @Nullable Vec3 source) {
        return new Layer(event, false, from, until, volume, pitch, source);
    }

    /** A short land sound, started now; it comes from {@code source}'s way (null: all round). */
    private void shot(SoundEvent event, float volume, float pitch, @Nullable Vec3 source) {
        int now = Mth.floor(this.time(0.0F));
        this.land(event, now, now + 400, volume, pitch, source).start();
    }

    /** A film layer, on the film's clock; call {@code start()}. */
    private Layer film(SoundEvent event, int from, int until, float volume, float pitch) {
        return new Layer(event, true, from, until, volume, pitch, null);
    }

    /** A short film sound, started now and cut {@code length} ticks later. */
    private void filmShot(SoundEvent event, int now, float volume, float pitch, int length) {
        this.film(event, now, now + Math.max(1, length), volume, pitch).start();
    }

    /** A sound near the camera, in the world (not on the clock: unpitched by the speed slider); {@code volume} as for the other skills. */
    private void play(SoundEvent event, Vec3 at, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(event.getLocation(), SoundSource.PLAYERS, volume * 16.0F,
            Mth.clamp(pitch, 0.5F, 2.0F), SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR,
            at.x, at.y, at.z, false));
    }

    // ---- Helpers. -------------------------------------------------------------------------------------------------------------

    /** Whether the clock passed {@code tick} since it last stood at {@code from}: robust to the speed slider's skipped ticks. */
    private static boolean at(int from, int t, int tick) {
        return from < tick && tick <= t;
    }

    /** Whether one of {@code start}, {@code start + period}, ... (before {@code end}) was passed since {@code from}. */
    private static boolean every(int from, int t, int start, int end, int period) {
        int lo = Math.max(from + 1, start);
        int hi = Math.min(t, end - 1);
        if (lo > hi) {
            return false;
        }
        return start + Math.floorDiv(lo - start + period - 1, period) * period <= hi;
    }

    /** A point on the wall of fire, {@code wave} blocks out, on the camera's side of the mark. */
    private Vec3 toward(Vec3 camera, double wave) {
        Vec3 out = new Vec3(camera.x - this.plan.target.x, 0.0, camera.z - this.plan.target.z).normalize();
        return this.plan.target.add(out.scale(wave)).add(0.0, 20.0, 0.0);
    }

    private static Vec3 unit(Vec3 v) {
        double d = v.length();
        return d < 1.0E-6 || Double.isNaN(d) ? ProximaCosmos.UP : v.scale(1.0 / d);
    }

    private static float particleShare(Minecraft minecraft) {
        ParticleStatus status = minecraft.options.particles().get();
        return status == ParticleStatus.ALL ? 1.0F : status == ParticleStatus.DECREASED ? 0.45F : 0.12F;
    }

    private int count(int n) {
        return n <= 0 ? 0 : Math.max(1, Math.round(n * this.particles));
    }

    private double gauss(double scale) {
        return this.random.nextGaussian() * scale;
    }

    private void particle(ClientLevel level, ParticleOptions options, Vec3 at, double vx, double vy, double vz) {
        level.addParticle(options, true, at.x, at.y, at.z, vx, vy, vz);
    }

    /**
     * The ground's height at (x, z): the heightmaps a client has count leaves (MOTION_BLOCKING_NO_LEAVES is empty there), so this
     * steps down through a tree's crown and trunk; {@code fallback} where the land is not loaded.
     */
    private static double ground(ClientLevel level, double x, double z, double fallback) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        if (!level.hasChunk(bx >> 4, bz >> 4)) {
            return fallback;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
        if (y <= level.getMinBuildHeight()) {
            return fallback;
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(bx, y - 1, bz);
        for (int i = 0; i < 24 && at.getY() > level.getMinBuildHeight(); i++) {
            BlockState state = level.getBlockState(at);
            if (!state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)) {
                break;
            }
            at.move(0, -1, 0);
        }
        return at.getY() + 1;
    }

    /** The leaves or log at the top of a tree standing at (x, z), or null when no tree stands there. */
    @Nullable
    private static BlockState treeTop(ClientLevel level, double x, double z, double ground) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        if (!level.hasChunk(bx >> 4, bz >> 4)) {
            return null;
        }
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
        if (top < ground) {
            return null;
        }
        BlockState state = level.getBlockState(new BlockPos(bx, top, bz));
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) ? state : null;
    }

    private static float window(float t, float in0, float in1, float out0, float out1) {
        return (float) (Mth.clamp((t - in0) / Math.max(in1 - in0, 0.001), 0.0, 1.0)
            * (1.0 - Mth.clamp((t - out0) / Math.max(out1 - out0, 0.001), 0.0, 1.0)));
    }
}
