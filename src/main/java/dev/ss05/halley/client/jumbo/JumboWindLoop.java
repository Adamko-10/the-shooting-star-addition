package dev.ss05.halley.client.jumbo;

import dev.ss05.halley.content.HalleyContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * 2026-12-18 (Fable, round 5, S2): JuMBO's wind as one looping bed (Adam, after CME 7: "also both the sfx for the wind dotn fit in").
 * Before, a 4.5 s cut of the wind was fired again every 90 plan ticks, pinned where the camera was, its pitch on the speed slider:
 * a pulse every 4.5 s, the same gust shape over and over. Now one seamless loop of a real open-land wind recording (jumbo_wind, streamed,
 * art/make_jumbo_film.sh) plays with the camera (not placed in the world), its volume easing toward the wind's strength over about a
 * second, its pitch always 1 (the wind is the same wind at any speed of the remote's slider).
 *
 * <p>Client only. {@link JumboFx} calls {@link #tick} once a client tick from its wind tick and {@link #stop} when its effect ends.
 */
public final class JumboWindLoop {
    /** Under this the wind is not heard (JumboFx's own threshold for the wind). */
    private static final float QUIET = 0.03F;
    /** The bed's volume at full wind (the loop is mixed to -20 LUFS: a bed under the gusts and the land's hits). */
    private static final float FULL = 1.0F;
    /** How much of the gap to the wanted volume is closed each tick: about 1 s to settle (1 - 0.9^20 = 88%). */
    private static final float EASE = 0.1F;

    private static Bed bed;
    /** Ticks since the bed was asked to play: the sound engine may take a few ticks before it reports it as playing. */
    private static int asked;

    private JumboWindLoop() {
    }

    /**
     * Once a client tick while a JuMBO effect runs. {@code wind}: the wind's strength at the camera, 0 to 1. {@code silenced}: true
     * while a film soundtrack carries the sound (the bed then fades out, as every land sound is left out then).
     */
    public static void tick(float wind, boolean silenced) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            stop();
            return;
        }
        float want = silenced || wind <= QUIET ? 0.0F : Mth.clamp(wind, 0.0F, 1.0F) * FULL;
        // the engine dropped it (sounds turned off and on, a device change, the world's sounds stopped): start it again if still wanted
        if (bed != null && (bed.isStopped() || ++asked > 40 && !minecraft.getSoundManager().isActive(bed))) {
            bed = null;
        }
        if (bed == null) {
            if (want <= 0.0F) {
                return;
            }
            bed = new Bed();
            asked = 0;
            minecraft.getSoundManager().play(bed);
        }
        bed.want = want;
        bed.idle = 0;
    }

    /** Fades it out at once and lets it go (the effect is over, or the world was left). */
    public static void stop() {
        if (bed != null) {
            bed.want = 0.0F;
            bed.fast = true;
            bed = null;
        }
    }

    /** The looping bed: non-positional (it follows the camera), eased toward its wanted volume by the sound engine's own tick. */
    private static final class Bed extends AbstractTickableSoundInstance {
        private float want;
        /** Set by {@link #stop()}: fade over about a third of a second instead of a second. */
        private boolean fast;
        /**
         * 2026-12-19 (Fable, round 5, integrator): sound ticks since {@link JumboWindLoop#tick} last spoke to this bed. If the JuMBO effect
         * is dropped without its end being called (so neither tick nor stop comes any more), the bed would hold its last volume for
         * good; after about 2 s of silence from it, it fades out on its own.
         */
        private int idle;

        Bed() {
            super(HalleyContent.JUMBO_WIND.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = 0.0F;
            this.pitch = 1.0F;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (++this.idle > 40) {
                this.want = 0.0F;
            }
            this.volume += (this.want - this.volume) * (this.fast ? 0.3F : EASE);
            if (this.want <= 0.0F && this.volume < 0.005F) {
                this.stop();
            }
        }
    }
}
