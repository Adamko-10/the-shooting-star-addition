package dev.ss05.halley.client.roche;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.StrikeMusic;
import dev.ss05.halley.content.HalleyContent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Everything of SA-03A Roche that is heard: the far hum, the cracks like thunder as it is pulled apart, the break-up, its
 * music, each piece's whistle and landing, the hush, the main hit, the frost, a cold wind after it. {@link RocheFx} says when:
 * it calls {@link #tick}, {@link #landed} and {@link #farLanded} on the strike's clock, never in another world, and
 * {@link #removed} when the strike is gone.
 *
 * <p>2026-12-22 (Fable, 2.0.1; art/make_roche_film.sh). Whoever watches the film hears its soundtrack ({@code roche_film}), as
 * JuMBO's and Proxima's. One thing is different here: the landings and the main hit are not in it. Where the pieces come down,
 * how big they are and when changes with every strike, so those are played live on top of it, with and without a film.
 *
 * <p>How loud a sound is, is worked out here ({@link #nearness}) and not left to the game's own fall-off, in which a sound's
 * volume sets how far it reaches: most of the rain could not be heard at all, and from three times the power on neither could
 * the main hit. Each landing is one sound (it was up to six), so that sixty of them fit under the game's limit.
 */
final class RocheSounds {
    /** How far from the mark (in blocks) a player outside the film still hears its music (its sky is seen far off). */
    private static final double MUSIC_RANGE = 1500.0;
    /** From this far off a landing is a dull thud ({@code _far}), and past {@link #OUT_OF_EARSHOT} it is not heard. */
    private static final double FAR_OFF = 180.0;
    private static final double OUT_OF_EARSHOT = 1000.0;
    /** Outside the film a sound from the land comes later the further off it is, as Luna's: blocks a tick, and the most ticks. */
    private static final double SOUND_SPEED = 17.0;
    private static final int MAX_DELAY = 30;
    /** At most so many near landings start in one tick, and so many of Roche's sounds play at once (the game has 247 for everything). */
    private static final int LANDINGS_A_TICK = 3;
    private static final int MOST_VOICES = 90;
    /** The main hit's own loudness: as loud as it always was from the film's camera (Adam: the hit stays exactly the same). */
    private static final float MAIN_HIT = 0.65F;
    /** How long everything takes to fall silent at the hush, in ticks. */
    private static final int HUSH_FADE = 4;
    /** The plates coming loose: single cracks, faster and faster into the break-up (the film's own, in ticks before it). */
    private static final int[] CLOSING_CRACKS = {90, 80, 71, 62, 55, 48, 42, 37, 32, 28, 24, 21, 18, 15, 13};
    /** The cold wind after the hit: rises from the first frost, sinks from {@link #WIND_SINKS}, silent well before the strike's end. */
    private static final int WIND_FROM = 1000;
    private static final int WIND_SINKS = 1220;
    private static final int WIND_SILENT = 1380;

    private final RocheFx fx;
    private final RochePlan plan;
    private final RandomSource random;
    @Nullable
    private StrikeMusic music;
    /** The film's soundtrack ({@code roche_film}), or null; whether it was looked for yet; whether it was heard past the hit. */
    @Nullable
    private SoundInstance soundtrack;
    private boolean soundtrackAsked;
    private boolean filmHeard;
    private final List<Voice> voices = new ArrayList<>();
    /** What was heard to start but has not reached the camera yet. */
    private final List<Later> later = new ArrayList<>();
    /** Near landings started in the plan's tick {@link #landingsAt}. */
    private int landings;
    private int landingsAt = Integer.MIN_VALUE;
    @Nullable
    private Wind wind;

    /** A sound on its way: played at the plan's tick {@code due}. */
    private record Later(double due, Runnable play) {
    }

    RocheSounds(RocheFx fx) {
        this.fx = fx;
        this.plan = fx.plan;
        this.random = fx.random;
    }

    /** The strike is over or its world left: what still plays for it stops (the soundtrack asks {@link RocheFx#running} itself). */
    void removed() {
        if (this.music != null) {
            Minecraft.getInstance().getSoundManager().stop(this.music);
            this.music = null;
        }
        for (Voice voice : this.voices) {
            Minecraft.getInstance().getSoundManager().stop(voice);
        }
        this.voices.clear();
        this.later.clear();
        // (the wind fades itself out: it asks running() too)
        this.wind = null;
    }

    /** Everything timed by the strike's clock but the landings. */
    void tick(Vec3 camera, int t) {
        this.voices.removeIf(Voice::done);
        this.arrive(t);
        this.soundtrack();
        boolean scored = this.scored();
        this.filmHeard |= scored && t >= RochePlan.IMPACT;
        if (this.fx.crossed(RochePlan.PRESS) && this.fx.mine) {
            this.press(camera);
        }
        // its music (a recut of Luna's theme, art/make_roche_music.sh: its drop on the main piece), for the caster and
        // anyone near, with the Music switch on the remote's plate on
        if (this.fx.crossed(RochePlan.HUM) && HalleyClientConfig.lunaMusic() && (this.fx.mine || camera.distanceTo(this.plan.target) <= MUSIC_RANGE)) {
            HalleyAddon.LOG.debug("SA-03A Roche: its music starts, plan tick {}", t);
            this.music = StrikeMusic.play("roche_music", this.fx.host, RochePlan.HUM, () -> this.fx.time(0.0F), () -> !this.fx.running());
        }
        if (!scored) {
            this.sky();
        }
        this.whistles(camera);
        if (!scored) {
            this.hushAndAfter(camera);
        }
        this.blow(t, scored);
        if (this.voices.size() > 1 && this.fx.beat(20) >= RochePlan.FIRST_FALL) {
            HalleyAddon.LOG.debug("SA-03A Roche: {} sounds playing, plan tick {}", this.voices.size(), t);
        }
    }

    /** What the ice world, its break-up and its ring sound like from the land: from where it hangs, as loud wherever one stands. */
    private void sky() {
        // four, each laid over the end of the last, so the hum does not breathe
        for (int i = 0; i < 4; i++) {
            if (this.fx.crossed(RochePlan.HUM + 110 * i)) {
                this.inSky(HalleyContent.ROCHE_HUM.get(), 0.65F, 1.0F, RochePlan.UNRAVEL);
            }
        }
        // pulled long: groans, each a little higher than the last, and a rumble under them
        for (int i = 0; i < 4; i++) {
            if (this.fx.crossed(RochePlan.STRETCH_FROM + 20 + 40 * i)) {
                this.inSky(HalleyContent.ROCHE_GROAN.get(), 0.45F + 0.05F * i, 0.85F + 0.09F * i, RochePlan.UNRAVEL);
            }
        }
        if (this.fx.crossed(RochePlan.STRETCH_FROM + 40)) {
            this.inSky(HalleyContent.ROCHE_RUMBLE.get(), 0.45F, 1.0F, RochePlan.UNRAVEL);
        }
        // late cracks, like far thunder, before its plates come loose and after it has come apart
        int thunder = this.fx.beat(23);
        if (thunder >= RochePlan.STRETCH_FROM && thunder < RochePlan.UNRAVEL - CLOSING_CRACKS[0] || thunder > RochePlan.UNRAVEL + 40 && thunder < RochePlan.GONE) {
            this.inSky(HalleyContent.ROCHE_CRACK.get(), 0.45F, 0.9F + this.random.nextFloat() * 0.2F, RochePlan.HUSH);
        }
        for (int i = 0; i < CLOSING_CRACKS.length; i++) {
            if (this.fx.crossed(RochePlan.UNRAVEL - CLOSING_CRACKS[i])) {
                float near = i / (CLOSING_CRACKS.length - 1.0F);
                this.inSky(HalleyContent.ROCHE_CRACK.get(), 0.25F + 0.2F * near, 0.85F + 0.3F * near + this.random.nextFloat() * 0.08F, RochePlan.UNRAVEL);
            }
        }
        // the roar of it giving way (cut off for the breath), the breath in, and the break-up: a blast of its own (it was Luna's shock wave), just under
        // the main hit, with the long tearing under it
        if (this.fx.crossed(RochePlan.UNRAVEL - 60)) {
            this.inSky(HalleyContent.ROCHE_BUILDUP.get(), 0.45F, 1.0F, RochePlan.UNRAVEL);
        }
        if (this.fx.crossed(RochePlan.UNRAVEL - 14)) {
            this.inSky(HalleyContent.ROCHE_INHALE.get(), 0.5F, 1.0F, RochePlan.UNRAVEL);
        }
        if (this.fx.crossed(RochePlan.UNRAVEL)) {
            this.inSky(HalleyContent.ROCHE_BURST.get(), 1.0F, 1.0F, RochePlan.HUSH);
            this.inSky(HalleyContent.ROCHE_TEAR.get(), 0.4F, 1.0F, RochePlan.HUSH);
        }
        if (this.fx.crossed(RochePlan.RING_FROM + 20)) {
            this.inSky(HalleyContent.ROCHE_RING.get(), 0.65F, 1.0F, RochePlan.HUSH);
        }
    }

    /** The pieces near the camera are heard coming, a tearing whistle that ends as they land (its cut is 25 ticks long). */
    private void whistles(Vec3 camera) {
        for (RochePlan.Impact c : this.plan.impacts()) {
            if (c.main() || !this.fx.crossed(c.tick() - 25)) {
                continue;
            }
            double d = camera.distanceTo(c.at());
            if (d < FAR_OFF && this.room(MOST_VOICES / 2)) {
                float gain = 0.45F * nearness(d);
                float tone = 1.0F + this.random.nextFloat() * 0.2F;
                this.fromLand(d, () -> this.start(new Voice(HalleyContent.ROCHE_WHISTLE.get(), gain, tone, RochePlan.HUSH, this.coming(c))));
            }
        }
    }

    /** The main piece coming, the breath in, and the frost running out after the hit (in the film its soundtrack has them). */
    private void hushAndAfter(Vec3 camera) {
        float main = this.mainNearness(camera);
        if (this.fx.crossed(RochePlan.IMPACT - 40)) {
            this.start(new Voice(HalleyContent.ROCHE_FALL.get(), 0.75F * main, 1.0F, RochePlan.HUSH, this.coming(this.plan.main())));
        }
        // the one thing heard in the hush
        if (this.fx.crossed(RochePlan.IMPACT - 13)) {
            this.start(new Voice(HalleyContent.ROCHE_INHALE.get(), 0.8F * main, 1.0F, RochePlan.IMPACT, null));
        }
        for (int jolt : RochePlan.FROST) {
            if (this.fx.crossed(jolt) && main > 0.1F) {
                this.start(new Voice(HalleyContent.ROCHE_FROST.get(), 0.6F * main, 1.0F, Integer.MAX_VALUE, () -> this.plan.target));
            }
        }
    }

    /** A far fireball out of the ring lands (looks only on the land): smaller than the pieces that dig, and most of them far off. */
    void farLanded(RochePlan.Impact far, Vec3 camera) {
        double d = camera.distanceTo(far.at());
        this.land(far, d, far.radius() > 9.0 ? 0.6F : 0.4F, 1.05F, MOST_VOICES / 2);
    }

    /** A piece lands, on land or in water. */
    void landed(RochePlan.Impact c) {
        Vec3 camera = camera();
        double d = camera.distanceTo(c.at());
        if (c.main()) {
            this.mainHit(c, d, this.mainNearness(camera));
            return;
        }
        float size = (float) Mth.clamp(c.radius() / 10.0, 0.5, 2.5);
        boolean heavy = this.plan.heavy(c);
        // the plain ones 6 dB under the heavy ones (whose own cuts are louder too), or sixty of them are a wall
        this.land(c, d, heavy ? 1.0F : this.plan.middling(c) ? 0.8F : 0.6F, 1.14F - 0.1F * size, heavy ? MOST_VOICES : MOST_VOICES * 3 / 4);
    }

    /** One landing, one sound: near, with its rubble and its steam in it; far off, a dull thud; in water, a splash. */
    private void land(RochePlan.Impact c, double d, float loud, float tone, int most) {
        float gain = loud * nearness(d);
        if (gain < 0.02F || !this.room(most)) {
            return;
        }
        boolean near = d < FAR_OFF;
        boolean heavy = this.plan.heavy(c);
        if (near && !heavy) {
            int now = Mth.floor(this.fx.time(0.0F));
            if (now != this.landingsAt) {
                this.landingsAt = now;
                this.landings = 0;
            }
            if (++this.landings > LANDINGS_A_TICK) {
                return;
            }
        }
        SoundEvent event = !near ? HalleyContent.ROCHE_HIT_FAR.get() : c.water() ? HalleyContent.ROCHE_SPLASH.get()
            : heavy ? HalleyContent.ROCHE_HIT_HEAVY.get() : HalleyContent.ROCHE_HIT.get();
        // (a heavy one's own cut is deep already)
        float pitch = (heavy && near && !c.water() ? 1.0F : tone) * (0.95F + this.random.nextFloat() * 0.1F);
        int until = c.tick() < RochePlan.HUSH ? RochePlan.HUSH : Integer.MAX_VALUE;
        this.fromLand(d, () -> this.start(new Voice(event, gain, pitch, until, c::at)));
    }

    /**
     * The main hit. The sound itself is the one it always was (Adam: "the main one can stay the same"): its boom, Luna's shock
     * wave, rubble and steam, as loud against each other as they were from the film's camera. What changed is how it carries:
     * heard at every power and from everywhere, softer, later and, far out, without its highs.
     */
    private void mainHit(RochePlan.Impact c, double d, float gain) {
        if (d > Math.max(600.0, c.radius() * 4.0)) {
            this.fromLand(d, () -> this.start(new Voice(HalleyContent.ROCHE_IMPACT_FAR.get(), gain, 1.0F, Integer.MAX_VALUE, c::at)));
            return;
        }
        float rubble = 0.9F + this.random.nextFloat() * 0.2F;
        float steam = 0.9F + this.random.nextFloat() * 0.2F;
        this.fromLand(d, () -> {
            this.start(new Voice(HalleyContent.ROCHE_IMPACT.get(), MAIN_HIT * gain, 1.0F, Integer.MAX_VALUE, c::at));
            this.start(new Voice(HalleyContent.MOON_SHOCKWAVE.get(), 0.54F * MAIN_HIT * gain, 1.1F, Integer.MAX_VALUE, c::at));
            this.start(new Voice(HalleyContent.MOON_DEBRIS.get(), 0.76F * MAIN_HIT * gain, rubble, Integer.MAX_VALUE, c::at));
            this.start(new Voice(HalleyContent.ROCHE_STEAM.get(), 0.66F * MAIN_HIT * gain, steam, Integer.MAX_VALUE, c::at));
        });
    }

    // ---- The film's soundtrack. ------------------------------------------------------------------------------------

    /**
     * From the film's first tick, as SA-04A's (ProximaFx): a stream only plays from its start, so a film already well under way
     * goes without it and the world's sounds play instead; it stops when the film ends or is skipped. Nor at a speed a sound can't be
     * played at (under half or over twice): it would run out of step with the picture, the break-up heard seconds before it is seen.
     */
    private void soundtrack() {
        if (this.soundtrackAsked) {
            return;
        }
        float film = this.fx.filmTime(0.0F);
        if (Float.isNaN(film)) {
            return;
        }
        this.soundtrackAsked = true;
        if (film < 10.0F && Math.abs(this.speed() - this.fx.host.speed()) < 0.01F) {
            this.soundtrack = StrikeMusic.film("roche_film", this.fx.host, 0, () -> this.fx.filmTime(0.0F),
                () -> !this.fx.running() || Float.isNaN(this.fx.filmTime(0.0F)));
        }
    }

    /** Whether this client hears the film's soundtrack now: then only what is not in it is played (the landings, the main hit). */
    private boolean scored() {
        return this.soundtrack != null && Minecraft.getInstance().getSoundManager().isActive(this.soundtrack);
    }

    // ---- How it carries. -------------------------------------------------------------------------------------------

    /**
     * How loud a landing is {@code d} blocks off: whole to 60 blocks, then half (-6 dB) at 150, a quarter at 300, an eighth at
     * 600, and nothing past 1,000.
     */
    static float nearness(double d) {
        if (d <= 60.0) {
            return 1.0F;
        }
        if (d >= OUT_OF_EARSHOT) {
            return 0.0F;
        }
        double halvings = d < 150.0 ? Math.log(d / 60.0) / Math.log(2.5) : 1.0 + Math.log(d / 150.0) / Math.log(2.0);
        return (float) (Math.pow(0.5, halvings) * Math.min(1.0, (OUT_OF_EARSHOT - d) / 200.0));
    }

    /** The same for the main hit: whole as far as its film's camera stands, whatever its size, and never gone. */
    private float mainNearness(Vec3 camera) {
        double whole = Math.max(150.0, this.plan.main().radius() * 2.5);
        double d = camera.distanceTo(this.plan.target);
        return d <= whole ? 1.0F : (float) Math.max(0.06, Math.pow(whole / d, 0.8));
    }

    /** Plays something that happened {@code d} blocks off: at once in the film, else once its sound has come that far. */
    private void fromLand(double d, Runnable play) {
        double delay = Float.isNaN(this.fx.filmTime(0.0F)) ? Math.min(MAX_DELAY, d / SOUND_SPEED) * this.speed() : 0.0;
        if (delay < 1.0) {
            play.run();
        } else {
            this.later.add(new Later(this.fx.time(0.0F) + delay, play));
        }
    }

    /** What has reached the camera by tick {@code t}. What was still on its way when the hush began is never heard. */
    private void arrive(int t) {
        if (this.fx.crossed(RochePlan.HUSH)) {
            this.later.clear();
        }
        if (this.later.isEmpty()) {
            return;
        }
        List<Later> now = this.later.stream().filter(sound -> sound.due() <= t).toList();
        this.later.removeAll(now);
        // (not what came due while this game was in another world)
        now.stream().filter(sound -> this.fx.arrival.seen(sound.due())).forEach(sound -> sound.play().run());
    }

    /** Whether fewer than {@code most} of Roche's sounds are playing: the small and far ones give way first. */
    private boolean room(int most) {
        return this.voices.size() + this.later.size() < most;
    }

    private static Vec3 camera() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    private float speed() {
        return Mth.clamp(this.fx.host.speed(), 0.5F, 2.0F);
    }

    /** Where piece {@code c} is on its way down (its place on the land before and after). */
    private Supplier<Vec3> coming(RochePlan.Impact c) {
        return () -> {
            Vec3 at = this.plan.fireball(c, this.fx.time(0.0F));
            return at != null ? at : c.at();
        };
    }

    /** One of the sky's sounds: from where the ice world hangs, at the same loudness for everyone, wherever the camera goes. */
    private void inSky(SoundEvent event, float gain, float tone, int until) {
        this.start(new Voice(event, gain, tone, until, () -> camera().add(this.plan.bodyDirection(this.fx.time(0.0F)).scale(60.0))));
    }

    /** The remote's button, quietly, at the camera (the same as the other skills'). */
    private void press(Vec3 at) {
        SoundEvent press = this.fx.host.remoteSound(true);
        if (press != null) {
            Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(press.getLocation(), SoundSource.PLAYERS, 0.06F * 16.0F, this.speed(),
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR, at.x, at.y, at.z, false));
        }
    }

    private void start(Voice voice) {
        voice.update();
        if (!voice.isStopped()) {
            this.voices.add(voice);
            Minecraft.getInstance().getSoundManager().play(voice);
        }
    }

    /**
     * One of Roche's sounds, from the way it comes from and as loud as it was asked to be (the CME's Layer, with an end that
     * fades): from the plan's tick {@code until} on it falls silent within {@link #HUSH_FADE} ticks.
     */
    private final class Voice extends AbstractTickableSoundInstance {
        private final float gain;
        private final float tone;
        private final int until;
        @Nullable
        private final Supplier<Vec3> source;
        private int checks;

        /** @param source where it comes from, or null for all round */
        Voice(SoundEvent event, float gain, float tone, int until, @Nullable Supplier<Vec3> source) {
            super(event, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.gain = gain;
            this.tone = tone;
            this.until = until;
            this.source = source;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.relative = source == null;
            this.looping = false;
        }

        /** Whether it can be let go of: stopped, or done playing (asked once a tick; the engine may take a few to report it). */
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
            float t = RocheSounds.this.fx.time(0.0F);
            float left = this.until == Integer.MAX_VALUE ? 1.0F : 1.0F - (t - this.until) / HUSH_FADE;
            if (left <= 0.0F || !RocheSounds.this.fx.running() || !RocheSounds.this.fx.arrival.here()) {
                this.stop();
                return;
            }
            this.volume = Mth.clamp(this.gain * Math.min(1.0F, left), 0.0F, 1.0F);
            this.pitch = Mth.clamp(this.tone * RocheSounds.this.speed(), 0.5F, 2.0F);
            if (this.source != null) {
                Vec3 camera = camera();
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
    }

    // ---- The wind after it. ----------------------------------------------------------------------------------------

    /**
     * The cold wind over the frozen land, for whoever is near and did not watch the film past the hit (its soundtrack has its own, and
     * Adam found the CME's end too long: once is enough).
     */
    private void blow(int t, boolean scored) {
        if (this.wind == null && t >= WIND_FROM && t < WIND_SINKS && !scored && !this.filmHeard) {
            Wind wind = new Wind();
            if (wind.wanted() > 0.0F) {
                this.wind = wind;
                Minecraft.getInstance().getSoundManager().play(wind);
            }
        }
    }

    /** One seamless loop that goes with the camera (JuMBO's wind bed): its volume eases to what is wanted, its pitch is always 1. */
    private final class Wind extends AbstractTickableSoundInstance {
        Wind() {
            super(HalleyContent.ROCHE_WIND.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = 0.0F;
        }

        float wanted() {
            float t = RocheSounds.this.fx.time(0.0F);
            if (!RocheSounds.this.fx.running() || !RocheSounds.this.fx.arrival.here() || t >= WIND_SILENT) {
                return 0.0F;
            }
            double away = camera().distanceTo(RocheSounds.this.plan.target) / RocheSounds.this.plan.main().radius();
            return Mth.clamp((t - WIND_FROM) / 60.0F, 0.0F, 1.0F) * Mth.clamp((WIND_SILENT - t) / (WIND_SILENT - WIND_SINKS), 0.0F, 1.0F)
                * (float) Mth.clamp((9.0 - away) / 4.0, 0.0, 1.0);
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            float want = this.wanted();
            this.volume += (want - this.volume) * 0.1F;
            float t = RocheSounds.this.fx.time(0.0F);
            if (want <= 0.0F && this.volume < 0.005F && (t >= WIND_SILENT || !RocheSounds.this.fx.running() || !RocheSounds.this.fx.arrival.here())) {
                this.stop();
            }
        }
    }
}
