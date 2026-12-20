package dev.ss05.halley.world;

/**
 * <b>FABLE'S FILE.</b> How SA-04B, the Proxima CME, is named and shown on the Stellar Remote (2026-12-17, task C3). It has no row and no
 * key of its own: it shares the solar flare's (G on the card switches them, see compat/tss/FamilySkill).
 */
public final class ProximaCmeInfo {
    /** Also its icon's file name: assets/shooting_star_demo/textures/gui/sprites/skill/stellar_remote/proxima_cme.png */
    public static final String ID = "proxima_cme";
    /** Hotter than the flare's crimson, toward the plasma's orange, so the two are told apart on the row. */
    public static final int COLOR = 0xFF5A2E;

    /**
     * "SA-04B · CME" (see {@link Codenames}). 2026-12-17 (Fable, C3, round 3): it was "SA-04B · Proxima CME", and RimuLib's list cut its row
     * (with "  [G]" after it) to "SA-04B · Proxima CM..." (Adam: "the text on the H menu is slightly cut off"). The card keeps the long name
     * (lang: gui.shooting_star_addition.card.proxima_cme).
     */
    public static String title() {
        return Codenames.PROXIMA_CME + " · CME";
    }

    private ProximaCmeInfo() {
    }
}
