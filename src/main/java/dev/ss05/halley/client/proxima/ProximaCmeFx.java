package dev.ss05.halley.client.proxima;

import dev.ss05.halley.HalleyAddon;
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
 * <p>Built after the previz Adam approved ({@code RETURN/previz/C2}, story.js's cmeLand and the film's frame): every moment is a tick of
 * {@link ProximaCmePlan}. There are no sound files of its own: each sound is one of the addon's others or the game's, pitched and
 * layered, and kept ({@link Layer}) so that it can be faded, bent and cut on the strike's clock, whatever the remote's speed slider.
 * The film's space shots get their own layers, heard only while that film plays; the land's own sounds give way to them.
 */
public final class ProximaCmeFx {
    private static final List<ProximaCmeFx> ACTIVE = new ArrayList<>();
    /** The flash's light: white with a red edge, as the Flare's. */
    private static final int FLASH_RGB = 0xFFD8C8;
    private static final int CRIMSON = 0xB3122E;
    /** The impact frames, about a tick and a half each: ProximaFx's first three. */
    private static final int[] FRAMES = {9, 15, 10};
    private static final float FRAME_TICKS = 1.5F;
    private static final String MUSIC = "proxima_cme_music";
    private static final int MUSIC_AT = 60;
    private static final double MUSIC_RANGE = 1500.0;
    /** The land's sounds while the caster's film shows space: a breath of them, as if heard from outside. */
    private static final float DUCKED = 0.12F;
    /** Where the lens's tiles thud home: quicker and quicker, from GATHER + 8 to just before the charge. */
    private static final int[] TILES = tiles();
    private static final int GLINTS = 26;
    private static boolean afterFailed;

