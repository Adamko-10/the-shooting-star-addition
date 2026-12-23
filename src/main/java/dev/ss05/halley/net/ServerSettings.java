package dev.ss05.halley.net;

/**
 * What the server this game is connected to has set (client side; plain fields, so nothing client-only is loaded on a
 * dedicated server): whether players may switch the Stellar Remote's cooldowns off ({@code no_cooldown}) and whether
 * survival players may too ({@code no_cooldown_survival}), and the sizes the remote's menu shows our skills by
 * ({@link Widths}). Unknown (a server without the addon) until it says.
 */
public final class ServerSettings {
    private static volatile boolean known;
    private static volatile boolean noCooldown;
    private static volatile boolean survival;
    private static volatile Widths widths;
    /** Set by the client: what to do once the server has said (tell it the player's own switch). */
    public static volatile Runnable onReceived = () -> { };

    private ServerSettings() {
    }

    /** {@code widths} is null from a 2.0.0 server: {@link #widths()} then stays with this game's own. */
    public static void received(boolean noCooldown, boolean survival, Widths widths) {
        ServerSettings.noCooldown = noCooldown;
        ServerSettings.survival = survival;
        ServerSettings.widths = widths;
        ServerSettings.known = true;
        onReceived.run();
    }

    public static void forget() {
        known = false;
        noCooldown = false;
        survival = false;
        widths = null;
    }

    /** Whether the server has said (it runs the addon). */
    public static boolean known() {
        return known;
    }

    public static boolean noCooldown() {
        return noCooldown;
    }

    public static boolean survival() {
        return survival;
    }

    /**
     * The sizes the remote's menu shows our skills by: the server's once it has said (Codex C26: the client's own config
     * said 100 across where the server would cut 200), else this game's own config (singleplayer before the first
     * packet, the title screen, a dedicated server).
     */
    public static Widths widths() {
        Widths told = widths;
        return known && told != null ? told : Widths.local();
    }
}
