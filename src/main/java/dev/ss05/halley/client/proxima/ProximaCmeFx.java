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
import java.util.function.Supplier;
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
 * caster has "Extended cutscenes" on; the whole strike runs on it).
 *
 * <p>2026-12-18 (Fable, sounds, part D2): its sounds are its own, as SA-04A's ({@link ProximaFx}): the caster's film plays one soundtrack
 * (proxima_cme_film, or proxima_cme_film_ext for the extended film) through {@link StrikeMusic#film}, and while it plays ({@link #scored})
 * the land's sounds are left out, so the caster hears only the mix. Everyone else, and a caster without the film, hears the same moments
 * cut from that mix (art/make_proxima_cme_film.sh) at their ticks, from where they come (the gate, the falling mass, the mark, the star),
 * kept ({@link Layer}) so that they follow the speed slider and the fall can be cut at the hush. No borrowed or vanilla sound is left.
 */
public final class ProximaCmeFx {
    private static final List<ProximaCmeFx> ACTIVE = new ArrayList<>();
    /** The flash's light: white with a red edge, as the Flare's. */
    private static final int FLASH_RGB = 0xFFD8C8;
    private static final int CRIMSON = 0xB3122E;
    /** The impact frames, one tick each: SA-04A's five (ProximaFx.screen; 2026-12-17, C3, round 3: it was its first three, 1.5 ticks each). */
    private static final int[] FRAMES = {9, 15, 10, 17, 2};
    private static final float FRAME_TICKS = 1.0F;
    // 2026-12-18 (Fable, sounds, D2): the request for "proxima_cme_music" is gone: that track was never made (no file, no sounds.json entry),
    // so the CME has no music yet; its film's soundtrack carries it
    /** The land's sounds while the caster's film shows space: a breath of them, as if heard from outside. */
    private static final float DUCKED = 0.12F;
    /**
     * 2026-12-18 (Fable, sounds, D2): how many ticks before a shock wall reaches the camera its sound starts: proxima_cme_wave peaks 0.5 s in
     * (D1-notes); the air's shock plays it at pitch 1.25, so 8 ticks there (worked out where it starts, from the pitch it really plays at).
     */
    private static final int WAVE_LEAD = 10;
    /**
     * The aftermath's bed (a low wind, a dark tone, the auroras' trace) at its loudest, within the scorch round the bowl: quiet, under everything.
     * 2026-12-18 (Fable, round 5, S1): 0.3 (was 0.45; Adam on CME 7: the end "too much ... make them quieter"; the file itself is now -24 LUFS,
     * was -18).
     */
    private static final float AFTER_VOLUME = 0.3F;
    /**
     * 2026-12-18 (Fable, round 5, S1; Adam: "they last waaaaaaayyyyy too long"): the bed's own life, in world ticks after the impact: full to
     * {@code AFTER_FULL}, gone by {@code AFTER_GONE} (it followed the magnetic storm's five minutes; the storm's sparks and the auroras still do).
     */
    private static final double AFTER_FULL = 300.0;
    private static final double AFTER_GONE = 600.0;
    /**
     * 2026-12-18 (Fable, round 5, S1): the seed of the last strike whose film soundtrack this client heard (0: none). That caster's film has
     * its own short aftermath and goes quiet; the world's bed coming in after it would be the sound going on again, so it is left out for them.
     */
    private static long filmHeardSeed;
    private static final int GLINTS = 26;
    private static boolean afterFailed;
    @Nullable
    private static AfterBed afterBed;
    private static int afterAsked;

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
    /** The caster's film's soundtrack (2026-12-18, Fable, sounds, D2: as ProximaFx's), or null; asked for once, when the film is first seen. */
    @Nullable
    private StrikeMusic soundtrack;
    private boolean soundtrackAsked;
    /** The last tick of the strike's clock that was seen (MIN_VALUE: none yet). */
    private int last = Integer.MIN_VALUE;
    private double lastAir;
    private double lastWave;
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
        if (afterBed != null) {
            Minecraft.getInstance().getSoundManager().stop(afterBed);
            afterBed = null;
        }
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
        if (this.soundtrack != null) {
            minecraft.getSoundManager().stop(this.soundtrack);
            this.soundtrack = null;
        }
    }

    /**
     * Whether this client hears the caster's film's soundtrack, which carries the land's sounds too (2026-12-18, Fable, sounds, D2: ProximaFx's
     * own): then the world sounds are left out.
     */
    boolean scored() {
        return this.soundtrack != null && Minecraft.getInstance().getSoundManager().isActive(this.soundtrack);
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
            }
            int from = this.last;
            this.last = Math.max(this.last, t);
            this.soundtrack();
            // (2026-12-18, round 5, S1: heard past the impact, so its own aftermath played; a film skipped before it leaves the bed in)
            if (t >= this.plan.at.IMPACT && this.scored()) {
                filmHeardSeed = this.plan.seed;
            }
            if (t > from) {
                this.landSounds(minecraft, level, camera, from, t);
                this.shockPassing(level, camera, from, t);
            }
            this.landParticles(level, camera, t);
        } catch (RuntimeException failed) {
            this.fail("sounds and particles", failed);
        }
    }

    /**
     * Your soundtrack, caster: SA-04A's way (ProximaFx), from the film's first tick only (a stream plays only from its start: a film already
     * well under way, as for a player who joined late, goes without it, and the world sounds play instead); it stops when the film ends or is
     * skipped (2026-12-18, Fable, sounds, D2).
     */
    private void soundtrack() {
        if (this.soundtrackAsked) {
            return;
        }
        float film = this.host.filmTime(0.0F);
        if (Float.isNaN(film)) {
            return;
        }
        this.soundtrackAsked = true;
        if (film < 10.0F) {
            this.soundtrack = StrikeMusic.film(this.plan.at.extended ? "proxima_cme_film_ext" : "proxima_cme_film", this.host, 0,
                () -> this.host.filmTime(0.0F), () -> !ACTIVE.contains(this) || Float.isNaN(this.host.filmTime(0.0F)));
        }
    }

    /**
     * 2026-12-18 (Fable, sounds, D2): the land's sounds, the CME's own world cuts (D1-notes' table), each started a tick or two before its moment
     * so that its hit lands on it (the cut begins 0.05 to 0.1 s before its hit), from where it comes. Volumes by role as SA-04A's (every cut is
     * levelled for its role already, so each plays whole), falling off with distance as the strike's light does: what comes out of the sky
     * is heard everywhere in range, the ground's things fall off past the scorch. None while the caster's soundtrack plays.
     */
    private void landSounds(Minecraft minecraft, ClientLevel level, Vec3 camera, int from, int t) {
        ProximaCmePlan p = this.plan;
        ProximaCmeClock at = p.at;
        double scorch = p.params.scorchRadius();
        double bowl = p.params.bowlRadius();
        double away = p.horizontal(camera.x, camera.z);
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
        boolean scored = this.scored();
        if (!scored) {
            // the windup heard from the land: the jolts and snaps far off, dull, from the red star's way
            if (at(from, t, at.JOLT0 - 2)) {
                this.cue(at.extended ? HalleyContent.PROXIMA_CME_WINDUP_FAR_EXT.get() : HalleyContent.PROXIMA_CME_WINDUP_FAR.get(), sky, 1.0F,
                    this::starWay);
            }
            // 2026-12-18 (Fable, round 5, S1; Adam: "theres a lack of sfx during and after the implosion"): the climax, the implosion, the bounce and
            // the shot far off, from the same way (the land heard nothing from the windup's end to the gate: 7.8 s, 13.5 s long). Its cut starts
            // 0.2 s before the implosion, so 4 ticks before it
            if (at(from, t, at.IMPLOSION - 4)) {
                this.cue(at.extended ? HalleyContent.PROXIMA_CME_BOUNCE_FAR_EXT.get() : HalleyContent.PROXIMA_CME_BOUNCE_FAR.get(), sky, 1.0F,
                    this::starWay);
            }
            // the gate catches the mass: a deep clang, a strained hum rising while it holds
            if (at(from, t, at.CATCH - 1)) {
                this.cue(HalleyContent.PROXIMA_CME_GATE.get(), sky, 1.0F, () -> gate);
            }
            // its shock wave: a deep whump from the sky, the highs cut (it is felt as it passes: shockPassing)
            if (at(from, t, at.SHOCK - 2)) {
                this.cue(HalleyContent.PROXIMA_CME_SHOCK.get(), sky, 1.0F, () -> gate);
            }
            // the flash: all round, as SA-04A's
            if (at(from, t, at.FLASH - 1)) {
                this.cue(HalleyContent.PROXIMA_CME_FLASH.get(), sky, 1.0F, null);
            }
            // the mass coming down from the gate: a growing roar from where it is, cut at the hush as SA-04A cuts its front's
            if (at(from, t, at.PILLAR - 1)) {
                new Layer(at.extended ? HalleyContent.PROXIMA_CME_FALL_EXT.get() : HalleyContent.PROXIMA_CME_FALL.get(), at.HUSH, sky, 1.0F,
                    () -> ProximaCmeHeavens.massCentre(p, this.time(0.0F))).start();
            }
            // the air drawn in, ending on the impact; the impact at the mark
            if (at(from, t, at.HUSH - 1)) {
                this.cue(HalleyContent.PROXIMA_CME_INHALE.get(), near, 1.0F, () -> mark);
            }
            if (at(from, t, at.IMPACT - 1)) {
                this.cue(HalleyContent.PROXIMA_CME_IMPACT.get(), near, 1.0F, () -> mark);
            }
        }
        if (at(from, t, at.IMPACT)) {
            this.impact(level);
        }
        // the air's shock passing the camera: its sound a little ahead (it peaks as the shock arrives), then a hard slap, a jolt, dust and leaves
        // thrown outward (inside the bowl the impact itself is the blast)
        double air = p.airRadius(t);
        // 2026-12-18 (Fable, sounds, review): the lead from the pitch it really plays at: 1.25 x the speed is held at 2.0, so above speed 1.6
        // the file runs slower than the clock and its peak needs more ticks (8 at speed 1, as before)
        int airLead = (int) Math.ceil(WAVE_LEAD * this.speedPitch / Mth.clamp(1.25F * this.speedPitch, 0.5F, 2.0F) - 1.0E-4);
        if (!scored && away >= bowl && away < scorch * 4.0 && p.airRadius(from + airLead) < away && p.airRadius(t + airLead) >= away) {
            this.cue(HalleyContent.PROXIMA_CME_WAVE.get(), 0.7F * near, 1.25F, null);
        }
        if (t > at.IMPACT && this.lastAir < away && air >= away && away < scorch * 4.0) {
            this.host.shake(camera, away < scorch * 2.0 ? 0.6F : 0.35F, 60.0);
            this.slap(level, camera, new Vec3(camera.x - mark.x, 0.0, camera.z - mark.z), 1.0F, true);
        }
        this.lastAir = air;
        // the shock wall: its sound from the wall's way, starting so that it peaks as the wall reaches the camera; a jolt as it does
        double wave = p.waveRadius(t);
        boolean rolling = this.rolling(t);
        if (!scored && away > bowl && away <= scorch && p.waveRadius(from + WAVE_LEAD) < away && p.waveRadius(t + WAVE_LEAD) >= away) {
            this.cue(HalleyContent.PROXIMA_CME_WAVE.get(), near, 1.0F, () -> this.toward(Minecraft.getInstance().gameRenderer.getMainCamera()
                .getPosition(), this.plan.waveRadius(this.time(0.0F))));
        }
        if (rolling && this.lastWave < away && wave >= away) {
            this.host.shake(camera, 0.5F, 60.0);
        }
        this.lastWave = wave;
        // (afterwards: the auroras and the static, a quiet bed round the bowl: tickAfter)
    }

    /** Where the red star is from the camera: the windup's far sounds come from there. */
    private Vec3 starWay() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().add(this.plan.starDirection().scale(1000.0));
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
        if (k < 0.05F) {
            return;
        }
        Vec3 gate = p.gatePosition();
        // 2026-12-18 (Fable, sounds, D2): the CME's own shock-wall sound from the gate's way (SA-04A plays its one wave sound for both its walls,
        // pitched apart; so does this), started so that it peaks as the shell passes; no vanilla wind or grass any more
        int lead = (int) Math.ceil(passes) - WAVE_LEAD;
        if (at(from, t, Math.max(p.at.SHOCK, lead)) && !this.scored()) {
            this.cue(HalleyContent.PROXIMA_CME_WAVE.get(), 0.8F * k, 1.1F, () -> gate);
        }
        if (!at(from, t, (int) Math.ceil(passes))) {
            return;
        }
        this.host.shake(camera, 0.4F * k, 60.0);
        this.slap(level, camera, new Vec3(camera.x - gate.x, 0.0, camera.z - gate.z), k, false);
    }

    /** IMPACT: the explosion, fire thrown out of the bowl, a hard shake reaching far (its sound: proxima_cme_impact, from landSounds). */
    private void impact(ClientLevel level) {
        ProximaCmePlan p = this.plan;
        Vec3 mark = p.target;
        double bowl = p.params.bowlRadius();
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
                // (2026-12-18, Fable, sounds, D2: its vanilla hiss is gone: no vanilla sound in the CME)
            }
        }
    }

    /** Along the wall of fire's front at {@code wave} blocks out, facing the camera. */
    private void front(ClientLevel level, Vec3 camera, double wave, boolean wide) {
        Vec3 mark = this.plan.target;
        double facing = Math.atan2(camera.z - mark.z, camera.x - mark.x);
        double spread = wide ? 1.1 : Math.min(1.0, 60.0 / Math.max(1.0, wave));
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
                // (2026-12-18, Fable, sounds, D2: the trees bursting were vanilla's door-breaking sound: gone; the wall's own sound,
                // proxima_cme_wave, carries it)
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

    /** From the client tick, also long after a strike: the storm, the hot bowl, the aftermath's sound. */
    public static void tickAfter() {
        if (afterFailed) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.isPaused()) {
            return;
        }
        try {
            ProximaCmeAfter.Sight sight = ProximaCmeAfter.sight(0.0F);
            if (sight == null) {
                afterBed(minecraft, 0.0F);
                return;
            }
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
        }
        double since = sight.since();
        // 2026-12-18 (Fable, sounds, D2): the auroras and the static (the radio out) as one quiet bed, proxima_cme_after looped, while the storm
        // blows here (within the scorch round the bowl, for its five minutes), from when the shock wall has passed the camera; half as loud at
        // the scorch's edge as by the bowl; not while the caster's soundtrack plays (its mix has its own aftermath). It replaces the game's
        // fire crackles that stood for the static and the auroras.
        if (first) {
            ProximaCmePlan plan = sight.plan();
            double bowl = plan.params.bowlRadius();
            double scorch = plan.params.scorchRadius();
            double away = plan.horizontal(camera.x, camera.z);
            boolean passed = plan.waveRadius(sight.t()) >= Math.min(away, scorch - 1.0)
                || since > ProximaCmePlan.WAVE_DELAY + ProximaCmePlan.WAVE_TICKS;
            boolean scored = sight.live() != null && sight.live().scored();
            double close = 1.0 - 0.5 * ProximaCmePlan.smooth((away - bowl) / Math.max(1.0, scorch - bowl));
            // 2026-12-18 (Fable, round 5, S1): its own life (full to 15 s after the impact, gone by 30 s; it ran the storm's 300 s), and not for
            // the caster whose film was heard (its soundtrack has its own short aftermath and then goes quiet)
            double life = 1.0 - ProximaCmePlan.smooth((since - AFTER_FULL) / (AFTER_GONE - AFTER_FULL));
            boolean heard = filmHeardSeed != 0L && filmHeardSeed == plan.seed;
            afterBed(minecraft, since > 0.0 && since < AFTER_GONE && passed && !scored && !heard
                ? (float) (AFTER_VOLUME * Math.min(1.0, 1.5 * storm) * close * life) : 0.0F);
        }
        int radiation = sight.plan().params.radiationTicks();
        if (radiation != 0 && since >= 0.0 && (radiation == ProximaParams.PERMANENT || since < radiation)) {
            float left = radiation == ProximaParams.PERMANENT ? 1.0F : (float) (1.0 - since / radiation);
            hotBowl(minecraft, level, camera, random, sight.plan(), left * sight.left());
        }
    }

    /** Asks for the aftermath's bed at {@code volume} (0: let it fade out and stop); starts it when it is wanted and not playing. */
    private static void afterBed(Minecraft minecraft, float volume) {
        if (afterBed != null && (afterBed.isStopped() || ++afterAsked > 40 && !minecraft.getSoundManager().isActive(afterBed))) {
            afterBed = null;
        }
        if (afterBed == null) {
            if (volume < 0.01F) {
                return;
            }
            afterBed = new AfterBed();
            afterAsked = 0;
            minecraft.getSoundManager().play(afterBed);
        }
        afterBed.want = volume;
    }

    /**
     * 2026-12-18 (Fable, sounds, D2): proxima_cme_after (auroras, static, wind; its ends faded 1 s each, D1), looped all round, easing toward
     * the volume asked for (about a second from nothing to full), stopping once it has faded out.
     */
    private static final class AfterBed extends AbstractTickableSoundInstance {
        private float want;

        AfterBed() {
            super(HalleyContent.PROXIMA_CME_AFTER.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = 0.0F;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            this.volume += Mth.clamp(this.want - this.volume, -0.02F, 0.02F);
            if (this.want < 0.01F && this.volume < 0.01F) {
                this.stop();
            }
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

    /** The bowl while it stays dangerous: crimson motes and sparks shimmering up near the camera (about 12 a tick). */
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
        // (2026-12-18, Fable, sounds, D2: the hum at its edge was the Flare's HUM, borrowed: gone; the aftermath's bed is heard here)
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
     * One kept world sound, on the strike's clock: pitched with the remote's speed slider, cut at {@code until} (or when it is done), heard
     * from {@code source}'s way (null: all round) at the volume given whatever the distance, a breath of it while the caster's film shows space.
     * 2026-12-18 (Fable, sounds, D2): kept for the CME's own world cuts; the film's layers, the fades and the bends it had for the borrowed
     * sounds are gone with them.
     */
    private final class Layer extends AbstractTickableSoundInstance {
        private final int until;
        private final float gain;
        private final float tone;
        @Nullable
        private final Supplier<Vec3> source;
        private int checks;

        Layer(SoundEvent event, int until, float gain, float tone, @Nullable Supplier<Vec3> source) {
            super(event, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.until = until;
            this.gain = gain;
            this.tone = tone;
            this.source = source;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.relative = source == null;
            this.looping = false;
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
            double t = ProximaCmeFx.this.time(0.0F);
            if (ProximaCmeFx.this.removed || Double.isNaN(t) || t >= this.until) {
                this.stop();
                return;
            }
            float v = this.gain * (ProximaCmeFx.this.inSpace(0.0F) ? DUCKED : 1.0F);
            this.volume = Mth.clamp(v, 0.0F, 1.0F);
            this.pitch = Mth.clamp(this.tone * ProximaCmeFx.this.speedPitch, 0.5F, 2.0F);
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
            Vec3 from = this.source.get();
            Vec3 way = from.subtract(camera);
            double d = way.length();
            // a few blocks off the way it comes from: heard from there, at the volume it was given
            Vec3 at = d < 6.0 ? from : camera.add(way.scale(6.0 / d));
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
        }
    }

    /** One of the CME's world cuts, started now and played whole; it comes from {@code source}'s way (null: all round). */
    private void cue(SoundEvent event, float volume, float pitch, @Nullable Supplier<Vec3> source) {
        new Layer(event, Integer.MAX_VALUE, volume, pitch, source).start();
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
