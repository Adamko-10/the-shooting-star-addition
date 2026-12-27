package dev.ss05.halley.world;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboConfig;
import dev.ss05.halley.JumboPass;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.compat.StarBridge;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * SA-03B JuMBO, part 1, on the server (docs/2.0.0-PLAN.md; the timeline is {@link JumboPlan}): the sky lurches and
 * stops (the overworld's day runs on a little, then the day cycle is switched off for the whole server), the wind from
 * the west pushes creatures east and strips the land round the caster in three jolts, and at the TIME LOCK JuMBO is
 * held, frozen, until someone picks LET IT PASS? (or UNPAUSE?: the crash, stage 4) or the time-out passes.
 *
 * <p>Only one JuMBO is in a server at a time ({@link #live()}). The day cycle's old value is kept in a game rule of
 * ours, {@link #DAY_WAS}, which is saved in level.dat together with the day cycle's own rule (Codex C11: a separate
 * file could reach the disk at another moment), so if the server stops or crashes while JuMBO is held, it is put back
 * the next time the server runs.
 *
 * <p>The jolts and the wind keep to where JuMBO was called (Codex C21: a caster who respawned far off took them along),
 * the wind works once a server tick whatever the speed slider (C17), and each jolt goes through the land ring by ring
 * as it works, never listing it all first (C18).
 *
 * <p>2026-12-01 (Adam: "the destruction to span at least 30 chunks in every direction"; his shockwave test had two
 * "Can't keep up" of 2 s at the first blast): reach 480, and a blast's whole work a tick (reading the land and
 * painting what changed, which relights and resends each chunk) keeps to one budget, nearest first. A new blast starts
 * again from the middle (each blast takes all the earlier ones took, and more), and the chunks in reach that weren't
 * loaded when the last blast went by are stripped quietly as they load (nothing flung), so the storm's mark covers the
 * whole reach however far the render distance goes.
 */
public final class JumboStrike {
    private enum Phase { RUNNING, HELD, PASSING, DONE }

    /** The day cycle's value before JuMBO stopped it: 0 none held, 1 it was off, 2 it was on. */
    @Nullable
    private static GameRules.Key<GameRules.IntegerValue> DAY_WAS;

    @Nullable
    private static JumboStrike live;
    /** Whether the saved data has been checked since the server started (a JuMBO cut off by a stop puts the day back). */
    private static boolean checked;

    private final ServerLevel level;
    private final UUID caster;
    private final Vec3 origin;
    private final long seed;
    private final JumboConfig.Tuning config;
    private final double reach;
    private Phase phase = Phase.RUNNING;
    private long dayAtLurch;
    private long lockedAt;
    private long passAt;
    private long dayAtPass;
    /** 2026-12-16 (Fable, L1), the push (see {@link dev.ss05.halley.JumboPass}): from a held JuMBO only. */
    private boolean pushed;
    /** Whether its film plays: someone pressed L (not when the time-out passed). */
    private boolean passFilm;
    private int pusher = -1;
    private Vec3 pushAt = Vec3.ZERO;
    private float pushYaw;
    private boolean pushDone;
    /** 2026-12-18 (Fable, round 5): the wave coming back round after the push, on the land (JumboEcho), or null. */
    @Nullable
    private JumboEcho echo;
    /** The jolt under way works ring by ring out from where JuMBO was called: the ring, the place in it, the last ring. */
    private int ring = -1;
    private int ringStep;
    private int rings;
    private int jolt = -1;
    private int stripped;
    /** Blocks flung as falling blocks in the jolt under way, and trees heard breaking (each capped a jolt). */
    private int flung;
    private int cracked;
    /** Ground blocks torn up and flung in the jolt under way (2.0.0, his pick "Ground torn up"). */
    private int torn;
    /** The next dry lightning bolt in the storm, in world ticks (his pick "Lightning in the storm"). */
    private long nextBolt;
    /** A jolt this server tick (its gust pushes harder). */
    private boolean joltPush;
    /** The plan's tick last run (the wind works from it). */
    private int planTick;
    /** A blast's work a tick, reading and painting together (2026-12-01; was 10 ms of reading, the painting on top). */
    // 2026-12-04 (Adam: "3x more destruction"): 10 ms (was 8), the first blast (the shockwave) 14 ms
    private static final long BUDGET_NS = 10_000_000L;
    private static final long FIRST_BUDGET_NS = 14_000_000L;
    /** The same for the chunks stripped as they load after the last blast. */
    private static final long LOAD_BUDGET_NS = 4_000_000L;
    /** What painting one chunk costs (relit and resent), learned as it goes. */
    private double paintNs = 400_000.0;
    /** The walk under way: its ticks and its slowest tick (logged). */
    private int walkTicks;
    private long worstNs;
    /** Stripping a chunk as it loads after the last blast: nothing flung, dropped or heard. */
    private boolean quiet;
    /** Chunks in reach not loaded when the last blast went by: stripped as they load. */
    private final LongOpenHashSet unloaded = new LongOpenHashSet();
    private int unloadedDone;
    /** Strikes over with chunks still to strip as they load. */
    private static final java.util.List<JumboStrike> AFTER = new java.util.ArrayList<>();
    /** Tornadoes, fissures, the tide surge and the stampede (2026-12-03, the rework). */
    private final JumboStorm storm;
    /** The tick's shared budget for the world work, and the flung blocks falling (2026-12-08 round 5). */
    private final JumboLoad load = new JumboLoad();
    /** Mountain blocks torn off in the jolt under way, flung as falling blocks, and chunks heard breaking off. */
    private int mountainFlung;
    private int mountainTorn;
    private int mountainHeard;

    public JumboStrike(ServerLevel level, ServerPlayer caster, long seed, float power) {
        this.level = level;
        this.caster = caster.getUUID();
        this.origin = caster.position();
        this.seed = seed;
        // (with griefing off JuMBO comes, blows and is held as ever, and leaves every block where it is)
        this.config = dev.ss05.halley.Griefing.allowed(level) ? JumboConfig.tuning() : JumboConfig.tuning().sparing();
        this.reach = Math.max(0.0, this.config.windReach() * Mth.clamp(power, 0.1F, 10.0F));
        this.storm = new JumboStorm(level, this.caster, this.origin, seed, this.reach, this.config, this.load);
        live = this;
    }

    /** The JuMBO in this server, if one is on its way or held. */
    @Nullable
    public static JumboStrike live() {
        return live;
    }

    public boolean held() {
        return this.phase == Phase.HELD;
    }

    /** Whether its two choices are open (from {@link JumboPlan#ROWS}, a little after the freeze; Codex C2). */
    public boolean choosable() {
        return this.phase == Phase.HELD && this.level.getGameTime() - this.lockedAt >= JumboPlan.ROWS - JumboPlan.LOCK;
    }

    /** Called once as the mod is made: our game rule. */
    public static void registerRule() {
        if (DAY_WAS == null) {
            DAY_WAS = GameRules.register("shootingStarAdditionJumboDay", GameRules.Category.MISC, GameRules.IntegerValue.create(0));
        }
    }

    public boolean done() {
        return this.phase == Phase.DONE;
    }

    /** World ticks left before it lets itself pass. */
    public int ticksLeft() {
        return this.phase == Phase.HELD
            ? (int) Math.max(0L, this.config.timeOutTicks() - (this.level.getGameTime() - this.lockedAt)) : 0;
    }

    // ---- The clock. ------------------------------------------------------------------------------------------------

    /** The plan's events, at the remote's speed slider. */
    public void tick(int t, @Nullable ServerPlayer caster) {
        this.planTick = t;
        ServerLevel overworld = this.level.getServer().overworld();
        if (this.phase == Phase.RUNNING) {
            if (t == JumboPlan.LURCH) {
                this.dayAtLurch = overworld.getDayTime();
            }
            // the whole sky lurches: the day runs on, slowing, and stops dead
            if (t > JumboPlan.LURCH && t <= JumboPlan.IMPACT) {
                overworld.setDayTime(this.dayAtLurch + Math.round(JumboPlan.LURCH_DAY_TICKS * JumboPlan.lurch(t)));
            }
            if (t == JumboPlan.IMPACT) {
                stopDay(this.level.getServer());
            }
            for (int i = 0; i < JumboPlan.JOLTS.length; i++) {
                if (t == JumboPlan.JOLTS[i]) {
                    this.joltPush = true;
                    this.startJolt(i);
                }
            }
            if (t == JumboPlan.LOCK) {
                this.phase = Phase.HELD;
                this.lockedAt = this.level.getGameTime();
                this.tellAll();
                HalleyAddon.LOG.info("SA-03B JuMBO is held in time; it lets itself pass in {} s unless someone picks a row on the remote.",
                    this.config.timeOutTicks() / 20);
            }
        } else if (this.phase == Phase.HELD) {
            if (this.ticksLeft() <= 0) {
                this.letPass(null);
            }
        } else if (this.phase == Phase.PASSING) {
            long since = this.level.getGameTime() - this.passAt;
            if (this.pushed) {
                this.pushTick(overworld, since);
            } else {
                // as it goes, Earth spins up again: the day slides on a little, then the day cycle is back
                double k = Mth.clamp(since / (double) JumboPlan.DRIFT, 0.0, 1.0);
                overworld.setDayTime(this.dayAtPass + Math.round(JumboPlan.PASS_DAY_TICKS * k * k));
                if (since >= JumboPlan.DRIFT) {
                    restoreDay(this.level.getServer());
                }
            }
            if (since >= Math.max(JumboPlan.DRIFT, JumboPlan.WIND_DIES)) {
                this.end();
            }
        }
    }

    /**
     * Once every server tick: the wind and the jolt under way. The world work shares one budget a tick (2026-12-08 round
     * 5, {@link JumboLoad}): the blast's walk first, then the mountain lumps, then the storm (the sea before the fissures).
     */
    public void serverTick() {
        this.load.begin(this.level.getServer());
        try {
            this.wind(this.planTick);
            this.lightning(this.planTick);
            this.joltPush = false;
            this.strip();
            this.lumpsTick();
            if (this.phase != Phase.DONE) {
                this.storm.tick(this.planTick, this.phase == Phase.RUNNING, this.phase == Phase.RUNNING || this.phase == Phase.HELD);
            }
            // 2026-12-18 (Fable, round 5): the wave coming back round after a push throws the ground about (its own share)
            if (this.phase == Phase.PASSING && this.echo != null) {
                this.echo.tick(this.level.getGameTime() - this.passAt);
            }
            this.stripLoaded();
        } finally {
            this.load.end();
        }
    }

    /** The server is stopping: the sea put back and the flood taken away at once (they are painted, nothing else would). */
    public static void serverStopping() {
        if (live != null) {
            try {
                live.storm.putBack();
            } catch (RuntimeException failed) {
                HalleyAddon.LOG.error("SA-03B JuMBO couldn't put the sea back as the server stopped", failed);
            }
        }
    }

    /**
     * Dry lightning inside the dust storm (2.0.0, his pick "Lightning in the storm"): bolts that only look and sound
     * (visual-only: no fire, no damage, nothing struck), now and then where the wind is full, 40 blocks out or further.
     */
    private void lightning(int t) {
        if (this.reach <= 0.0 || this.phase == Phase.DONE || this.phase == Phase.PASSING || t < JumboPlan.IMPACT) {
            return;
        }
        long now = this.level.getGameTime();
        if (now < this.nextBolt) {
            return;
        }
        // about one every two seconds in the full storm, one every five while it is held (the hard breeze)
        boolean held = this.phase == Phase.HELD;
        this.nextBolt = now + (held ? 60 : 24) + this.level.random.nextInt(held ? 80 : 30);
        double out = Math.min(this.reach, 440.0);
        double r = 40.0 + this.level.random.nextDouble() * Math.max(1.0, out - 40.0);
        double a = this.level.random.nextDouble() * Math.PI * 2.0;
        double x = this.origin.x + Math.cos(a) * r;
        double z = this.origin.z + Math.sin(a) * r;
        if (this.windAt(t, x - this.origin.x) < (held ? 0.3 : 0.6) || !this.level.isLoaded(BlockPos.containing(x, this.origin.y, z))) {
            return;
        }
        int y = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(this.level);
        if (bolt != null) {
            bolt.moveTo(x, y, z);
            bolt.setVisualOnly(true);
            this.level.addFreshEntity(bolt);
        }
    }

    /**
     * 2026-12-16 (Fable, L1): the push, world ticks since L was pressed (dev.ss05.halley.JumboPass). At the push itself the
     * scorched ring and the bald spot in the clouds; later the day slides on by 9 degrees of sky in ten seconds (Adam's
     * pick "a visible slide") and the day cycle is back on from there, not only as JuMBO has set.
     */
    private void pushTick(ServerLevel overworld, long since) {
        if (!this.pushDone && since >= JumboPass.PUSH) {
            this.pushDone = true;
            BaldSky.make(this.level, this.pushAt.x, this.pushAt.z);
            // anyone may press L, from anywhere: the ground is only burnt where the storm itself could have reached
            boolean near = Math.hypot(this.pushAt.x - this.origin.x, this.pushAt.z - this.origin.z) <= this.reach;
            int burnt = this.config.land() && this.reach > 0.0 && near ? JumboScorch.ring(this.level, this.pushAt, this.seed) : 0;
            HalleyAddon.LOG.info("SA-03B JuMBO is pushed away: {} blocks of ground scorched round {}, {}; the clouds open over it.", burnt,
                Mth.floor(this.pushAt.x), Mth.floor(this.pushAt.z));
        }
        long slid = since - JumboPass.DAY_FROM;
        if (slid < 0L) {
            // Earth still stands: nothing else moves the clock while the day cycle is off
            return;
        }
        if (slid <= JumboPass.DAY_TICKS) {
            overworld.setDayTime(this.dayAtPass
                + Math.round(JumboPass.DAY_SLIDE * JumboPass.smooth(slid / (double) JumboPass.DAY_TICKS)));
        } else {
            restoreDay(this.level.getServer());
        }
    }

    /**
     * LET IT PASS (a row on the remote, the command, or the time-out): it thaws and drifts away; the day comes back.
     * {@code by}: whoever pressed it, null for the time-out (the push is then the caster's, if they are still there).
     */
    public void letPass(@Nullable ServerPlayer by) {
        if (this.phase != Phase.HELD && this.phase != Phase.RUNNING) {
            return;
        }
        if (this.phase == Phase.RUNNING) {
            // let it pass before the lock (the command): the day is stopped at once if it hadn't been
            stopDay(this.level.getServer());
            this.lockedAt = this.level.getGameTime();
        } else {
            this.pushed = true;
            // (pressed from another world: nobody stands here to film)
            this.passFilm = by != null && by.serverLevel() == this.level;
            ServerPlayer from = by != null ? by : this.level.getServer().getPlayerList().getPlayer(this.caster);
            if (from != null && from.serverLevel() == this.level) {
                this.pusher = from.getId();
                this.pushAt = from.position();
                this.pushYaw = from.getYRot();
            } else {
                this.pushAt = this.origin;
            }
            this.echo = new JumboEcho(this.level, this.pushAt, this.config, this.load);
        }
        this.phase = Phase.PASSING;
        this.passAt = this.level.getGameTime();
        this.dayAtPass = this.level.getServer().overworld().getDayTime();
        this.tellAll();
        HalleyAddon.LOG.info("SA-03B JuMBO lets itself pass.");
    }

    /** The strike's end (or the spell stopped): the day back, the rows grey again. */
    public void end() {
        if (this.phase == Phase.DONE) {
            return;
        }
        this.phase = Phase.DONE;
        restoreDay(this.level.getServer());
        // (the sea's work stops with it: anything it still had out is put back)
        this.storm.putBack();
        this.tellAll();
        if (live == this) {
            live = null;
        }
        if (!this.unloaded.isEmpty() && !AFTER.contains(this)) {
            AFTER.add(this);
        }
    }

    // ---- What players are told (the remote's rows, the frozen sky). ------------------------------------------------

    private int statePhase() {
        return this.phase == Phase.HELD ? JumboState.HELD : this.phase == Phase.PASSING ? JumboState.PASSING : JumboState.NONE;
    }

    private void tellAll() {
        for (ServerPlayer player : this.level.getServer().getPlayerList().getPlayers()) {
            this.tell(player);
        }
    }

    private void tell(ServerPlayer player) {
        long now = this.level.getGameTime();
        int sinceLock = this.phase == Phase.HELD || this.phase == Phase.PASSING ? (int) Math.min(Integer.MAX_VALUE, now - this.lockedAt) : 0;
        int sincePass = this.phase == Phase.PASSING ? (int) Math.min(Integer.MAX_VALUE, now - this.passAt) : 0;
        StarBridge.jumboState(player, this.statePhase(), this.level.dimension().location().toString(), sinceLock, sincePass,
            this.config.timeOutTicks(), this.pushed, this.pusher, this.pushAt, this.pushYaw, this.passFilm);
    }

    /** A player joins (or changes world): if JuMBO is held or passing, they are told. */
    public static void joined(ServerPlayer player) {
        if (live != null && live.phase != Phase.RUNNING) {
            live.tell(player);
        }
    }

    // ---- The day cycle (the game rule, its old value in our own rule: both saved in level.dat together). ----------

    private static void stopDay(MinecraftServer server) {
        GameRules.BooleanValue rule = server.getGameRules().getRule(GameRules.RULE_DAYLIGHT);
        if (DAY_WAS != null) {
            GameRules.IntegerValue was = server.getGameRules().getRule(DAY_WAS);
            if (was.get() == 0) {
                was.set(rule.get() ? 2 : 1, server);
            }
        }
        rule.set(false, server);
    }

    private static void restoreDay(MinecraftServer server) {
        if (DAY_WAS == null) {
            return;
        }
        GameRules.IntegerValue was = server.getGameRules().getRule(DAY_WAS);
        if (was.get() != 0) {
            server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(was.get() == 2, server);
            was.set(0, server);
        }
    }

    /** From the server tick: once after the server starts, a JuMBO cut off by a stop or a crash puts the day back. */
    public static void tickLingering(MinecraftServer server) {
        AFTER.removeIf(strike -> {
            try {
                // (its own share of the tick, as while it ran)
                strike.load.begin(server);
                try {
                    strike.stripLoaded();
                } finally {
                    strike.load.end();
                }
                return strike.unloaded.isEmpty();
            } catch (RuntimeException | LinkageError failed) {
                HalleyAddon.LOG.error("A past JuMBO's land still to strip failed and was dropped", failed);
                return true;
            }
        });
        if (!checked) {
            checked = true;
            if (live == null) {
                boolean held = DAY_WAS != null && server.getGameRules().getRule(DAY_WAS).get() != 0;
                // the 2.0.0 stage 3 test builds kept it in the overworld's saved data instead
                Saved legacy = Saved.of(server.overworld());
                if (legacy.active) {
                    if (!held) {
                        server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(legacy.ruleWas, server);
                    }
                    legacy.active = false;
                    legacy.setDirty();
                    held = true;
                }
                restoreDay(server);
                if (held) {
                    HalleyAddon.LOG.info("SA-03B JuMBO was still held when the server last stopped: the day cycle is back as it was.");
                }
            }
        }
    }

    public static void clearLingering() {
        live = null;
        checked = false;
        AFTER.clear();
    }

    private static final class Saved extends SavedData {
        private static final String NAME = "shooting_star_addition_jumbo";
        boolean active;
        boolean ruleWas = true;

        static Saved of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Saved::new, Saved::load, null), NAME);
        }

        private static Saved load(CompoundTag tag, HolderLookup.Provider registries) {
            Saved saved = new Saved();
            saved.active = tag.getBoolean("active");
            saved.ruleWas = !tag.contains("rule_was") || tag.getBoolean("rule_was");
            return saved;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putBoolean("active", this.active);
            tag.putBoolean("rule_was", this.ruleWas);
            return tag;
        }
    }

    // ---- The wind from the west. -----------------------------------------------------------------------------------

    /** The wind's strength now at a spot this far east of where JuMBO was called (0 to 1). */
    private double windAt(int t, double east) {
        if (this.phase == Phase.RUNNING) {
            return JumboPlan.wind(t, east);
        }
        if (this.phase == Phase.HELD) {
            // after the lock the wind keeps the world's clock (ten real minutes whatever the speed slider)
            double since = JumboPlan.LOCK + (this.level.getGameTime() - this.lockedAt);
            return JumboPlan.wind(since, Double.NEGATIVE_INFINITY);
        }
        if (this.phase == Phase.PASSING) {
            double since = this.level.getGameTime() - this.passAt;
            return JumboPlan.BREEZE * Math.max(0.0, 1.0 - since / JumboPlan.WIND_DIES);
        }
        return 0.0;
    }

    /** Pushes creatures out in the open east, capped; players in gusts (never the caster, nor creative or spectators). */
    private void wind(int t) {
        if (this.reach <= 0.0 || t < JumboPlan.IMPACT || this.phase == Phase.DONE) {
            return;
        }
        Vec3 centre = this.origin;
        long now = this.level.getGameTime();
        boolean gust = now % 20 == 0;
        boolean joltNow = this.joltPush;
        if (now % 2 != 0 && !gust && !joltNow) {
            return;
        }
        // 2026-12-04 (his log: "Can't keep up" while it was held): only round the players (128 blocks), not the whole
        // 960-block reach, whose thousands of flung blocks and items were looked through every other tick
        it.unimi.dsi.fastutil.ints.IntOpenHashSet seen = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
        for (ServerPlayer near : this.level.players()) {
            if (Math.hypot(near.getX() - centre.x, near.getZ() - centre.z) > this.reach + 128.0) {
                continue;
            }
            AABB box = new AABB(near.getX() - 128.0, near.getY() - 48.0, near.getZ() - 128.0, near.getX() + 128.0, near.getY() + 64.0,
                near.getZ() + 128.0);
            if (now % 2 == 0) {
                this.blowLoose(centre, t, box, seen);
            }
            this.windOn(t, box, gust, joltNow, seen);
        }
    }

    private void windOn(int t, AABB box, boolean gust, boolean joltNow, it.unimi.dsi.fastutil.ints.IntOpenHashSet seen) {
        Vec3 centre = this.origin;
        for (LivingEntity living : this.level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!seen.add(living.getId())) {
                continue;
            }
            if (Math.hypot(living.getX() - centre.x, living.getZ() - centre.z) > this.reach
                || !this.level.canSeeSky(BlockPos.containing(living.getX(), living.getEyeY(), living.getZ()))) {
                continue;
            }
            double w = this.windAt(t, living.getX() - this.origin.x);
            if (w <= 0.01) {
                continue;
            }
            if (living instanceof Player player) {
                if (player.isCreative() || player.isSpectator() || player.getUUID().equals(this.caster) || !(gust || joltNow)) {
                    continue;
                }
                // 2.0.0 (Adam: "more powerful and stronger"): about half as strong again as stage 3's
                double push = this.config.playerPush() * w * (joltNow ? 1.6 : 0.75);
                this.push(living, push, this.config.playerPush());
                living.hurtMarked = true;
            } else if (living instanceof Mob && this.config.mobPush() > 0.0) {
                this.push(living, 0.09 * w * this.config.mobPush() * (joltNow ? 6.0 : 1.0), 0.9 * this.config.mobPush());
            }
        }
    }

    /** Adds {@code amount} east, with the thing's speed east held to {@code cap}. */
    private void push(net.minecraft.world.entity.Entity living, double amount, double cap) {
        Vec3 v = living.getDeltaMovement();
        double east = Math.min(cap, v.x + amount);
        if (east > v.x) {
            living.setDeltaMovement(east, v.y + (living.onGround() ? 0.04 * amount : 0.0), v.z);
            living.hurtMarked = true;
        }
    }

    /** Loose things out in the open (his pick "Loose things blown away"): dropped items, boats and minecarts slide east. */
    private void blowLoose(Vec3 centre, int t, AABB box, it.unimi.dsi.fastutil.ints.IntOpenHashSet seen) {
        for (net.minecraft.world.entity.Entity loose : this.level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, box,
            e -> e instanceof net.minecraft.world.entity.item.ItemEntity || e instanceof net.minecraft.world.entity.vehicle.Boat
                || e instanceof net.minecraft.world.entity.vehicle.AbstractMinecart)) {
            if (!seen.add(loose.getId())) {
                continue;
            }
            if (Math.hypot(loose.getX() - centre.x, loose.getZ() - centre.z) > this.reach
                || !this.level.canSeeSky(BlockPos.containing(loose.getX(), loose.getY() + 1.0, loose.getZ()))) {
                continue;
            }
            double w = this.windAt(t, loose.getX() - this.origin.x);
            if (w > 0.05) {
                boolean item = loose instanceof net.minecraft.world.entity.item.ItemEntity;
                this.push(loose, (item ? 0.12 : 0.05) * w, item ? 0.9 : 0.45);
            }
        }
    }

    // ---- The three jolts: the land stripped round where JuMBO was called. ------------------------------------------

    /**
     * A blast: its walk starts from the middle. One still under way is cut short there and logged: the new one takes
     * all it would have taken further out (each blast takes what the ones before took, and more), so the near land gets
     * every blast and the far land the last one, with the reach doing at most one long walk (2026-12-01; until then a
     * blast waited for the one before, and at 300 blocks five whole walks ran one after another).
     */
    private void startJolt(int i) {
        if (!this.config.stripPlants() || this.reach <= 0.0) {
            return;
        }
        if (this.ring >= 0) {
            HalleyAddon.LOG.info("SA-03B JuMBO: jolt {} handed over to jolt {} at {} blocks out ({} stripped, {} mountain lumps, {} ticks, slowest {} ms).",
                this.jolt + 1, i + 1, this.ring * 16, this.stripped, this.lumps, this.walkTicks, String.format(java.util.Locale.ROOT, "%.1f", this.worstNs / 1.0E6));
        }
        this.jolt = i;
        this.walkTicks = 0;
        this.worstNs = 0L;
        this.ring = 0;
        this.ringStep = 0;
        this.rings = (int) Math.ceil((this.reach + 24.0) / 16.0);
        this.stripped = 0;
        this.flung = 0;
        this.cracked = 0;
        this.torn = 0;
        this.mountainFlung = 0;
        this.mountainTorn = 0;
        this.mountainHeard = 0;
        this.lumps = 0;
    }

    /**
     * Works through the jolt under way, the chunks round the middle one square ring by square ring (the nearest first),
     * only the loaded ones read; the stripped blocks of a tick are painted together, and reading and painting share
     * {@link #BUDGET_NS} (painting a chunk relights and resends it: its cost is learned as it goes and kept for).
     */
    private void strip() {
        if (this.ring < 0) {
            return;
        }
        long start = System.nanoTime();
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        int cx = Mth.floor(this.origin.x) >> 4;
        int cz = Mth.floor(this.origin.z) >> 4;
        double within = (this.reach + 24.0) * (this.reach + 24.0);
        boolean last = this.jolt == JumboPlan.JOLTS.length - 1;
        // the clock is read after every loaded chunk (real work) and every 64 skipped ones (cheap); at least one is read
        int cheap = 0;
        int read = 0;
        int touched = 0;
        // (round 5: within the tick's shared budget, about two thirds of it)
        long budget = Math.min(this.jolt == 0 ? FIRST_BUDGET_NS : BUDGET_NS, this.load.until(0.65) - start);
        // (and never more than ten chunks painted in one tick: the round 3 run had 195-222 ms walk ticks)
        while (this.ring >= 0 && touched < 10 && (cheap != 0 || read == 0 || System.nanoTime() - start + touched * this.paintNs < budget)) {
            cheap = (cheap + 1) & 63;
            int d = this.ring;
            int side = d == 0 ? 0 : this.ringStep / (2 * d);
            int off = d == 0 ? 0 : this.ringStep % (2 * d);
            int dx = side == 0 ? -d + off : side == 1 ? d : side == 2 ? d - off : -d;
            int dz = side == 0 ? -d : side == 1 ? -d + off : side == 2 ? d : d - off;
            if (++this.ringStep >= Math.max(1, 8 * d)) {
                this.ringStep = 0;
                if (++this.ring > this.rings) {
                    this.ring = -1;
                }
            }
            if ((dx * dx + dz * dz) * 256.0 > within) {
                continue;
            }
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(cx + dx, cz + dz);
            if (chunk != null) {
                int before = blocks.size();
                this.stripChunk(chunk, blocks);
                if (blocks.size() > before) {
                    touched++;
                }
                read++;
                cheap = 0;
                if (last) {
                    this.unloaded.remove(chunk.getPos().toLong());
                }
            } else if (last) {
                this.unloaded.add(net.minecraft.world.level.ChunkPos.asLong(cx + dx, cz + dz));
            }
        }
        this.paintTimed(blocks, touched);
        this.stripped += blocks.size();
        this.walkTicks++;
        this.worstNs = Math.max(this.worstNs, System.nanoTime() - start);
        if (this.ring < 0) {
            HalleyAddon.LOG.info("SA-03B JuMBO: jolt {} stripped {} blocks within {} blocks of where it was called ({} flung from trees, {} ground blocks torn up, {} mountain blocks torn off in {} lumps ({} left as rubble); {} ticks, slowest {} ms{}).",
                this.jolt + 1, this.stripped, Math.round(this.reach), this.flung, this.torn, this.mountainTorn, this.lumps, this.mountainFlung, this.walkTicks,
                String.format(java.util.Locale.ROOT, "%.1f", this.worstNs / 1.0E6),
                last && !this.unloaded.isEmpty() ? "; " + this.unloaded.size() + " chunks in reach not loaded, stripped as they load" : "");
        }
    }

    /** Paints a tick's stripped blocks and learns what a chunk costs to paint. */
    private void paintTimed(Map<BlockPos, BlockState> blocks, int touched) {
        if (blocks.isEmpty()) {
            return;
        }
        long t0 = System.nanoTime();
        StarBridge.paint(this.level, blocks);
        if (touched > 0) {
            this.paintNs = this.paintNs * 0.7 + 0.3 * (System.nanoTime() - t0) / (double) touched;
        }
    }

    /**
     * The chunks in reach that weren't loaded when the last blast went by: each stripped as the last blast would have, as
     * it loads (looked for every half second), quietly (nothing flung, dropped or heard: the storm is long over there),
     * {@link #LOAD_BUDGET_NS} a tick.
     */
    private void stripLoaded() {
        if (this.unloaded.isEmpty() || this.ring >= 0 || this.level.getGameTime() % 10 != 0) {
            return;
        }
        long start = System.nanoTime();
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        int touched = 0;
        int was = this.jolt;
        this.jolt = JumboPlan.JOLTS.length - 1;
        this.quiet = true;
        try {
            for (LongIterator it = this.unloaded.iterator(); it.hasNext(); ) {
                long key = it.nextLong();
                LevelChunk chunk = this.level.getChunkSource().getChunkNow(net.minecraft.world.level.ChunkPos.getX(key),
                    net.minecraft.world.level.ChunkPos.getZ(key));
                if (chunk == null) {
                    continue;
                }
                int before = blocks.size();
                this.stripChunk(chunk, blocks);
                if (blocks.size() > before) {
                    touched++;
                }
                it.remove();
                this.unloadedDone++;
                if (System.nanoTime() - start + touched * this.paintNs >= Math.min(LOAD_BUDGET_NS, this.load.deadline() - start)) {
                    break;
                }
            }
        } finally {
            this.quiet = false;
            this.jolt = was;
        }
        this.paintTimed(blocks, touched);
        if (this.unloaded.isEmpty()) {
            HalleyAddon.LOG.info("SA-03B JuMBO: the last {} chunks in its reach were stripped as they loaded.", this.unloadedDone);
        }
    }

    private void stripChunk(LevelChunk chunk, Map<BlockPos, BlockState> blocks) {
        // at the loaded land's edge nothing is flung or dropped (that updates the neighbouring blocks, which loads the next
        // chunk on the spot): the land is stripped quietly there
        boolean wasQuiet = this.quiet;
        if (!this.inner(chunk.getPos().x, chunk.getPos().z)) {
            this.quiet = true;
        }
        try {
            this.stripChunkNow(chunk, blocks);
        } finally {
            this.quiet = wasQuiet;
        }
    }

    private void stripChunkNow(LevelChunk chunk, Map<BlockPos, BlockState> blocks) {
        BlockState air = Blocks.AIR.defaultBlockState();
        int bottom = this.level.getMinBuildHeight();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        // the highest log of each column under natural leaves: a tree's crown, to tear apart below
        java.util.List<BlockPos> crowns = new java.util.ArrayList<>();
        for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++) {
            for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
                if (Math.hypot(x + 0.5 - this.origin.x, z + 0.5 - this.origin.z) > this.reach) {
                    continue;
                }
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
                boolean leafy = false;
                // under leaves or wood: the ground there is sheltered (never torn up)
                boolean covered = false;
                for (int y = top; y >= Math.max(bottom, top - 48); y--) {
                    at.set(x, y, z);
                    BlockState state = chunk.getBlockState(at);
                    if (state.isAir()) {
                        continue;
                    }
                    if (state.is(BlockTags.LEAVES)) {
                        // natural leaves only (never placed ones), a quarter more each blast
                        boolean natural = !state.hasProperty(LeavesBlock.PERSISTENT) || !state.getValue(LeavesBlock.PERSISTENT);
                        leafy |= natural;
                        covered = true;
                        // 2026-12-04 (Adam: "3x more destruction ... more initial damage from the shockwave"): half at the
                        // first blast (was a quarter), all by the fourth
                        if (natural && this.noise(x, y, z, 1) < 0.5 + 0.17 * this.jolt) {
                            blocks.put(at.immutable(), air);
                        }
                        continue;
                    }
                    if (state.is(BlockTags.LOGS)) {
                        covered = true;
                        if (leafy) {
                            crowns.add(at.immutable());
                            leafy = false;
                        }
                        continue;
                    }
                    // crops flattened back a stage or two (from the second jolt)
                    if (state.getBlock() instanceof net.minecraft.world.level.block.CropBlock crop && this.jolt >= 1) {
                        int age = crop.getAge(state);
                        if (age > 0 && this.noise(x, y, z, 5) < 0.7) {
                            blocks.put(at.immutable(), crop.getStateForAge(Math.max(0, age - 2)));
                        }
                        break;
                    }
                    // torches and lanterns standing in the open are blown off (dropped, carried east); campfires go out
                    if (state.is(Blocks.TORCH) || state.is(Blocks.SOUL_TORCH) || state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN)) {
                        if (this.noise(x, y, z, 6) < 0.4 * (this.jolt + 1)) {
                            blocks.put(at.immutable(), air);
                            if (!this.quiet) {
                                this.drop(state, at);
                            }
                        }
                        continue;
                    }
                    if (state.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock
                        && state.getValue(net.minecraft.world.level.block.CampfireBlock.LIT)) {
                        blocks.put(at.immutable(), state.setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
                        break;
                    }
                    if (plant(state)) {
                        if (this.noise(x, y, z, 2) < 0.85 + 0.15 * this.jolt) {
                            blocks.put(at.immutable(), air);
                        }
                        continue;
                    }
                    if (state.is(Blocks.SNOW)) {
                        if (this.jolt >= 0) {
                            blocks.put(at.immutable(), air);
                        }
                        continue;
                    }
                    // the ground (or a roof): nothing under it is in the wind; open ground is torn up or peeled
                    if (!covered) {
                        this.ground(state, at, blocks);
                    }
                    break;
                }
            }
        }
        if (!crowns.isEmpty()) {
            this.tearTrees(crowns, blocks);
        }
        if (!this.quiet && this.config.tearMountains()) {
            this.mountains(chunk, blocks);
        }
    }

    // ---- Mountains torn off in massive chunks (2026-12-03, Adam: "above a certain y level blocks just get absolutely torn
    // in massive chunks"). -------------------------------------------------------------------------------------------

    /** Most mountain blocks a jolt leaves as real falling blocks (they land and stay: rubble down the wind). */
    private static final int MAX_MOUNTAIN = 500;
    /** Most lumps a jolt tears off (each a big bite out of the mountain, drawn flying on the clients). */
    private static final int MAX_LUMPS = 200;
    private int lumps;

    /**
     * High land in the chunk (above the config's {@code mountain_y}): here and there a massive lump of it, bigger and
     * likelier the higher it stands and the later the blast (the first, the shockwave, hard too), is torn off whole and
     * thrown east as one piece (2026-12-04, Adam: "It also still didnt tear a mountain apart": the lumps were 2.5 to 6
     * across and read as gravel; now 5 to 13 across, three times as many, drawn flying as one piece on every client).
     */
    private void mountains(LevelChunk chunk, Map<BlockPos, BlockState> blocks) {
        int my = this.config.mountainY();
        int j = Math.max(0, Math.min(4, this.jolt));
        int x0 = chunk.getPos().getMinBlockX();
        int z0 = chunk.getPos().getMinBlockZ();
        // one lump a chunk a blast at most (the harness run: four in one chunk made a 120 ms tick), the highest that goes
        int bestX = 0;
        int bestZ = 0;
        int bestTop = Integer.MIN_VALUE;
        double bestHigh = 0.0;
        for (int gx = 0; gx < 16; gx += 8) {
            for (int gz = 0; gz < 16; gz += 8) {
                if (this.lumps >= MAX_LUMPS) {
                    return;
                }
                int x = x0 + gx + (int) (this.noise(x0 + gx, j, z0 + gz, 40) * 8.0);
                int z = z0 + gz + (int) (this.noise(x0 + gx, j + 7, z0 + gz, 40) * 8.0);
                if (Math.hypot(x + 0.5 - this.origin.x, z + 0.5 - this.origin.z) > this.reach) {
                    continue;
                }
                // the top block's own y (until 2026-12-04 this read one block low)
                int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
                if (top < my) {
                    continue;
                }
                double high = Mth.clamp((top - my) / 40.0, 0.25, 1.0);
                if (this.noise(x, top, z, 41) > high * new double[]{0.55, 0.45, 0.5, 0.55, 0.6}[j]) {
                    continue;
                }
                if (top > bestTop) {
                    bestTop = top;
                    bestX = x;
                    bestZ = z;
                    bestHigh = high;
                }
            }
        }
        if (bestTop != Integer.MIN_VALUE) {
            this.lumps++;
            this.lumpQueue.add(new double[]{bestX, bestTop, bestZ, 5.0 + 3.5 * bestHigh + 3.5 * bestHigh * this.noise(bestX, 0, bestZ, 42), this.jolt});
        }
    }

    /** Lumps found by the walk, torn off a little later on their own time (2026-12-04, his log: ranges of mountains made
     * 80-150 ms ticks when each chunk's lump was torn inside the walk's own budget): x, top, z, radius, blast. */
    private final java.util.ArrayDeque<double[]> lumpQueue = new java.util.ArrayDeque<>();
    /** A lump's own work a tick (at least one a tick while any wait, at most two). */
    private static final long LUMP_NS = 6_000_000L;

    private void lumpsTick() {
        if (this.lumpQueue.isEmpty()) {
            return;
        }
        long start = System.nanoTime();
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        int was = this.jolt;
        try {
            // (round 5: only while the tick's shared budget lasts)
            long until = Math.min(start + LUMP_NS, this.load.until(0.8));
            for (int n = 0; n < 2 && !this.lumpQueue.isEmpty() && System.nanoTime() < until; n++) {
                double[] lump = this.lumpQueue.poll();
                this.jolt = (int) lump[4];
                this.tearOff((int) lump[0], (int) lump[1], (int) lump[2], lump[3], blocks);
            }
        } finally {
            this.jolt = was;
        }
        if (!blocks.isEmpty()) {
            StarBridge.paint(this.level, blocks);
            this.stripped += blocks.size();
        }
    }

    private void tearOff(int cx, int top, int cz, double r, Map<BlockPos, BlockState> blocks) {
        java.util.List<BlockPos> parts = new java.util.ArrayList<>();
        java.util.List<BlockState> states = new java.util.ArrayList<>();
        // its skin (what is seen of it): a few of these are left as real falling blocks, rubble that lands and stays
        java.util.List<Integer> skin = new java.util.ArrayList<>();
        int big = Mth.ceil(r);
        int cy = Mth.floor(top - r * 0.3);
        java.util.Map<BlockState, Integer> made = new java.util.HashMap<>();
        for (int dx = -big; dx <= big; dx++) {
            for (int dz = -big; dz <= big; dz++) {
                LevelChunk chunk = this.level.getChunkSource().getChunkNow((cx + dx) >> 4, (cz + dz) >> 4);
                if (chunk == null) {
                    continue;
                }
                for (int dy = -big; dy <= big; dy++) {
                    double ragged = 0.7 + 0.6 * this.noise(cx + dx >> 1, cy + dy >> 1, cz + dz >> 1, 43);
                    double dd = dx * dx + dy * dy / 0.6 + dz * dz;
                    if (dd > r * r * ragged) {
                        continue;
                    }
                    BlockPos p = new BlockPos(cx + dx, cy + dy, cz + dz);
                    BlockState state = chunk.getBlockState(p);
                    if (rocky(state)) {
                        if (dd > (r - 1.6) * (r - 1.6) * ragged) {
                            skin.add(parts.size());
                        }
                        parts.add(p);
                        states.add(state);
                        made.merge(state, 1, Integer::sum);
                    }
                }
            }
        }
        if (parts.size() < 40) {
            return;
        }
        // the whole lump flies the same way, as one piece torn off the mountain
        double hard = this.jolt == 0 ? 1.4 : 1.0;
        double vx = hard * (1.1 + 0.9 * this.noise(cx, cy, cz, 44));
        double vy = hard * (0.6 + 0.6 * this.noise(cx, cy, cz, 45));
        double vz = (this.noise(cx, cy, cz, 46) - 0.5) * 0.4;
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int i = 0; i < parts.size(); i++) {
            blocks.put(parts.get(i), air);
        }
        this.mountainTorn += parts.size();
        // a little of its skin as real falling blocks: rubble that lands down the wind and stays
        int real = Math.min(12, MAX_MOUNTAIN - this.mountainFlung);
        for (int n = 0; n < real && !skin.isEmpty(); n++) {
            int pick = skin.remove((int) (this.noise(cx + n, cy, cz, 47) * skin.size()) % skin.size());
            BlockPos p = parts.get(pick);
            if (!this.inner(p.getX() >> 4, p.getZ() >> 4) || !this.load.canFling()) {
                continue;
            }
            blocks.remove(p);
            net.minecraft.world.entity.item.FallingBlockEntity block = net.minecraft.world.entity.item.FallingBlockEntity.fall(this.level, p, states.get(pick));
            this.load.flung(block);
            block.dropItem = false;
            block.setDeltaMovement(vx + (this.noise(p.getX(), p.getY(), p.getZ(), 48) - 0.5) * 0.12, vy, vz);
            block.hurtMarked = true;
            this.mountainFlung++;
        }
        BlockState most = states.get(0);
        int mostN = 0;
        for (Map.Entry<BlockState, Integer> e : made.entrySet()) {
            if (e.getValue() > mostN) {
                most = e.getKey();
                mostN = e.getValue();
            }
        }
        // every client near draws the lump flying off whole
        StarBridge.jumboLump(this.level, cx + 0.5, cy + 0.5, cz + 0.5, (float) r, (float) vx, (float) vy, (float) vz, most,
            (int) (this.noise(cx, cy, cz, 50) * Integer.MAX_VALUE));
        this.level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, most),
            cx + 0.5, cy + 0.5, cz + 0.5, 50, r * 0.6, r * 0.5, r * 0.6, 0.4);
        if (this.mountainHeard++ < 20) {
            this.level.playSound(null, cx + 0.5, top, cz + 0.5, dev.ss05.halley.content.HalleyContent.JUMBO_CRUMBLE.get(),
                net.minecraft.sounds.SoundSource.BLOCKS, 8.0F, 0.5F + (float) this.noise(cx, 0, cz, 49) * 0.15F);
            this.level.playSound(null, cx + 0.5, top, cz + 0.5, dev.ss05.halley.content.HalleyContent.JUMBO_SPLIT.get(),
                net.minecraft.sounds.SoundSource.BLOCKS, 6.0F, 0.55F);
        }
    }

    /** The mountain's own stuff: natural stone, ground, snow and ice, ores (never anything protected or built). */
    private static boolean rocky(BlockState s) {
        return !Protected.is(s) && (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND)
            || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE) || s.is(Blocks.GRAVEL) || s.is(Blocks.CALCITE)
            || s.is(BlockTags.COAL_ORES) || s.is(BlockTags.IRON_ORES) || s.is(BlockTags.COPPER_ORES) || s.is(BlockTags.EMERALD_ORES)
            || s.is(BlockTags.GOLD_ORES) || s.is(BlockTags.REDSTONE_ORES) || s.is(BlockTags.LAPIS_ORES) || s.is(BlockTags.DIAMOND_ORES));
    }

    /** Most ground blocks a jolt tears up and flings. */
    private static final int MAX_TORN = 450;

    /**
     * Open ground in the storm (2.0.0, his pick "Ground torn up"): natural ground blocks (the dirt and sand families,
     * gravel; a placed one can't be told from a natural one, but only the top block open to the sky is touched) are torn
     * up and flung east, the nearest first, and grass is peeled to bare dirt in patches, more each jolt.
     */
    private void ground(BlockState state, BlockPos.MutableBlockPos at, Map<BlockPos, BlockState> blocks) {
        boolean dirt = state.is(BlockTags.DIRT);
        if (!dirt && !state.is(BlockTags.SAND) && !state.is(Blocks.GRAVEL) || Protected.is(state)) {
            return;
        }
        int x = at.getX();
        int y = at.getY();
        int z = at.getZ();
        int j = Math.max(0, Math.min(4, this.jolt));
        if (!this.quiet && this.torn < MAX_TORN && this.load.canFling() && this.noise(x, y, z, 16) < new double[]{0.12, 0.08, 0.1, 0.12, 0.15}[j]) {
            BlockPos p = at.immutable();
            net.minecraft.world.entity.item.FallingBlockEntity block = net.minecraft.world.entity.item.FallingBlockEntity.fall(this.level, p, state);
            this.load.flung(block);
            block.disableDrop();
            double hard = j == 0 ? 1.7 : 1.0;
            block.setDeltaMovement(hard * (1.1 + this.noise(x, y, z, 17) * 1.4), hard * (0.4 + this.noise(x, y, z, 18) * 0.7),
                (this.noise(x, y, z, 19) - 0.5) * 0.5);
            block.hurtMarked = true;
            blocks.remove(p);
            if (this.torn++ % 10 == 0) {
                this.level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, state),
                    x + 0.5, y + 1.0, z + 0.5, 14, 0.6, 0.3, 0.6, 0.25);
            }
            return;
        }
        // 2026-12-04 (Adam: "3x more destruction"): the top of the open ground scoured away in ragged patches by every
        // blast (so the land round the middle, which every blast walks, loses more and more of it), never at the water's edge
        double scour = this.noise(x >> 2, j, z >> 2, 22) * 0.6 + this.noise(x, y, z, 23) * 0.4;
        if (scour < new double[]{0.16, 0.12, 0.14, 0.16, 0.2}[j] && this.dry(at)) {
            blocks.put(at.immutable(), Blocks.AIR.defaultBlockState());
            return;
        }
        // grass peeled to bare dirt in patches (a coarse noise for the patches, a fine one for their ragged edges)
        if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)) {
            double patch = this.noise(x >> 3, 0, z >> 3, 20) * 0.7 + this.noise(x, 0, z, 21) * 0.3;
            if (patch < new double[]{0.3, 0.38, 0.46, 0.54, 0.62}[j]) {
                blocks.put(at.immutable(), (state.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT : Blocks.COARSE_DIRT).defaultBlockState());
            }
        }
    }

    /**
     * The block here if its chunk is loaded, else null. Never {@code level.getBlockState}: at the edge of the loaded land
     * that loads (or generates) the next chunk on the spot (2026-12-04: his log's 32 s and 13 s stalls; the scour's water
     * check and the tree tops read past the loaded edge, chunk after chunk).
     */
    @Nullable
    private BlockState stateNow(BlockPos p) {
        LevelChunk chunk = this.level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(p);
    }

    /** Whether the four chunks round this one are loaded (things that update their neighbours are only done there). */
    private boolean inner(int cx, int cz) {
        net.minecraft.server.level.ServerChunkCache cache = this.level.getChunkSource();
        return cache.getChunkNow(cx + 1, cz) != null && cache.getChunkNow(cx - 1, cz) != null && cache.getChunkNow(cx, cz + 1) != null
            && cache.getChunkNow(cx, cz - 1) != null;
    }

    /** No water beside or above this block (scouring it away mustn't open a hole for a river or the sea). */
    private boolean dry(BlockPos at) {
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
            BlockState there = side == net.minecraft.core.Direction.DOWN ? null : this.stateNow(at.relative(side));
            if (side != net.minecraft.core.Direction.DOWN && (there == null || !there.getFluidState().isEmpty())) {
                return false;
            }
        }
        return true;
    }

    /** A torch or lantern blown off: its item, thrown east. */
    private void drop(BlockState state, BlockPos at) {
        net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(state.getBlock().asItem());
        if (stack.isEmpty()) {
            return;
        }
        net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(this.level, at.getX() + 0.5,
            at.getY() + 0.5, at.getZ() + 0.5, stack, 0.5, 0.2, 0.0);
        this.level.addFreshEntity(item);
    }

    // ---- Trees torn apart (2.0.0, Adam: "whole trees and tops and leaves ... blocks getting flung"). ------------------

    /** Most a jolt flings as falling blocks, and most trees heard breaking. */
    // 2.0.0 (Adam, 2026-11-29, his pick "Huge"): 160 -> 360 flung, 14 -> 30 heard
    private static final int MAX_FLUNG = 650;
    private static final int MAX_CRACKS = 30;
    /** A tree bigger than this (in logs) is left alone: it may well be someone's build. */
    private static final int MAX_LOGS = 48;
    private static final int MAX_TREE = 520;

    /**
     * Each crown found in the chunk: some trees are torn out whole (more each jolt), others lose their tops; what goes is
     * set to air with the other stripped blocks, a few pieces of each flung east as falling blocks (they vanish where
     * they land), with a crack of wood and a burst of splinters.
     */
    private void tearTrees(java.util.List<BlockPos> crowns, Map<BlockPos, BlockState> blocks) {
        java.util.Set<BlockPos> taken = new java.util.HashSet<>();
        // about three times as many trees torn out whole as at first (his pick "Huge"), most of the rest losing their tops
        // 2.0.0 round 2 (Adam: "do even more damage"): five blasts, the first the hardest
        // 2026-12-04 (Adam: "3x more destruction and ... more initial damage from the shockwave"): the first blast tears half
        // the trees out whole and tops most of the rest
        double whole = new double[]{0.5, 0.45, 0.55, 0.65, 0.75}[Math.max(0, Math.min(4, this.jolt))];
        double tops = new double[]{0.4, 0.4, 0.35, 0.3, 0.25}[Math.max(0, Math.min(4, this.jolt))];
        for (BlockPos crown : crowns) {
            if (taken.contains(crown) || blocks.containsKey(crown)) {
                continue;
            }
            double roll = this.noise(crown.getX(), crown.getY(), crown.getZ(), 9);
            java.util.List<BlockPos> parts;
            if (roll < whole) {
                parts = this.tree(crown);
            } else if (roll < whole + tops) {
                parts = this.top(crown);
            } else {
                continue;
            }
            if (parts.isEmpty()) {
                continue;
            }
            taken.addAll(parts);
            this.fling(parts, blocks, this.quiet ? 0 : roll < whole ? 24 : 9);
        }
    }

    /** The whole tree a crown belongs to: its logs and natural leaves joined to them, or nothing if it is too big. */
    private java.util.List<BlockPos> tree(BlockPos crown) {
        java.util.ArrayDeque<BlockPos> open = new java.util.ArrayDeque<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        open.add(crown);
        seen.add(crown);
        int logs = 0;
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            BlockState s = this.stateNow(p);
            if (s == null) {
                return java.util.List.of();
            }
            boolean log = s.is(BlockTags.LOGS);
            boolean leaf = s.is(BlockTags.LEAVES) && (!s.hasProperty(LeavesBlock.PERSISTENT) || !s.getValue(LeavesBlock.PERSISTENT));
            if (!log && !leaf || Protected.is(s)) {
                continue;
            }
            out.add(p);
            if (log && ++logs > MAX_LOGS || out.size() > MAX_TREE) {
                return java.util.List.of();
            }
            // logs reach their neighbours all round (branches); leaves only spread from logs and from leaves nearby
            int r = log ? 1 : 1;
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (!log && Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != 1) {
                            continue;
                        }
                        BlockPos n = p.offset(dx, dy, dz);
                        if (Math.hypot(n.getX() - crown.getX(), n.getZ() - crown.getZ()) <= 8.0 && seen.add(n)) {
                            open.add(n);
                        }
                    }
                }
            }
        }
        return out;
    }

    /** A tree's top: its highest one to three logs and the leaves round them. */
    private java.util.List<BlockPos> top(BlockPos crown) {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        int logs = 1 + (int) (this.noise(crown.getX(), crown.getY(), crown.getZ(), 10) * 3.0);
        for (int i = 0; i < logs; i++) {
            BlockPos p = crown.below(i);
            BlockState log = this.stateNow(p);
            if (log != null && log.is(BlockTags.LOGS) && !Protected.is(log)) {
                out.add(p);
            }
        }
        for (BlockPos p : BlockPos.betweenClosed(crown.offset(-2, -1, -2), crown.offset(2, 3, 2))) {
            BlockState s = this.stateNow(p);
            if (s != null && s.is(BlockTags.LEAVES) && (!s.hasProperty(LeavesBlock.PERSISTENT) || !s.getValue(LeavesBlock.PERSISTENT))) {
                out.add(p.immutable());
            }
        }
        return out;
    }

    /** Clears a torn tree (or top); up to {@code most} of its pieces, logs first, fly east as falling blocks. */
    private void fling(java.util.List<BlockPos> parts, Map<BlockPos, BlockState> blocks, int most) {
        BlockState air = Blocks.AIR.defaultBlockState();
        java.util.List<BlockPos> order = new java.util.ArrayList<>(parts);
        order.removeIf(p -> this.stateNow(p) == null);
        if (order.isEmpty()) {
            return;
        }
        order.sort(java.util.Comparator.comparingInt(p -> this.stateNow(p).is(BlockTags.LOGS) ? 0 : 1));
        int thrown = 0;
        BlockPos crown = parts.get(0);
        BlockState wood = this.stateNow(crown) == null ? Blocks.OAK_LOG.defaultBlockState() : this.stateNow(crown);
        for (BlockPos p : order) {
            BlockState s = this.stateNow(p);
            boolean throwIt = thrown < most && this.flung < MAX_FLUNG && this.load.canFling()
                && (s.is(BlockTags.LOGS) || this.noise(p.getX(), p.getY(), p.getZ(), 11) < 0.4);
            if (throwIt) {
                net.minecraft.world.entity.item.FallingBlockEntity block = net.minecraft.world.entity.item.FallingBlockEntity.fall(this.level, p, s);
                this.load.flung(block);
                block.disableDrop();
                // thrown harder and further (Adam: "the destruction isnt powerful enough"): the crown flies as a loose cloud
                double hard = this.jolt == 0 ? 1.6 : 1.0;
                double east = hard * (1.5 + this.noise(p.getX(), p.getY(), p.getZ(), 12) * 1.7);
                double lift = hard * (0.5 + this.noise(p.getX(), p.getY(), p.getZ(), 13) * 0.75);
                double side = (this.noise(p.getX(), p.getY(), p.getZ(), 14) - 0.5) * 0.5;
                block.setDeltaMovement(east, lift, side);
                block.hurtMarked = true;
                thrown++;
                this.flung++;
                blocks.remove(p);
            } else {
                blocks.put(p, air);
            }
        }
        if (!this.quiet && this.cracked < MAX_CRACKS) {
            this.cracked++;
            // 2026-12-18 (Fable, round 5): our own real wood crack (jumbo_treecrack), not the game's zombie-door sound, played
            // near its own pitch (the door was pitched far down to pass for a trunk)
            this.level.playSound(null, crown, dev.ss05.halley.content.HalleyContent.JUMBO_TREECRACK.get(), net.minecraft.sounds.SoundSource.BLOCKS,
                2.0F, 0.85F + (float) this.noise(crown.getX(), 0, crown.getZ(), 15) * 0.3F);
            this.level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, wood),
                crown.getX() + 0.5, crown.getY() + 0.5, crown.getZ() + 0.5, 30, 1.2, 1.6, 1.2, 0.2);
        }
    }

    private static boolean plant(BlockState state) {
        return state.is(BlockTags.FLOWERS) || state.is(BlockTags.SMALL_FLOWERS) || state.is(BlockTags.TALL_FLOWERS)
            || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)
            || state.is(Blocks.DEAD_BUSH);
    }

    /** 0 to 1, the same for every jolt at this block (so each jolt takes more of the same leaves). */
    private double noise(int x, int y, int z, int salt) {
        long h = this.seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L) ^ salt;
        h = (h ^ (h >>> 33)) * 0xFF51AFD7ED558CCDL;
        h = (h ^ (h >>> 33)) * 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) / (double) (1L << 53);
    }
}
