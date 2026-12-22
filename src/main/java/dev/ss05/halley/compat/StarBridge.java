package dev.ss05.halley.compat;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.HalleyAddon;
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
 * How the rest of the addon reaches The Shooting Star. The code that touches it is {@code compat/tss/}, and the
 * release jar holds one copy of that per version of The Shooting Star it supports ({@code compat/v1_4_1/} and so on,
 * each mapped to that version's obfuscated names). {@link #install()} picks the copy for the version that is running
 * ({@link TssVersion}); everything else here hands over to it.
 *
 * <p>In the dev runs nothing is copied yet, so the plain {@code compat/tss/} is used.
 */
public final class StarBridge {
    /** Where the copies of compat/tss/ live in the release jar: this, then the version's {@link TssVersion#tag}. */
    public static final String VERSIONED = "dev.ss05.halley.compat.";
    /** compat/tss/ itself (dev runs only; the release jar has only the copies). */
    public static final String UNVERSIONED = "dev.ss05.halley.compat.tss";

    private static volatile StarLink link;
    private static volatile String problem = "not installed yet";

    private StarBridge() {
    }

    public static boolean installed() {
        return link != null;
    }

    public static String problem() {
        return problem;
    }

    /**
     * Adds Halley and Luna to the Stellar Remote: after the built-in skills, each with its own index, key binding,
     * menu row, tooltip line and cooldown, exactly as if they had been among them. Safe to call more than once.
     */
    public static synchronized boolean install() {
        if (link != null) {
            return true;
        }
        try {
            StarLink found = find();
            found.install();
            link = found;
            problem = "";
            return true;
        } catch (Throwable failed) {
            problem = failed.getClass().getSimpleName() + ": " + failed.getMessage();
            HalleyAddon.LOG.error("Halley and Luna couldn't attach to The Shooting Star, so the skills are disabled. "
                + "This usually means The Shooting Star was updated - see compat/tss/TssLink.java.", failed);
            return false;
        }
    }

    /** The copy of compat/tss/ built for the running version of The Shooting Star. */
    private static StarLink find() throws ReflectiveOperationException {
        String version = TssVersion.running();
        if (version == null) {
            throw new IllegalStateException("The Shooting Star isn't loaded");
        }
        ClassLoader loader = StarBridge.class.getClassLoader();
        for (String pkg : new String[] {VERSIONED + TssVersion.tag(version), UNVERSIONED}) {
            Class<?> type;
            try {
                type = Class.forName(pkg + ".TssLink", true, loader);
            } catch (ClassNotFoundException absent) {
                continue;
            }
            HalleyAddon.LOG.info("Attaching to The Shooting Star {} through {}", version, pkg);
            return (StarLink) type.getDeclaredConstructor().newInstance();
        }
        throw new IllegalStateException("this build of The Shooting Star Addition: SA Series doesn't support The Shooting Star " + version);
    }

    /** Runs the strikes in progress; from the loader's server tick. Does nothing if the addon didn't attach. */
    public static void tick(MinecraftServer server) {
        if (link != null) {
            link.tick(server);
        }
    }

    /** The operators' /ssa command; does nothing if the addon didn't attach. */
    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (link != null) {
            link.registerCommands(dispatcher);
        }
    }

    /** Forgets every strike in progress; when the server stops. */
    public static void clear() {
        if (link != null) {
            link.clear();
        }
    }

    /** The client half: catches Halley's and Luna's effect packets. Does nothing if the server half didn't attach. */
    public static void installClient() {
        if (link != null) {
            link.installClient();
        }
    }

    /** The index The Shooting Star uses for Halley in its packets, or -1 when it isn't attached. */
    public static int skillIndex() {
        return link != null ? link.skillIndex() : -1;
    }

    /** The index The Shooting Star uses for Luna in its packets, or -1 when it isn't attached. */
    public static int moonIndex() {
        return link != null ? link.moonIndex() : -1;
    }

    /** Halley's or Luna's {@code Skill} object, or null when it isn't attached (for the test harness). */
    public static Object skill(boolean moon) {
        return link != null ? link.skill(moon) : null;
    }

    private static StarLink link() {
        StarLink current = link;
        if (current == null) {
            throw new IllegalStateException("The Shooting Star Addition: SA Series isn't attached to The Shooting Star (" + problem + ")");
        }
        return current;
    }

    // ---- Handed over to the attached compat/tss/ (see StarLink for what each does) ---------------------------------

    public static void startHalley(ServerPlayer caster, Vec3 target, long seed, HalleyParams params, CastTuning tuning) {
        link().startHalley(caster, target, seed, params, tuning);
    }

    public static void startMoon(ServerPlayer caster, Vec3 target, long seed, MoonParams params, CastTuning tuning) {
        link().startMoon(caster, target, seed, params, tuning);
    }

    public static void startRoche(ServerPlayer caster, Vec3 target, long seed, dev.ss05.halley.RocheParams params, CastTuning tuning) {
        link().startRoche(caster, target, seed, params, tuning);
    }

    public static void startJumbo(ServerPlayer caster, long seed, CastTuning tuning) {
        link().startJumbo(caster, seed, tuning);
    }

    public static void jumboState(ServerPlayer player, int phase, String world, int sinceLock, int sincePass, int timeOut, boolean pushed,
                                  int pusher, Vec3 at, float yaw, boolean film) {
        link().jumboState(player, phase, world, sinceLock, sincePass, timeOut, pushed, pusher, at, yaw, film);
    }

    /** 2026-12-16 (Fable, L1): where this world's bald spot in the clouds is. */
    public static void baldSky(ServerPlayer player, String world, double x, double z, double wide, int age) {
        link().baldSky(player, world, x, z, wide, age);
    }

    /** 2026-12-17 (Fable, C3): what a Proxima CME left in this world's sky. */
    public static void proximaCmeSky(ServerPlayer player, String world, Vec3 target, long seed, int[] params, int since) {
        link().proximaCmeSky(player, world, target, seed, params, since);
    }

    /** A ring Roche left in this world's sky. */
    public static void rocheRing(ServerPlayer player, String world, Vec3 target, long seed, int ticks, long formed) {
        link().rocheRing(player, world, target, seed, ticks, formed);
    }

    /** A player has changed world: a strike running in the one they come to is sent to them again. */
    public static void changedWorld(ServerPlayer player) {
        if (installed()) {
            link().changedWorld(player);
        }
    }

    public static void startProximaCme(ServerPlayer caster, Vec3 target, long seed, dev.ss05.halley.ProximaCmeParams params, CastTuning tuning) {
        link().startProximaCme(caster, target, seed, params, tuning);
    }

    public static boolean proximaCmeRunning(ServerPlayer player) {
        return link().proximaCmeRunning(player);
    }

    public static void jumboFissure(net.minecraft.server.level.ServerLevel level, dev.ss05.halley.JumboWeather.Fissure fissure) {
        link().jumboFissure(level, fissure);
    }

    public static void jumboLump(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float radius, float vx, float vy,
                                 float vz, net.minecraft.world.level.block.state.BlockState block, int seed) {
        link().jumboLump(level, x, y, z, radius, vx, vy, vz, block, seed);
    }

    public static boolean rocheRunning(ServerPlayer player) {
        return link().rocheRunning(player);
    }

    public static void startProxima(ServerPlayer caster, Vec3 target, long seed, dev.ss05.halley.ProximaParams params, CastTuning tuning) {
        link().startProxima(caster, target, seed, params, tuning);
    }

    public static void startFlare(ServerPlayer near, Vec3 target, long seed, dev.ss05.halley.ProximaParams params, CastTuning tuning) {
        link().startFlare(near, target, seed, params, tuning);
    }

    public static boolean proximaRunning(ServerPlayer player) {
        return link().proximaRunning(player);
    }

    public static boolean alreadyFlying(ServerPlayer player) {
        return link().alreadyFlying(false, player);
    }

    public static boolean moonAlreadyFalling(ServerPlayer player) {
        return link().alreadyFlying(true, player);
    }

    /** The caster's currently running strike, or null (the test harness only). */
    public static StrikeInfo activeStrike(boolean moon, java.util.UUID caster) {
        return link != null ? link.activeStrike(moon, caster) : null;
    }

    public static Vec3 aimGround(ServerPlayer player, double reach, double fallback) {
        return link().aimGround(player, reach, fallback);
    }

    public static void deny(ServerPlayer player, String message) {
        link().deny(player, message);
    }

    public static void ward(ServerPlayer caster) {
        link().ward(caster);
    }

    public static boolean affects(Entity entity, ServerPlayer caster) {
        return link().affects(entity, caster);
    }

    public static void erase(ServerLevel level, LivingEntity victim, ServerPlayer attacker) {
        link().erase(level, victim, attacker);
    }

    public static void hit(ServerLevel level, LivingEntity victim, ServerPlayer attacker, float damage) {
        link().hit(level, victim, attacker, damage);
    }

    public static boolean liftClear(ServerPlayer caster, Vec3 target, double zone, double refuge, int ticks, boolean lift) {
        return link().liftClear(caster, target, zone, refuge, ticks, lift);
    }

    public static void paint(ServerLevel level, Map<BlockPos, BlockState> blocks) {
        link().paint(level, blocks);
    }

    public static Excavation.Sink sink(ServerLevel level, ChunkPos pos, int fromY, int toY, int clearFrom) {
        return link().sink(level, pos, fromY, toY, clearFrom);
    }

    public static void relight(ServerLevel level, List<ChunkPos> chunks) {
        link().relight(level, chunks);
    }

    public static boolean spares(ServerLevel level, int x, int z) {
        return link().spares(level, x, z);
    }

    public static Excavation excavate(ServerLevel level, Vec3 centre, double radius, Excavation.Floor floor,
                                      Excavation.Surface surface, BlockPos spared, String name, int chunksPerTick,
                                      Excavation.Loader loader) {
        return link().excavate(level, centre, radius, floor, surface, spared, name, chunksPerTick, loader);
    }
}
