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
    /** 2026-12-17 (Fable, C3): SA-04's: the solar flare (by default) or the CME. */
    private static final Map<UUID, Boolean> SA04_CME = new ConcurrentHashMap<>();
    /** 2026-12-17 (Fable, C3): each player's setting "Extended cutscenes", as their game last told the server (off by default). */
    private static final Map<UUID, Boolean> EXTENDED = new ConcurrentHashMap<>();
    /** On a client: whether SA-03's card is set to JuMBO. */
    public static volatile BooleanSupplier clientSa03Jumbo = () -> false;
    /** On a client: whether SA-04's card is set to the CME. */
    public static volatile BooleanSupplier clientSa04Cme = () -> false;
    /** On a client: the page shown the first time a family's row is picked in the menu (by its id), or null. */
    public static volatile java.util.function.Function<String, String> clientTip = id -> null;
    /** On a client: what follows the row's name in the menu (by its id): what its card's G switches to. */
    public static volatile java.util.function.Function<String, String> clientMark = id -> "";
    /** On a client: vanilla's BlockEntityWithoutLevelRenderer and Fabric's DynamicItemRenderer (intermediary-safe). */
    public static volatile Class<?> clientItemRenderer;
    public static volatile Class<?> clientDynamicItemRenderer;

    private Families() {
    }

    public static boolean sa03Jumbo(ServerPlayer player) {
        return SA03_JUMBO.getOrDefault(player.getUUID(), false);
    }

    public static boolean sa04Cme(ServerPlayer player) {
        return SA04_CME.getOrDefault(player.getUUID(), false);
    }

    /** Whether this player's casts run on the long film's clock, for the skills that have one (SA-04B's {@link ProximaCmeClock}). */
    public static boolean extended(ServerPlayer player) {
        return EXTENDED.getOrDefault(player.getUUID(), false);
    }

    public static void choose(ServerPlayer player, boolean sa03Jumbo, boolean sa04Cme, boolean extended) {
        EXTENDED.put(player.getUUID(), extended);
        SA03_JUMBO.put(player.getUUID(), sa03Jumbo);
        SA04_CME.put(player.getUUID(), sa04Cme);
    }

    public static void forget(ServerPlayer player) {
        SA03_JUMBO.remove(player.getUUID());
        SA04_CME.remove(player.getUUID());
        EXTENDED.remove(player.getUUID());
    }
}
