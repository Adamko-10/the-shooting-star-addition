package dev.ss05.halley.client.jumbo;

import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.StrikeMusic;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03B JuMBO, part 1, on a client: what is heard and felt on the land (docs/2.0.0-PLAN.md, stage 3). The giant is
 * drawn in the sky by {@link JumboSky}; here: a very low drone as it comes, the whole sky lurching (a rumble and a
 * shake), the deep thud as the sun stops, the wind from the west (its roar, dust and torn leaves flying east), the
 * jolts, the remote at its limit, the pale flash as JuMBO is locked in time. Its sounds are its own (2026-12-18, Fable,
 * sounds: art/make_jumbo_film.sh; the film's soundtrack for whoever watches the film, the same moments cut as world
 * sounds for everyone else). It talks to the remote through Luna's {@link MoonFx.Host}.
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
    private final int casterId;
    /**
     * The earliest tick the next gust may fire (2026-12-18, round 5: a short rest after one), and whether the wind front
     * has passed the camera yet.
     */
    private int nextGust;
    /** 2026-12-18 (Fable, round 5): the gust at the camera last tick (a gust fires as it crosses GUST_FIRES going up). */
    private double lastGust = Double.POSITIVE_INFINITY;
    private static final double GUST_FIRES = 1.2;
    private boolean frontPassed;
    private boolean inhaled;
    /** The strike's seed (the storm's tornadoes and fissures are worked out from it, as on the server). */
    private final long seed;
    private final List<dev.ss05.halley.JumboWeather.Fissure> fissures;
    /** The plan tick of the last client tick. */
    private double nowT;
    /** 2026-12-18 (Fable, sounds, review): the latest tick seen before this one, and the latest of all (cues start once each). */
    private int fromT = Integer.MIN_VALUE;
    private int lastT = Integer.MIN_VALUE;
    /** 2026-12-16 (Fable, L1): the push that sends it off, while it passes. */
    private final JumboPush push = new JumboPush(this);
    // 2026-12-18 (Fable, sounds): JuMBO's own sounds (art/make_jumbo_film.sh), as SA-04A's (ProximaFx): the film's
    // soundtrack for whoever watches it from its start, the world sounds cut from it for everyone else
    /** The film's soundtrack (jumbo_film), or null; whether it was looked for yet. */
    @Nullable
    private SoundInstance soundtrack;
    private boolean soundtrackAsked;
    /** Whether the wall of wind's roar has been started for this camera (it is heard coming for its last 81 ticks). */
    private boolean wallHeard;
    /** How long before the wind front reaches the camera its roar starts (the sound's length), and the breath drawn in before the hit. */
    private static final double WALL_HEARD_TICKS = 81.0;
    private static final double INHALE_TICKS = 13.0;
    /**
     * The plan tick from which this game shows JuMBO's one-time moments: every one of them for a cast (minus infinity).
     * A player who came into its world after the cast has an effect that began part-way ({@link #arrive}): a moment that
     * began before they were there (the sky stopping, the wall's hit, a blast, the lock) is not played to them, in whole
     * or in part, as if it went off the instant they arrived. See {@link #seen}.
     */
    private double joinedAt = Double.NEGATIVE_INFINITY;
    /**
     * Begun part-way with the wind front already past this camera: its hit is never shown here. Settled once, on arrival
     * (not by {@link #seen}: when the front reaches the camera changes as the camera moves).
     */
    private boolean frontMissed;
    /**
     * Begun part-way, and this game's view is not in JuMBO's world yet (the terrain is still loading: the camera stands
     * where it last was, perhaps in another world). Nothing is played or drawn here until it is: see {@link #arrive}.
     */
    private boolean arriving;

    public JumboFx(MoonFx.Host host, int casterId, Vec3 origin, long seed) {
        this(host, casterId, origin, seed, false);
    }

    /**
     * {@code startedLate}: for a player who came into JuMBO's world after the cast, the host's clock already at the
     * strike's tick (a cast's effect is never this: it takes every path as it is written).
     */
    public JumboFx(MoonFx.Host host, int casterId, Vec3 origin, long seed, boolean startedLate) {
        this.arriving = startedLate;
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
        BaldClouds.clear();
        FarLandHold.want(false);
        // 2026-12-18 (Fable, round 5): the wind's bed stops, and the clouds' wind push goes back to nothing (it was never
        // reset, so a strike ended while they raced replayed its last step every frame)
        JumboWindLoop.stop();
        resetClouds();
    }

    public void removed() {
        ACTIVE.remove(this);
        if (ACTIVE.isEmpty()) {
            FarLandHold.want(false);
            JumboWindLoop.stop();
        }
    }

    /** A fissure the server tore open next to a player (its own, or another's): drawn running like the others. */
    public static void fissureNear(dev.ss05.halley.JumboWeather.Fissure fissure) {
        JumboFx fx = current();
        if (fx != null) {
            fx.fissures.add(fissure);
        }
    }

    /**
     * Every fissure of this JuMBO this client knows of: the ones worked out from the seed and the ones the server tore
     * open next to players (index 100 and up). 2026-12-16 (Fable, J2): for the film's shot of the land splitting.
     */
    public List<dev.ss05.halley.JumboWeather.Fissure> fissures() {
        return this.fissures;
    }

    /** The strike's clock (ticks since the cast, at the remote's speed slider). */
    public float time(float partial) {
        return this.host.clock(partial);
    }

    /** The strike's seed: one JuMBO is told from another by it (0 for the push's own effect, which has no strike). */
    public long seed() {
        return this.seed;
    }

    /** Whether a one-time moment that begins at plan tick {@code start} is played here: not one from before this game came. */
    private boolean seen(double start) {
        return start >= this.joinedAt;
    }

    /**
     * An effect begun part-way waits here, once a tick, until this game's view is in JuMBO's world: the camera's entity is
     * of the world now shown (after a login or a change of world the camera still stands where it last was until the
     * first frame of the new world is drawn, and everything below measures from it). Then {@code t} is the tick this
     * game came at, and the wind front's three one-time sounds are marked as done where the front is already that near or
     * past: they are timed to end on its hit, so one started late would run on after it.
     */
    private boolean arrive(Minecraft minecraft, int t) {
        net.minecraft.client.Camera view = minecraft.gameRenderer.getMainCamera();
        if (minecraft.player == null || !view.isInitialized() || view.getEntity() == null || view.getEntity().level() != minecraft.level) {
            return false;
        }
        this.arriving = false;
        this.joinedAt = t;
        double ahead = view.getPosition().x - (this.origin.x + JumboPlan.front(t));
        this.wallHeard = ahead <= WALL_HEARD_TICKS * JumboPlan.FRONT_SPEED;
        this.inhaled = ahead <= INHALE_TICKS * JumboPlan.FRONT_SPEED;
        this.frontPassed = ahead <= 0.0;
        this.frontMissed = this.frontPassed;
        return true;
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
        if (this.arriving && !this.arrive(minecraft, t)) {
            return;
        }
        // 2026-12-18 (Fable, sounds, review): The Shooting Star's clock can step more than one tick at a time (its speed slider;
        // MoonFxAdapter and ProximaCmeFx handle it the same way), so each cue starts when its tick is crossed, not only when it
        // is hit exactly, and once (a tick seen again, or the server's word setting the clock back, starts nothing twice)
        this.fromT = this.lastT == Integer.MIN_VALUE ? t - 1 : this.lastT;
        this.lastT = Math.max(this.lastT, t);
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        Vec3 sky = camera.add(JumboPlan.direction(Math.min(t, JumboPlan.LOCK)).scale(60.0));
        if (this.crossed(JumboPlan.PRESS, t) && this.mine) {
            SoundEvent press = this.host.remoteSound(true);
            if (press != null) {
                this.sound(press, camera, 0.06F, 1.0F);
            }
        }
        // 2026-12-18 (Fable, sounds): the film's soundtrack from its first tick, as SA-04A's (ProximaFx): a stream only
        // plays from its start, so a film already well under way goes without it; it stops when the film ends or is skipped.
        // While it plays it carries the land's sounds too, and the world sounds below are left out (scored)
        if (!this.soundtrackAsked) {
            float film = this.host.filmTime(0.0F);
            if (!Float.isNaN(film)) {
                this.soundtrackAsked = true;
                if (film < 10.0F) {
                    this.soundtrack = StrikeMusic.film("jumbo_film", this.host, 0, () -> this.host.filmTime(0.0F),
                        () -> !ACTIVE.contains(this) || Float.isNaN(this.host.filmTime(0.0F)));
                }
            }
        }
        // the far drone as it comes (and animals going quiet: nothing to do for that, it is how it feels); 2026-12-18
        // (Fable, sounds): each of JuMBO's moments its own sound from here on (they were the other skills', pitched down)
        if (this.crossed(JumboPlan.DRONE, t) || this.crossed(JumboPlan.DRONE + 150, t) || this.crossed(JumboPlan.DRONE + 300, t)) {
            this.play(HalleyContent.JUMBO_DRONE.get(), sky, 0.7F, 1.0F);
        }
        if (this.crossed(JumboPlan.BRAKE - 8, t)) {
            this.play(HalleyContent.JUMBO_BRAKE.get(), sky, 0.7F, 1.0F);
        }
        // the whole sky lurches, then stops dead
        if (this.crossed(JumboPlan.LURCH, t)) {
            this.play(HalleyContent.JUMBO_LURCH.get(), camera, 0.9F, 1.0F);
        }
        // the hard hits (2.0.0, Adam: "kinda too little screenshake"; his pick "Hard hits + steady rumble"): The Shooting
        // Star's own camera kick at the sky stopping, each jolt and the lock, on top of the screen shake in screen()
        if (this.crossed(JumboPlan.IMPACT, t)) {
            this.play(HalleyContent.JUMBO_STOP.get(), camera.add(0.0, 30.0, 0.0), 1.2F, 1.0F);
            this.host.shake(camera, 0.6F, 1.0E9);
        }
        for (int jolt : JumboPlan.JOLTS) {
            if (this.crossed(jolt, t)) {
                // 2.0.0 round 2 (Adam: "more explosive"): each later blast a boom of its own (the first is the shockwave)
                if (jolt != JumboPlan.JOLTS[0]) {
                    this.play(HalleyContent.JUMBO_JOLT.get(), camera.add(-30.0, 6.0, 0.0), 0.7F, 0.95F + this.random.nextFloat() * 0.1F);
                }
                this.host.shake(camera, 0.5F, 1.0E9);
            }
        }
        if (this.crossed(JumboPlan.LOCK, t)) {
            this.host.shake(camera, 0.5F, 1.0E9);
        }
        // the remote at its limit (for the caster): crackles coming faster
        if (this.mine && t >= JumboPlan.OVERLOAD && t < JumboPlan.LOCK) {
            int every = Math.max(3, 20 - (t - JumboPlan.OVERLOAD) / 9);
            if (t % every == 0) {
                this.play(HalleyContent.JUMBO_CRACKLE.get(), camera, 0.25F, 0.9F + this.random.nextFloat() * 0.3F);
            }
        }
        // the lock: the beam's flash, the ice shatter, a clunk, the ringing (one sound)
        if (this.crossed(JumboPlan.LOCK, t)) {
            this.play(HalleyContent.JUMBO_LOCK.get(), camera, 0.9F, 1.0F);
        }
        // 2.0.0 (Adam: "an indicator that the remote froze jumbo"); round 5 ("make the 3rd person beam much cooler like a
        // chargeup and wind up"): the remote gathering light over the overload, then a beam up to the giant (our own light)
        this.bitsTick(level);
        this.beamTick(level, t);
        if (this.pushing()) {
            this.push.tick(level, camera);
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
        // 2026-12-18 (Fable, round 5; Adam: "both the sfx for the wind dotn fit in"): one looping bed that follows the
        // camera, its volume easing with the wind (JumboWindLoop), instead of a 4.5 s cut re-fired every 90 ticks (a pulse
        // every 4.5 s, pinned where it started, pitched by the speed slider). Only the newest JuMBO drives it; it is
        // silenced while a film's soundtrack carries the land's sounds
        if (this == current()) {
            JumboWindLoop.tick((float) w, this.scored());
        }
        double gustHere = dev.ss05.halley.JumboWeather.gust(t, camera.x, camera.z);
        double gustBefore = this.lastGust;
        this.lastGust = gustHere;
        if (w <= 0.03) {
            return;
        }
        // gusts: a kick of the camera and a howl while the wind is strong (his pick "Hard hits + steady rumble");
        // 2026-12-18 (round 5): fired when a real gust band reaches the camera (gust() crossing 1.2 going up, at most once
        // in 30 ticks), not on a random timer that beat against the bed
        if (w > 0.4 && gustBefore < GUST_FIRES && gustHere >= GUST_FIRES && t >= this.nextGust) {
            this.nextGust = t + 30;
            this.host.shake(camera, (float) (0.22 * w), 1.0E9);
            this.play(HalleyContent.JUMBO_GUST.get(), camera.add(-20.0, 4.0, 0.0), (float) (0.35 * w), 0.9F + this.random.nextFloat() * 0.2F);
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
            Blocks.GRASS.defaultBlockState(), soil, soil, Blocks.DIRT.defaultBlockState(), Blocks.OAK_LOG.defaultBlockState(),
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
                // 2026-12-18 (Fable, round 5; Adam: "a bit larger"): 70 high (was 55); its width follows the plan's radius
                // (JumboWeather, 1.3x wider this round), the puffs let go at 100 (WindParticles.funnelTick)
                h = h * h * 70.0;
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
                this.play(HalleyContent.JUMBO_TWISTER.get(), foot, 1.8F * near * (float) tw.strength(), 0.95F + this.random.nextFloat() * 0.1F);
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
            if (this.crossed(f.opens(), t) && d < 500.0) {
                float near = (float) (1.0 - d / 500.0);
                Vec3 sound = new Vec3(mid.x, camera.y, mid.z);
                this.play(HalleyContent.JUMBO_SPLIT.get(), sound, 1.8F * near + 0.4F, 0.95F + this.random.nextFloat() * 0.1F);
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
                    // 2026-12-08 round 5 (Adam: "the fissures arent cool enough make them less vanilla"): hot shards thrown up
                    // (our own light, drawn in fissureLight) instead of the game's block bits, and jets of dust bursting up
                    double fl = f.length();
                    double fnx = -(f.z1() - f.z0()) / fl;
                    double fnz = (f.x1() - f.x0()) / fl;
                    for (int n = 0; n < this.count(4); n++) {
                        double out = (this.random.nextDouble() - 0.5) * 0.8;
                        this.shard(tip.x + this.random.nextGaussian() * 1.2, gy + 0.3, tip.z + this.random.nextGaussian() * 1.2, fnx * out, 0.45 + this.random.nextDouble() * 0.7,
                            fnz * out, 25 + this.random.nextInt(25), 0.1 + this.random.nextDouble() * 0.14);
                    }
                    if ((t + side) % 3 == 0) {
                        for (int n = 0; n < this.count(4); n++) {
                            WindParticles.Dust jet = WindParticles.dust(level, tip.x + this.random.nextGaussian() * 0.8, gy + 0.5 + n * 1.2,
                                tip.z + this.random.nextGaussian() * 0.8, 3.0F + this.random.nextFloat() * 3.5F, this.shade(0x7A6E62), 0.5F, 35 + this.random.nextInt(20));
                            if (jet != null) {
                                jet.carried(this.random.nextGaussian() * 0.05, 0.32 + this.random.nextDouble() * 0.25, this.random.nextGaussian() * 0.05, 0.01);
                            }
                        }
                    }
                    for (int n = 0; n < this.count(3); n++) {
                        WindParticles.Dust puff = WindParticles.dust(level, tip.x + this.random.nextGaussian() * 2.0, gy + 0.5 + this.random.nextDouble() * 2.0,
                            tip.z + this.random.nextGaussian() * 2.0, 4.0F + this.random.nextFloat() * 5.0F, this.shade(0x8F8170), 0.45F, 50 + this.random.nextInt(40));
                        if (puff != null) {
                            puff.rising(0.06 + this.random.nextDouble() * 0.06);
                        }
                    }
                    if ((t + side) % 5 == 0 && d < 300.0) {
                        this.play(HalleyContent.JUMBO_CRUMBLE.get(), new Vec3(tip.x, gy, tip.z), 0.6F, 0.9F + this.random.nextFloat() * 0.2F);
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
                    this.shard(p.x, gy - 0.3, p.z, this.random.nextGaussian() * 0.08, 0.3 + this.random.nextDouble() * 0.3, this.random.nextGaussian() * 0.08, 30,
                        0.08 + this.random.nextDouble() * 0.06);
                }
            }
        }
        // one of JuMBO's moons flung past: a roar coming on and passing over (2026-12-18, Fable, sounds: one sound of 4 s,
        // loudest 2 s in, as it passes closest), and a jolt
        if (this.crossed(dev.ss05.halley.JumboWeather.FLING_CLOSEST - 40, t)) {
            this.play(HalleyContent.JUMBO_FLING.get(), camera.add(0.0, 60.0, 20.0), 1.2F, 1.0F);
        }
        // (the jolt belongs to the roar, which begins 40 ticks before: not for whoever came after it began)
        if (this.crossed(dev.ss05.halley.JumboWeather.FLING_CLOSEST, t) && this.seen(dev.ss05.halley.JumboWeather.FLING_CLOSEST - 40)) {
            this.host.shake(camera, 0.7F, 1.0E9);
        }
        // the sea, drawing back and surging in (2026-12-08 round 5: sooner, and plain to see)
        this.seaTick(level, camera, t);
    }

    // ---- The sea (2026-12-08 round 5, Adam: "still nothing happening with the water, also make it happen sooner"). -----

    /** How far each water column near the camera is from its shore (blocks, low bits) and which way the shore is. */
    private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap shoreCache = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
    /** The middle of the water near the camera when the sea starts drawing back (its sounds come from there), or null. */
    @Nullable
    private Vec3 seaAt;
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /**
     * As the sky stops the sea draws back from every shore near the camera (the server bares the bed: its waterline is
     * {@link dev.ss05.halley.JumboWeather#seaFront}), churning white along the falling waterline; a crest of white water
     * shows far out and races in, faster and faster, a wall of spray; it breaks on the shore in a burst as the flood runs
     * inland, white water foaming along its edge while it is held, then running back. All before the wall of wind's haze.
     */
    private void seaTick(ClientLevel level, Vec3 camera, int t) {
        int from = dev.ss05.halley.JumboWeather.DRAWBACK;
        int surge = dev.ss05.halley.JumboWeather.SURGE;
        int end = dev.ss05.halley.JumboWeather.SURGE_END;
        if (t < from - 2 || t > end + 30) {
            if (t > end + 30 && !this.shoreCache.isEmpty()) {
                this.shoreCache.clear();
            }
            return;
        }
        if (this.crossed(from - 2, t) || this.seaAt == null && t < surge) {
            this.seaAt = this.findSea(level, camera);
        }
        if (this.seaAt == null) {
            return;
        }
        Vec3 sea = this.seaAt;
        double front = dev.ss05.halley.JumboWeather.seaFront(t);
        double crest = dev.ss05.halley.JumboWeather.crest(t);
        // sounds: the sea sucked out (a long low roar and hiss), the crest's roar growing, the break on the shore
        if (this.crossed(from + 2, t)) {
            this.play(HalleyContent.JUMBO_DRAWBACK.get(), sea, 1.4F, 1.0F);
        }
        if (crest >= 0.0 && t % 8 == 0) {
            float k = (float) (1.0 - crest / dev.ss05.halley.JumboWeather.CREST_OUT);
            this.play(HalleyContent.JUMBO_CREST.get(), sea, 0.6F + 1.0F * k, 0.88F + 0.15F * k);
        }
        if (this.crossed(surge, t)) {
            this.play(HalleyContent.JUMBO_SEA.get(), sea, 1.4F, 1.0F);
            if (sea.distanceTo(camera) < 90.0) {
                this.host.shake(camera, 0.35F, 1.0E9);
            }
        }
        if (t > surge && t < dev.ss05.halley.JumboWeather.SURGE_BACK && t % 9 == 0) {
            this.play(HalleyContent.JUMBO_SPLASH.get(), sea.add(this.random.nextGaussian() * 10.0, 0.0, this.random.nextGaussian() * 10.0), 1.2F,
                0.9F + this.random.nextFloat() * 0.2F);
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // (many while the crest comes in: each column's shore is kept, so a look is cheap; the test run's crest was a few
        // round puffs, not a wall)
        int samples = this.count(crest >= 0.0 ? 700 : t < surge ? 110 : 80);
        for (int n = 0; n < samples; n++) {
            double r = 112.0 * Math.sqrt(this.random.nextDouble());
            double a = this.random.nextDouble() * Math.PI * 2.0;
            int x = Mth.floor(camera.x + Math.cos(a) * r);
            int z = Mth.floor(camera.z + Math.sin(a) * r);
            if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            int wy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            p.set(x, wy, z);
            net.minecraft.world.level.material.FluidState fluid = level.getFluidState(p);
            if (!fluid.is(net.minecraft.tags.FluidTags.WATER)) {
                continue;
            }
            if (t < surge) {
                int shore = this.shore(level, x, z);
                if (shore < 0) {
                    continue;
                }
                int sd = shore >> 2;
                int[] dir = DIRS[shore & 3];
                if (crest >= 0.0 && Math.abs(sd - crest) <= 2.2) {
                    // the crest: a wall of white water racing to the shore
                    // (as fast as the crest itself: from nothing far out to about 1.4 blocks a tick at the shore)
                    double grow = 1.0 - crest / dev.ss05.halley.JumboWeather.CREST_OUT;
                    double speed = 0.2 + 1.2 * Math.pow(grow, 0.375);
                    for (int m = 0; m < 2; m++) {
                        double up = this.random.nextDouble();
                        up *= up;
                        WindParticles.Dust wave = WindParticles.dust(level, x + this.random.nextDouble(), wy + 0.4 + up * (1.5 + 4.5 * grow), z + this.random.nextDouble(),
                            2.6F + this.random.nextFloat() * 2.6F + (float) (2.0 * grow), up > 0.3 ? 0xF6FAFC : 0xC8DDE8, 0.7F, 14 + this.random.nextInt(10));
                        if (wave != null) {
                            wave.carried(dir[0] * speed, 0.06 + up * 0.12, dir[1] * speed, 0.012);
                        }
                    }
                } else if (sd <= dev.ss05.halley.JumboWeather.DRAW && front < 0.0 && Math.abs(sd + front) <= 1.5) {
                    // the falling waterline, churning as the water pulls away from the shore
                    WindParticles.Dust foam = WindParticles.dust(level, x + this.random.nextDouble(), wy + 1.0, z + this.random.nextDouble(),
                        2.0F + this.random.nextFloat() * 2.5F, 0xE6EEF2, 0.45F, 24 + this.random.nextInt(16));
                    if (foam != null) {
                        foam.carried(-dir[0] * 0.22, 0.03, -dir[1] * 0.22, 0.002);
                    }
                }
                continue;
            }
            // after the crest: white water along the flood's edge (water with dry land a step away), bursting at the break
            boolean edge = false;
            for (int d = 0; d < 4 && !edge; d++) {
                int sx = x + DIRS[d][0] * 2;
                int sz = z + DIRS[d][1] * 2;
                int sy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, sx, sz) - 1;
                edge = sy >= wy - 1 && level.getFluidState(p.set(sx, sy, sz)).isEmpty();
            }
            if (!edge) {
                continue;
            }
            boolean breaking = t < surge + 24;
            float h = breaking ? 1.0F - (t - surge) / 24.0F : 0.0F;
            WindParticles.Dust spray = WindParticles.dust(level, x + this.random.nextDouble(), wy + 1.0, z + this.random.nextDouble(),
                (breaking ? 5.0F : 2.5F) + this.random.nextFloat() * (breaking ? 6.0F : 3.0F), 0xF4F8FB, breaking ? 0.6F : 0.4F, 30 + this.random.nextInt(25));
            if (spray != null) {
                spray.carried((this.random.nextDouble() - 0.5) * 0.3, 0.12 + h * 0.6 + this.random.nextDouble() * 0.15,
                    (this.random.nextDouble() - 0.5) * 0.3, 0.02);
            }
        }
    }

    /** The middle of the open water within about a hundred blocks of the camera, or null when there is none. */
    @Nullable
    private Vec3 findSea(ClientLevel level, Vec3 camera) {
        double sx = 0.0;
        double sy = 0.0;
        double sz = 0.0;
        int found = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int n = 0; n < 400; n++) {
            double r = 112.0 * Math.sqrt(this.random.nextDouble());
            double a = this.random.nextDouble() * Math.PI * 2.0;
            int x = Mth.floor(camera.x + Math.cos(a) * r);
            int z = Mth.floor(camera.z + Math.sin(a) * r);
            if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            int wy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            if (level.getFluidState(p.set(x, wy, z)).is(net.minecraft.tags.FluidTags.WATER) && this.shore(level, x, z) >= 0) {
                sx += x;
                sy += wy;
                sz += z;
                found++;
            }
        }
        return found < 6 ? null : new Vec3(sx / found, sy / found + 1.0, sz / found);
    }

    /**
     * How far this water column is from dry land along x or z (up to 56 blocks), times four, plus which way it is
     * ({@link #DIRS}); -1 when there is none that near. Kept: the shores don't move while it is worked out.
     */
    private int shore(ClientLevel level, int x, int z) {
        long key = net.minecraft.world.level.ChunkPos.asLong(x, z);
        int known = this.shoreCache.getOrDefault(key, Integer.MIN_VALUE);
        if (known != Integer.MIN_VALUE) {
            return known;
        }
        int best = -1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int d = 0; d < 4; d++) {
            for (int k = 1; k <= 56 && (best < 0 || k < best >> 2); k += k < 12 ? 1 : 2) {
                int cx = x + DIRS[d][0] * k;
                int cz = z + DIRS[d][1] * k;
                if (!level.getChunkSource().hasChunk(cx >> 4, cz >> 4)) {
                    break;
                }
                int cy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, cx, cz) - 1;
                if (level.getFluidState(p.set(cx, cy, cz)).isEmpty()) {
                    best = k << 2 | d;
                    break;
                }
            }
        }
        if (this.shoreCache.size() < 60000) {
            this.shoreCache.put(key, best);
        }
        return best;
    }

    // ---- Hot shards, the beam's motes and arcs (2026-12-08 round 5: our own light, no vanilla particles). -----------

    /** Hot shards thrown up by the fissures' running tips: x, y, z, last x, y, z, vx, vy, vz, age, life, size. */
    private final List<double[]> shards = new ArrayList<>();
    /** Motes of light drawn into the remote as it charges: angle, radius, height, last x, y, z, x, y, z, age, speed. */
    private final List<double[]> motes = new ArrayList<>();
    /** Arcs crackling off the remote: points (x, y, z) along it, age, life. */
    private final List<double[]> arcs = new ArrayList<>();

    private void shard(double x, double y, double z, double vx, double vy, double vz, int life, double size) {
        if (this.shards.size() < 700) {
            this.shards.add(new double[]{x, y, z, x, y, z, vx, vy, vz, 0, life, size});
        }
    }

    /** The shards fly and cool, the motes spiral in, the arcs flicker out (once a client tick). */
    private void bitsTick(ClientLevel level) {
        for (java.util.Iterator<double[]> it = this.shards.iterator(); it.hasNext(); ) {
            double[] s = it.next();
            s[3] = s[0];
            s[4] = s[1];
            s[5] = s[2];
            s[7] -= 0.045;
            s[6] *= 0.985;
            s[8] *= 0.985;
            s[0] += s[6];
            s[1] += s[7];
            s[2] += s[8];
            s[9]++;
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(s[0]), Mth.floor(s[2]));
            if (s[9] > s[10] || s[7] < 0.0 && s[1] < gy) {
                it.remove();
            }
        }
        for (java.util.Iterator<double[]> it = this.motes.iterator(); it.hasNext(); ) {
            double[] m = it.next();
            m[3] = m[6];
            m[4] = m[7];
            m[5] = m[8];
            m[9]++;
            m[10] *= 1.09;
            m[1] = Math.max(0.0, m[1] - m[10]);
            m[2] *= 0.86;
            m[0] += 0.45 / Math.max(0.4, m[1]);
            if (m[1] <= 0.05 || m[9] > 60) {
                it.remove();
            }
        }
        this.arcs.removeIf(a -> ++a[a.length - 2] > a[a.length - 1]);
    }

    /** Whether it is being pushed away in the world this game is in (2026-12-16, L1; the newest JuMBO's doing only). */
    private boolean pushing() {
        return this == current() && JumboState.pushed() && JumboState.skyPhase() == JumboState.PASSING;
    }

    /** The Shooting Star's camera kick, wherever the camera is. */
    void kick(Vec3 camera, float amount) {
        this.host.shake(camera, amount, 1.0E9);
    }

    private Vec3 remoteAt(ClientLevel level, float partial) {
        return this.remoteAt(level, partial, this.casterId, this.origin.add(0.0, 1.2, 0.0));
    }

    /**
     * The remote, where its holder has it (in first person, a little ahead of the eye, low and to the right); {@code gone}
     * when they are not in this game's sight.
     */
    Vec3 remoteAt(ClientLevel level, float partial, int holder, Vec3 gone) {
        net.minecraft.world.entity.Entity caster = level.getEntity(holder);
        if (caster == null) {
            return gone;
        }
        Vec3 eye = caster.getEyePosition(partial);
        Vec3 look = caster.getViewVector(partial);
        double yaw = Math.toRadians(caster.getViewYRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0.0, -Math.sin(yaw));
        Minecraft mc = Minecraft.getInstance();
        boolean firstPerson = caster == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        return firstPerson ? eye.add(look.scale(0.9)).add(right.scale(0.32)).add(0.0, -0.32, 0.0)
            : eye.add(look.scale(0.45)).add(right.scale(0.36)).add(0.0, -0.55, 0.0);
    }

    /**
     * The remote freezing JuMBO, seen by everyone (2026-12-08 round 5, Adam: "make the 3rd person beam much cooler like a
     * chargeup and wind up and cool vfx non vanilla particles just like a beam that looks real and cool idk but dont
     * overdo it"; it was a stream of the game's end-rod sparks). Over the overload the remote gathers light: motes drawn in
     * from round it, a few arcs crackling off it, a glow growing at its tip; a beat of wind-up; then at the lock a beam,
     * a white core in a soft blue sheath with a shimmer running up it, lighting the land round the caster; it fades over
     * three seconds. Here the sounds and the motes and arcs; drawn in {@link #beam}.
     */
    private void beamTick(ClientLevel level, int t) {
        if (t < JumboPlan.OVERLOAD || t > JumboPlan.LOCK + 70) {
            return;
        }
        Vec3 at = this.remoteAt(level, 1.0F);
        float load = Mth.clamp((t - JumboPlan.OVERLOAD) / (float) (JumboPlan.LOCK - JumboPlan.OVERLOAD), 0.0F, 1.0F);
        boolean charging = t < JumboPlan.LOCK;
        if (charging) {
            // motes of light drawn in, more and faster as the load builds
            int n = this.count(1 + Math.round(5.0F * load * load));
            for (int i = 0; i < n; i++) {
                double angle = this.random.nextDouble() * Math.PI * 2.0;
                double radius = 2.0 + 3.0 * this.random.nextDouble();
                double height = (this.random.nextDouble() - 0.4) * 3.0;
                this.motes.add(new double[]{angle, radius, height, at.x, at.y, at.z, at.x, at.y, at.z, 0, 0.05 + 0.06 * load});
            }
            // arcs crackling off it from a little after the overload
            if (t > JumboPlan.OVERLOAD + 30 && this.random.nextFloat() < 0.04F + 0.22F * load) {
                this.arc(at, 1.2 + 2.8 * this.random.nextDouble());
            }
        }
        // the motes' places this tick, round the remote
        for (double[] m : this.motes) {
            m[6] = at.x + Math.cos(m[0]) * m[1];
            m[7] = at.y + m[2] * Math.min(1.0, m[1] / 2.0);
            m[8] = at.z + Math.sin(m[0]) * m[1];
            if (m[9] == 0) {
                m[3] = m[6];
                m[4] = m[7];
                m[5] = m[8];
            }
        }
        // sounds (2026-12-18, Fable, sounds): the remote's hum rising at its limit (3 s), the wind-up (2 s, ending on the
        // lock); the beam's flash is in the lock's own sound (tick)
        if (this.crossed(JumboPlan.OVERLOAD + 40, t)) {
            this.play(HalleyContent.JUMBO_OVERLOAD.get(), at, 0.5F + 0.4F * load, 1.0F);
        }
        if (this.crossed(JumboPlan.LOCK - 40, t)) {
            this.play(HalleyContent.JUMBO_WINDUP.get(), at, 0.9F, 1.0F);
        }
        if (this.crossed(JumboPlan.LOCK, t)) {
            // dust blown out round the caster's feet as it fires
            for (int i = 0; i < this.count(24); i++) {
                double a = Math.PI * 2.0 * i / 24.0;
                WindParticles.Dust puff = WindParticles.dust(level, at.x + Math.cos(a), this.origin.y + 0.4, at.z + Math.sin(a),
                    2.5F + this.random.nextFloat() * 2.0F, 0xD8DCE0, 0.4F, 30 + this.random.nextInt(15));
                if (puff != null) {
                    puff.carried(Math.cos(a) * 0.55, 0.04, Math.sin(a) * 0.55, 0.0);
                }
            }
        }
        // a few arcs as it fires, then it settles
        if (!charging && t < JumboPlan.LOCK + 16 && this.random.nextFloat() < 0.35F) {
            this.arc(at, 2.0 + 3.0 * this.random.nextDouble());
        }
    }

    /** One arc off the remote: a jagged line out to a point this far away, gone in two or three ticks. */
    private void arc(Vec3 from, double length) {
        Vec3 dir = new Vec3(this.random.nextGaussian(), this.random.nextGaussian() * 0.6 - 0.2, this.random.nextGaussian()).normalize();
        int points = 6;
        double[] a = new double[points * 3 + 2];
        for (int i = 0; i < points; i++) {
            double k = (double) i / (points - 1);
            double jag = i == 0 ? 0.0 : 0.18 * length * (1.0 - k * 0.5);
            Vec3 p = from.add(dir.scale(length * k)).add(this.random.nextGaussian() * jag, this.random.nextGaussian() * jag, this.random.nextGaussian() * jag);
            a[i * 3] = p.x;
            a[i * 3 + 1] = p.y;
            a[i * 3 + 2] = p.z;
        }
        a[points * 3] = 0;
        a[points * 3 + 1] = 2 + this.random.nextInt(2);
        this.arcs.add(a);
    }

    /** The beam, its charge-up and the light on the land (see {@link #beamTick}). */
    private void beam(dev.ss05.halley.client.render.GlowBatch world, float t, float partial, ClientLevel level) {
        if (t < JumboPlan.OVERLOAD || t > JumboPlan.LOCK + 70) {
            return;
        }
        Vec3 at = this.remoteAt(level, partial);
        float load = Mth.clamp((t - JumboPlan.OVERLOAD) / (JumboPlan.LOCK - JumboPlan.OVERLOAD), 0.0F, 1.0F);
        float since = t - JumboPlan.LOCK;
        // the beam's strength: up in three ticks, held, then fading over two and a half seconds
        float beam = since < 0.0F ? 0.0F : since < 3.0F ? since / 3.0F : since < 14.0F ? 1.0F : Math.max(0.0F, 1.0F - (since - 14.0F) / 52.0F);
        beam = beam * beam * (3.0F - 2.0F * beam);
        // the glow at its tip: growing with the load, pulsing faster, brightest in the wind-up's last beat
        if (since < 0.0F) {
            float windUp = Mth.clamp((t - (JumboPlan.LOCK - 20)) / 20.0F, 0.0F, 1.0F);
            float pulse = 0.75F + 0.25F * Mth.sin(t * (0.35F + 1.4F * load));
            world.billboard(at, 0.18 + 0.55 * load * load + 0.35 * windUp, dev.ss05.halley.client.render.Shapes.GLOW, 0, 0xCFE4FF,
                (0.3F + 0.55F * load) * pulse, 0.0);
            if (windUp > 0.0F) {
                // a ring drawn in tight round it
                world.billboard(at, 3.2 * (1.0 - windUp) + 0.25, dev.ss05.halley.client.render.Shapes.SHOCK, 0, 0xE6F2FF, 0.5F * windUp, t * 0.05);
                // the pilot line flickering on toward the giant
                if (windUp > 0.5F && this.random.nextFloat() < 0.6F) {
                    this.beamLine(world, at, t, 0.25F * (windUp - 0.5F), 0.6);
                }
            }
            world.flat(new Vec3(at.x, this.groundUnder(level, at) + 0.06, at.z), new Vec3(1.0, 0.0, 0.0), 2.5 + 4.0 * load, 2.5 + 4.0 * load,
                dev.ss05.halley.client.render.Shapes.GLOW, dev.ss05.halley.client.render.Shapes.HAZE, 0xAFCBFF, 0.12F + 0.25F * load);
        } else if (beam > 0.0F) {
            this.beamLine(world, at, t, beam, 1.0);
            world.billboard(at, 0.8 + 1.0 * beam, dev.ss05.halley.client.render.Shapes.GLOW, 0, 0xF4F8FF, 0.9F * beam, 0.0);
            world.rect(at, 2.6 * beam, 0.05, dev.ss05.halley.client.render.Shapes.FLARE, 0, 0xDCEBFF, 0.45F * beam);
            // the light it throws on the land round the caster
            world.flat(new Vec3(at.x, this.groundUnder(level, at) + 0.06, at.z), new Vec3(1.0, 0.0, 0.0), 13.0 * beam, 13.0 * beam,
                dev.ss05.halley.client.render.Shapes.GLOW, dev.ss05.halley.client.render.Shapes.HAZE, 0xBFD6FF, 0.55F * beam);
            // the first instant: a ring bursting off the remote, and one across the ground
            if (since < 10.0F) {
                float k = since / 10.0F;
                world.billboard(at, 0.6 + 6.0 * k, dev.ss05.halley.client.render.Shapes.SHOCK, 1, 0xF0F6FF, 0.7F * (1.0F - k), 0.0);
                world.flat(new Vec3(at.x, this.groundUnder(level, at) + 0.1, at.z), new Vec3(1.0, 0.0, 0.0), 1.0 + 16.0 * k, 1.0 + 16.0 * k,
                    dev.ss05.halley.client.render.Shapes.RING, 0, 0xDDEAFF, 0.6F * (1.0F - k));
            }
            // where it meets the giant
            Vec3 up = JumboPlan.direction(JumboPlan.LOCK);
            world.billboard(at.add(up.scale(900.0)), 40.0 * beam, dev.ss05.halley.client.render.Shapes.GLOW, 0, 0xE6F0FF, 0.6F * beam, 0.0);
        }
        // the motes spiralling in, each a spark with a short trail
        for (double[] m : this.motes) {
            Vec3 now = new Vec3(Mth.lerp(partial, m[3], m[6]), Mth.lerp(partial, m[4], m[7]), Mth.lerp(partial, m[5], m[8]));
            Vec3 last = new Vec3(m[3], m[4], m[5]);
            float fade = (float) Math.min(1.0, m[9] / 4.0);
            world.billboard(now, 0.06, dev.ss05.halley.client.render.Shapes.GLOW, 0, 0xBFE6FF, 0.8F * fade, 0.0);
            if (now.distanceToSqr(last) > 1.0E-4) {
                world.ribbon(now, last.add(last.subtract(now).scale(1.5)), Vec3.ZERO, 0.035, 0.005, 1, dev.ss05.halley.client.render.Shapes.STREAK,
                    dev.ss05.halley.client.render.Shapes.ION, 0xA8DCFF, 0.7F * fade);
            }
        }
        // the arcs, flickering
        for (double[] a : this.arcs) {
            int points = (a.length - 2) / 3;
            float s = 0.6F + 0.4F * this.random.nextFloat();
            for (int i = 0; i + 1 < points; i++) {
                Vec3 p0 = new Vec3(a[i * 3], a[i * 3 + 1], a[i * 3 + 2]);
                Vec3 p1 = new Vec3(a[i * 3 + 3], a[i * 3 + 4], a[i * 3 + 5]);
                world.ribbon(p0.add(p0.subtract(p1).scale(0.15)), p1.add(p1.subtract(p0).scale(0.15)), Vec3.ZERO, 0.045, 0.03, 1,
                    dev.ss05.halley.client.render.Shapes.DASH, 0, 0xE2F0FF, s);
            }
            world.billboard(new Vec3(a[(points - 1) * 3], a[(points - 1) * 3 + 1], a[(points - 1) * 3 + 2]), 0.12,
                dev.ss05.halley.client.render.Shapes.GLOW, 0, 0xD6EAFF, 0.6F * s, 0.0);
        }
    }

    /**
     * The beam itself, from the remote up to the giant: a thin white core and a soft blue sheath on either side (made of
     * plain light quads, so it is even all the way up), the sheath's width shimmering and two pulses of light running up it.
     */
    private void beamLine(dev.ss05.halley.client.render.GlowBatch world, Vec3 at, float t, float strength, double width) {
        this.beamLine(world, at, t, strength, width, JumboPlan.direction(JumboPlan.LOCK), 0xD6E8FF, 0x7FA8FF, 0.0);
    }

    /**
     * The same toward {@code up}, its sheath in these two colours, near the core and at its edge (2026-12-16: the push's is
     * gold). Nearer to the eye than {@code slim} blocks it is drawn thinner, or a beam out of one's own hand is a wedge over
     * half the screen (0: never).
     */
    void beamLine(dev.ss05.halley.client.render.GlowBatch world, Vec3 at, float t, float strength, double width, Vec3 up, int near, int edge,
                  double slim) {
        Vec3 camera = world.camera();
        double[] along = {0.0, 0.6, 1.5, 3.0, 5.0, 8.0, 12.0, 18.0, 26.0, 36.0, 50.0, 70.0, 100.0, 140.0, 200.0, 300.0, 450.0, 650.0, 900.0};
        Vec3 lastP = null;
        Vec3 lastSide = null;
        float lastCore = 0.0F;
        float lastSheath = 0.0F;
        double lastW = 0.0;
        double lastThin = 1.0;
        for (double s : along) {
            Vec3 p = at.add(up.scale(s));
            Vec3 side = up.cross(camera.subtract(p));
            double sl = side.length();
            side = sl < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : side.scale(1.0 / sl);
            // the sheath's width ripples, and two pulses of light run up it
            double run = (t - JumboPlan.LOCK) * 22.0;
            float pulse = (float) (Math.exp(-Math.pow((s - run % 260.0) / 9.0, 2.0)) + Math.exp(-Math.pow((s - (run + 130.0) % 260.0) / 9.0, 2.0)));
            // (the test run's beam read thin from twenty blocks away: a wider sheath)
            double w = width * (0.75 + 0.12 * Math.sin(s * 0.35 - t * 1.7) + 0.07 * Math.sin(s * 0.9 + t * 2.3)) * (1.0 + 0.004 * s);
            double thin = slim <= 0.0 ? 1.0 : Math.min(1.0, p.distanceTo(camera) / slim);
            w *= thin;
            float core = strength * (0.95F + 0.45F * pulse);
            float sheath = strength * (0.32F + 0.06F * Mth.sin((float) (s * 0.21 - t * 1.1)) + 0.3F * pulse);
            if (lastP != null) {
                double c0 = 0.1 * width * thin;
                double c1 = 0.1 * width * lastThin;
                // the core
                world.corner(lastP.subtract(lastSide.scale(c1)), 0xFFFFFF, lastCore);
                world.corner(p.subtract(side.scale(c0)), 0xFFFFFF, core);
                world.corner(p.add(side.scale(c0)), 0xFFFFFF, core);
                world.corner(lastP.add(lastSide.scale(c1)), 0xFFFFFF, lastCore);
                // the sheath, fading out to its edges on both sides
                for (int k = -1; k <= 1; k += 2) {
                    world.corner(lastP.add(lastSide.scale(k * c1)), near, lastSheath);
                    world.corner(p.add(side.scale(k * c0)), near, sheath);
                    world.corner(p.add(side.scale(k * w)), edge, 0.0F);
                    world.corner(lastP.add(lastSide.scale(k * lastW)), edge, 0.0F);
                }
            }
            lastP = p;
            lastSide = side;
            lastCore = core;
            lastSheath = sheath;
            lastW = w;
            lastThin = thin;
        }
    }

    /** The ground's height under a point near the camera (where the caster stands). */
    double groundUnder(ClientLevel level, Vec3 at) {
        int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
        return Math.min(at.y - 0.4, gy);
    }

    /**
     * The fissures' own light (2026-12-08 round 5, Adam: "the fissures arent cool enough make them less vanilla"): as one
     * tears open, its two edges glow hot along the freshly torn stretch behind each running tip, cooling from white-orange
     * to a dull red over a few seconds; a bright point at each tip with a thin crack of light running just ahead of it;
     * the hot shards it throws up, each a spark with a trail.
     */
    private void fissureLight(dev.ss05.halley.client.render.GlowBatch world, float t, float partial, ClientLevel level) {
        Vec3 camera = world.camera();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (dev.ss05.halley.JumboWeather.Fissure f : this.fissures) {
            if (t < f.opens() || t > f.opens() + dev.ss05.halley.JumboWeather.FISSURE_OPENS + 60) {
                continue;
            }
            Vec3 mid = f.at(0.5);
            double len = f.length();
            if (Math.hypot(mid.x - camera.x, mid.z - camera.z) > 260.0 + len * 0.5) {
                continue;
            }
            double open = f.open(t);
            double nx = -(f.z1() - f.z0()) / len;
            double nz = (f.x1() - f.x0()) / len;
            // how much of the half-length cools in the glow's time (50 ticks)
            double cool = 50.0 / dev.ss05.halley.JumboWeather.FISSURE_OPENS;
            double step = 2.5 / (len * 0.5);
            for (int side = -1; side <= 1; side += 2) {
                // the tip, and the crack of light just ahead of it
                if (open < 1.0) {
                    Vec3 tip = f.at(0.5 + side * open * 0.5);
                    double ty = this.surface(level, p, tip.x, tip.z);
                    if (!Double.isNaN(ty)) {
                        Vec3 tipAt = new Vec3(tip.x, ty + 0.4, tip.z);
                        float flick = 0.8F + 0.2F * this.random.nextFloat();
                        world.billboard(tipAt, 1.4, dev.ss05.halley.client.render.Shapes.GLOW, 0, 0xFFC27A, 0.85F * flick, 0.0);
                        world.billboard(tipAt, 4.0, dev.ss05.halley.client.render.Shapes.GLOW, dev.ss05.halley.client.render.Shapes.HAZE, 0xFF7A2A, 0.35F, 0.0);
                        Vec3 ahead = f.at(Mth.clamp(0.5 + side * (open * 0.5 + 6.0 / len), 0.0, 1.0));
                        double ay = this.surface(level, p, ahead.x, ahead.z);
                        if (!Double.isNaN(ay)) {
                            world.ribbon(tipAt.add(0.0, -0.25, 0.0), new Vec3(ahead.x, ay + 0.12, ahead.z), Vec3.ZERO, 0.12, 0.03, 1,
                                dev.ss05.halley.client.render.Shapes.STREAK, dev.ss05.halley.client.render.Shapes.ION, 0xFFD9A0, 0.7F * flick);
                        }
                    }
                }
                // its two edges along the stretch torn in the last few seconds, hottest nearest the tip
                for (int lip = -1; lip <= 1; lip += 2) {
                    Vec3 last = null;
                    float lastGlow = 0.0F;
                    for (double u = open; u >= Math.max(0.0, open - cool) - 1.0E-6; u -= step) {
                        float glow = (float) Mth.clamp(1.0 - (open - u) / cool, 0.0, 1.0);
                        if (t > f.opens() + dev.ss05.halley.JumboWeather.FISSURE_OPENS) {
                            glow *= Math.max(0.0F, 1.0F - (t - f.opens() - dev.ss05.halley.JumboWeather.FISSURE_OPENS) / 60.0F);
                        }
                        double k = 0.5 + side * u * 0.5;
                        Vec3 c = f.at(k);
                        double hw = f.halfWidth(k) + 0.7;
                        double x = c.x + nx * hw * lip;
                        double z = c.z + nz * hw * lip;
                        double y = this.surface(level, p, x, z);
                        if (Double.isNaN(y)) {
                            last = null;
                            continue;
                        }
                        Vec3 here = new Vec3(x, y + 0.1, z);
                        if (last != null && glow + lastGlow > 0.02F) {
                            int hot = glow > 0.6F ? 0xFFB060 : 0xE0501C;
                            Vec3 inHere = here.add(-nx * lip * 0.9, -0.05, -nz * lip * 0.9);
                            Vec3 inLast = last.add(-nx * lip * 0.9, -0.05, -nz * lip * 0.9);
                            world.corner(last, hot, 0.0F);
                            world.corner(here, hot, 0.0F);
                            world.corner(inHere, hot, 0.75F * glow);
                            world.corner(inLast, hot, 0.75F * lastGlow);
                        }
                        last = here;
                        lastGlow = glow;
                    }
                }
            }
        }
        // the hot shards
        for (double[] s : this.shards) {
            Vec3 now = new Vec3(Mth.lerp(partial, s[3], s[0]), Mth.lerp(partial, s[4], s[1]), Mth.lerp(partial, s[5], s[2]));
            float heat = (float) Math.max(0.0, 1.0 - s[9] / s[10]);
            int rgb = heat > 0.6F ? 0xFFC882 : heat > 0.3F ? 0xFF7A2A : 0xB83A12;
            world.billboard(now, s[11], dev.ss05.halley.client.render.Shapes.GLOW, 0, rgb, 0.4F + 0.6F * heat, 0.0);
            Vec3 back = now.subtract(s[6] * 2.5, s[7] * 2.5, s[8] * 2.5);
            world.ribbon(now, back, Vec3.ZERO, s[11] * 0.5, 0.01, 1, dev.ss05.halley.client.render.Shapes.STREAK,
                dev.ss05.halley.client.render.Shapes.ION, rgb, 0.5F * heat);
        }
    }

    /** The land's top here (on the client), or NaN where it isn't loaded or is water. */
    private double surface(ClientLevel level, BlockPos.MutableBlockPos p, double x, double z) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        if (!level.getChunkSource().hasChunk(bx >> 4, bz >> 4)) {
            return Double.NaN;
        }
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
        if (!level.getFluidState(p.set(bx, y - 1, bz)).isEmpty() && level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) {
            return Double.NaN;
        }
        return y;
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
        // 2026-12-18 (Fable, round 5): with no JuMBO running nothing steps the push any more, so it is held where it got
        // to (never set back to 0 mid-game: every cloud would jump back by the whole way the wind carried it)
        if (ACTIVE.isEmpty()) {
            cloudPrev = cloudShift;
            cloudSpeed = 0.0;
            return cloudShift;
        }
        return Mth.lerp(partial, cloudPrev, cloudShift);
    }

    private static double cloudShift;
    private static double cloudPrev;
    private static double cloudSpeed;

    /** 2026-12-18 (Fable, round 5): the clouds' top speed in the wind, blocks a tick (was up to about 8 in the gusts). */
    private static final double CLOUD_CAP = 4.0;
    /** How much of the gap to the wanted speed is closed a tick (was 0.05): about 1.6 s to pick up or lose speed. */
    private static final double CLOUD_EASE = 0.03;
    /** The shockwave's shove as it passes the camera: this much on the wanted speed at its peak, over CLOUD_BUMP_TICKS. */
    private static final double CLOUD_BUMP = 6.0;
    private static final int CLOUD_BUMP_TICKS = 40;

    /**
     * How fast the wind carries the clouds east now, blocks a tick (2026-12-18, round 5: BaldClouds works out from it how far
     * a cloud block drifts in one tick).
     */
    static double cloudSpeedNow() {
        return ACTIVE.isEmpty() ? 0.0 : cloudSpeed;
    }

    /** Sets the clouds' wind push back to nothing (the world was left: a new world's clouds start where the game puts them). */
    private static void resetClouds() {
        cloudShift = 0.0;
        cloudPrev = 0.0;
        cloudSpeed = 0.0;
    }

    /** The plan tick the wind front passed this camera (for the clouds' shove), or MIN_VALUE before. */
    private int frontPassedAt = Integer.MIN_VALUE;

    private void cloudsTick(Vec3 camera, int t) {
        if (this != current()) {
            return;
        }
        // 2026-12-04 (Adam: "clouds arent noticeably different, make them race faster"): up to about 8 blocks a tick in
        // the gusts (was 3), picking up speed in two or three seconds (was eight), and shoved hard as the shockwave passes.
        // 2026-12-18 (Fable, round 5; Adam: "theyre also jittery and stuttery in general during the wind"): the whole deck
        // moved by one number taken from the gust AT THE CAMERA (0.54 to 1.4 times, a band every ~75 ticks, and film cuts
        // jumping it), so the whole sky surged and braked every few seconds, and the shockwave added 9 b/t at once (a
        // lurch). Now one storm-wide speed from the wind's strength at the cast (no gusts: they still roll through the
        // dust, scud and particles, which move each on their own), eased slower, capped at 4 b/t, and the shockwave's
        // shove a smooth bump on the wanted speed (not the speed itself)
        // (2026-12-19, the lead, review A6: the cap is on the wind's own share now, the shockwave's shove rides on top of it; capped
        // together, at full wind the shove added nothing, and Adam asked for that shove on 2026-12-04. Still a smooth rise and fall)
        double target = Mth.clamp(2.0 * dev.ss05.halley.JumboWeather.TOP_SPEED * this.wind(t, this.origin.x), 0.0, CLOUD_CAP);
        int sinceFront = t - this.frontPassedAt;
        if (this.frontPassedAt != Integer.MIN_VALUE && sinceFront >= 0 && sinceFront < CLOUD_BUMP_TICKS) {
            double s = Math.sin(Math.PI * sinceFront / CLOUD_BUMP_TICKS);
            target += CLOUD_BUMP * s * s;
        }
        cloudSpeed += (target - cloudSpeed) * CLOUD_EASE;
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
        // (a quake already under way when this game came is left out whole: its shake in screen() is too)
        if (k <= 0.0 || !this.seen(since >= 0 && since < 80 ? JumboPlan.IMPACT + 4 : JumboPlan.JOLTS[1])) {
            return;
        }
        if (since == 0 || since2 == 0) {
            this.play(HalleyContent.JUMBO_QUAKE.get(), camera.add(0.0, -6.0, 0.0), 1.4F, 1.0F);
        }
        if (t % 9 == 0) {
            this.play(HalleyContent.JUMBO_RUMBLE.get(), camera.add(this.random.nextGaussian() * 8.0, -4.0, this.random.nextGaussian() * 8.0),
                (float) (0.6 + 0.6 * k), 0.9F + this.random.nextFloat() * 0.2F);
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
        if (!this.inhaled && ahead <= INHALE_TICKS * JumboPlan.FRONT_SPEED) {
            this.inhaled = true;
            this.play(HalleyContent.JUMBO_INHALE.get(), camera, 1.0F, 1.0F);
        }
        if (!this.frontPassed && ahead <= 0.0) {
            this.frontPassed = true;
            this.play(HalleyContent.JUMBO_HIT.get(), camera, 1.2F, 1.0F);
            this.host.shake(camera, 1.6F, 1.0E9);
            // the shockwave shoves the clouds over the camera east (2026-12-18, round 5: a smooth bump over 40 ticks on the
            // speed they ease toward, cloudsTick; was +9 b/t all at once)
            this.frontPassedAt = t;
        }
        // 2026-12-04 (Adam: "make the shockwave take a little longer to arrive and make it more epic"): its roar heard
        // coming, louder and deeper as it nears. 2026-12-18 (Fable, sounds): one sound, the film's, rising over its last
        // 81 ticks into the hush (the inhale above) and the hit
        if (!this.wallHeard && ahead > INHALE_TICKS * JumboPlan.FRONT_SPEED && ahead <= WALL_HEARD_TICKS * JumboPlan.FRONT_SPEED) {
            this.wallHeard = true;
            this.play(HalleyContent.JUMBO_WALL.get(), camera.add(-60.0, 4.0, 0.0), 1.6F, 1.0F);
        }
        if (ahead > 0.0 && ahead < 760.0 && t % 16 == 0) {
            float near = (float) (1.0 - ahead / 760.0);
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

    /** 2026-12-18 (Fable, round 5): the dice for echoFoot (static: it may be called with no JuMBO of this client's). */
    private static final RandomSource ECHO_RANDOM = RandomSource.create();

    /**
     * One tick of the dust and thrown ground at the foot of the wave coming back round after REPEL (2026-12-18, Fable,
     * round 5; Adam: "a much very much more scaled down version of the one where jumbo arrives ... but blocks and stuff is
     * still thrown"): a scaled copy of frontTick's two loops (its wall of dust and its foot), at {@code x}, over z +/-60
     * round the camera. {@code strength} 0 to 1 scales how much (1: about 20 puffs and 12 ground blocks a tick at the
     * full particle setting). Called by JumboPush while the echo is near the camera; it draws only particles.
     */
    public static void echoFoot(ClientLevel level, Vec3 camera, double x, float strength) {
        if (level == null || strength <= 0.0F) {
            return;
        }
        JumboFx fx = current();
        float particles = fx != null ? fx.particles : 1.0F;
        RandomSource random = ECHO_RANDOM;
        int bx = Mth.floor(x);
        // its dust: thick at the foot, thinning upward, up to 14 high, racing east with it
        // (2026-12-19, after the first run: 20 small puffs a tick did not read as a wall of dust from any distance: 60, bigger, higher, over a
        // longer stretch)
        int puffs = echoCount(60.0F * strength, particles);
        for (int i = 0; i < puffs; i++) {
            double z = camera.z - 110.0 + random.nextDouble() * 220.0;
            if (!level.getChunkSource().hasChunk(bx >> 4, Mth.floor(z) >> 4)) {
                continue;
            }
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, bx, Mth.floor(z));
            double up = random.nextDouble();
            WindParticles.Dust puff = WindParticles.dust(level, x - random.nextDouble() * 4.0, gy + up * up * 26.0, z,
                5.0F + random.nextFloat() * 6.0F, echoShade(random, 0xB8A184), 0.42F, 36 + random.nextInt(24));
            if (puff != null) {
                puff.fixedEast(JumboPlan.FRONT_SPEED * (0.75 + random.nextDouble() * 0.25), 0.03 + random.nextDouble() * 0.1);
            }
        }
        // its foot: the ground's own blocks thrown up (lower and slower than the arrival's)
        int bits = echoCount(22.0F * strength, particles);
        for (int i = 0; i < bits; i++) {
            double z = camera.z - 60.0 + random.nextDouble() * 120.0;
            int bz = Mth.floor(z);
            if (!level.getChunkSource().hasChunk(bx >> 4, bz >> 4)) {
                continue;
            }
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, bx, bz);
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(new BlockPos(bx, gy - 1, bz));
            if (state.isAir() || !state.getFluidState().isEmpty()) {
                continue;
            }
            WindParticles.debris(level, x, gy + 0.2, z, state, 0.12F + random.nextFloat() * 0.2F,
                1.2 + random.nextDouble() * 1.4, 0.35 + random.nextDouble() * 0.45, (random.nextDouble() - 0.5) * 0.2, -1);
        }
    }

    /** As count(), for echoFoot: n at the full particle setting, at least one while n is above zero. */
    private static int echoCount(float n, float particles) {
        return n <= 0.0F ? 0 : Math.max(1, Math.round(n * particles));
    }

    /** As shade(), for echoFoot. */
    private static int echoShade(RandomSource random, int rgb) {
        float k = 0.88F + random.nextFloat() * 0.2F;
        int r = Math.min(255, Math.round((rgb >> 16 & 0xFF) * k));
        int g = Math.min(255, Math.round((rgb >> 8 & 0xFF) * k));
        int b = Math.min(255, Math.round((rgb & 0xFF) * k));
        return r << 16 | g << 8 | b;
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

    public static void fogColor(net.minecraftforge.client.event.ViewportEvent.ComputeFogColor event) {
        // held: the air lit red by JuMBO's night side (2026-12-03, the rework)
        float red = landRed((float) event.getPartialTick()) * 0.4F;
        if (red > 0.0F && event.getCamera().getFluidInCamera() == net.minecraft.world.level.material.FogType.NONE) {
            event.setRed(Mth.lerp(red, event.getRed(), 0.62F));
            event.setGreen(Mth.lerp(red, event.getGreen(), 0.13F));
            event.setBlue(Mth.lerp(red, event.getBlue(), 0.09F));
        }
        float windUp = windUpDim();
        if (windUp > 0.0F) {
            event.setRed(event.getRed() * (1.0F - windUp));
            event.setGreen(event.getGreen() * (1.0F - windUp));
            event.setBlue(event.getBlue() * (1.0F - windUp));
        }
        double h = haze();
        if (h <= 0.0 || event.getCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) {
            return;
        }
        event.setRed((float) Mth.lerp(h, event.getRed(), DUST.x));
        event.setGreen((float) Mth.lerp(h, event.getGreen(), DUST.y));
        event.setBlue((float) Mth.lerp(h, event.getBlue(), DUST.z));
    }

    /** How far the push's wind-up darkens the sky, the land and the clouds now, 0 to 1 (2026-12-16, L1; ClientLevelMixin). */
    public static float windUpDim() {
        return JumboState.pushed() ? JumboPush.dim(JumboState.sincePass()) : 0.0F;
    }

    public static void fogDistance(net.minecraftforge.client.event.ViewportEvent.RenderFog event) {
        double h = haze();
        if (h <= 0.0 || event.getCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) {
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
        if (this.arriving) {
            return;
        }
        float t = this.host.clock(partial);
        if (this.pushing()) {
            this.push.screen(screen);
        }
        // 2.0.0 (Adam, 2026-11-29: "kinda too little screenshake", his pick "Hard hits + steady rumble"): about half as
        // strong again at every moment, plus the front's hit, the jolts', the lock's, and a steady rumble while the wind is
        // full (the camera kicks are in tick())
        float shake = 0.0F;
        // the lurch: the whole sky slides; a deep shake as it stops dead
        if (t >= JumboPlan.LURCH && t < JumboPlan.IMPACT + 40 && this.seen(JumboPlan.LURCH)) {
            shake = Math.max(shake, 0.7F * window(t, JumboPlan.LURCH, JumboPlan.LURCH + 20, JumboPlan.IMPACT, JumboPlan.IMPACT + 40));
        }
        if (t >= JumboPlan.IMPACT && t < JumboPlan.IMPACT + 40 && this.seen(JumboPlan.IMPACT)) {
            float since = (t - JumboPlan.IMPACT) / 40.0F;
            shake = Math.max(shake, 1.3F * (1.0F - since));
            screen.vignette(0x302018, 0.3F * (1.0F - since));
            // round 2, the sky ring (his pick "Full cinematic"): the sky darkens in a flash as the ring bursts out of it
            screen.flash(0x0A0C14, 0.55F * (1.0F - since) * (1.0F - since));
        }
        // the wind front reaching the camera
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float sinceFront = (float) (t - this.frontReaches(camera.x)) / 30.0F;
        // (the front's shake and its hit below: not where it had already passed when this game came)
        if (JumboState.skyPhase() == JumboState.NONE && sinceFront >= 0.0F && sinceFront < 1.0F && !this.frontMissed) {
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
        if (JumboState.skyPhase() == JumboState.NONE && hit >= 0.0F && hit < 1.2F && !this.frontMissed) {
            screen.stoppedWorld(window(hit, 0.0F, 0.03F, 0.7F, 1.1F), 8.0F);
            impactSequence(screen, hit, camera.add(-20.0, 2.0, 0.0), 1.0F, 0.05F, 3, 1, 3, 1, 3, 0, 1, 3);
            screen.flash(0xFFF6E8, 0.85F * Math.max(0.0F, 1.0F - hit / 0.7F));
            screen.aberration(0.5F * Math.max(0.0F, 1.0F - hit));
        }
        // 2026-12-16 (Fable, J2; Adam: "like earth splitting and cracking a little"): the ground splitting, only with the
        // config's jumbo_split_beat. A shorter run than the wall's, each frame a little longer, no stopped time; the
        // strokes run out of a point low in front of the camera, where the land tears. A first guess, like its flash
        float split = (t - dev.ss05.halley.JumboWeather.SPLIT) / 20.0F;
        if (JumboState.skyPhase() == JumboState.NONE && split >= 0.0F && split < 0.8F
            && dev.ss05.halley.JumboConfig.tuning().splitBeat() && this.seen(dev.ss05.halley.JumboWeather.SPLIT)) {
            Vec3 ahead = Vec3.directionFromRotation(0.0F, Minecraft.getInstance().gameRenderer.getMainCamera().getYRot());
            impactSequence(screen, split, camera.add(ahead.scale(20.0)).add(0.0, -5.0, 0.0), 1.0F, 0.08F, 3, 1, 3, 0, 3);
            screen.flash(0xFFF6E8, split < 0.4F ? 0.0F : 0.4F * (1.0F - (split - 0.4F) / 0.4F));
        }
        for (int jolt : JumboPlan.JOLTS) {
            float since = (t - jolt) / 20.0F;
            if (since >= 0.0F && since < 1.0F && this.seen(jolt)) {
                shake = Math.max(shake, 1.0F * (1.0F - since) * (1.0F - since));
            }
        }
        // the remote at its limit, for the caster
        if (this.mine && t >= JumboPlan.OVERLOAD && t < JumboPlan.LOCK) {
            shake = Math.max(shake, 0.08F + 0.3F * (t - JumboPlan.OVERLOAD) / (JumboPlan.LOCK - JumboPlan.OVERLOAD));
        }
        // the lock: a hard stop, a pale flash, the colour drained for a moment
        if (t >= JumboPlan.LOCK && t < JumboPlan.LOCK + 30 && this.seen(JumboPlan.LOCK)) {
            float since = (t - JumboPlan.LOCK) / 30.0F;
            shake = Math.max(shake, 1.0F * (1.0F - since) * (1.0F - since));
            screen.flash(PALE, (this.mine ? 0.85F : 0.5F) * (1.0F - since) * (1.0F - since));
            screen.desaturate(0.45F * (1.0F - since));
        }
        // the earthquake as the sky stops (and a shorter one with the second blast)
        if (JumboState.skyPhase() == JumboState.NONE) {
            float quake = t - (JumboPlan.IMPACT + 4);
            float quake2 = t - JumboPlan.JOLTS[1];
            if (quake >= 0.0F && quake < 80.0F && this.seen(JumboPlan.IMPACT + 4)) {
                shake = Math.max(shake, 0.9F * (1.0F - quake / 80.0F));
            }
            if (quake2 >= 0.0F && quake2 < 40.0F && this.seen(JumboPlan.JOLTS[1])) {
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
        if (this.arriving) {
            return;
        }
        float t = this.host.clock(partial);
        this.streaks(world, partial);
        if (JumboState.skyPhase() != JumboState.PASSING) {
            this.beam(world, t, partial, level);
            this.fissureLight(world, t, partial, level);
        } else if (this.pushing()) {
            this.push.render(world, partial, level);
        }
        // (the lava's glow billboards are no longer drawn: 2026-12-04, they showed through the ground as "random glowing
        // stuff" (his words); the fissures' real lava lights itself)
        if (JumboState.skyPhase() != JumboState.NONE || t < JumboPlan.IMPACT) {
            return;
        }
        Vec3 camera = world.camera();
        float since = t - JumboPlan.IMPACT;
        if (since < 50.0F && this.seen(JumboPlan.IMPACT)) {
            this.skyRing(world, camera, since / 50.0F);
        }
        double front = this.origin.x + JumboPlan.front(t);
        // seen from its start far in the west until it is well past the camera
        double past = front - camera.x;
        if (past < 480.0) {
            float fade = Math.min(1.0F, since / 8.0F) * (float) Mth.clamp(1.0 - (past - 180.0) / 240.0, 0.0, 1.0);
            this.wall(world, front, t, fade, level, camera, 240.0, 900.0, 1.0F);
        }
    }

    /** The ring of light bursting across the sky from under JuMBO, {@code k} 0 to 1 over two and a half seconds. */
    private void skyRing(dev.ss05.halley.client.render.GlowBatch world, Vec3 camera, float k) {
        this.skyRing(world, camera, k, JumboPlan.direction(JumboPlan.IMPACT), 0xF4F8FF, 0xC8DCFF);
    }

    /** The same round {@code d}, in these two colours: its bright edge and its soft inside (2026-12-16: the push's is gold). */
    void skyRing(dev.ss05.halley.client.render.GlowBatch world, Vec3 camera, float k, Vec3 d, int bright, int soft) {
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
            world.corner(in0, soft, 0.0F);
            world.corner(in1, soft, 0.0F);
            world.corner(mid1, bright, strength);
            world.corner(mid0, bright, strength);
            world.corner(mid0, bright, strength);
            world.corner(mid1, bright, strength);
            world.corner(out1, 0xFFFFFF, 0.0F);
            world.corner(out0, 0xFFFFFF, 0.0F);
        }
    }

    private static Vec3 onSky(Vec3 camera, Vec3 d, Vec3 u, Vec3 v, double angle, double around, double far) {
        Vec3 side = u.scale(Math.cos(around)).add(v.scale(Math.sin(around)));
        return camera.add(d.scale(Math.cos(angle)).add(side.scale(Math.sin(angle))).scale(far));
    }

    /**
     * The pressure wall at {@code x}: pale and bright at its foot, a shimmering crest, churned dust on the ground behind.
     * 2026-12-18 (Fable, round 5): its size and brightness are parameters, so the wave coming back round after REPEL
     * (JumboPush, Adam: "a much very much more scaled down version of the one where jumbo arrives") draws the same wall,
     * smaller. {@code height} above the ground (the arrival 240), {@code span} each way along z round the camera (900),
     * {@code strength} times its brightness (1).
     */
    void wall(dev.ss05.halley.client.render.GlowBatch world, double x, float t, float fade, ClientLevel level, Vec3 camera,
        double height, double span, float strength) {
        fade *= strength;
        if (fade <= 0.003F || height <= 0.0 || span <= 0.0) {
            return;
        }
        // 2026-12-04 (more epic): taller and wider (was 150 high, 1,440 wide); 2026-12-18 (round 5): as many segments for
        // its width as the arrival's (64 over 1,800), at least 16, so a small wall is no coarser and no dearer than needed
        int segments = Mth.clamp((int) Math.round(64.0 * span / 900.0), 16, 64);
        // the band of churned dust behind it scales with its height (70 behind the arrival's 240)
        double behind = Math.max(16.0, 70.0 * height / 240.0);
        double[] zs = new double[segments + 1];
        double[] ground = new double[segments + 1];
        double[] groundBehind = new double[segments + 1];
        // 2026-12-19 (Fable, round 5 fix R5-C1): how far its foot is sunk scales with its height (40 for the arrival's 240,
        // about 7 for the echo's 40): with a fixed 40 the echo's bright foot band ended below the ground and only a faint
        // haze showed. At 240 every number below is the same as before.
        double sink = Math.min(40.0, height / 6.0);
        // its foot well down into the ground (the land hides what is under it), so seen from high up it stands on the land
        // all the way to the horizon (2026-12-04, Adam: "if im high up the shockwave is visibly the same level i am rather
        // then also below me": where the land wasn't loaded its foot was set at the caster's height)
        for (int j = 0; j <= segments; j++) {
            zs[j] = camera.z - span + 2.0 * span * j / segments;
            ground[j] = this.groundAt(level, x, zs[j]) - sink;
            groundBehind[j] = this.groundAt(level, x - behind, zs[j]);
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
            c0 += sink;
            c1 += sink;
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
            Vec3 h0 = new Vec3(x - behind, groundBehind[j] + 0.3, z0);
            Vec3 h1 = new Vec3(x - behind, groundBehind[j + 1] + 0.3, z1);
            world.corner(h0, 0xC8A878, 0.0F);
            world.corner(h1, 0xC8A878, 0.0F);
            world.corner(b1.add(0.0, sink + 0.3, 0.0), 0xE0C090, 0.45F * fade);
            world.corner(b0.add(0.0, sink + 0.3, 0.0), 0xE0C090, 0.45F * fade);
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

    /**
     * One of JuMBO's world sounds. 2026-12-18 (Fable, sounds): left out while this client hears a film's soundtrack (the
     * cast's, or LET IT PASS's), which carries the land's sounds itself, as SA-04A's scored() does.
     */
    void play(SoundEvent event, Vec3 at, float volume, float pitch) {
        if (!this.scored()) {
            this.sound(event, at, volume, pitch);
        }
    }

    /**
     * One of LET IT PASS's world sounds. 2026-12-18 (Fable, sounds, review): as play(), but at the world's pace: LET IT PASS
     * runs on world ticks (JumboState.sincePass) and its cuts are timed by their length (jumbo_pass_windup ends on the
     * push), so the remote's speed slider must not pitch them up or down (its soundtrack is kept at speed 1 the same way).
     */
    void playPaced(SoundEvent event, Vec3 at, float volume, float pitch) {
        if (!this.scored()) {
            this.sound(event, at, volume, pitch, 1.0F);
        }
    }

    /** Whether the plan tick x was crossed since the last client tick (t is this one's). */
    private boolean crossed(int x, int t) {
        return this.fromT < x && x <= t;
    }

    /** Whether this client hears one of JuMBO's films' soundtracks now. */
    boolean scored() {
        return this.soundtrack != null && Minecraft.getInstance().getSoundManager().isActive(this.soundtrack) || this.push.scored();
    }

    /**
     * The strike's host with the world's own pace (speed 1): LET IT PASS runs on the world's ticks
     * (JumboState.sincePass), not at the remote's speed slider, so its soundtrack is kept in step at that pace.
     */
    MoonFx.Host worldPaced() {
        MoonFx.Host host = this.host;
        return new MoonFx.Host() {
            @Override
            public float filmWeight() {
                return host.filmWeight();
            }

            @Override
            public float filmTime(float partial) {
                return host.filmTime(partial);
            }

            @Override
            public void shake(Vec3 source, float amount, double range) {
                host.shake(source, amount, range);
            }

            @Nullable
            @Override
            public SoundEvent remoteSound(boolean press) {
                return host.remoteSound(press);
            }

            @Override
            public float clock(float partial) {
                return host.clock(partial);
            }

            @Override
            public float speed() {
                return 1.0F;
            }
        };
    }

    /** Whether this effect is still running (a soundtrack started for it stops once it is not). */
    boolean running() {
        return ACTIVE.contains(this);
    }

    private void sound(SoundEvent event, Vec3 at, float volume, float pitch) {
        this.sound(event, at, volume, pitch, Mth.clamp(this.host.speed(), 0.5F, 2.0F));
    }

    private void sound(SoundEvent event, Vec3 at, float volume, float pitch, float speed) {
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

    int count(int n) {
        return n <= 0 ? 0 : Math.max(1, Math.round(n * this.particles));
    }

    /** Impact frames, a step every {@code frameSeconds} (the plate's F switch: full, fainter or none; as Luna's). */
    static void impactSequence(MoonFx.Screen screen, float since, Vec3 focus, float strength, float frameSeconds, int... modes) {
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
