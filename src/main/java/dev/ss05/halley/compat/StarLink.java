package dev.ss05.halley.compat;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.HalleyParams;
import dev.ss05.halley.MoonParams;
import dev.ss05.halley.world.Excavation;
import com.mojang.brigadier.CommandDispatcher;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * What the addon needs from The Shooting Star, in its own types only. Implemented by {@code compat/tss/TssLink}, of
 * which the release jar holds one copy per supported version of The Shooting Star; {@link StarBridge} picks one.
 */
public interface StarLink {
    /** Adds Halley and Luna to the Stellar Remote. Throws if this version of The Shooting Star doesn't let it. */
    void install() throws Exception;

    /** Runs the strikes in progress, once per server tick (The Shooting Star 1.5.0+ doesn't run them for us). */
    void tick(MinecraftServer server);

    /** Forgets every strike in progress (the server stopped). */
    void clear();

    /** Catches Halley's and Luna's effect packets on the client (see compat/tss/client/StarClientBridge). */
    void installClient();

    /** The index The Shooting Star uses for Halley in its packets. */
    int skillIndex();

    /** The index The Shooting Star uses for Luna in its packets. */
    int moonIndex();

    /** Halley's or Luna's {@code Skill} object (for the test harness). */
    Object skill(boolean moon);

    /**
     * Starts a spell and broadcasts its effect packet to nearby players, like the built-in skills. Its timeline (the
     * server's and every client's film) runs at {@code tuning.speed()}, the remote's speed slider.
     */
    void startHalley(ServerPlayer caster, Vec3 target, long seed, HalleyParams params, CastTuning tuning);

    void startMoon(ServerPlayer caster, Vec3 target, long seed, MoonParams params, CastTuning tuning);

    /** Starts SA-03A Roche (2.0.0) for {@code caster} at {@code target}. */
    void startRoche(ServerPlayer caster, Vec3 target, long seed, dev.ss05.halley.RocheParams params, CastTuning tuning);

    /** Starts SA-03B JuMBO (2.0.0) for {@code caster}. */
    void startJumbo(ServerPlayer caster, long seed, CastTuning tuning);

    /** Tells {@code player} where a JuMBO held in time stands (see dev.ss05.halley.JumboState). */
    void jumboState(ServerPlayer player, int phase, String world, int sinceLock, int sincePass, int timeOut, boolean pushed,
                    int pusher, Vec3 at, float yaw, boolean film);

    /** Tells {@code player} of the bald spot in this world's clouds (2026-12-16, L1; {@code age} below 0: there is none). */
    void baldSky(ServerPlayer player, String world, double x, double z, double wide, int age);

    /** Tells {@code player} what a Proxima CME left in this world's sky (2026-12-17 (Fable, C3); {@code since} its impact, below 0: nothing). */
    void proximaCmeSky(ServerPlayer player, String world, Vec3 target, long seed, int[] params, int since);

    /**
     * Tells {@code player} of a ring Roche left in this world's sky: {@code ticks} it stays (or that it is gone, RocheParams.CLEARED),
     * the game time it {@code formed} at.
     */
    void rocheRing(ServerPlayer player, String world, Vec3 target, long seed, int ticks, long formed);

    /** {@code player} has changed world: their game has dropped the strikes of the one they left. */
    void changedWorld(ServerPlayer player);

    /** Starts SA-04B Proxima CME (2026-12-17 (Fable, C3)) for {@code caster} at {@code target}. */
    void startProximaCme(ServerPlayer caster, Vec3 target, long seed, dev.ss05.halley.ProximaCmeParams params, CastTuning tuning);

    /** Whether {@code player}'s CME is still on its way (not finishing its land). */
    boolean proximaCmeRunning(ServerPlayer player);

    /** Tells every player in the world about a fissure torn open next to a player (they draw it running). */
    void jumboFissure(net.minecraft.server.level.ServerLevel level, dev.ss05.halley.JumboWeather.Fissure fissure);

