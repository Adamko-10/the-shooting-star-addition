package dev.ss05.halley.client.jumbo;

import dev.ss05.halley.JumboPass;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.StrikeMusic;
import dev.ss05.halley.client.film.FilmLand;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.render.GlowBatch;
import dev.ss05.halley.client.render.Shapes;
import dev.ss05.halley.content.HalleyContent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> The push that sends JuMBO off, as everyone near sees and hears it, film or not (2026-12-16, task L1;
 * the plan is {@link JumboPass}, the picture the 3D previz Adam said yes to): the clock ticking faster as its time comes
 * back, a long wind-up (light drawn into the remote, the ground lifting off round whoever holds it, the sky going dark),
 * one held breath in which all of that hangs still, then the beam, gold where the freeze's was blue, a ring over the ground
 * and one across the sky. The clouds are {@link BaldClouds}', JuMBO itself {@link JumboSky}'s. Ten seconds after the film
 * the wave that ran round the Earth rolls over once more ({@link JumboPass#WAVE_BACK}): since 2026-12-18 (round 5) a small
 * copy of the arrival's wall seen coming from the west past the spot, throwing up the ground at its foot (echoTick).
 *
 * <p>One to a {@link JumboFx}, which hands its tick, its light and its screen on to it while JuMBO passes. Its sounds are
 * JuMBO's own (2026-12-18, Fable, sounds: art/make_jumbo_film.sh): the film's soundtrack (jumbo_pass_film) for whoever
 * watches the film from its start, the same moments cut as world sounds for everyone else.
 */
public final class JumboPush {
    private static final int GOLD = 0xFFD48A;
    private static final int WARM = 0xFFE9C4;

    private final JumboFx fx;
    private final RandomSource random = RandomSource.create();
    /** The tick of the last call: what happens at a tick happens once, whatever the speed slider does to the calls. */
    private int last = -1;
    /** Where the day stood before it slides on (below 0: not seen, joined since). */
    private long dayStood = -1L;
    /** The land's level round them: they may stand in a crack, and the ring runs over the land. */
    private double land = Double.NEGATIVE_INFINITY;
    /** Motes drawn into the remote: angle, radius, height, the last place, this place, age, pull (as JumboFx's). */
    private final List<double[]> motes = new ArrayList<>();
    /** 2026-12-18 (Fable, sounds): the film's soundtrack (jumbo_pass_film), or null; whether it was looked for yet. */
    private SoundInstance soundtrack;
    private boolean soundtrackAsked;
    /**
     * 2026-12-18 (Fable, round 5): the wave coming back round, as this camera meets it: whether its roar was started, and
     * the tick (since L) its front passed this camera (NaN: not yet, or it never reaches here).
     */
    private boolean echoHeard;
    private double echoPassed = Double.NaN;

    JumboPush(JumboFx fx) {
        this.fx = fx;
    }

    /** Where the remote is (in the hand of whoever pushes; over the spot if they are gone). */
    private Vec3 tip(ClientLevel level, float partial) {
        return this.fx.remoteAt(level, partial, JumboState.pusher(), JumboState.pushAt().add(0.0, 1.9, 0.0));
    }

    /** Whether this client hears LET IT PASS's soundtrack now. */
    boolean scored() {
        return this.soundtrack != null && Minecraft.getInstance().getSoundManager().isActive(this.soundtrack);
    }

    private boolean at(int now, int tick) {
        return this.last < tick && now >= tick;
    }

    // ---- Tick by tick. --------------------------------------------------------------------------------------------------

    void tick(ClientLevel level, Vec3 camera) {
        int s = (int) JumboState.sincePass();
        // (or before it: the server's word on the time can set this game's clock back a tick, and nothing may happen twice)
        if (s <= this.last) {
            return;
        }
        if (this.last < 0) {
            // joined, or came back, while it is on its way: nothing that is over is played again
            this.last = s - 1;
        }
        Vec3 tip = this.tip(level, 1.0F);
        Vec3 feet = JumboState.pushAt();
        // 2026-12-18 (Fable, sounds): the film's soundtrack, as JumboFx's for the cast's film: only for whoever watches it
        // from its start (its clock is the world's, since L was pressed); while it plays the world sounds are left out
        if (!this.soundtrackAsked && JumboPassHud.watching) {
            this.soundtrackAsked = true;
            if (s < 10) {
                this.soundtrack = StrikeMusic.film("jumbo_pass_film", this.fx.worldPaced(), 0, JumboState::sincePass,
                    () -> !this.fx.running() || JumboState.skyPhase() != JumboState.PASSING || !JumboPassHud.watching);
            }
        }
        // its time comes back: a clock's ticks, closer and closer, ice cracking as the colour returns
        if (s < JumboPass.WINDUP && JumboPass.steps(s) > JumboPass.steps(this.last) && JumboPass.blur(s) < 0.6) {
            this.fx.playPaced(HalleyContent.JUMBO_TICK, camera, 0.22F, 1.0F);
        }
        if (this.at(s, JumboPass.THAW_FROM)) {
            this.fx.playPaced(HalleyContent.JUMBO_THAW, camera.add(JumboPass.direction(0.0).scale(40.0)), 0.8F, 1.0F);
        }
        this.land = FilmLand.level(feet);
        this.slideDay(level, s);
        this.windUp(level, s, tip, feet);
        if (this.at(s, JumboPass.PUSH)) {
            this.fire(level, camera, tip, feet);
        }
        double since = s - JumboPass.PUSH;
        if (since > 0.0 && since < 30.0) {
            this.groundRing(level, feet, ringRadius(since));
        }
        this.echoTick(level, camera, s);
        this.stepMotes(tip);
        this.last = s;
    }

    // ---- The wave coming back round (2026-12-18, Fable, round 5). ------------------------------------------------------

    /** Whether the camera stands where the wave's front runs past (its 560 blocks west to east, its length north to south). */
    private static boolean inEcho(Vec3 camera, Vec3 spot) {
        return Math.abs(camera.x - spot.x) <= (JumboPass.ECHO_TO - JumboPass.WAVE_BACK) * JumboPass.ECHO_SPEED
            && Math.abs(camera.z - spot.z) <= JumboPass.ECHO_SPAN;
    }

    /**
     * Adam: "make the shockwave that goes around actually be visible going around which is just a much very much more scaled
     * down version of the one where jumbo arrives ... blocks and stuff is still thrown". Its wall (render) comes from the west
     * past the spot where L was pressed (JumboPass.echoX); here its dust and thrown ground at its foot (JumboFx.echoFoot),
     * its roar timed so it rolls over (2.0 s into jumbo_wave_back) as the front reaches this camera, and the kick and shake as
     * it passes. Replaces round 4's ring of dust running in onto the spot (nothing was seen going round).
     */
    private void echoTick(ClientLevel level, Vec3 camera, int s) {
        if (s < JumboPass.ECHO_FROM - 40 || s > JumboPass.ECHO_TO + 40) {
            return;
        }
        Vec3 spot = JumboState.pushAt();
        double front = JumboPass.echoX(spot.x, s);
        double ahead = camera.x - front;
        boolean here = inEcho(camera, spot);
        if (!this.echoHeard && JumboPass.echoing(s)) {
            if (here && ahead <= 40.0 * JumboPass.ECHO_SPEED) {
                // (its roll-over is 40 ticks into the sound: started 280 blocks before the front reaches the camera, or at
                // once for a camera it starts closer to)
                this.echoHeard = true;
                this.fx.playPaced(HalleyContent.JUMBO_WAVE_BACK, camera, 0.8F, 1.0F);
            } else if (!here && s >= JumboPass.ECHO_FROM && camera.distanceTo(spot) < 700.0) {
                // near, but off its path: heard far, once, as it passes the spot
                this.echoHeard = true;
                this.fx.playPaced(HalleyContent.JUMBO_WAVE_BACK, camera, 0.35F, 1.0F);
            }
        }
        if (here && Double.isNaN(this.echoPassed) && JumboPass.echoing(s) && ahead <= 0.0) {
            this.echoPassed = s;
            this.fx.kick(camera, 0.4F);
        }
        float fade = echoFade(s, front, camera);
        if (fade > 0.0F && Math.abs(front - camera.x) < 300.0 && Math.abs(camera.z - spot.z) < JumboPass.ECHO_SPAN + 110.0) {
            // the foot's dust over z +/-110 round the camera, kept inside the wall's length (2026-12-19: seen from 300 off, was 200)
            double z = Mth.clamp(camera.z, spot.z - JumboPass.ECHO_SPAN + 110.0, spot.z + JumboPass.ECHO_SPAN - 110.0);
            JumboFx.echoFoot(level, new Vec3(camera.x, camera.y, z), front, fade);
        }
    }

    /** How strongly the wave coming back shows: in over 8 ticks, out over its last 12, and gone 30 ticks past the camera. */
    private static float echoFade(double s, double front, Vec3 camera) {
        if (!JumboPass.echoing(s)) {
            return 0.0F;
        }
        double in = Math.min(1.0, (s - JumboPass.ECHO_FROM) / 8.0);
        double out = Mth.clamp((JumboPass.ECHO_TO - s) / 12.0, 0.0, 1.0);
        double past = front - camera.x;
        double gone = Mth.clamp(1.0 - (past - 30.0 * JumboPass.ECHO_SPEED) / 70.0, 0.0, 1.0);
        return (float) (in * out * gone);
    }

    /**
     * The sun's slide, every tick: the server moves the day by the same sum (JumboStrike.pushTick) but tells its players the
     * time only once a second, and with the day cycle off this game would not move it in between: the sun went in steps.
     */
    private static long daySlideShift;

    public static long clockShift() {
        return daySlideShift;
    }

    private void slideDay(ClientLevel level, int s) {
        if (s < JumboPass.DAY_FROM) {
            this.dayStood = level.getDefaultClockTime();
            daySlideShift = 0L;
        } else if (this.dayStood >= 0L && s <= JumboPass.DAY_FROM + JumboPass.DAY_TICKS) {
            double k = JumboPass.smooth((s - JumboPass.DAY_FROM) / (double) JumboPass.DAY_TICKS);
            daySlideShift = (this.dayStood + Math.round(JumboPass.DAY_SLIDE * k)) - level.getDefaultClockTime();
        } else {
            daySlideShift = 0L;
        }
    }

    private void windUp(ClientLevel level, int s, Vec3 tip, Vec3 feet) {
        if (s < 104 || s >= JumboPass.HUSH) {
            return;
        }
        float charge = (float) JumboPass.charge(s);
        // 2026-12-18 (Fable, sounds): the whole wind-up and the held breath in one sound (4.15 s), ending on the push
        if (this.at(s, 104)) {
            this.fx.playPaced(HalleyContent.JUMBO_PASS_WINDUP, tip, 1.0F, 1.0F);
        }
        int n = this.fx.count(2 + Math.round(12.0F * charge));
        for (int i = 0; i < n; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double radius = 2.5 + 6.0 * this.random.nextDouble();
            double height = this.random.nextDouble() * 5.0 - 0.8;
            this.motes.add(new double[]{angle, radius, height, tip.x, tip.y, tip.z, tip.x, tip.y, tip.z, 0, 0.06 + 0.10 * charge});
        }
        // the ground round them comes loose and rises
        int bits = this.fx.count(Math.round(1.0F + 9.0F * charge));
        for (int i = 0; i < bits; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double radius = 3.0 + 22.0 * Math.sqrt(this.random.nextDouble());
            double x = feet.x + Math.cos(angle) * radius;
            double z = feet.z + Math.sin(angle) * radius;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            BlockState state = level.getBlockState(new BlockPos(Mth.floor(x), top - 1, Mth.floor(z)));
            if (!state.isAir() && state.getFluidState().isEmpty()) {
                Minecraft.getInstance().particleEngine.add(new Lifted(level, x, top + 0.1, z, feet, state,
                    0.10F + 0.28F * this.random.nextFloat() * this.random.nextFloat() + 0.05F, 0.5F + charge));
            }
        }
    }

    private void fire(ClientLevel level, Vec3 camera, Vec3 tip, Vec3 feet) {
        this.fx.playPaced(HalleyContent.JUMBO_PUSH, camera, 1.3F, 1.0F);
        this.fx.kick(camera, 1.0F);
        this.motes.clear();
        this.groundRing(level, feet, 1.5);
    }

    /** The ring's reach over the ground this many ticks after the push (3.4 blocks a tick). */
    private static double ringRadius(double since) {
        return 3.0 + since * 3.4;
    }

    private void groundRing(ClientLevel level, Vec3 feet, double radius) {
        int n = this.fx.count(18 + (int) Math.min(60.0, radius));
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2.0 * (i + this.random.nextDouble()) / n;
            double x = feet.x + Math.cos(a) * radius;
            double z = feet.z + Math.sin(a) * radius;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            if (Math.abs(top - Math.max(feet.y, this.land)) > 40.0) {
                continue;
            }
            WindParticles.Dust puff = WindParticles.dust(level, x, top + 0.6, z, 3.0F + this.random.nextFloat() * 3.5F, 0xC2AE94, 0.42F,
                26 + this.random.nextInt(16));
            if (puff != null) {
                puff.carried(Math.cos(a) * 1.3, 0.10 + 0.10 * this.random.nextDouble(), Math.sin(a) * 1.3, 0.004);
            }
            if (i % 3 == 0) {
                BlockState state = level.getBlockState(new BlockPos(Mth.floor(x), top - 1, Mth.floor(z)));
                if (!state.isAir() && state.getFluidState().isEmpty()) {
                    WindParticles.debris(level, x, top + 0.4, z, state, 0.3F + 0.3F * this.random.nextFloat(), Math.cos(a) * 0.7,
                        0.45 + 0.5 * this.random.nextDouble(), Math.sin(a) * 0.7, -1);
                }
            }
        }
    }

    private void stepMotes(Vec3 tip) {
        double s = JumboState.sincePass();
        boolean hush = s >= JumboPass.HUSH;
        for (Iterator<double[]> it = this.motes.iterator(); it.hasNext(); ) {
            double[] m = it.next();
            m[3] = m[6];
            m[4] = m[7];
            m[5] = m[8];
            m[9]++;
            if (!hush) {
                m[10] *= 1.08;
                m[1] = Math.max(0.0, m[1] - m[10]);
                m[2] *= 0.88;
                m[0] += 0.40 / Math.max(0.5, m[1]);
                if (m[1] <= 0.05) {
                    it.remove();
                    continue;
                }
            } else {
                // the held breath: they hang there, and only the nearest sink into the point
                m[1] *= 0.93;
                m[2] *= 0.96;
            }
            m[6] = tip.x + Math.cos(m[0]) * m[1];
            m[7] = tip.y + m[2] * Math.min(1.0, m[1] / 2.0);
            m[8] = tip.z + Math.sin(m[0]) * m[1];
            if (m[9] == 1.0) {
                m[3] = m[6];
                m[4] = m[7];
                m[5] = m[8];
            }
        }
    }

    // ---- The light. -----------------------------------------------------------------------------------------------------

    void render(GlowBatch world, float partial, ClientLevel level) {
        double s = JumboState.sincePass();
        // 2026-12-18 (Fable, round 5): the wave coming back round, the arrival's wall at about a sixth of its size, across
        // its length round the spot where L was pressed (not round the camera: it is a small thing in one place)
        if (JumboPass.echoing(s)) {
            Vec3 camera = world.camera();
            Vec3 spot = JumboState.pushAt();
            double front = JumboPass.echoX(spot.x, s);
            float fade = echoFade(s, front, camera);
            if (fade > 0.0F && Math.hypot(camera.x - spot.x, camera.z - spot.z) < 1200.0) {
                this.fx.wall(world, front, (float) s, fade, level, new Vec3(camera.x, camera.y, spot.z), JumboPass.ECHO_HEIGHT,
                    JumboPass.ECHO_SPAN, JumboPass.ECHO_STRENGTH);
            }
        }
        if (s < 104.0 || s > JumboPass.PUSH + 60.0) {
            return;
        }
        Vec3 tip = this.tip(level, partial);
        float charge = (float) JumboPass.charge(s);
        double since = s - JumboPass.PUSH;
        // a light this close to the eye fills the screen (no film, in their own hand: half of it was white for a second)
        double close = Mth.clamp(tip.distanceTo(world.camera()) / 5.0, 0.22, 1.0);
        Vec3 ground = new Vec3(tip.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(tip.x), Mth.floor(tip.z)) + 0.06, tip.z);
        if (since < 0.0) {
            float hush = (float) JumboPass.smooth((s - JumboPass.HUSH) / 17.0);
            float pulse = s >= JumboPass.HUSH ? 1.0F : 0.8F + 0.2F * Mth.sin((float) s * (0.4F + 1.5F * charge));
            // the glow grows through the wind-up, and shrinks to one hard white point in the held breath
            world.billboard(tip, close * Mth.lerp(hush, 0.2 + 1.1 * charge * charge, 0.10), Shapes.GLOW, 0, WARM,
                (0.35F + 0.65F * charge) * pulse, 0.0);
            world.billboard(tip, close * Mth.lerp(hush, 0.08 + 0.25 * charge, 0.07), Shapes.GLOW, 0, 0xFFFFFF, 0.9F * charge, 0.0);
            world.flat(ground, new Vec3(1.0, 0.0, 0.0), 3.0 + 9.0 * charge, 3.0 + 9.0 * charge, Shapes.GLOW, Shapes.HAZE, GOLD,
                0.45F * charge * (1.0F - 0.7F * hush));
            // rings drawn in, one after another, faster as it fills
            if (hush < 0.2F && charge > 0.15F) {
                for (int i = 0; i < 2; i++) {
                    float k = (float) ((s * (0.02 + 0.05 * charge) + i * 0.5) % 1.0);
                    world.billboard(tip, 0.3 + 6.5 * (1.0 - k), Shapes.SHOCK, 0, WARM, 0.35F * k * charge, s * 0.03);
                }
            }
            if (charge > 0.6F && hush < 0.5F && this.random.nextFloat() < 0.7F) {
                this.fx.beamLine(world, tip, (float) s, 0.3F * (charge - 0.6F), 0.7, JumboPass.direction(s), GOLD, 0xFFB35C, 14.0);
            }
            for (double[] m : this.motes) {
                Vec3 now = new Vec3(Mth.lerp(partial, m[3], m[6]), Mth.lerp(partial, m[4], m[7]), Mth.lerp(partial, m[5], m[8]));
                Vec3 was = new Vec3(m[3], m[4], m[5]);
                float fade = (float) Math.min(1.0, m[9] / 4.0);
                world.billboard(now, 0.07, Shapes.GLOW, 0, WARM, 0.9F * fade, 0.0);
                if (now.distanceToSqr(was) > 1.0E-4) {
                    world.ribbon(now, was.add(was.subtract(now).scale(1.8)), Vec3.ZERO, 0.04, 0.005, 1, Shapes.STREAK, Shapes.DUST, GOLD,
                        0.75F * fade);
                }
            }
            return;
        }
        float beam = (float) (since < 24.0 ? 1.0 : Math.max(0.0, 1.0 - (since - 24.0) / 18.0));
        if (beam > 0.0F) {
            Vec3 up = JumboPass.direction(s);
            this.fx.beamLine(world, tip, (float) s, 1.15F * beam, 2.4 - 1.0 * Math.min(1.0, since / 24.0), up, GOLD, 0xFFA043, 14.0);
            world.billboard(tip, close * (1.4 + 1.6 * beam), Shapes.GLOW, 0, 0xFFF6E4, beam, 0.0);
            world.rect(tip, 5.0 * close * beam, 0.07 * close, Shapes.FLARE, 0, WARM, 0.6F * beam);
            world.flat(ground, new Vec3(1.0, 0.0, 0.0), 26.0 * beam, 26.0 * beam, Shapes.GLOW, Shapes.HAZE, GOLD, 0.75F * beam);
            world.billboard(world.camera().add(up.scale(900.0)), 130.0 * beam + 60.0, Shapes.GLOW, 0, 0xFFF2DC, 0.8F * beam, 0.0);
        }
        // over the ground, and across the sky from JuMBO
        double r = ringRadius(since);
        float fade = (float) (1.0 - JumboPass.smooth((since - 14.0) / 22.0));
        if (fade > 0.0F) {
            world.flat(new Vec3(tip.x, Math.max(JumboState.pushAt().y, this.land) + 0.4, tip.z), new Vec3(1.0, 0.0, 0.0), r, r, Shapes.RING, 0, WARM, 0.9F * fade);
        }
        if (since < 50.0) {
            this.fx.skyRing(world, world.camera(), (float) (since / 50.0), JumboPass.direction(JumboPass.PUSH), 0xFFF3DC, GOLD);
        }
    }

    // ---- The screen. ----------------------------------------------------------------------------------------------------

    void screen(MoonFx.Screen screen) {
        double s = JumboState.sincePass();
        Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        // how near: full within 60 blocks, gone at 400 (it is a beam out of one hand, not the whole sky's doing)
        float near = (float) Mth.clamp(1.0 - (camera.distanceTo(JumboState.pushAt()) - 60.0) / 340.0, 0.0, 1.0);
        float charge = (float) JumboPass.charge(s);
        if (s >= 104.0 && s < JumboPass.HUSH) {
            screen.shake(0.35F * charge * charge * near);
            screen.vignette(0x100C08, 0.45F * charge * near);
            screen.aberration(0.15F * charge * charge * near);
        } else if (s >= JumboPass.HUSH && s < JumboPass.PUSH) {
            screen.desaturate(0.7F * (float) JumboPass.smooth((s - JumboPass.HUSH) / 6.0) * near);
            screen.vignette(0x000000, 0.55F * near);
        }
        float since = (float) (s - JumboPass.PUSH);
        if (since >= 0.0F && since < 34.0F) {
            float k = 1.0F - since / 34.0F;
            screen.shake(2.2F * k * k * near);
            JumboFx.impactSequence(screen, since / 20.0F, this.tip(Minecraft.getInstance().level, 1.0F), near, 0.07F, 3, 1, 3, 0, 1);
            screen.flash(0xFFF4E0, since < 7.0F ? 0.0F : 0.75F * near * Math.max(0.0F, 1.0F - (since - 7.0F) / 14.0F));
            screen.zoomBlur(0.5F * k * k * near);
        }
        // (2026-12-18, round 5: when its front passed this camera, no longer at a fixed tick for everyone)
        float back = (float) (s - this.echoPassed);
        if (!Double.isNaN(this.echoPassed) && back >= 0.0F && back < 24.0F) {
            float k = 1.0F - back / 24.0F;
            screen.shake(0.9F * k * k);
            screen.flash(0xFFFFFF, 0.12F * k * k);
        }
    }

    /** How far the wind-up darkens the sky and the land, 0 to 1 (read by ClientLevelMixin, as Roche's ring's shade is). */
    public static float dim(double sincePass) {
        if (!JumboState.pushed() || JumboState.skyPhase() != JumboState.PASSING || sincePass > JumboPass.PUSH + 20.0) {
            return 0.0F;
        }
        double k = sincePass < JumboPass.PUSH ? JumboPass.charge(sincePass) : 1.0 - JumboPass.smooth((sincePass - JumboPass.PUSH) / 20.0);
        return (float) (0.62 * k);
    }

    /**
     * A bit of the ground lifted by the wind-up: it rises, slower and slower, turning round whoever pushes; hangs dead
     * still through the held breath; and is blown straight out by the push.
     */
    private static final class Lifted extends TerrainParticle {
        private final Vec3 round;
        private boolean blown;

        Lifted(ClientLevel level, double x, double y, double z, Vec3 round, BlockState state, float size, float lift) {
            super(level, x, y, z, 0.0, 0.0, 0.0, state);
            this.round = round;
            this.quadSize = size;
            this.lifetime = 150;
            this.gravity = 0.0F;
            this.hasPhysics = false;
            this.xd = 0.0;
            this.zd = 0.0;
            this.yd = (0.05 + 0.13 * this.random.nextDouble()) * lift;
        }

        @Override
        public void tick() {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            double s = JumboState.sincePass();
            if (this.age++ >= this.lifetime || JumboState.phase() != JumboState.PASSING) {
                this.remove();
                return;
            }
            if (s >= JumboPass.HUSH && s < JumboPass.PUSH) {
                return;
            }
            double dx = this.x - this.round.x;
            double dz = this.z - this.round.z;
            double r = Math.max(0.5, Math.hypot(dx, dz));
            if (s < JumboPass.PUSH) {
                this.yd *= 0.985;
                double turn = 0.35 / r;
                this.setPos(this.x - dz * turn * 0.25 - dx / r * 0.02, this.y + this.yd, this.z + dx * turn * 0.25 - dz / r * 0.02);
                return;
            }
            if (!this.blown) {
                this.blown = true;
                double out = 0.9 + 0.8 * this.random.nextDouble();
                this.xd = dx / r * out;
                this.zd = dz / r * out;
                this.yd = 0.15 + 0.3 * this.random.nextDouble();
                this.age = Math.max(this.age, this.lifetime - 45);
            }
            this.yd -= 0.035;
            this.setPos(this.x + this.xd, this.y + this.yd, this.z + this.zd);
        }
    }
}
