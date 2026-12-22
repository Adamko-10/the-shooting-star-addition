package dev.ss05.halley.compat.tss;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.world.JumboStrike;
import net.minecraft.server.level.ServerPlayer;

/**
 * SA-03B running as one of the addon's spells (see {@link Spell}); all the behaviour is in {@link JumboStrike}. It is
 * held past its timeline for as long as JuMBO is frozen in time, until a choice (or the time-out) and its passing end it.
 */
final class JumboSpell extends Spell {
    private final JumboStrike strike;

    JumboSpell(ServerPlayer caster, long seed, CastTuning tuning) {
        super(TssLink.JUMBO, caster, caster.position(), seed, tuning);
        this.strike = new JumboStrike(this.level, caster, seed, tuning.power());
    }

    @Override
    protected void onTick(int t) {
        this.strike.tick(t, this.caster);
    }

    @Override
    protected void onServerTick(int t) {
        this.strike.serverTick();
    }

    @Override
    protected boolean finished() {
        return this.strike.done();
    }

    @Override
    protected int[] fxTargets() {
        return new int[0];
    }

    /** In the late effect packet's int array (read on the client by JumboFxAdapter.startedLate): the plan tick, then the caster's entity. */
    private static final int LATE_TICK = 0;
    private static final int LATE_CASTER = 1;
    /** In the caster's place when they are not in this world now: the client keeps the entity the cast named. */
    private static final int CASTER_AWAY = -1;

    /**
     * Whoever comes into its world while JuMBO is on its way or held (a login, another world's portal, a respawn) is sent
     * the cast's effect again with the plan tick it is at, so their game shows the giant coming, the storm and the wind
     * from there on. That tick is {@code age}, the next tick of the plan this spell runs: the clock the cast's own effect
     * counts on every client (ticks since the cast at the remote's speed slider, running on past the lock while it is
     * held), so a game that starts there stays in step with the others at any slider speed. The caster's entity goes
     * along as it is now (it is a new one after they log in again).
     *
     * <p>Nothing once it is passing or gone: the state packet says where JuMBO is then, and the push has its own effect.
     * (Let pass by command before the lock, it still counts as on its way here until the plan reaches the lock: a game
     * that comes then gets what the games that were there still show.)
     */
    @Override
    protected int[] lateTargets() {
        boolean held = this.strike.held();
        // (JumboStrike does not say "on its way" itself: not held, not gone, and the plan not yet past the lock)
        boolean onItsWay = !held && !this.strike.done() && this.age <= JumboPlan.LOCK;
        if (!held && !onItsWay) {
            return null;
        }
        int[] late = new int[2];
        late[LATE_TICK] = this.age;
        late[LATE_CASTER] = this.caster != null ? this.caster.getId() : CASTER_AWAY;
        return late;
    }

    /** A 2.0.0 game doesn't read the tick in the late packet: it would start JuMBO over, minutes behind the world. */
    @Override
    protected boolean lateFor(ServerPlayer player) {
        return knowsLateStart(player);
    }

    @Override
    protected cyou.rimuru.rimulib.mc1211.skill.Skill fxSkill() {
        return TssLink.SA03;
    }

    @Override
    protected int fxFlags() {
        return StrikeFx.FLAG_VARIANT_B;
    }

    /** It carves nothing (the stripped leaves go as they are painted). */
    @Override
    protected boolean worldDone() {
        return true;
    }

    /** Its giant fills the sky for everyone in the world. */
    @Override
    protected double reach() {
        return 1.0E7;
    }

    @Override
    protected void onEnd() {
        this.strike.end();
    }
}
