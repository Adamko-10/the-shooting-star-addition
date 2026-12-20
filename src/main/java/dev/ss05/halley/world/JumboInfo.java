package dev.ss05.halley.world;

/**
 * How JuMBO and its two choice rows are named and shown on the Stellar Remote. The menu also reads their descriptions
 * and key names from the language file (assets/shooting_star_addition/lang/en_us.json), so wording changes go there.
 */
public final class JumboInfo {
    /** Also the icon's file name: assets/shooting_star_demo/textures/gui/sprites/skill/stellar_remote/jumbo.png */
    public static final String ID = "jumbo";
    /** The two rows that only work while a JuMBO is held in time. */
    public static final String UNPAUSE_ID = "jumbo_unpause";
    public static final String PASS_ID = "jumbo_pass";
    /** The platform all the remote's skills belong to. */
    public static final String TIER = "The Shooting Star";
    /** Storm amber (its cloud bands); the rows are grey until JuMBO is held, then red. */
    public static final int COLOR = 0xE0A060;
    public static final int GREY = 0x7A7F88;
    public static final int RED = 0xFF3B3B;
    /**
     * GLFW key code 77 = M: free in vanilla, The Shooting Star (H, J, U, I, K, Y) and the addon's other skills (O, N, V, Z, B).
     * On our plate M switches the music while the menu is open (the plate's keys win while it shows). Players can rebind
     * it in Controls or from the remote's menu. The two rows have no key (they are picked in the menu).
     */
    public static final int DEFAULT_KEY = 77;

    /** "SA-03B · JuMBO" (see {@link Codenames}). */
    public static String title() {
        return Codenames.JUMBO + " · JuMBO";
    }

    private JumboInfo() {
    }
}
