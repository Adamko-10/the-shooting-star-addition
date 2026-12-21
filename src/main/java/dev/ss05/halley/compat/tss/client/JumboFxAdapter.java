package dev.ss05.halley.compat.tss.client;

import cyou.rimuru.rimulib.mc1211.api.SkillApi;
import cyou.rimuru.rimulib.mc1211.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.mc1211.client.cinematic.Subject;
import cyou.rimuru.rimulib.mc1211.client.render.ScreenFx;
import cyou.rimuru.shootingstardemo.mc1211.client.fx.FxManager;
import cyou.rimuru.shootingstardemo.mc1211.client.fx.Frame;
import cyou.rimuru.shootingstardemo.mc1211.client.fx.SpellFx;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.jumbo.JumboFx;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.compat.tss.StrikeFx;
import dev.ss05.halley.compat.tss.TssLink;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03B's effects as one of The Shooting Star's spell effects: it ticks and draws its screen effects there. While
 * JuMBO is held in time it never runs out (The Shooting Star reads the duration every tick).
 */
final class JumboFxAdapter extends SpellFx {
    private final JumboFx fx;
    // 2026-12-12 (Fable, J1: JuMBO's film): the film's subject and the strike's seed are kept for the film
    // (JumboCutscene, StarClientBridge.renderFilmHud). The subject is the very one the effect's own host asks
    // RimuLib's director about below, so the film's clock and the effect's can never be about two subjects.
    private final Subject subject;
    private final long seed;
    /** 2026-12-16 (Fable, L1): made for the push alone ({@link #late}): its clock is then JuMBO's own, not since it was made. */
    private final boolean late;

    /**
     * The effect for a player who was not there for the strike (joined while JuMBO was held): as if it had run all along,
     * so the push, its light, its sounds and its film's picture are there for them too.
     */
    static JumboFxAdapter late() {
        Vec3 at = JumboState.pushAt();
        return new JumboFxAdapter(new StrikeFx(SkillApi.index(TssLink.SA03), JumboState.pusher(), at, at, JumboState.pushYaw(), 0L,
            new int[0], StrikeFx.FLAG_VARIANT_B, 1.0F, 1.0F), true);
    }

    JumboFxAdapter(StrikeFx strike) {
        this(strike, false);
    }

    private JumboFxAdapter(StrikeFx strike, boolean late) {
        super(StarClientBridge.payload(strike));
        this.late = late;
        Subject subject = FxSubject.of(this);
        this.subject = subject;
        this.seed = strike.seed();
        this.fx = new JumboFx(new MoonFx.Host() {
            @Override
            public float filmWeight() {
                return CutsceneDirector.weight(subject);
            }

            @Override
            public float filmTime(float partial) {
                return CutsceneDirector.time(subject, partial);
            }

            @Override
            public float clock(float partial) {
                return JumboFxAdapter.this.late ? (float) (JumboPlan.LOCK + JumboState.sinceLock()) : JumboFxAdapter.this.time(partial);
            }

            @Override
            public float speed() {
                return JumboFxAdapter.this.speed;
            }

            @Override
            public void shake(Vec3 source, float amount, double range) {
                FxManager.shake(source, amount, range);
            }

            @Nullable
            @Override
            public SoundEvent remoteSound(boolean press) {
                return BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath("shooting_star_demo", press ? "star_press" : "star_arm"));
            }
        }, strike.casterId(), strike.target(), strike.seed());
    }

    JumboFx jumbo() {
        return this.fx;
    }

    /** The film's subject: the caster, the strike's target and the way they faced. */
    Subject subject() {
        return this.subject;
    }

    /** The remote's speed slider for this cast: the film's clock runs at it too. */
    float filmSpeed() {
        return this.speed;
    }

    /**
     * The film's own clock, in the strike's ticks (NaN when no film plays for this strike: films off, held back by
     * Stellar Convergence, or another player's cast that is not played for everyone or is beyond this client's render
     * distance). JumboFx keeps its host to itself, so the film's HUD and space scene are handed these two numbers by
     * StarClientBridge.renderFilmHud.
     */
    float filmTime(float partial) {
        return CutsceneDirector.time(this.subject, partial);
    }

    /** How much of the view the film holds, 0 to 1. */
    float filmWeight() {
        return CutsceneDirector.weight(this.subject);
    }

    /** The strike's seed: the storyboard finds the fissures with it, as the world does. */
    long seed() {
        return this.seed;
    }

    @Override
    // The Shooting Star's tick (1.6.0 added the Minecraft argument; the name isn't mapped)
    public void liiillli1l(Minecraft minecraft, ClientLevel level, int t) {
        this.fx.tick(Minecraft.getInstance(), level, this.late ? (int) (JumboPlan.LOCK + JumboState.sinceLock()) : t);
    }

    @Override
    public int duration() {
        // (the push's own effect, made for a player who came after the cast, has nothing left once JuMBO is gone: its clock
        // would stand at the lock's tick, flash and shake, until the cast's whole length had passed in its own ticks)
        return this.fx.keep() ? Integer.MAX_VALUE : this.late ? 0 : JumboPlan.DURATION;
    }

    @Override
    public void onRemoved() {
        this.fx.removed();
    }

    /** Its giant fills the sky for everyone in the world. */
    @Override
    public double range() {
        return 1.0E7;
    }

    @Override
    public void screen(Frame frame, ScreenFx screen) {
        this.fx.screen(new MoonFxAdapter.Screen(screen), Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
    }
}
