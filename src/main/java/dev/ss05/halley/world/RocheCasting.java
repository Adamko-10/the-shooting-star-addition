package dev.ss05.halley.world;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.NoCooldown;
import dev.ss05.halley.RocheConfig;
import dev.ss05.halley.RocheGround;
import dev.ss05.halley.RocheParams;
import dev.ss05.halley.compat.StarBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What happens when SA-03A's button is pressed (server side). The cooldown is handled by the remote itself (see NoCooldown). */
public final class RocheCasting {
    private RocheCasting() {
    }

    /** Returns false (and tells the player why) if the ice world can't be called right now. {@code cast} is the remote's sliders. */
    public static boolean cast(ServerPlayer player, CastTuning cast) {
        RocheConfig.Tuning config = RocheConfig.tuning();
        if (!config.enabled()) {
            StarBridge.deny(player, RocheInfo.title() + ": switched off on this server");
            return false;
        }
        // (with no cooldown, another may be called while one is still on its way)
        if (!NoCooldown.appliesTo(player) && !NoCooldown.casting() && StarBridge.rocheRunning(player)) {
            StarBridge.deny(player, RocheInfo.title() + ": the ice world is already on its way");
            return false;
        }
        ServerLevel level = player.serverLevel();
        // it comes down out of the sky: none in a world with a roof (the Nether), none onto a mark deep under the land
        if (level.dimensionType().hasCeiling()) {
            StarBridge.deny(player, RocheInfo.title() + ": there is no sky here");
            return false;
        }
        Vec3 target = StarBridge.aimGround(player, HalleyConfig.tuning().reach(), 260.0);
        if (ProximaStrike.groundAt(level, (int) Math.floor(target.x), (int) Math.floor(target.z)) > target.y + 6.0) {
            StarBridge.deny(player, RocheInfo.title() + ": the ice needs open sky over the mark");
            return false;
        }
        long seed = player.getRandom().nextLong();
        RocheParams params = RocheParams.of(cast.power());
        if (config.smallCraters()) {
            // the small craters' places: on loaded land only (Codex C13: unloaded land could hide a lake under the mark's
            // height), on the ground as it is now; a piece over water comes down in it (2026-12-01, his pick "water hits":
            // a blast of steam and waves, no crater), never in lava
            int fallback = (int) Math.floor(target.y);
            // the land this player can see: main takes their render distance or the server's, whichever is shorter (2026-12-22);
            // 1.20.1's server does not keep a player's own, so with a shorter one a far bowl may land out of their sight
            Vec3 from = player.position();
            double seen = level.getServer().getPlayerList().getViewDistance() * 16.0 + 8.0;
            params = params.withCraters(RocheGround.pickCraters(target, from, seed, params,
                seen + Math.hypot(target.x - from.x, target.z - from.z),
                at -> at[2] > 0 && !(Math.hypot(at[0] - from.x, at[1] - from.z) + at[2] < seen && loaded(level, at[0], at[1], at[2]))
                    || !level.hasChunk(at[0] >> 4, at[1] >> 4) ? 0 : dry(level, at[0], at[1]) ? 1 : water(level, at[0], at[1]) ? 2 : 0,
                (x, z) -> !level.hasChunk(x >> 4, z >> 4) ? fallback : water(level, x, z)
                    ? level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) : ProximaStrike.groundAt(level, x, z)));
        }
        HalleyAddon.LOG.debug("Roche: {} pieces placed at power {}", params.smallCount(), params.power());
        StarBridge.startRoche(player, target, seed, params, cast);
        return true;
    }

    /** Whether a whole bowl's land is loaded (its middle's is not enough: a bowl with a chunk missing is never finished being cut). */
    private static boolean loaded(ServerLevel level, int x, int z, int reach) {
        for (int cx = x - reach >> 4; cx <= x + reach >> 4; cx++) {
            for (int cz = z - reach >> 4; cz <= z + reach >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Whether the top of this column is water. */
    private static boolean water(ServerLevel level, int x, int z) {
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        return level.getBlockState(new BlockPos(x, top, z)).getFluidState().is(net.minecraft.tags.FluidTags.WATER);
    }

    /** Whether the top of this column isn't water (or lava). */
    private static boolean dry(ServerLevel level, int x, int z) {
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        return level.getBlockState(new BlockPos(x, top, z)).getFluidState().isEmpty();
    }
}
