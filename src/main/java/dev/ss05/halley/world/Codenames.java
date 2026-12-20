package dev.ss05.halley.world;

/**
 * The codenames this addon's skills carry on the Stellar Remote and in their HUDs. The Shooting Star numbers its own
 * skills SS-01, SS-02 and so on, and every release may add one; this addon's skills have a series of their own, SA
 * (Shooting star Addition), so they can never clash with a built-in skill, whatever The Shooting Star adds. A new
 * skill of this addon takes the next SA number.
 */
public final class Codenames {
    /** Halley, the comet. */
    public static final String HALLEY = "SA-01";
    /** Luna, the moonfall. */
    public static final String LUNA = "SA-02";
    /** Proxima, the flare star's coronal mass ejection (SA-03 is kept for a skill between the moon and a star, the user, 2026-11-05). */
    public static final String PROXIMA = "SA-04A";
    /** The Proxima CME, the same star's far bigger shot (2.0.0: SA-04 became two skills, as SA-03 did; 2026-12-17 (Fable, C3)). */
    public static final String PROXIMA_CME = "SA-04B";
    /** Roche, the ice world torn apart at Earth's Roche limit (2.0.0: SA-03 became two skills, SA-03A and SA-03B, Adam, 2026-11-15). */
    public static final String ROCHE = "SA-03A";
    /** JuMBO, the starless giant that brakes Earth's spin (2.0.0, SA-03's second half). */
    public static final String JUMBO = "SA-03B";
    /** Stellar Convergence: every ticked weapon at once (not a weapon of its own, so before the others). */
    public static final String CONVERGENCE = "SA-00";

    private Codenames() {
    }
}
