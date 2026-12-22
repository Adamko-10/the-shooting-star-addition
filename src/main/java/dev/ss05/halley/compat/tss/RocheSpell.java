package dev.ss05.halley.compat.tss;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.RocheParams;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.world.RocheStrike;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** SA-03A running as one of the addon's spells (see {@link Spell}). All the behaviour is in {@link RocheStrike}. */
final class RocheSpell extends Spell {
    /** How long the spell may run on past its timeline to finish its work on loaded land: five minutes of it. */
    private static final int MAX_EXTRA = 6000;

    private final RocheStrike strike;

    RocheSpell(ServerPlayer caster, Vec3 target, long seed, RocheParams params, CastTuning tuning) {
        super(TssLink.ROCHE, caster, target, seed, tuning);
        this.strike = new RocheStrike(this.level, new RochePlan(this.target, seed, params), caster, tuning);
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
        int extra = this.age - RochePlan.DURATION;
        return extra > 0 && (this.strike.worldDone() || extra > MAX_EXTRA);
    }

    /** The strike's sizes and its small craters' places ride along in the effect packet, so clients draw the same strike. */
    @Override
    protected int[] fxTargets() {
        return this.strike.plan().params.encode();
    }

    /**
     * Whoever comes into its world or its range while it runs (a login, a portal, a respawn, on foot) is sent the cast's
     * effect again with the plan's tick it is at, so their game shows the ice world, its pieces and the falls from there on.
     * That tick is {@code age}, the next one this spell runs: it counts at the remote's speed slider, as every client's
     * effect does. Nothing once the ring is handed over: all that is left to see then is the ring, which
     * world/RocheRingSky tells them of.
     */
    @Override
    protected int[] lateTargets() {
        return this.age < RochePlan.RING_KEPT ? this.strike.plan().params.encodeLate(this.age) : null;
    }

    /** A 2.0.0 game doesn't read the tick in the late packet: it would play the whole strike from its start. */
    @Override
    protected boolean lateFor(ServerPlayer player) {
        return knowsLateStart(player);
    }

    /**
     * Everyone in its world: its ice world, the break-up and the ring fill the whole sky, as JuMBO does (it was 1,500 blocks, or
     * as far as its pieces and its frost reach). What only those near the mark see and hear is up to their game: the film, the
     * music, the landings.
     */
    @Override
    protected double reach() {
        return 1.0E7;
    }

    @Override
    protected cyou.rimuru.rimulib.mc1211.skill.Skill fxSkill() {
        return TssLink.SA03;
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
