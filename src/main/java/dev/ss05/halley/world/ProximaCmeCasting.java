package dev.ss05.halley.world;

import dev.ss05.halley.CastTuning;
import dev.ss05.halley.Families;
import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.NoCooldown;
import dev.ss05.halley.ProximaCmeConfig;
import dev.ss05.halley.ProximaCmeParams;
import dev.ss05.halley.compat.StarBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** <b>FABLE'S FILE.</b> What happens when SA-04B's button is pressed (server side; 2026-12-17, task C3), as {@link ProximaCasting}. */
public final class ProximaCmeCasting {
    /**
     * 2026-12-17 (Fable, C3 review): the clock a cast planned ahead of time must run on (Stellar Convergence times its impact by it), or
     * null: the caster's setting now. Server thread only, set just round that one cast.
     */
    private static Boolean planned;

    private ProximaCmeCasting() {
    }

    /** The clock the next casts run on, whatever the caster's setting says by then (true: the long film's); null to stop. */
    public static void planned(Boolean extended) {
        planned = extended;
    }

    /** Returns false (and tells the player why) if it can't be called right now. {@code cast} is the remote's sliders. */
    public static boolean cast(ServerPlayer player, CastTuning cast) {
        if (!ProximaCmeConfig.tuning().enabled()) {
            StarBridge.deny(player, ProximaCmeInfo.title() + ": switched off on this server");
            return false;
        }
        if (!NoCooldown.appliesTo(player) && !NoCooldown.casting() && StarBridge.proximaCmeRunning(player)) {
            StarBridge.deny(player, ProximaCmeInfo.title() + ": the ejection is already on its way");
            return false;
        }
        // it comes down out of the sky: none under a roof (the Nether), none onto a mark deep under the land
        if (player.serverLevel().dimensionType().hasCeiling()) {
            StarBridge.deny(player, ProximaCmeInfo.title() + ": there is no sky here");
            return false;
        }
        Vec3 target = StarBridge.aimGround(player, HalleyConfig.tuning().reach(), 260.0);
        int x = (int) Math.floor(target.x);
        int z = (int) Math.floor(target.z);
        // (reading the ground of a chunk that isn't loaded would make the server load or generate it on the spot)
        if (player.serverLevel().hasChunk(x >> 4, z >> 4) && ProximaStrike.groundAt(player.serverLevel(), x, z) > target.y + 6.0) {
            StarBridge.deny(player, ProximaCmeInfo.title() + ": it needs open sky over the mark");
            return false;
        }
        Vec3 way = target.subtract(player.position());
        // cast at one's own feet, the mark lies no way at all: the way they face
        float yaw = way.horizontalDistanceSqr() < 16.0 ? player.getYRot() : (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        boolean extended = planned != null ? planned : Families.extended(player);
        StarBridge.startProximaCme(player, target, player.getRandom().nextLong(), ProximaCmeParams.of(cast.power(), yaw, extended), cast);
        return true;
    }
}
