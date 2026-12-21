package dev.ss05.halley.world;

import dev.ss05.halley.CastTuning;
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
            params = params.withCraters(RocheGround.pickCraters(target, player.position(), seed, params,
                at -> !level.hasChunk(at[0] >> 4, at[1] >> 4) ? 0 : dry(level, at[0], at[1]) ? 1 : water(level, at[0], at[1]) ? 2 : 0,
                (x, z) -> !level.hasChunk(x >> 4, z >> 4) ? fallback : water(level, x, z)
                    ? level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) : ProximaStrike.groundAt(level, x, z)));
        }
        StarBridge.startRoche(player, target, seed, params, cast);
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