    public final ProximaCmePlan plan;
    public final boolean mine;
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
        return this.host.clock(partial) > ProximaCmePlan.DURATION;
    }

    /** The film's shots that are not on the land: from Earth seen from orbit to the gate firing, and the impact seen from orbit. */
    static boolean spaceShot(double filmTick) {
        return filmTick >= ProximaCmePlan.ORBIT_VIEW && filmTick < ProximaCmePlan.FLASH
            || filmTick >= ProximaCmePlan.ORBIT && filmTick < ProximaCmePlan.WAVE_SHOT;
    }

    /** Whether this client's film holds the view and shows space now (the land is hidden behind it). */
    private boolean inSpace(float partial) {
        float ft = this.filmTime(partial);
        return this.filmWeight() > 0.5F && !Float.isNaN(ft) && spaceShot(ft);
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
                this.roared = t > ProximaCmePlan.IMPACT + ProximaCmePlan.WAVE_DELAY;
            }
            int from = this.last;
            this.last = Math.max(this.last, t);
            if (t > from) {
                this.landSounds(minecraft, level, camera, from, t);
            }
            this.filmSounds();
            this.landParticles(level, camera, t);
        } catch (RuntimeException failed) {
            this.fail("sounds and particles", failed);
        }
    }

    private void landSounds(Minecraft minecraft, ClientLevel level, Vec3 camera, int from, int t) {
        ProximaCmePlan p = this.plan;
        double scorch = p.params.scorchRadius();
        double away = p.horizontal(camera.x, camera.z);
        // what comes out of the sky is heard everywhere in range, the ground's things fall off past the scorch
        float sky = (float) (1.0 - 0.5 * ProximaCmePlan.smooth((away - 1800.0) / 1400.0));
        float near = (float) (1.0 - 0.75 * ProximaCmePlan.smooth((away - scorch * 1.5) / 2400.0));
        Vec3 star = camera.add(p.starDirection().scale(1000.0));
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
        // the star kindles: a faint high tone swelling with its pulses and climbing with the charge, gone as it goes out
        if (at(from, t, 140)) {
            this.land(HalleyContent.HUM.get(), 140, ProximaCmePlan.POINT, 0.35F * sky, 1.5F, star).looping()
                .swell(s -> Math.min(1.0, ProximaCmePlan.starBright(s) * 1.4))
                .bend(s -> 1.0 + 0.22 * ProximaCmePlan.smooth(ProximaCmePlan.charge(s)) + 0.1 * ProximaCmePlan.over(s)).start();
        }
        // eight ticks of silence, then two far booms, the second lower
        if (at(from, t, ProximaCmePlan.BOUNCE)) {
            this.shot(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.55F * sky, 0.5F, star);
        }
        if (at(from, t, ProximaCmePlan.BOUNCE + 4)) {
            this.shot(HalleyContent.BOOM.get(), 0.6F * sky, 0.5F, star);
        }
        // the gate: heavy panels unfolding far up, the bolt caught, a strained groan while it holds, the thump, the release
        if (at(from, t, ProximaCmePlan.GATE + 8)) {
            this.land(HalleyContent.MOON_SETTLE.get(), ProximaCmePlan.GATE + 8, ProximaCmePlan.CATCH, 0.4F * sky, 0.5F, gate)
                .fade(0, 8).start();
        }
        for (int k = 0; k < 12; k++) {
            if (at(from, t, ProximaCmePlan.GATE + 8 + 4 * k)) {
                this.shot(SoundEvents.IRON_DOOR_OPEN, 0.3F * sky, 0.5F + 0.04F * (k % 3), gate);
            }
        }
        if (at(from, t, ProximaCmePlan.CATCH)) {
            this.shot(HalleyContent.ROCHE_CRACK.get(), 0.6F * sky, 0.7F, gate);
            this.land(HalleyContent.ROCHE_GROAN.get(), ProximaCmePlan.CATCH, ProximaCmePlan.SHOCK, 0.8F * sky, 0.5F, gate)
                .looping().fade(10, 0)
                .swell(s -> 0.3 + 0.7 * ProximaCmePlan.gateHold(s)).bend(s -> 1.0 + 0.7 * ProximaCmePlan.gateHold(s)).start();
        }
        if (at(from, t, ProximaCmePlan.SHOCK)) {
            this.land(HalleyContent.PROXIMA_IMPACT.get(), ProximaCmePlan.SHOCK, ProximaCmePlan.FLASH, 0.8F * sky, 0.5F, gate)
                .fade(0, 10).start();
        }
        if (at(from, t, ProximaCmePlan.GATE_FIRES)) {
            this.land(HalleyContent.ROCHE_TEAR.get(), ProximaCmePlan.GATE_FIRES, ProximaCmePlan.FLASH + 10, 0.6F * sky, 1.3F, gate)
                .fade(0, 10).start();
        }
        // the flash: a searing white rush
        if (at(from, t, ProximaCmePlan.FLASH)) {
            this.shot(HalleyContent.PROXIMA_FLASH.get(), sky, 1.0F, null);
        }
        // the pillar: a roar coming down from above, lower and louder, the radio's whine in it, the ground starting
        // to hum; all cut at the hush
        if (at(from, t, ProximaCmePlan.PILLAR)) {
            Vec3 above = mark.add(0.0, 150.0, 0.0);
            this.land(HalleyContent.PROXIMA_FRONT.get(), ProximaCmePlan.PILLAR, ProximaCmePlan.HUSH, 0.9F * sky, 1.0F, gate).start();
            this.land(HalleyContent.MOON_FALL.get(), ProximaCmePlan.PILLAR, ProximaCmePlan.HUSH, sky, 0.85F, above).fade(20, 0)
                .swell(s -> 0.4 + 0.6 * ProximaCmePlan.ramp(s, ProximaCmePlan.PILLAR, ProximaCmePlan.HUSH))
                .bend(s -> 1.1 - 0.3 * ProximaCmePlan.ramp(s, ProximaCmePlan.PILLAR, ProximaCmePlan.HUSH)).start();
        }
        if (at(from, t, ProximaCmePlan.PILLAR + 50)) {
            this.land(HalleyContent.ROCHE_HUM.get(), ProximaCmePlan.PILLAR + 50, ProximaCmePlan.HUSH, 0.7F * near, 0.6F, mark)
                .looping().fade(60, 0).start();
        }
        // the breath drawn in, ending on the impact
        if (at(from, t, ProximaCmePlan.IMPACT - 13)) {
            this.shot(HalleyContent.PROXIMA_INHALE.get(), 0.9F * near, 1.0F, null);
        }
        if (at(from, t, ProximaCmePlan.IMPACT)) {
            this.impact(level, camera, near);
        }
        // the air's shock passing the camera: a hard slap, a jolt, dust and leaves thrown outward
        double air = p.airRadius(t);
        if (t > ProximaCmePlan.IMPACT && this.lastAir < away && air >= away && away < scorch * 4.0) {
            this.shot(HalleyContent.PROXIMA_WAVE.get(), near, 1.25F, null);
            this.shot(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6F * near, 0.6F, null);
            this.host.shake(camera, away < scorch * 2.0 ? 0.6F : 0.35F, 60.0);
            this.slap(level, camera);
        }
        this.lastAir = air;
        // the wall of fire: its roar as it nears (arriving high, leaving low), a jolt as it reaches the camera
        double wave = p.waveRadius(t);
        boolean rolling = t > ProximaCmePlan.IMPACT + ProximaCmePlan.WAVE_DELAY
            && t < ProximaCmePlan.IMPACT + ProximaCmePlan.WAVE_DELAY + ProximaCmePlan.WAVE_TICKS;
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
        if (t > ProximaCmePlan.IMPACT + 80 && t >= this.nextRumble) {
            this.nextRumble = t + 100 + this.random.nextInt(80);
            this.shot(HalleyContent.MOON_AFTERSHOCK.get(), 0.45F * near, 0.7F + 0.2F * this.random.nextFloat(), mark);
        }
        if (t > ProximaCmePlan.IMPACT + 40 && away < p.params.bowlRadius() * 1.3) {
            if (this.random.nextFloat() < 0.08F) {
                this.play(SoundEvents.GLASS_HIT, camera.add(this.gauss(6.0), -1.0, this.gauss(6.0)), 0.03F,
                    1.5F + 0.5F * this.random.nextFloat());
            }
            if (this.random.nextFloat() < 0.01F) {
                this.play(HalleyContent.ROCHE_STEAM.get(), camera.add(this.gauss(8.0), -1.0, this.gauss(8.0)), 0.04F, 1.2F);
            }
        }
    }

    /** IMPACT: a falling sub thump and a crack, the explosion, fire thrown out of the bowl, a hard shake reaching far. */
    private void impact(ClientLevel level, Vec3 camera, float near) {
        ProximaCmePlan p = this.plan;
        Vec3 mark = p.target;
        double bowl = p.params.bowlRadius();
        this.land(HalleyContent.PROXIMA_IMPACT.get(), ProximaCmePlan.IMPACT, ProximaCmePlan.IMPACT + 140, near, 1.0F, mark).start();
        this.land(HalleyContent.ROCHE_IMPACT.get(), ProximaCmePlan.IMPACT, ProximaCmePlan.IMPACT + 320, 0.8F * near, 0.7F, mark)
            .fade(0, 60).start();
        this.host.shake(mark, 0.9F, p.params.scorchRadius() * 4.0);
        level.addParticle(ParticleTypes.EXPLOSION_EMITTER, true, mark.x, mark.y + 1.0, mark.z, 0.0, 0.0, 0.0);
        if (camera.distanceTo(mark) < 600.0 + bowl) {
            for (int i = 0; i < 6; i++) {
                double a = i / 6.0 * Math.PI * 2.0;
                level.addParticle(ParticleTypes.EXPLOSION_EMITTER, true, mark.x + Math.cos(a) * bowl * 0.5, mark.y + 2.0,
                    mark.z + Math.sin(a) * bowl * 0.5, 0.0, 0.0, 0.0);
            }
        }
        for (int i = 0; i < this.count(300); i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            Vec3 out = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            Vec3 at = mark.add(out.scale(bowl * (0.2 + 0.6 * this.random.nextDouble()))).add(0.0, 1.0 + this.random.nextDouble() * 3.0, 0.0);
            Vec3 v = out.scale(1.2 + this.random.nextDouble() * 2.0).add(0.0, 0.1 + this.random.nextDouble() * 0.4, 0.0);
            this.particle(level, this.random.nextFloat() < 0.7F ? ParticleTypes.FLAME : ParticleTypes.LAVA, at, v.x, v.y, v.z);
        }
    }

    /** The air's shock at the camera: dust and the leaves of trees near it, flung away from the mark. */
    private void slap(ClientLevel level, Vec3 camera) {
        Vec3 out = new Vec3(camera.x - this.plan.target.x, 0.0, camera.z - this.plan.target.z).normalize();
        for (int i = 0; i < this.count(40); i++) {
            Vec3 at = camera.add(this.gauss(6.0), this.gauss(1.5) - 1.0, this.gauss(6.0));
            double fling = 0.5 + this.random.nextDouble() * 0.6;
            this.particle(level, this.random.nextFloat() < 0.6F ? ParticleTypes.CLOUD : ParticleTypes.POOF, at, out.x * fling,
                0.05 + this.random.nextDouble() * 0.15, out.z * fling);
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
            for (int k = 0; k < this.count(5); k++) {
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
        this.filmOpening(from, ft);
        this.filmLens(from, ft);
        this.filmBolt(from, ft);
        // 16. seen from orbit: nearly silent, the thump felt rather than heard, a faint crackle as the auroras light
        if (at(from, ft, ProximaCmePlan.ORBIT)) {
            this.film(HalleyContent.PROXIMA_IMPACT.get(), ProximaCmePlan.ORBIT, ProximaCmePlan.WAVE_SHOT, 0.35F, 0.5F).fade(0, 30).start();
        }
        if (every(from, ft, ProximaCmePlan.ORBIT + 18, ProximaCmePlan.WAVE_SHOT - 10, 18)) {
            this.filmShot(HalleyContent.MOON_SIZZLE.get(), ft, 0.12F, 1.6F, 40);
        }
        // 17. the wave, from in front of it: trees bursting like gunfire, debris
        if (at(from, ft, ProximaCmePlan.WAVE_SHOT + 10)) {
            this.film(HalleyContent.MOON_DEBRIS.get(), ProximaCmePlan.WAVE_SHOT + 10, ProximaCmePlan.AFTER, 0.6F, 0.8F).fade(0, 20).start();
        }
        // 18. afterwards: the wind coming back
        if (at(from, ft, ProximaCmePlan.AFTER)) {
            this.film(SoundEvents.ELYTRA_FLYING, ProximaCmePlan.AFTER, ProximaCmePlan.FILM_END, 0.3F, 0.5F).looping().fade(40, 30).start();
        }
    }

    /** Shots 1 to 5: the uplink, leaving Earth, the transit, the star, inside the sphere. */
    private void filmOpening(int from, int ft) {
        // 1. the uplink: the Flare's hum an octave lower, a second tone under it
        if (at(from, ft, 9)) {
            this.film(HalleyContent.HUM.get(), 9, ProximaCmePlan.LEAVE, 0.6F, 0.5F).fade(10, 10).start();
            this.film(HalleyContent.ROCHE_HUM.get(), 9, ProximaCmePlan.LEAVE, 0.45F, 0.75F).fade(14, 10).start();
        }
        // 2. leaving Earth: wind rushing past, cut at the white punch to near silence and a deep drone for space
        if (at(from, ft, ProximaCmePlan.LEAVE)) {
            this.film(SoundEvents.ELYTRA_FLYING, ProximaCmePlan.LEAVE, ProximaCmePlan.ORBIT_VIEW, 0.8F, 1.2F).looping().fade(6, 0)
                .swell(s -> 0.4 + 0.6 * ProximaCmePlan.ramp(s, ProximaCmePlan.LEAVE, ProximaCmePlan.ORBIT_VIEW)).start();
        }
        if (at(from, ft, ProximaCmePlan.ORBIT_VIEW - 3)) {
            this.filmShot(HalleyContent.EVAC.get(), ft, 0.6F, 0.7F, 30);
        }
        if (at(from, ft, ProximaCmePlan.ORBIT_VIEW)) {
            this.film(HalleyContent.ROCHE_HUM.get(), ProximaCmePlan.ORBIT_VIEW, ProximaCmePlan.TRANSIT + 4, 0.7F, 0.55F).fade(12, 6).start();
        }
        // 3. the transit: a long rising rush, stopped hard into silence at the white
        if (at(from, ft, ProximaCmePlan.TRANSIT)) {
            this.film(HalleyContent.APPROACH.get(), ProximaCmePlan.TRANSIT, ProximaCmePlan.STAR - 2, 0.9F, 1.9F).start();
            this.film(SoundEvents.ELYTRA_FLYING, ProximaCmePlan.TRANSIT, ProximaCmePlan.STAR - 2, 0.7F, 0.6F).looping().fade(20, 0)
                .swell(s -> 0.3 + 0.7 * ProximaCmePlan.ramp(s, ProximaCmePlan.TRANSIT, ProximaCmePlan.STAR - 2))
                .bend(s -> 1.0 + 1.6 * ProximaCmePlan.ramp(s, ProximaCmePlan.TRANSIT, ProximaCmePlan.STAR - 2)).start();
        }
        // 4. the star: a huge low roar, close (it echoes on, lower, inside the sphere); crackle and hiss; the arch's hum passing overhead
        if (at(from, ft, ProximaCmePlan.STAR)) {
            this.film(HalleyContent.MOON_FALL.get(), ProximaCmePlan.STAR, ProximaCmePlan.IRIS_SHOT, 1.0F, 0.5F).fade(4, 20)
                .swell(s -> s < ProximaCmePlan.INSIDE ? 1.0 : 0.6).start();
        }
        if (at(from, ft, 196) || at(from, ft, 262)) {
            this.film(HalleyContent.MOON_SIZZLE.get(), ft, ProximaCmePlan.INSIDE, 0.45F, 0.8F).fade(0, 6).start();
        }
        if (at(from, ft, 214)) {
            this.film(HalleyContent.ROCHE_HUM.get(), 214, ProximaCmePlan.INSIDE, 0.8F, 0.5F)
                .swell(s -> 0.2 + 0.8 * Math.sin(Math.PI * ProximaCmePlan.ramp(s, 214, ProximaCmePlan.INSIDE))).start();
        }
        // 5. inside the sphere: servos by the thousand, a pulse tone running along each rib
        if (ft >= ProximaCmePlan.INSIDE && ft < ProximaCmePlan.IRIS_SHOT && this.random.nextFloat() < 0.3F) {
            this.filmShot(this.random.nextBoolean() ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, ft,
                0.08F + 0.1F * this.random.nextFloat(), 0.5F + 0.5F * this.random.nextFloat(), 20);
        }
        if (every(from, ft, ProximaCmePlan.INSIDE + 6, ProximaCmePlan.IRIS_SHOT, 26)) {
            this.filmShot(SoundEvents.BEACON_POWER_SELECT, ft, 0.3F, 0.6F, 60);
        }
    }

    /** Shots 6 to 8: the iris and the lens, the long charge, the implosion. */
    private void filmLens(int from, int ft) {
        // 6. giant servos in counter-rhythm, a clank per blade; then the tiles thudding into place, quicker and quicker
        if (at(from, ft, ProximaCmePlan.IRIS - 2)) {
            this.film(HalleyContent.MOON_SETTLE.get(), ProximaCmePlan.IRIS - 2, ProximaCmePlan.GATHER + 16, 0.6F, 0.5F).fade(4, 10).start();
        }
        if (every(from, ft, ProximaCmePlan.IRIS + 2, ProximaCmePlan.IRIS + 50, 2)) {
            this.filmShot(SoundEvents.IRON_DOOR_CLOSE, ft, 0.45F, ft % 4 == 0 ? 0.5F : 0.62F, 30);
        }
        for (int tile : TILES) {
            if (at(from, ft, tile)) {
                this.filmShot(SoundEvents.NETHERITE_BLOCK_PLACE, ft, 0.5F, 0.5F + 0.2F * this.random.nextFloat(), 20);
            }
        }
        // 7. the charge: a whine that never stops climbing, in three steps, over a low bed; metal ticking as it heats; the overcharge's alarm
        if (at(from, ft, ProximaCmePlan.CHARGE + 2)) {
            this.film(SoundEvents.BEACON_AMBIENT, ProximaCmePlan.CHARGE + 2, ProximaCmePlan.POINT, 0.6F, 0.55F).looping().fade(20, 0)
                .swell(s -> 0.5 + 0.5 * ProximaCmePlan.ramp(s, ProximaCmePlan.CHARGE, ProximaCmePlan.IMPLOSION))
                .bend(ProximaCmeFx::whine).start();
            this.film(HalleyContent.ROCHE_HUM.get(), ProximaCmePlan.CHARGE, ProximaCmePlan.POINT, 0.5F, 0.5F).looping().fade(30, 0)
                .bend(s -> 1.0 + 2.0 * ProximaCmePlan.cave(s)).start();
            this.filmShot(SoundEvents.BEACON_ACTIVATE, ft, 0.5F, 0.5F, 80);
        }
        if (at(from, ft, 650)) {
            this.filmShot(SoundEvents.BEACON_ACTIVATE, ft, 0.5F, 0.65F, 80);
        }
        if (ft >= ProximaCmePlan.CHARGE && ft < ProximaCmePlan.IMPLOSION
            && this.random.nextFloat() < 0.08F + 0.3F * (float) ProximaCmePlan.charge(ft)) {
            this.filmShot(SoundEvents.CHAIN_HIT, ft, 0.12F + 0.1F * this.random.nextFloat(), 1.3F + 0.7F * this.random.nextFloat(), 10);
        }
        if (at(from, ft, ProximaCmePlan.FULL)) {
            this.filmShot(SoundEvents.BEACON_ACTIVATE, ft, 0.5F, 0.8F, 80);
            this.film(HalleyContent.MOON_ALARM.get(), ProximaCmePlan.FULL, ProximaCmePlan.POINT, 0.55F, 0.8F)
                .bend(s -> 1.0 + ProximaCmePlan.cave(s)).start();
        }
        // 8. the implosion: everything sucked backwards into one point (the layers above bend up with it and are cut at POINT),
        // eight ticks of true silence, then a double boom, the second lower, and glass
        if (at(from, ft, 786)) {
            this.film(HalleyContent.PROXIMA_INHALE.get(), 786, ProximaCmePlan.POINT, 1.0F, 0.5F).start();
        }
        if (at(from, ft, 795)) {
            this.film(HalleyContent.MOON_INHALE.get(), 795, ProximaCmePlan.POINT, 0.9F, 0.75F).start();
        }
        if (at(from, ft, ProximaCmePlan.BOUNCE)) {
            this.film(HalleyContent.PROXIMA_IMPACT.get(), ProximaCmePlan.BOUNCE, ProximaCmePlan.FIRE + 6, 1.0F, 0.9F).fade(0, 6).start();
        }
        if (at(from, ft, ProximaCmePlan.BOUNCE + 2)) {
            this.filmShot(SoundEvents.GLASS_BREAK, ft, 0.8F, 0.5F, 30);
        }
        if (at(from, ft, ProximaCmePlan.BOUNCE + 4)) {
            this.film(HalleyContent.BOOM.get(), ProximaCmePlan.BOUNCE + 4, ProximaCmePlan.FIRE + 20, 1.0F, 0.6F).fade(0, 12).start();
        }
        if (at(from, ft, ProximaCmePlan.BOUNCE + 5)) {
            this.filmShot(SoundEvents.GLASS_BREAK, ft, 0.6F, 0.7F, 30);
        }
        if (at(from, ft, ProximaCmePlan.BOUNCE + 6)) {
            this.film(HalleyContent.ROCHE_RING.get(), ProximaCmePlan.BOUNCE + 6, ProximaCmePlan.RIDE, 0.5F, 1.0F).fade(0, 10).start();
        }
    }

    /** Shots 9 to 11: it fires, the relay, the gate. */
    private void filmBolt(int from, int ft) {
        // 9. a crack, a falling sub, a roar with a metal ring; then beside the bolt its steady scream
        if (at(from, ft, ProximaCmePlan.FIRE)) {
            this.film(HalleyContent.ROCHE_CRACK.get(), ProximaCmePlan.FIRE, ProximaCmePlan.RIDE + 20, 1.0F, 1.0F).start();
            this.film(HalleyContent.PROXIMA_IMPACT.get(), ProximaCmePlan.FIRE, ProximaCmePlan.RELAY_SHOT, 0.9F, 0.6F).fade(0, 20).start();
        }
        if (at(from, ft, ProximaCmePlan.FIRE + 2)) {
            this.film(HalleyContent.MOON_TEAR.get(), ProximaCmePlan.FIRE + 2, ProximaCmePlan.RELAY_SHOT, 0.8F, 0.9F).fade(0, 10).start();
        }
        if (at(from, ft, ProximaCmePlan.RIDE)) {
            this.film(HalleyContent.ROCHE_WHISTLE.get(), ProximaCmePlan.RIDE, ProximaCmePlan.RELAY_SHOT, 0.55F, 0.9F)
                .looping().fade(8, 4).start();
            this.film(SoundEvents.ELYTRA_FLYING, ProximaCmePlan.RIDE, ProximaCmePlan.RELAY_SHOT, 0.6F, 1.5F).looping().fade(8, 4).start();
        }
        // 10. the bolt arriving as a rising scream, a deep gong as it hits the relay, the narrower bolt's hum after
        if (at(from, ft, ProximaCmePlan.RELAY_SHOT)) {
            this.film(HalleyContent.ROCHE_WHISTLE.get(), ProximaCmePlan.RELAY_SHOT, ProximaCmePlan.RELAY_HIT + 1, 0.8F, 2.0F)
                .swell(s -> 0.3 + 0.7 * ProximaCmePlan.ramp(s, ProximaCmePlan.RELAY_SHOT, ProximaCmePlan.RELAY_HIT)).start();
        }
        if (at(from, ft, ProximaCmePlan.RELAY_HIT)) {
            this.filmShot(SoundEvents.BELL_BLOCK, ft, 1.0F, 0.5F, 60);
            this.filmShot(SoundEvents.BELL_RESONATE, ft, 0.6F, 0.5F, ProximaCmePlan.GATE - ft);
            this.film(HalleyContent.ROCHE_RING.get(), ProximaCmePlan.RELAY_HIT, ProximaCmePlan.GATE, 0.6F, 0.5F).fade(0, 24).start();
        }
        if (at(from, ft, ProximaCmePlan.RELAY_HIT + 4)) {
            this.film(SoundEvents.BEACON_AMBIENT, ProximaCmePlan.RELAY_HIT + 4, ProximaCmePlan.GATE, 0.3F, 1.6F)
                .looping().fade(10, 10).start();
        }
        // 11. the gate: heavy panels unfolding over a low, tense bed; a strained, rising groan and rattling as it holds; the whump
        // with all highs cut as it vents; the release
        if (at(from, ft, ProximaCmePlan.GATE)) {
            this.film(HalleyContent.ROCHE_HUM.get(), ProximaCmePlan.GATE, ProximaCmePlan.SHOCK, 0.45F, 0.5F).looping().fade(20, 0).start();
        }
        if (at(from, ft, ProximaCmePlan.GATE + 8)) {
            this.film(HalleyContent.MOON_SETTLE.get(), ProximaCmePlan.GATE + 8, ProximaCmePlan.CATCH, 0.6F, 0.6F).fade(0, 8).start();
        }
        if (every(from, ft, ProximaCmePlan.GATE + 8, ProximaCmePlan.GATE + 52, 3)) {
            this.filmShot(SoundEvents.IRON_DOOR_OPEN, ft, 0.45F, (ft - ProximaCmePlan.GATE) / 3 % 2 == 0 ? 0.5F : 0.56F, 30);
        }
        if (at(from, ft, ProximaCmePlan.CATCH)) {
            this.filmShot(HalleyContent.ROCHE_CRACK.get(), ft, 0.8F, 0.7F, 80);
            this.filmShot(HalleyContent.PROXIMA_WAVE.get(), ft, 0.7F, 0.7F, 80);
            this.film(HalleyContent.ROCHE_GROAN.get(), ProximaCmePlan.CATCH, ProximaCmePlan.SHOCK, 1.0F, 0.5F).looping().fade(10, 0)
                .swell(s -> 0.35 + 0.65 * ProximaCmePlan.gateHold(s)).bend(s -> 1.0 + 0.8 * ProximaCmePlan.gateHold(s)).start();
        }
        double shake = ProximaCmePlan.gateShake(ft);
        if (ft > ProximaCmePlan.CATCH && this.random.nextFloat() < 0.6 * shake * shake) {
            this.filmShot(SoundEvents.CHAIN_HIT, ft, 0.25F, 0.6F + 0.4F * this.random.nextFloat(), 10);
        }
        if (at(from, ft, ProximaCmePlan.SHOCK)) {
            this.film(HalleyContent.PROXIMA_IMPACT.get(), ProximaCmePlan.SHOCK, ProximaCmePlan.FLASH, 1.0F, 0.5F).fade(0, 8).start();
            this.film(HalleyContent.MOON_SHOCKWAVE.get(), ProximaCmePlan.SHOCK, ProximaCmePlan.FLASH, 0.7F, 0.55F).fade(0, 8).start();
        }
        if (at(from, ft, ProximaCmePlan.GATE_FIRES)) {
            this.film(HalleyContent.MOON_TEAR.get(), ProximaCmePlan.GATE_FIRES, ProximaCmePlan.FLASH + 2, 0.9F, 1.3F).start();
            this.filmShot(HalleyContent.ROCHE_CRACK.get(), ft, 0.7F, 1.2F, 40);
        }
    }

    /** The charge's whine: climbing through three steps, then bent up further as everything is sucked into one point. */
    private static double whine(double t) {
        double steps;
        if (t < 650.0) {
            steps = Mth.lerp(ProximaCmePlan.ramp(t, ProximaCmePlan.CHARGE, 650.0), 1.0, 1.55);
        } else if (t < ProximaCmePlan.FULL) {
            steps = Mth.lerp(ProximaCmePlan.ramp(t, 650.0, ProximaCmePlan.FULL), 1.65, 2.35);
        } else {
            steps = Mth.lerp(ProximaCmePlan.ramp(t, ProximaCmePlan.FULL, ProximaCmePlan.IMPLOSION), 2.5, 3.4);
        }
        return steps * (1.0 + 0.6 * ProximaCmePlan.cave(t));
    }

    private void landParticles(ClientLevel level, Vec3 camera, int t) {
        ProximaCmePlan p = this.plan;
        Vec3 mark = p.target;
        double scorch = p.params.scorchRadius();
        double bowl = p.params.bowlRadius();
        double away = p.horizontal(camera.x, camera.z);
        // the flash: what stands under the open sky smokes and throws up embers round the camera
        if (t > ProximaCmePlan.FLASH && t < ProximaCmePlan.FLASH + 70 && away < scorch * 1.5
            && level.canSeeSky(BlockPos.containing(camera))) {
            for (int i = 0; i < this.count(5); i++) {
                Vec3 at = camera.add(this.gauss(14.0), this.gauss(4.0) - 2.0, this.gauss(14.0));
                this.particle(level, this.random.nextFloat() < 0.6F ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE, at,
                    0.0, 0.03 + this.random.nextFloat() * 0.05, 0.0);
            }
        }
        double wave = p.waveRadius(t);
        boolean rolling = t > ProximaCmePlan.IMPACT + ProximaCmePlan.WAVE_DELAY
            && t < ProximaCmePlan.IMPACT + ProximaCmePlan.WAVE_DELAY + ProximaCmePlan.WAVE_TICKS;
        // water under the open sky steams in the flash and as the wall of fire passes
        boolean steaming = t >= ProximaCmePlan.FLASH && t < ProximaCmePlan.FLASH + 80 && away < scorch * 1.5
            || rolling && Math.abs(wave - away) < 40.0;
        if (steaming) {
            this.steam(level, camera);
        }
        // the wall of fire: fire and dust along its front, the trees it reaches bursting; in the film's wide shot of it, all along
        // the front in view, and the land rumbling under the camera
        boolean wide = this.filmWeight() > 0.5F && t >= ProximaCmePlan.WAVE_SHOT && t < ProximaCmePlan.AFTER;
        if (wide && rolling && t % 4 == 0) {
            this.host.shake(camera, 0.18F, 400.0);
        }
        if (rolling && (wide || Math.abs(wave - away) < 90.0)) {
            this.front(level, camera, wave, wide);
        }
        // afterwards: big columns of smoke over the bowl, smoke off the charred land, ash drifting near the camera
        if (t > ProximaCmePlan.IMPACT + 30) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double r = bowl * 0.9 * Math.sqrt(this.random.nextDouble());
            double x = mark.x + Math.cos(a) * r;
            double z = mark.z + Math.sin(a) * r;
            if (Math.hypot(x - camera.x, z - camera.z) < 260.0) {
                double y = ground(level, x, z, mark.y - p.params.depth() * 0.5);
                for (int k = 0; k < this.count(2); k++) {
                    this.particle(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, new Vec3(x + this.gauss(2.5), y + 0.5, z + this.gauss(2.5)),
                        this.gauss(0.01), 0.06 + this.random.nextDouble() * 0.06, this.gauss(0.01));
                }
            }
            if (t % 3 == 0) {
                double b = this.random.nextDouble() * Math.PI * 2.0;
                double rr = bowl + this.random.nextDouble() * (p.params.charRadius() - bowl);
                double cx = mark.x + Math.cos(b) * rr;
                double cz = mark.z + Math.sin(b) * rr;
                if (Math.hypot(cx - camera.x, cz - camera.z) < 160.0) {
                    this.particle(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, new Vec3(cx, ground(level, cx, cz, mark.y) + 0.5, cz),
                        0.0, 0.08, 0.0);
                }
            }
        }
        if (t > ProximaCmePlan.IMPACT + 20 && away < scorch * 1.25) {
            for (int i = 0; i < this.count(4); i++) {
                Vec3 at = camera.add(this.gauss(10.0), this.random.nextDouble() * 6.0, this.gauss(10.0));
                float pick = this.random.nextFloat();
                this.particle(level, pick < 0.55F ? ParticleTypes.WHITE_ASH : pick < 0.9F ? ParticleTypes.ASH : ParticleTypes.SMALL_FLAME, at,
                    0.0, -0.02, 0.0);
            }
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
                this.particle(level, ParticleTypes.FLAME, top, Math.cos(a) * 0.4, 0.2, Math.sin(a) * 0.4);
                this.particle(level, ParticleTypes.LARGE_SMOKE, top, Math.cos(a) * 0.3, 0.25, Math.sin(a) * 0.3);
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
            this.particle(level, pick < 0.45F ? ParticleTypes.CAMPFIRE_COSY_SMOKE : pick < 0.8F ? ParticleTypes.FLAME : ParticleTypes.LAVA,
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
    private static double red(double t) {
        return ProximaCmePlan.smooth((t - ProximaCmePlan.FLASH) / 16.0)
            * (1.0 - 0.75 * ProximaCmePlan.smooth((t - (ProximaCmePlan.AFTER - 20.0))
                / (ProximaCmePlan.FILM_END - ProximaCmePlan.AFTER + 20.0)))
            * (1.0 - ProximaCmePlan.smooth((t - ProximaCmePlan.FILM_END) / (double) (ProximaCmePlan.DURATION - ProximaCmePlan.FILM_END)));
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
        double t = Math.min(this.time(partial), ProximaCmePlan.DURATION);
        float w = this.skyWeight(camera);
        if (t < ProximaCmePlan.FIRE || w <= 0.002F) {
            return null;
        }
        ProximaCmePlan p = this.plan;
        float flashes = HalleyClientConfig.worldFlashes() ? 1.0F : 1.0F / 3.0F;
        double red = red(t);
        // while the star blazes before the flash: a faint red tint only
        double blaze = 0.12 * Math.min(1.0, ProximaCmePlan.starBright(t)) * (1.0 - ProximaCmePlan.smooth((t - ProximaCmePlan.FLASH) / 16.0));
        float night = (float) Math.max(0.85 * red, blaze);
        float flash = (float) (1.6 * ProximaCmePlan.pulse(t, ProximaCmePlan.FLASH, 12.0)
            + 1.5 * ProximaCmePlan.pulse(t, ProximaCmePlan.IMPACT, 10.0))
            * flashes;
        float veil = (float) (0.6 * ProximaCmePlan.smooth((t - (ProximaCmePlan.IMPACT + 10.0)) / 40.0)
            * (1.0 - ProximaCmePlan.smooth((t - (ProximaCmePlan.DURATION - 60.0)) / 60.0)));
        // the glow: round the gate as it heats, running down the pillar with its head, then the burning mark
        Vec3 head = p.gatePosition().add(p.pillarDirection().scale(p.pillarLength() * p.pillarFill(t)));
        double impactGlow = t < ProximaCmePlan.IMPACT ? 0.0 : 1.8 * Math.exp(-(t - ProximaCmePlan.IMPACT) / 30.0);
        double gateGlow = 0.5 * red + 0.6 * ProximaCmePlan.gateHeat(t);
        Vec3 toGate = unit(head.subtract(camera));
        Vec3 toMark = unit(p.target.add(0.0, 20.0, 0.0).subtract(camera));
        Vec3 toward = unit(toGate.lerp(toMark, impactGlow / (impactGlow + gateGlow + 1.0E-6)));
        float glow = (float) (impactGlow + gateGlow);
        double since = t - ProximaCmePlan.IMPACT;
        ClientLevel level = Minecraft.getInstance().level;
        float aurora = since <= 0.0 || level == null ? 0.0F
            : (float) (0.9 * ProximaCmePlan.Sky.aurora(since) * auroraLight(level, partial, since) * auroraReach(p, camera));
        // with a shader pack on, the red sky is the pack's sunset: wound on at the flash, and on round to the same time of day (or
        // back) at the end
        double held = ProximaCmePlan.smooth((t - ProximaCmePlan.FLASH) / 16.0);
        double wound = this.toSunset * held * w;
        double rise = ProximaCmePlan.smooth((t - (ProximaCmePlan.AFTER - 20.0)) / (ProximaCmePlan.DURATION - ProximaCmePlan.AFTER + 20.0));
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
            this.light(world, glare, Math.min(this.time(partial), ProximaCmePlan.DURATION), level);
        } catch (RuntimeException failed) {
            this.fail("light on the land", failed);
        }
    }

    private void light(GlowBatch world, GlowBatch glare, float t, ClientLevel level) {
        float since = t - ProximaCmePlan.IMPACT;
        if (since < 0.0F) {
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
            float frames = HalleyClientConfig.impactFrames().strength;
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
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double scorch = this.plan.params.scorchRadius();
        // full within the scorch, 0.15 past four times it
        float near = (float) (1.0 - 0.85 * ProximaCmePlan.smooth((this.plan.horizontal(camera.x, camera.z) - scorch) / (scorch * 3.0)));
        float shake = 0.0F;
        // a kick as the gate's first shock wave passes over
        shake += 0.2F * (float) ProximaCmePlan.pulse(t, ProximaCmePlan.SHOCK + 18, 10.0);
        // the flash: white-red, searing, fading over two seconds
        if (t >= ProximaCmePlan.FLASH && t < ProximaCmePlan.FLASH + 40) {
            float k = 1.0F - (t - ProximaCmePlan.FLASH) / 40.0F;
            screen.flash(FLASH_RGB, k * k * 0.85F * flashes);
            screen.aberration(0.3F * k);
            shake += 0.12F * (float) ProximaCmePlan.pulse(t, ProximaCmePlan.FLASH, 12.0);
        }
        // the pillar's rumble, building
        if (t >= ProximaCmePlan.PILLAR && t < ProximaCmePlan.HUSH) {
            shake += 0.12F * (float) ProximaCmePlan.ramp(t, ProximaCmePlan.PILLAR, ProximaCmePlan.HUSH);
        }
        // the red sky: vignette and bloom
        float red = (float) red(t) * this.skyWeight(camera);
        if (red > 0.002F) {
            screen.vignette(CRIMSON, 0.35F * red);
            screen.bloom(0.35F * red, 1.2F);
        }
        // the hush: the colour drains, and nothing moves
        if (t >= ProximaCmePlan.HUSH && t < ProximaCmePlan.IMPACT) {
            screen.desaturate(0.75F * (float) ProximaCmePlan.smooth((t - ProximaCmePlan.HUSH) / 6.0));
            shake = 0.0F;
        }
        if (t >= ProximaCmePlan.IMPACT) {
            float since = t - ProximaCmePlan.IMPACT;
            int step = (int) (since / FRAME_TICKS);
            if (frames > 0.0F && step < FRAMES.length) {
                screen.impact(frames * near, FRAMES[step], this.plan.target);
            }
            float white = frames > 0.0F ? FRAMES.length * FRAME_TICKS : 0.0F;
            if (since >= white) {
                screen.flash(0xFFFFFF, 0.9F * (float) Math.exp(-(since - white) / 8.0) * near * flashes);
            }
            screen.zoomBlur(0.5F * (float) Math.exp(-since / 10.0) * near);
            // strong for a second and a half, gone after five
            shake += window(since, 0.0F, 1.0F, 30.0F, 100.0F) * 0.9F;
        }
        if (shake > 0.001F) {
            screen.shake(shake * near);
        }
    }

    /** The film's space shots: the implosion and its bounce, the shot, the gate venting and firing, the cut to orbit. */
    private void spaceScreen(MoonFx.Screen screen, float ft, float flashes, float frames) {
        if (ft >= ProximaCmePlan.IMPLOSION && ft < ProximaCmePlan.BOUNCE) {
            float cave = (float) ProximaCmePlan.cave(ft);
            screen.zoomBlur(0.6F * cave);
            screen.aberration(0.5F * cave);
            screen.vignette(0x000000, Math.min(0.95F, 0.15F + 0.8F * cave));
            screen.bloom(0.36F + 0.3F * cave, 1.2F);
            if (ft < ProximaCmePlan.POINT) {
                screen.shake(0.15F * (float) ProximaCmePlan.ramp(ft, ProximaCmePlan.IMPLOSION, ProximaCmePlan.POINT));
            }
        } else if (ft >= ProximaCmePlan.BOUNCE && ft < ProximaCmePlan.FIRE) {
            float b = ft - ProximaCmePlan.BOUNCE;
            int step = (int) (b / FRAME_TICKS);
            if (frames > 0.0F && step < FRAMES.length) {
                screen.impact(frames, FRAMES[step], ahead());
            }
            float white = frames > 0.0F ? FRAMES.length * FRAME_TICKS : 0.0F;
            if (b >= white) {
                screen.flash(0xFFFFFF, 0.55F * (float) Math.exp(-(b - white) / 2.8) * flashes);
            }
            screen.bloom(0.36F, 1.2F);
            screen.shake(0.5F * (float) Math.exp(-b / 6.0));
        } else if (ft >= ProximaCmePlan.FIRE && ft < ProximaCmePlan.RIDE) {
            screen.flash(0xFFE6EC, 0.7F * (float) ProximaCmePlan.pulse(ft, ProximaCmePlan.FIRE, 4.0) * flashes);
            screen.shake(0.4F * (float) ProximaCmePlan.pulse(ft, ProximaCmePlan.FIRE, 10.0));
        } else if (ft >= ProximaCmePlan.SHOCK && ft < ProximaCmePlan.FLASH) {
            float k = (float) Math.max(0.2 * ProximaCmePlan.pulse(ft, ProximaCmePlan.SHOCK + 8, 4.0),
                0.3 * ProximaCmePlan.pulse(ft, ProximaCmePlan.GATE_FIRES, 4.0));
            screen.flash(0xFFFFFF, k * flashes);
            screen.shake(0.15F * (float) ProximaCmePlan.pulse(ft, ProximaCmePlan.SHOCK + 7, 8.0));
        } else if (ft >= ProximaCmePlan.ORBIT && ft < ProximaCmePlan.ORBIT + 7) {
            // the cut to orbit, after the impact: a soft white, not the land's
            screen.flash(0xFFFFFF, 0.35F * (1.0F - (ft - ProximaCmePlan.ORBIT) / 7.0F) * flashes);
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

    private static int[] tiles() {
        int n = 24;
        int[] at = new int[n];
        for (int i = 0; i < n; i++) {
            at[i] = ProximaCmePlan.GATHER + 8
                + (int) Math.round((ProximaCmePlan.CHARGE - 2 - ProximaCmePlan.GATHER - 8) * Math.pow((double) i / n, 0.6));
        }
        return at;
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
