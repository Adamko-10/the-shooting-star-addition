package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1201.api.NetApi;
import cyou.rimuru.rimulib.mc1201.skill.Skill;
import cyou.rimuru.rimulib.mc1201.skill.SkillSet;
import cyou.rimuru.shootingstardemo.mc1201.magic.Casting;
import dev.ss05.halley.CastTuning;
import dev.ss05.halley.HalleyAddon;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * A strike running on the server. The Shooting Star 1.5.0's spell engine only runs its own skills, so Halley and Luna
 * run here, the way its engine ran them: a clock at the remote's speed slider, the caster looked up every tick, the
 * effect packet sent at the start to everyone near the target.
 */
abstract class Spell {
    private static final List<Spell> ACTIVE = new ArrayList<>();

    final Skill skill;
    final ServerLevel level;
    final UUID casterId;
    final Vec3 origin;
    final Vec3 target;
    final long seed;
    private final CastTuning tuning;
    private final float yaw;
    protected ServerPlayer caster;
    /** The entity named as the caster in the effect packet. */
    private final int fxCaster;
    protected int age;
    private double clock;

    Spell(Skill skill, ServerPlayer caster, Vec3 target, long seed, CastTuning tuning) {
        this.skill = skill;
        this.level = caster.serverLevel();
        this.casterId = caster.getUUID();
        this.caster = caster;
        this.fxCaster = caster.getId();
        this.origin = caster.position();
        this.target = target;
        this.seed = seed;
        this.tuning = tuning;
        this.yaw = caster.getYRot();
    }

    /**
     * A strike nobody cast (a random solar flare): it has no caster (nobody is warded, none of its spells counts as a
     * player's), {@code near} only stands in for one in the effect packet; its clock starts at {@code startTick}.
     */
    Spell(Skill skill, ServerPlayer near, Vec3 target, long seed, CastTuning tuning, int startTick) {
        this.skill = skill;
        this.level = near.serverLevel();
        this.casterId = UUID.randomUUID();
        this.caster = null;
        this.fxCaster = near.getId();
        this.origin = target;
        this.target = target;
        this.seed = seed;
        this.tuning = tuning;
        this.yaw = near.getYRot();
        this.age = startTick;
        this.clock = startTick;
    }

    protected abstract void onTick(int t);

    protected abstract boolean finished();

    /** Rides along in the effect packet (the strike's sizes), so clients film the same strike. */
    protected abstract int[] fxTargets();

    protected abstract void onEnd();

    /** Whether the strike's work on the land that can be done now is done (its effects may run on after it). */
    protected abstract boolean worldDone();

    /** How far from the mark the strike hurts anything (its effect is sent at least this far, so nobody is hit unseen). */
    protected abstract double reach();

    /** The row its effect is sent as (a family's variant: the family's row). */
    protected Skill fxSkill() {
        return this.skill;
    }

    /** Extra effect flags (a family's second variant: {@link StrikeFx#FLAG_VARIANT_B}). */
    protected int fxFlags() {
        return 0;
    }

    /**
     * Once every server tick, after the plan's ticks due (whatever the speed slider: work kept to a budget a tick, or
     * done every so many world ticks, goes here; Codex C17, C20). {@code t} is the plan's last tick run.
     */
    protected void onServerTick(int t) {
    }

    /**
     * What a player who comes into range while the strike is on its way is sent in {@link #fxTargets}'s place, or null: nothing
     * (2026-12-17, Fable, C3: the Proxima CME is 71 seconds on its way, so someone may well walk into a strike they were never shown).
     */
    protected int[] lateTargets() {
        return null;
    }

    /**
     * Whether this player's game can start this strike part-way, so that {@link #lateTargets} may go to them. The skills whose
     * late start came with 2.0.1 ask {@link #knowsLateStart}: an older game would play the whole strike from its first tick.
     */
    protected boolean lateFor(ServerPlayer player) {
        return true;
    }

    /** Whether this player's addon is 2.0.1 or newer: only then do both sides speak the same version of our settings channel. */
    protected static boolean knowsLateStart(ServerPlayer player) {
        return dev.ss05.halley.net.AddonNetwork.remotePresent(player.connection.connection);
    }

    /** Who has been sent this strike's effect and is still in its world. */
    private final java.util.Set<ServerPlayer> told = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    /**
     * A player has changed world, so their game may have dropped what it drew: the strikes of the world they are in now are sent to
     * them again. ({@link #tellLate} looks only once a second: out and back between two looks, it saw nobody leave.)
     */
    static void forget(ServerPlayer player) {
        for (Spell spell : ACTIVE) {
            spell.told.remove(player);
        }
    }

