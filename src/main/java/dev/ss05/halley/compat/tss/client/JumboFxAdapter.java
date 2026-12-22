package dev.ss05.halley.compat.tss.client;

import cyou.rimuru.rimulib.api.SkillApi;
import cyou.rimuru.rimulib.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.client.cinematic.Subject;
import cyou.rimuru.rimulib.client.render.ScreenFx;
import cyou.rimuru.shootingstardemo.client.fx.FxManager;
import cyou.rimuru.shootingstardemo.client.fx.Frame;
import cyou.rimuru.shootingstardemo.client.fx.SpellFx;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.jumbo.JumboFx;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.compat.tss.StrikeFx;
import dev.ss05.halley.compat.tss.TssLink;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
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
    /**
     * Made for the push alone ({@link #pushOnly()}), with no strike behind it: its clock is then JuMBO's own (the lock's
     * tick and the world ticks since), not the ticks since it was made. Not to be mixed up with {@link #startTick}.
     */
    private final boolean pushOnly;
    /**
     * The plan tick the strike was at when this effect began here: 0 for a cast (and for the push-only effect, whose
     * clock is not its own); later for a player who came into JuMBO's world while it was on its way or held
     * ({@link #startedLate}). The Shooting Star counts every effect's ticks from 0, so the strike's clock is its count plus this.
     */
    private final int startTick;

    /** In a late effect packet's int array (written by JumboSpell.lateTargets; a cast's array is empty): the plan tick, then the caster's entity. */
    private static final int LATE_TICK = 0;
    private static final int LATE_CASTER = 1;

    /**
     * The push's own effect, for a player who has no effect of the strike when REPEL is pressed (they came while JuMBO
     * was already passing, or their game lost the strike's effect): it draws the push, its light, its sounds and its
     * film's picture, and nothing of the strike before it.
     */
    static JumboFxAdapter pushOnly() {
        Vec3 at = JumboState.pushAt();
        return new JumboFxAdapter(new StrikeFx(SkillApi.index(TssLink.SA03), JumboState.pusher(), at, at, JumboState.pushYaw(), 0L,
            new int[0], StrikeFx.FLAG_VARIANT_B, 1.0F, 1.0F), true, 0);
    }

    /** The plan tick a JuMBO effect packet starts at: 0 for a cast, the strike's tick for a player who came after it. */
    static int startTick(StrikeFx strike) {
        int[] late = strike.targets();
        return late != null && late.length > LATE_TICK ? Math.max(0, late[LATE_TICK]) : 0;
    }

    /**
     * The strike's whole effect for a player who came into JuMBO's world after the cast, begun at the plan tick the
     * server says it is at: from there on it is the cast's effect (the giant coming, the storm, the lock, the hold, the
     * push, the end). The caster is the entity the server names now, when it names one (theirs is a new one after they
     * log in again); The Shooting Star is handed the packet as a cast's, with no int array.
     */
    static JumboFxAdapter startedLate(StrikeFx strike) {
        int[] late = strike.targets();
        int caster = late.length > LATE_CASTER && late[LATE_CASTER] >= 0 ? late[LATE_CASTER] : strike.casterId();
        return new JumboFxAdapter(new StrikeFx(strike.skill(), caster, strike.origin(), strike.target(), strike.yaw(), strike.seed(),
            new int[0], strike.flags(), strike.power(), strike.speed()), false, startTick(strike));
    }

    JumboFxAdapter(StrikeFx strike) {
        this(strike, false, 0);
    }

    private JumboFxAdapter(StrikeFx strike, boolean pushOnly, int startTick) {
        super(StarClientBridge.payload(strike));
        this.pushOnly = pushOnly;
        this.startTick = startTick;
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
                return JumboFxAdapter.this.pushOnly ? (float) (JumboPlan.LOCK + JumboState.sinceLock())
                    : JumboFxAdapter.this.time(partial) + JumboFxAdapter.this.startTick;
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
                return BuiltInRegistries.SOUND_EVENT.get(Identifier.fromNamespaceAndPath("shooting_star_demo", press ? "star_press" : "star_arm")).map(net.minecraft.core.Holder::value).orElse(null);
            }
        }, strike.casterId(), strike.target(), strike.seed(), startTick > 0);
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
        this.fx.tick(Minecraft.getInstance(), level, this.pushOnly ? (int) (JumboPlan.LOCK + JumboState.sinceLock()) : t + this.startTick);
    }

    @Override
    public int duration() {
        // (the push's own effect, made for a player who came after the cast, has nothing left once JuMBO is gone: its clock
        // would stand at the lock's tick, flash and shake, until the cast's whole length had passed in its own ticks.
        // The Shooting Star compares this with the effect's own count, which began at 0 even when the strike was already
        // at startTick: what is left of the cast's length then, nothing if it began past its end)
        return this.fx.keep() ? Integer.MAX_VALUE : this.pushOnly ? 0 : Math.max(0, JumboPlan.DURATION - this.startTick);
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
        this.fx.screen(new MoonFxAdapter.Screen(screen), Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
    }
}
