package dev.ss05.halley.compat.tss;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.ProximaParams;
import dev.ss05.halley.ProximaPlan;
import dev.ss05.halley.world.ProximaStrike;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** SA-04 running as one of the addon's spells (see {@link Spell}). All the behaviour is in {@link ProximaStrike}. */
final class ProximaSpell extends Spell {
    /** How long the spell may run on past its timeline to finish its work on loaded land: five minutes of it. */
    private static final int MAX_EXTRA = 6000;

    private final ProximaStrike strike;

    ProximaSpell(ServerPlayer caster, Vec3 target, long seed, ProximaParams params, CastTuning tuning) {
        super(TssLink.PROXIMA, caster, target, seed, tuning);
        this.strike = new ProximaStrike(this.level, new ProximaPlan(this.target, seed, params), caster, tuning);
    }

    /** A random solar flare near {@code near} (nobody cast it; it starts at the flash). */
    ProximaSpell(ServerPlayer near, Vec3 target, long seed, ProximaParams params, CastTuning tuning, boolean natural) {
        super(TssLink.PROXIMA, near, target, seed, tuning, params.startTick());
        this.strike = new ProximaStrike(this.level, new ProximaPlan(this.target, seed, params), null, tuning);
    }

    @Override
    protected void onTick(int t) {
        this.strike.tick(t, this.caster);
    }

    @Override
    protected boolean finished() {
        int extra = this.age - ProximaPlan.DURATION;
        return extra > 0 && (this.strike.worldDone() || extra > MAX_EXTRA);
    }

    /** 2026-12-17 (Fable, C3): the flare is SA-04's first variant, so its effect goes out as that row's. */
    @Override
    protected cyou.rimuru.rimulib.mc1211.skill.Skill fxSkill() {
        return TssLink.SA04;
    }

    /** The flare's sizes ride along in the effect packet's int array, so clients draw the same strike. */
    @Override
    protected int[] fxTargets() {
        return this.strike.plan().params.encode();
    }

    /** The flash burns out to 1.25 scorch radii, the shock wave runs out to its own reach. */
    @Override
    protected double reach() {
        ProximaPlan plan = this.strike.plan();
        return Math.max(plan.params.scorchRadius() * 1.25, plan.waveReach());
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