    private void tellLate() {
        int[] late = this.lateTargets();
        if (late == null) {
            return;
        }
        // (someone who left this world, died or came back lost what their game drew: they are told again)
        this.told.retainAll(this.level.players());
        this.send(late, (everyone(this.casterId) ? StrikeFx.FLAG_FOR_EVERYONE : 0) | this.fxFlags(), true);
    }

    private void send(int[] targets, int flags, boolean late) {
        StrikeFx fx = new StrikeFx(SkillSet.indexOf(this.fxSkill()), this.fxCaster, this.origin, this.target, this.yaw, this.seed, targets,
            flags, this.tuning.power(), this.tuning.speed());
        // as far as the built-in skills' effects reach, or further when this strike hurts further (a big strike)
        double range = Math.max(512.0, this.reach() + 64.0);
        for (ServerPlayer player : this.level.players()) {
            if (!this.told.contains(player) && player.distanceToSqr(this.target) <= range * range && NetApi.canSend(player, StrikeFx.PACKET)
                && (!late || this.lateFor(player))) {
                NetApi.send(player, fx);
                this.told.add(player);
            }
        }
    }

    /** The plan's tick at this clock tick (Luna's Epic mode slows part of its plan; see MoonPlan.warp). */
    protected double planClock(double clock) {
        return clock;
    }

    private boolean tick() {
        this.caster = this.level.getServer().getPlayerList().getPlayer(this.casterId);
        if (this.caster != null && this.caster.level() != this.level) {
            this.caster = null;
        }
        int due = (int) Math.floor(this.planClock(this.clock));
        while (this.age <= due && !this.finished()) {
            this.onTick(this.age);
            this.age++;
        }
        if (!this.finished()) {
            this.onServerTick(this.age - 1);
            if (this.level.getServer().getTickCount() % 20 == 0) {
                this.tellLate();
            }
        }
        this.clock += this.tuning.speed();
        return this.finished();
    }

    static void start(Spell spell) {
        ACTIVE.add(spell);
        spell.send(spell.fxTargets(), (everyone(spell.casterId) ? StrikeFx.FLAG_FOR_EVERYONE : 0) | spell.fxFlags(), false);
    }

    /** Whether the caster plays their films for everyone near (the remote's menu, "Play for everyone"). */
    private static boolean everyone(UUID caster) {
        try {
            return Casting.a(caster);
        } catch (LinkageError | RuntimeException unknown) {
            return false;
        }
    }

    /** Whether a strike of this skill by this caster is still working on the land (Stellar Convergence's finale waits for it). */
    static boolean busy(Skill skill, UUID caster) {
        for (Spell spell : ACTIVE) {
            if (spell.skill == skill && spell.casterId.equals(caster) && !spell.worldDone()) {
                return true;
            }
        }
        return false;
    }

    /** Whether a strike of this skill by this caster is still within its first {@code ticks} (on its way, not finishing its land). */
    static boolean onItsWay(Skill skill, UUID caster, int ticks) {
        for (Spell spell : ACTIVE) {
            if (spell.skill == skill && spell.casterId.equals(caster) && spell.age <= ticks) {
                return true;
            }
        }
        return false;
    }

    static boolean running(Skill skill, UUID caster) {
        return find(skill, caster) != null;
    }

    /** The running strike for this skill and caster, or null (the test harness reads its origin/target/seed back). */
    static Spell find(Skill skill, UUID caster) {
        for (Spell spell : ACTIVE) {
            if (spell.skill == skill && spell.casterId.equals(caster)) {
                return spell;
            }
        }
        return null;
    }

    static void tickAll() {
        for (Spell spell : List.copyOf(ACTIVE)) {
            boolean done;
            try {
                done = spell.tick();
            } catch (RuntimeException | LinkageError failed) {
                // LinkageError: a RimuLib update changed something we call outside its public API
                HalleyAddon.LOG.error("{} failed and was stopped", spell.skill.id(), failed);
                done = true;
            }
            if (done) {
                ACTIVE.remove(spell);
                try {
                    spell.onEnd();
                } catch (RuntimeException | LinkageError failed) {
                    HalleyAddon.LOG.error("{} failed while ending", spell.skill.id(), failed);
                }
            }
        }
    }

    static void clear() {
        ACTIVE.clear();
    }
}
