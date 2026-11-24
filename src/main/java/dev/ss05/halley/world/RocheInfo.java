package dev.ss05.halley.world;

/**
 * How Roche is named and shown on the Stellar Remote. The menu also reads its description and key name from the
 * language file (assets/shooting_star_addition/lang/en_us.json), so wording changes go there.
 */
public final class RocheInfo {
    /** Also the icon's file name: assets/shooting_star_demo/textures/gui/sprites/skill/stellar_remote/roche.png */
    public static final String ID = "roche";
    /** The platform all the remote's skills belong to. */
    public static final String TIER = "The Shooting Star";
    /** Ice blue-white (Halley is ice-cyan, Luna moon-cheese gold, Proxima flare crimson). */
    public static final int COLOR = 0xA9D8F2;
    /**
     * GLFW key code 44 = comma: free in vanilla, The Shooting Star (H, J, U, I, K, Y) and the addon's plates and other
     * skills (O, N, Z, B). Players can rebind it in Controls or from the remote's menu.
     */
    public static final int DEFAULT_KEY = 44;

    /** "SA-03A · Roche" (see {@link Codenames}). */
    public static String title() {
        return Codenames.ROCHE + " · Roche";
    }

    private RocheInfo() {
    }
}
