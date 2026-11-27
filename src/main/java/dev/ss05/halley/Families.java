package dev.ss05.halley;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2.0.0 (Adam: "Group them"): skills that share one row on the remote, the card beside it picking which fires. SA-03 is
 * SA-03A Roche or SA-03B JuMBO (G on its card). Each player's pick, as their game last told the server (Roche by
 * default); on a client, its own pick (set up by the client; Roche on a dedicated server).
 */
public final class Families {
    private static final Map<UUID, Boolean> SA03_JUMBO = new ConcurrentHashMap<>();
    /** On a client: whether SA-03's card is set to JuMBO. */
    public static volatile BooleanSupplier clientSa03Jumbo = () -> false;

    private Families() {
    }

    public static boolean sa03Jumbo(ServerPlayer player) {
        return SA03_JUMBO.getOrDefault(player.getUUID(), false);
    }

    public static void choose(ServerPlayer player, boolean sa03Jumbo) {
        SA03_JUMBO.put(player.getUUID(), sa03Jumbo);
    }

    public static void forget(ServerPlayer player) {
        SA03_JUMBO.remove(player.getUUID());
    }
}