    /** Tells the players near it about a lump of mountain JuMBO tore off (they draw it flying). */
    void jumboLump(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float radius, float vx, float vy, float vz,
                   net.minecraft.world.level.block.state.BlockState block, int seed);

    /** Whether {@code player}'s Roche is still running. */
    boolean rocheRunning(ServerPlayer player);

    void startProxima(ServerPlayer caster, Vec3 target, long seed, dev.ss05.halley.ProximaParams params, CastTuning tuning);

    boolean proximaRunning(ServerPlayer player);

    /** A random solar flare near {@code near} (nobody cast it; see world/SolarFlares). */
    void startFlare(ServerPlayer near, Vec3 target, long seed, dev.ss05.halley.ProximaParams params, CastTuning tuning);

    boolean alreadyFlying(boolean moon, ServerPlayer player);

    /** The caster's currently running strike (its origin, target and seed), or null (the test harness only). */
    StrikeInfo activeStrike(boolean moon, java.util.UUID caster);

    /** The point on the ground under the crosshair (or under a creature in it), the way the built-in skills aim. */
    Vec3 aimGround(ServerPlayer player, double reach, double fallback);

    /** The purple action-bar message the remote uses when it refuses. */
    void deny(ServerPlayer player, String message);

    /** Resistance and fire resistance, refreshed every half second while the caster's own spell runs. */
    void ward(ServerPlayer caster);

    /** Whether a spell from {@code caster} may hit this entity (not the caster, their pets, armour stands...). */
    boolean affects(Entity entity, ServerPlayer caster);

    /** Kills outright, the way the other skills' strike zones do (bosses included). */
    void erase(ServerLevel level, LivingEntity victim, ServerPlayer attacker);

    /**
     * One hit of {@code damage}, the way the other skills hit when their damage slider is set: The Shooting Star's own
     * damage type; at {@link Float#POSITIVE_INFINITY} it erases, as {@link #erase} does.
     */
    void hit(ServerLevel level, LivingEntity victim, ServerPlayer attacker, float damage);

    /**
     * Takes a caster standing within {@code zone} of the target out of it, falling slowly: straight up ({@code lift}),
     * or out to {@code refuge} from the target when that land is loaded (else up). Never onto land that isn't loaded.
     */
    boolean liftClear(ServerPlayer caster, Vec3 target, double zone, double refuge, int ticks, boolean lift);

    /** Places blocks fast (straight into the chunk sections), relights and resends the chunks. */
    void paint(ServerLevel level, Map<BlockPos, BlockState> blocks);

    /** The operators' /ssa command (cast any remote skill without the remote). */
    void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher);

    /**
     * Copies a loaded chunk's sections from {@code fromY} to {@code toY} to build into off the server thread; whole
     * sections from {@code clearFrom} up start empty (a section-aligned y; {@link Integer#MAX_VALUE}: none).
     */
    Excavation.Sink sink(ServerLevel level, ChunkPos pos, int fromY, int toY, int clearFrom);

    /** Relights chunks written through a {@link Excavation.Sink} and sends each to its players once. */
    void relight(ServerLevel level, List<ChunkPos> chunks);

    /** Whether another mod's shield (a RimuLib ward) spares this column from strikes; safe off the server thread. */
    boolean spares(ServerLevel level, int x, int z);

    /**
     * Cuts everything above a floor away, a chunk at a time, nearest {@code centre} first: the same fast carver the
     * built-in skills use. {@code floor} returns {@link dev.ss05.halley.HalleyPlan#UNTOUCHED} outside the shape.
     * {@code loader} keeps the chunks it is waiting for loaded, a few at a time (null: only chunks already loaded).
     */
    Excavation excavate(ServerLevel level, Vec3 centre, double radius, Excavation.Floor floor,
                        Excavation.Surface surface, BlockPos spared, String name, int chunksPerTick, Excavation.Loader loader);
}
