package dev.ss05.halley.world;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboConfig;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.compat.StarBridge;
import java.util.ArrayDeque;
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
import net.minecraft.world.level.ChunkPos;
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
 * <p>Only one JuMBO is in a server at a time ({@link #live()}). The day cycle's old value is kept in the overworld's
 * saved data from the moment it is switched off, so if the server stops or crashes while JuMBO is held, it is put back
 * the next time the server runs.
 */
public final class JumboStrike {
    private enum Phase { RUNNING, HELD, PASSING, DONE }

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
    /** The land round the caster still to be stripped by the jolt under way, nearest first. */
    private final ArrayDeque<ChunkPos> stripping = new ArrayDeque<>();
    private int jolt = -1;
    private int stripped;
    private Vec3 joltCentre = Vec3.ZERO;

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

    public boolean done() {
        return this.phase == Phase.DONE;
    }

    /** World ticks left before it lets itself pass. */
    public int ticksLeft() {
        return this.phase == Phase.HELD
            ? (int) Math.max(0L, this.config.timeOutTicks() - (this.level.getGameTime() - this.lockedAt)) : 0;
    }

    // ---- The clock. ------------------------------------------------------------------------------------------------

    public void tick(int t, @Nullable ServerPlayer caster) {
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
                    this.startJolt(i, caster);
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
        this.wind(t, caster);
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
        StarBridge.jumboState(player, this.statePhase(), this.ticksLeft(), this.config.timeOutTicks());
    }

    /** A player joins (or changes world): if JuMBO is held or passing, they are told. */
    public static void joined(ServerPlayer player) {
        if (live != null && live.phase != Phase.RUNNING) {
            live.tell(player);
        }
    }

    // ---- The day cycle (the game rule, kept in the saved data). ----------------------------------------------------

    private static void stopDay(MinecraftServer server) {
        Saved saved = Saved.of(server.overworld());
        GameRules.BooleanValue rule = server.getGameRules().getRule(GameRules.RULE_DAYLIGHT);
        if (!saved.active) {
            saved.active = true;
            saved.ruleWas = rule.get();
            saved.setDirty();
        }
        rule.set(false, server);
    }

    private static void restoreDay(MinecraftServer server) {
        Saved saved = Saved.of(server.overworld());
        if (saved.active) {
            server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(saved.ruleWas, server);
            saved.active = false;
            saved.setDirty();
        }
    }

    /** From the server tick: once after the server starts, a JuMBO cut off by a stop or a crash puts the day back. */
    public static void tickLingering(MinecraftServer server) {
        if (!checked) {
            checked = true;
            if (live == null && Saved.of(server.overworld()).active) {
                restoreDay(server);
                HalleyAddon.LOG.info("SA-03B JuMBO was still held when the server last stopped: the day cycle is back as it was.");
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
    private void wind(int t, @Nullable ServerPlayer caster) {
        if (this.reach <= 0.0 || t < JumboPlan.IMPACT) {
            return;
        }
        Vec3 centre = caster != null ? caster.position() : this.origin;
        long now = this.level.getGameTime();
        boolean gust = now % 20 == 0;
        boolean joltNow = this.phase == Phase.RUNNING && (t == JumboPlan.JOLTS[0] || t == JumboPlan.JOLTS[1] || t == JumboPlan.JOLTS[2]);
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

    // ---- The three jolts: the land stripped round the caster. ------------------------------------------------------

    private void startJolt(int i, @Nullable ServerPlayer caster) {
        if (!this.config.stripPlants() || this.reach <= 0.0) {
            return;
        }
        this.jolt = i;
        this.joltCentre = caster != null ? caster.position() : this.origin;
        this.stripping.clear();
        int r = (int) Math.ceil(this.reach / 16.0);
        int cx = Mth.floor(this.joltCentre.x) >> 4;
        int cz = Mth.floor(this.joltCentre.z) >> 4;
        java.util.List<ChunkPos> all = new java.util.ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if ((dx * dx + dz * dz) * 256.0 <= (this.reach + 24.0) * (this.reach + 24.0)) {
                    all.add(new ChunkPos(cx + dx, cz + dz));
                }
            }
        }
        all.sort(java.util.Comparator.comparingInt(p -> (p.x - cx) * (p.x - cx) + (p.z - cz) * (p.z - cz)));
        this.stripping.addAll(all);
        this.stripped = 0;
    }

    /** Works through the jolt under way, about 10 ms a tick, the stripped blocks of a tick painted together. */
    private void strip() {
        if (this.stripping.isEmpty()) {
            return;
        }
        long deadline = System.nanoTime() + 10_000_000L;
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        while (!this.stripping.isEmpty() && System.nanoTime() < deadline) {
            ChunkPos pos = this.stripping.poll();
            LevelChunk chunk = this.level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk != null) {
                this.stripChunk(chunk, blocks);
            }
        }
        if (!blocks.isEmpty()) {
            this.stripped += blocks.size();
            StarBridge.paint(this.level, blocks);
        }
        if (this.stripping.isEmpty()) {
            HalleyAddon.LOG.info("SA-03B JuMBO: jolt {} stripped {} blocks within {} blocks of the caster.", this.jolt + 1, this.stripped, Math.round(this.reach));
        }
    }

    private void stripChunk(LevelChunk chunk, Map<BlockPos, BlockState> blocks) {
        BlockState air = Blocks.AIR.defaultBlockState();
        int bottom = this.level.getMinBuildHeight();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++) {
            for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
                if (Math.hypot(x + 0.5 - this.joltCentre.x, z + 0.5 - this.joltCentre.z) > this.reach) {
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
