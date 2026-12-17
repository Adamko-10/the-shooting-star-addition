package dev.ss05.halley.compat.tss;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.ProximaCmeParams;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.world.ProximaCmeStrike;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** <b>FABLE'S FILE.</b> SA-04B running as one of the addon's spells (2026-12-17, task C3). All the behaviour is in {@link ProximaCmeStrike}. */
final class ProximaCmeSpell extends Spell {
    /** How long the spell may run on past its timeline to finish its work on loaded land: five minutes of it. */
    private static final int MAX_EXTRA = 6000;

    private final ProximaCmeStrike strike;

    ProximaCmeSpell(ServerPlayer caster, Vec3 target, long seed, ProximaCmeParams params, CastTuning tuning) {
        super(TssLink.PROXIMA_CME, caster, target, seed, tuning);
        this.strike = new ProximaCmeStrike(this.level, new ProximaCmePlan(this.target, seed, params), caster, tuning);
    }

    @Override
    protected void onTick(int t) {
        this.strike.tick(t, this.caster);
    }

    @Override
    protected void onServerTick(int t) {
        this.strike.serverTick(t);
    }

    @Override
    protected boolean finished() {
        int extra = this.age - ProximaCmePlan.DURATION;
        return extra > 0 && (this.strike.worldDone() || extra > MAX_EXTRA);
    }

    /** The strike's sizes and the caster's bearing ride along in the effect packet, so that clients draw the same strike. */
    @Override
    protected int[] fxTargets() {
        return this.strike.plan().params.encode();
    }

    @Override
    protected int[] lateTargets() {
        return this.age < ProximaCmePlan.IMPACT + 200 ? this.strike.plan().params.encodeLate(this.age) : null;
    }

    /** It is seen from much further off than it burns: a red star, a gate half a kilometre up, a pillar. */
    @Override
    protected double reach() {
        return Math.max(2000.0, this.strike.plan().params.scorchRadius() * 1.25);
    }

    @Override
    protected cyou.rimuru.rimulib.mc1211.skill.Skill fxSkill() {
        return TssLink.SA04;
    }

    @Override
    protected int fxFlags() {
        return StrikeFx.FLAG_VARIANT_B;
    }

    @Override
    protected boolean worldDone() {
        return this.strike.worldDone();
    }

    @Override
    protected void onEnd() {
        this.strike.end();
    }
}
