package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1211.api.NetApi;
import dev.ss05.halley.CastTuning;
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

    /**
     * A player entering a world (logging in, changing dimension, respawning) while a JuMBO runs in it: sent the strike
     * and the plan tick it is at, so their game shows the giant on its way and the wind (Codex C6: only the cast's packet
     * made the effect, so a late joiner had the frozen sky but no approach, no wind). Their game skips a strike it
     * already shows.
     */
    static void joined(ServerPlayer player) {
        for (Spell spell : Spell.all()) {
            if (spell instanceof JumboSpell && spell.level == player.serverLevel() && !spell.finished()
                && NetApi.canSend(player, JumboJoinFx.PACKET)) {
                NetApi.send(player, new JumboJoinFx(spell.lateFx(), spell.nextTick()));
            }
        }
    }
}
