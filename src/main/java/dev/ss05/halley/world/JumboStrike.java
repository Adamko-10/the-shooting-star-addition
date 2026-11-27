package dev.ss05.halley.world;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboConfig;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.compat.StarBridge;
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
    /** The jolt under way works ring by ring out from where JuMBO was called: the ring, the place in it, the last ring. */
    private int ring = -1;
    private int ringStep;
    private int rings;
    private int jolt = -1;
    private int stripped;
    /** A jolt this server tick (its gust pushes harder). */
    private boolean joltPush;
    /** The plan's tick last run (the wind works from it). */
    private int planTick;

    public JumboStrike(ServerLevel level, ServerPlayer caster, long seed, float power) {
        this.level = level;
        this.caster = caster.getUUID();
        this.origin = caster.position();
        this.seed = seed;
        this.config = JumboConfig.tuning();
        this.reach = Math.max(0.0, this.config.windReach() * Mth.clamp(power, 0.1F, 10.0F));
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
                this.letPass();
            }
        } else if (this.phase == Phase.PASSING) {
            long since = this.level.getGameTime() - this.passAt;
            // as it goes, Earth spins up again: the day slides on a little, then the day cycle is back
            double k = Mth.clamp(since / (double) JumboPlan.DRIFT, 0.0, 1.0);
            overworld.setDayTime(this.dayAtPass + Math.round(JumboPlan.PASS_DAY_TICKS * k * k));
            if (since >= JumboPlan.DRIFT) {
                restoreDay(this.level.getServer());
            }
            if (since >= Math.max(JumboPlan.DRIFT, JumboPlan.WIND_DIES)) {
                this.end();
            }
        }
    }

    /** Once every server tick: the wind and the jolt under way. */
    public void serverTick() {
        this.wind(this.planTick);
        this.joltPush = false;
        this.strip();
    }

    /** LET IT PASS (a row on the remote, the command, or the time-out): it thaws and drifts away; the day comes back. */
    public void letPass() {
        if (this.phase != Phase.HELD && this.phase != Phase.RUNNING) {
            return;
        }
        if (this.phase == Phase.RUNNING) {
            // let it pass before the lock (the command): the day is stopped at once if it hadn't been
            stopDay(this.level.getServer());
            this.lockedAt = this.level.getGameTime();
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
        this.tellAll();
        if (live == this) {
            live = null;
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
            this.config.timeOutTicks());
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
        AABB box = new AABB(centre.x - this.reach, centre.y - 48.0, centre.z - this.reach, centre.x + this.reach, centre.y + 64.0,
            centre.z + this.reach);
        for (LivingEntity living : this.level.getEntitiesOfClass(LivingEntity.class, box)) {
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
                double push = this.config.playerPush() * w * (joltNow ? 1.0 : 0.45);
                this.push(living, push, this.config.playerPush());
                living.hurtMarked = true;
            } else if (living instanceof Mob && this.config.mobPush() > 0.0) {
                this.push(living, 0.05 * w * this.config.mobPush() * (joltNow ? 6.0 : 1.0), 0.6 * this.config.mobPush());
            }
        }
    }

    /** Adds {@code amount} east, with the creature's speed east held to {@code cap}. */
    private void push(LivingEntity living, double amount, double cap) {
        Vec3 v = living.getDeltaMovement();
        double east = Math.min(cap, v.x + amount);
        if (east > v.x) {
            living.setDeltaMovement(east, v.y + (living.onGround() ? 0.04 * amount : 0.0), v.z);
        }
    }

    // ---- The three jolts: the land stripped round where JuMBO was called. ------------------------------------------

    private void startJolt(int i) {
        if (!this.config.stripPlants() || this.reach <= 0.0) {
            return;
        }
        this.jolt = i;
        this.ring = 0;
        this.ringStep = 0;
        this.rings = (int) Math.ceil((this.reach + 24.0) / 16.0);
        this.stripped = 0;
    }

    /**
     * Works through the jolt under way, about 10 ms a tick, the stripped blocks of a tick painted together: the chunks
     * round the middle one, square ring by square ring, only the loaded ones read.
     */
    private void strip() {
        if (this.ring < 0) {
            return;
        }
        long deadline = System.nanoTime() + 10_000_000L;
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        int cx = Mth.floor(this.origin.x) >> 4;
        int cz = Mth.floor(this.origin.z) >> 4;
        double within = (this.reach + 24.0) * (this.reach + 24.0);
        int looked = 0;
        while (this.ring >= 0 && ((++looked & 63) != 0 || System.nanoTime() < deadline)) {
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
                this.stripChunk(chunk, blocks);
            }
        }
        if (!blocks.isEmpty()) {
            this.stripped += blocks.size();
            StarBridge.paint(this.level, blocks);
        }
        if (this.ring < 0) {
            HalleyAddon.LOG.info("SA-03B JuMBO: jolt {} stripped {} blocks within {} blocks of where it was called.", this.jolt + 1, this.stripped, Math.round(this.reach));
        }
    }

    private void stripChunk(LevelChunk chunk, Map<BlockPos, BlockState> blocks) {
        BlockState air = Blocks.AIR.defaultBlockState();
        int bottom = this.level.getMinBuildHeight();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++) {
            for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
                if (Math.hypot(x + 0.5 - this.origin.x, z + 0.5 - this.origin.z) > this.reach) {
                    continue;
                }
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
                for (int y = top; y >= Math.max(bottom, top - 48); y--) {
                    at.set(x, y, z);
                    BlockState state = chunk.getBlockState(at);
                    if (state.isAir()) {
                        continue;
                    }
                    if (state.is(BlockTags.LEAVES)) {
                        // natural leaves only (never placed ones), a third more each jolt
                        boolean natural = !state.hasProperty(LeavesBlock.PERSISTENT) || !state.getValue(LeavesBlock.PERSISTENT);
                        if (natural && this.noise(x, y, z, 1) < (this.jolt + 1) / 3.0) {
                            blocks.put(at.immutable(), air);
                        }
                        continue;
                    }
                    if (state.is(BlockTags.LOGS)) {
                        continue;
                    }
                    if (plant(state)) {
                        if (this.noise(x, y, z, 2) < (this.jolt + 1) / 2.0) {
                            blocks.put(at.immutable(), air);
                        }
                        continue;
                    }
                    if (state.is(Blocks.SNOW)) {
                        if (this.jolt >= 1) {
                            blocks.put(at.immutable(), air);
                        }
                        continue;
                    }
                    // the ground (or a roof): nothing under it is in the wind
                    break;
                }
            }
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
