package dev.ss05.halley.client.roche;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.StrikeMusic;
import dev.ss05.halley.content.HalleyContent;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Everything of SA-03A Roche that is heard: the far hum, the cracks like thunder as it is pulled apart, the rumble as it
 * unravels, its music, each piece's whistle and landing, the breath in before the main one, the frost. {@link RocheFx} says
 * when: it calls {@link #tick}, {@link #landed} and {@link #farLanded} on the strike's clock, never in another world, and
 * {@link #removed} when the strike is gone.
 */
final class RocheSounds {
    /** How far from the mark (in blocks) a player outside the film still hears its music (its sky is seen far off). */
    private static final double MUSIC_RANGE = 1500.0;

    private final RocheFx fx;
    private final RochePlan plan;
    private final RandomSource random;
    @Nullable
    private StrikeMusic music;

    RocheSounds(RocheFx fx) {
        this.fx = fx;
        this.plan = fx.plan;
        this.random = fx.random;
    }

    /** The strike is over or its world left: what still plays for it stops. */
    void removed() {
        if (this.music != null) {
            Minecraft.getInstance().getSoundManager().stop(this.music);
            this.music = null;
        }
    }

    /** Everything timed by the strike's clock but the landings. */
    void tick(Vec3 camera, int t) {
        if (t == RochePlan.PRESS && this.fx.mine) {
            SoundEvent press = this.fx.host.remoteSound(true);
            if (press != null) {
                this.play(press, camera, 0.06F, 1.0F);
            }
        }
        // the sky's sounds come from where the ice world hangs (far off, all round: heard by everyone in range)
        Vec3 sky = camera.add(this.plan.bodyDirection(t).scale(60.0));
        // its music (a recut of Luna's theme, art/make_roche_music.sh: its drop on the main piece), for the caster and
        // anyone near, with the Music switch on the remote's plate on
        if (t == RochePlan.HUM && HalleyClientConfig.lunaMusic() && (this.fx.mine || camera.distanceTo(this.plan.target) <= MUSIC_RANGE)) {
            this.music = StrikeMusic.play("roche_music", this.fx.host, RochePlan.HUM, () -> this.fx.time(0.0F), () -> !this.fx.running());
        }
        if (t == RochePlan.HUM || t == RochePlan.HUM + 120 || t == RochePlan.HUM + 240) {
            this.play(HalleyContent.ROCHE_HUM.get(), sky, 0.6F, 1.0F);
        }
        if (t == RochePlan.STRETCH_FROM + 20 || t == RochePlan.STRETCH_FROM + 100) {
            this.play(HalleyContent.ROCHE_GROAN.get(), sky, 0.6F, 0.9F + this.random.nextFloat() * 0.1F);
        }
        // 2.0.0 (Adam: the stretch "more cinematic with more sfx"): deeper groans between, a rumble under it all, the
        // roar of it giving way building to the break, and a breath in just before it blows
        if (t == RochePlan.STRETCH_FROM + 60 || t == RochePlan.STRETCH_FROM + 140) {
            this.play(HalleyContent.ROCHE_GROAN.get(), sky, 0.75F, t == RochePlan.STRETCH_FROM + 60 ? 0.7F : 0.8F);
        }
        if (t == RochePlan.STRETCH_FROM + 40) {
            this.play(HalleyContent.MOON_RUMBLE.get(), sky, 0.7F, 0.75F);
        }
        if (t == RochePlan.UNRAVEL - 50) {
            this.play(HalleyContent.MOON_BUILDUP.get(), sky, 0.9F, 0.8F);
        }
        if (t == RochePlan.UNRAVEL - 13) {
            this.play(HalleyContent.MOON_INHALE.get(), sky, 0.9F, 0.8F);
        }
        if (t >= RochePlan.UNRAVEL - 70 && t < RochePlan.UNRAVEL && t % 7 == 0) {
            float near = (t - (RochePlan.UNRAVEL - 70)) / 70.0F;
            this.play(HalleyContent.ROCHE_CRACK.get(), sky, 0.4F + 0.4F * near, 0.85F + 0.3F * near + this.random.nextFloat() * 0.1F);
        }
        if (t == RochePlan.UNRAVEL) {
            this.play(HalleyContent.MOON_SHOCKWAVE.get(), sky, 0.9F, 0.8F);
        }
        if (t == RochePlan.UNRAVEL + 10) {
            this.play(HalleyContent.MOON_DEBRIS.get(), sky, 0.8F, 0.8F);
        }
        if (t == RochePlan.RING_FROM + 20) {
            this.play(HalleyContent.ROCHE_RING.get(), sky, 0.7F, 1.0F);
        }
        // pulled apart: late cracks, like far thunder
        if (t >= RochePlan.STRETCH_FROM && t < RochePlan.GONE && t % 23 == 0) {
            this.play(HalleyContent.ROCHE_CRACK.get(), sky, 0.45F, 0.9F + this.random.nextFloat() * 0.2F);
        }
        if (t == RochePlan.UNRAVEL) {
            this.play(HalleyContent.ROCHE_TEAR.get(), sky, 0.9F, 1.0F);
        }
        for (RochePlan.Impact c : this.plan.impacts()) {
            // the tearing whistle as it comes down
            if (c.tick() - t == (c.main() ? 40 : 24)) {
                this.play(HalleyContent.ROCHE_WHISTLE.get(), c.at(), c.main() ? 1.0F : 0.5F, c.main() ? 0.75F : 1.0F + this.random.nextFloat() * 0.25F);
            }
        }
        // the breath in before the main piece (as Luna's)
        if (t == RochePlan.IMPACT - 13) {
            this.play(HalleyContent.MOON_INHALE.get(), this.plan.target, 1.0F, 0.85F);
        }
        for (int jolt : RochePlan.FROST) {
            if (t == jolt) {
                this.play(HalleyContent.ROCHE_FROST.get(), this.plan.target, 0.8F, 1.0F);
            }
        }
    }

    /** A far fireball out of the ring lands: a late, far thump (looks only on the land). */
    void farLanded(RochePlan.Impact far, Vec3 camera) {
        double d = camera.distanceTo(far.at());
        if (d < 400.0) {
            this.play(HalleyContent.ROCHE_HIT.get(), far.at(), 0.6F, 0.55F + this.random.nextFloat() * 0.1F);
        } else if (d < 1000.0 && far.radius() > 9.0) {
            this.play(HalleyContent.MOON_SHOCKWAVE.get(), far.at(), 0.5F, 0.7F);
        }
    }

    /** A piece lands, on land or in water. */
    void landed(RochePlan.Impact c) {
        Vec3 at = c.at();
        if (c.water()) {
            this.play(net.minecraft.sounds.SoundEvents.GENERIC_SPLASH, at, 1.2F, 0.5F + this.random.nextFloat() * 0.1F);
            this.play(HalleyContent.ROCHE_STEAM.get(), at, 1.0F, 0.75F + this.random.nextFloat() * 0.1F);
            this.play(HalleyContent.ROCHE_HIT.get(), at, 0.5F, 0.8F);
            if (this.plan.heavy(c)) {
                this.play(HalleyContent.ROCHE_IMPACT.get(), at, 0.7F, 1.2F);
            }
            return;
        }
        if (c.main()) {
            this.play(HalleyContent.ROCHE_IMPACT.get(), at, 1.3F, 1.0F);
            this.play(HalleyContent.MOON_SHOCKWAVE.get(), at, 0.7F, 1.1F);
        } else {
            float size = (float) Mth.clamp(c.radius() / 10.0, 0.5, 2.0);
            this.play(HalleyContent.ROCHE_HIT.get(), at, 0.5F + 0.3F * size, 1.25F - 0.2F * size);
            if (this.plan.heavy(c)) {
                // a heavy piece: the main piece's boom, smaller and higher, and a shock wave under it
                this.play(HalleyContent.ROCHE_IMPACT.get(), at, 0.85F, 1.15F + this.random.nextFloat() * 0.1F);
                this.play(HalleyContent.MOON_SHOCKWAVE.get(), at, 0.55F, 1.2F);
            } else if (this.plan.middling(c)) {
                this.play(HalleyContent.ROCHE_IMPACT.get(), at, 0.5F, 1.35F + this.random.nextFloat() * 0.1F);
            }
        }
        this.play(HalleyContent.MOON_DEBRIS.get(), at, c.main() ? 0.9F : 0.4F, 0.9F + this.random.nextFloat() * 0.2F);
        this.play(HalleyContent.ROCHE_STEAM.get(), at, c.main() ? 0.8F : 0.35F, 0.9F + this.random.nextFloat() * 0.2F);
    }

    // ---- Helpers. --------------------------------------------------------------------------------------------------

    /** {@code volume} as for the addon's other skills' sounds: heard far off, falling off with distance. */
    private void play(SoundEvent event, Vec3 at, float volume, float pitch) {
        float speed = Mth.clamp(this.fx.host.speed(), 0.5F, 2.0F);
        SoundInstance sound = new SimpleSoundInstance(event.getLocation(), SoundSource.PLAYERS, volume * 16.0F, Mth.clamp(pitch * speed, 0.5F, 2.0F),
            SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR, at.x, at.y, at.z, false);
        Minecraft.getInstance().getSoundManager().play(sound);
    }
}
