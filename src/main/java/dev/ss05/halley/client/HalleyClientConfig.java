package dev.ss05.halley.client;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * How SS-05 looks on this computer: {@code config/shooting_star_addition-client.toml}. These only change what you see,
 * never what the strike does, so every player can set them for themselves.
 */
public final class HalleyClientConfig {
    public static final ModConfigSpec SPEC;

    /** How to draw while a shader pack is on (see {@code ShaderPacks}). */
    public enum PackMode {
        /** Draw the shader-pack way whenever a shader pack is on. */
        AUTO,
        /** Always draw the shader-pack way, even without one (to compare, or if a pack isn't detected). */
        ALWAYS,
        /** Never: always use SS-05's own shaders (a shader pack then hides the comet and the sky). */
        NEVER
    }

    private static final ModConfigSpec.BooleanValue SKY;
    private static final ModConfigSpec.BooleanValue DARKEN_LAND;
    private static final ModConfigSpec.BooleanValue EXTRA_EFFECTS;
    private static final ModConfigSpec.BooleanValue ROCHE_RING_BAND;
    private static final ModConfigSpec.BooleanValue WORLD_FLASHES;
    private static final ModConfigSpec.BooleanValue COMET_MARKER;
    private static final ModConfigSpec.EnumValue<PackMode> SHADER_PACKS;
    private static final ModConfigSpec.BooleanValue TITLE_CARDS;
    private static final ModConfigSpec.BooleanValue LUNA_MUSIC;
    private static final ModConfigSpec.BooleanValue NO_COOLDOWN;
    private static final ModConfigSpec.BooleanValue EVAC_LIFT;
    private static final ModConfigSpec.BooleanValue KEEP_MOON;
    private static final ModConfigSpec.BooleanValue MEGALOPHOBIA;
    private static final ModConfigSpec.BooleanValue JUMBO_HOLD_FAR_LAND;
    private static final ModConfigSpec.BooleanValue SA03_JUMBO;
    private static final ModConfigSpec.ConfigValue<String> SA03_SLIDERS_ROCHE;
    private static final ModConfigSpec.ConfigValue<String> SA03_SLIDERS_JUMBO;
    private static final ModConfigSpec.BooleanValue SA04_CME;
    private static final ModConfigSpec.ConfigValue<String> SA04_SLIDERS_FLARE;
    private static final ModConfigSpec.ConfigValue<String> SA04_SLIDERS_CME;
    private static final ModConfigSpec.BooleanValue EXTENDED_FILMS;
    private static final ModConfigSpec.BooleanValue EDUCATIONAL;
    private static final ModConfigSpec.ConfigValue<String> FAMILY_TIPS_SEEN;
    private static final ModConfigSpec.ConfigValue<String> CHANGELOG_SEEN;
    private static final ModConfigSpec.BooleanValue EPIC_MODE;
    private static final ModConfigSpec.BooleanValue IMPERIAL;
    private static final ModConfigSpec.BooleanValue CLOSE_ON_PICK;
    private static final ModConfigSpec.BooleanValue HOLD_TO_CAST;
    private static final ModConfigSpec.BooleanValue STACK_MUSIC;
    private static final ModConfigSpec.EnumValue<ImpactFrames> IMPACT_FRAMES;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> CONVERGENCE;
    private static final ModConfigSpec.BooleanValue CONVERGENCE_RING;
    private static final ModConfigSpec.BooleanValue CONVERGENCE_PLATE;
    private static final ModConfigSpec.BooleanValue CONVERGENCE_PLATE_OLD;
    private static final ModConfigSpec.BooleanValue MENU_PLATES;
    private static final ModConfigSpec.BooleanValue PLATES_FOLDED;
    private static final ModConfigSpec.BooleanValue LESS_USED_OPEN;
    private static final ModConfigSpec.EnumValue<ConvergenceShake> CONVERGENCE_SHAKE;
    private static final ModConfigSpec.EnumValue<ConvergenceFilm> CONVERGENCE_FILM;
    /** What Stellar Convergence fires out of the box: every weapon but Gravitia (which only the menu chooses). */
    private static final List<String> CONVERGENCE_DEFAULT = List.of("the_shooting_star", "gungnir", "seven_stars", "tesseract", "halley", "luna", "proxima");

    /** How strong Halley's and Luna's impact frames are (F on the addon's plate cycles them). */
    public enum ImpactFrames {
        FULL(1.0F), SOFT(0.35F), OFF(0.0F);

        public final float strength;

        ImpactFrames(float strength) {
            this.strength = strength;
        }

        public ImpactFrames next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    /**
     * Stellar Convergence's film (F on its card; 1.9.0, Adam's pick: a setting): PANELS = each weapon's shot frozen into
     * a comic panel in turn; SPLIT = the screen split into a live part per weapon (his idea of 2026-11-05).
     */
    public enum ConvergenceFilm {
        PANELS, SPLIT;

        public ConvergenceFilm next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    /** The screen shake while a Stellar Convergence hits (X on its plate cycles it; the user, 2026-11-05). */
    public enum ConvergenceShake {
        CAPPED, FULL, OFF;

        public ConvergenceShake next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("How Halley and Luna look on this computer. These only change what you see.").push("looks");
        SKY = b.comment("The sky goes dark while the comet comes in (stars, an aurora, the comet lighting up the air),",
                "and hazy with ice after the impact (a halo and sun dogs round the sun).")
            .define("sky", true);
        DARKEN_LAND = b.comment("The land dims under that dark sky, so the comet's light stands out.")
            .define("darken_land", true);
        EXTRA_EFFECTS = b.comment("Fragments bursting in the sky, ice thrown out of the crater, cracks across the ground,",
                "the shock wall, the heart's beam and glittering air after the impact.")
            .define("extra_effects", true);
        WORLD_FLASHES = b.comment("The whole world lights up for an instant at touchdown and at the impact.",
                "Turn this off if flashing light bothers you.")
            .define("world_flashes", true);
        COMET_MARKER = b.comment("An arrow at the edge of the screen pointing at the comet while it's out of view.")
            .define("comet_marker", true);
        SHADER_PACKS = b.comment("Shader packs (Iris) only show what is drawn with Minecraft's own shaders, so while one is on",
                "Halley paints its comet and sky onto textures first and draws those the way the pack expects.",
                "AUTO: do that whenever a shader pack is on. ALWAYS: do it all the time. NEVER: don't (with a",
                "shader pack on, the comet and the sky then won't show).",
                "AUTO only sees Iris (and ports that keep Iris's API). With OptiFine's shaders, set ALWAYS.")
            .defineEnum("shader_packs", PackMode.AUTO);
        TITLE_CARDS = b.comment("The skills' title cards in their films (SA-01 HALLEY, SA-02 LUNA, and Proxima's PROXIMA CENTAURI,",
                "DYSON SPHERE, SOLAR FLARE, CORONAL MASS EJECTION and SA-04 PROXIMA). Shown with RimuLib's legacy film style too.")
            .define("title_cards", true);
        ROCHE_RING_BAND = b.comment("SA-03A Roche's ring is drawn as a solid band of ice with its pieces on it. false: only the pieces, as in",
                "2.0.0 (if a shader pack draws the band wrong).")
            .define("roche_ring_band", true);
        b.pop();

        b.comment("Your switches in the Stellar Remote's menu (H). They are saved here when you flip them there.").push("stellar_remote");
        LUNA_MUSIC = b.comment("Play the skills' music: Luna's as the moon comes down, Proxima's as the flare comes in (M in the remote's menu).")
            .define("luna_music", true);
        NO_COOLDOWN = b.comment("Cast without cooldowns where the server allows it (its no_cooldown setting; C in the remote's",
                "menu). Has no effect on a server that doesn't allow it.")
            .define("no_cooldown", true);
        EVAC_LIFT = b.comment("In creative, standing where your own strike lands: true lifts you straight up above it, false",
                "takes you out to the crater's edge (onto land that is loaded, else up). E in the remote's menu.")
            .define("evac_lift", true);
        KEEP_MOON = b.comment("Luna's moon model stays where it landed instead of crumbling into the block moon, until you switch",
                "this off or leave the world (for filming). L in the remote's menu.")
            .define("keep_moon", false);
        MEGALOPHOBIA = b.comment("Megalophobia mode: SA-03A Roche's ice world and SA-03B JuMBO never look wider than about 10 degrees",
                "in the land's sky (their films stay as they are). 9 on their cards in the remote's menu.")
            .define("megalophobia", false);
        JUMBO_HOLD_FAR_LAND = b.comment("While SA-03B JuMBO tears up the land (from the sky lurching until its wind dies), Distant",
                "Horizons stops generating far-off land for its distant view, so the computer's time goes to the destruction; it is",
                "put back as it was afterwards (your Distant Horizons settings aren't changed). Does nothing without Distant Horizons.")
            .define("jumbo_hold_far_land", true);
        SA03_JUMBO = b.comment("SA-03's row on the remote: false fires SA-03A Roche, true SA-03B JuMBO. G on its card switches it.")
            .define("sa03_jumbo", false);
        SA03_SLIDERS_ROCHE = b.comment("SA-03's sliders kept for Roche while the row is set to JuMBO (written by the game).")
            .define("sa03_sliders_roche", "");
        SA03_SLIDERS_JUMBO = b.comment("SA-03's sliders kept for JuMBO while the row is set to Roche (written by the game).")
            .define("sa03_sliders_jumbo", "");
        SA04_CME = b.comment("SA-04's row on the remote: false fires SA-04A, Proxima's solar flare, true SA-04B, the CME. G on its card",
                "switches it.")
            .define("sa04_cme", false);
        SA04_SLIDERS_FLARE = b.comment("SA-04's sliders kept for the solar flare while the row is set to the CME (written by the game).")
            .define("sa04_sliders_flare", "");
        SA04_SLIDERS_CME = b.comment("SA-04's sliders kept for the CME while the row is set to the solar flare (written by the game).")
            .define("sa04_sliders_cme", "");
        // 2026-12-17 (Fable, C3): Adam asked for these two as separate switches that mix freely ("make sure u can mix and
        // match the 2 modes"). Extended changes the strike's own clock, so it is the caster's and goes to the server.
        EXTENDED_FILMS = b.comment("Extended cutscenes: the films that have a longer cut play it (SA-04B's CME: 102 s instead of 59 s, with",
                "more shots). Cooler, but less good for short-form videos. It is yours as the caster: everyone watching your",
                "strike sees its length. The ; key in the remote's menu.")
            .define("extended_films", false);
        EDUCATIONAL = b.comment("Educational mode: short labels in the films that point out the real science (only on your own screen).",
                "The ' key in the remote's menu.")
            .define("educational_mode", false);
        FAMILY_TIPS_SEEN = b.comment("The skill rows whose 'two skills in one' page you have seen (written by the game).")
            .define("family_tips_seen", "");
        CHANGELOG_SEEN = b.comment("The newest version whose changelog you have opened (Tab in the remote's menu; written by the game).")
            .define("changelog_seen", "");
        EPIC_MODE = b.comment("Luna's Epic mode: the moon you call down falls slower and more ominously (20 s from the alarm to the",
                "impact instead of 16; everyone watching sees it), with the long cut of her music. G in the remote's menu.")
            .define("epic_mode", false);
        IMPERIAL = b.comment("Distances in the films' readouts (altitude, the flare's front, the shock wave): false for kilometres",
                "and metres, true for miles and feet. The - key in the remote's menu.")
            .define("imperial_units", false);
        STACK_MUSIC = b.comment("Strikes cast one after another each keep their own music playing (true), or the newest one's music",
                "takes over (false). The = key in the remote's menu.")
            .define("stack_music", false);
        CLOSE_ON_PICK = b.comment("Clicking a skill in the remote's menu picks it and closes the menu (true), or the menu stays open",
                "(false, as before). The [ key in the remote's menu.")
            .define("close_menu_on_pick", false);
        HOLD_TO_CAST = b.comment("Holding right-click with the Stellar Remote casts again and again (true), or once per click (false,",
                "so a held click doesn't fire a skill many times; clicking again still casts again). The ] key in the remote's menu.")
            .define("hold_to_cast", false);
        IMPACT_FRAMES = b.comment("Halley's and Luna's impact frames (the screen flashing to negative at an impact): FULL, SOFT",
                "(fainter) or OFF. F in the remote's menu.")
            .defineEnum("impact_frames", ImpactFrames.FULL);
        CONVERGENCE = b.comment("SA-00 Stellar Convergence: the remote's skills it fires, by id (ticked with 1-9 on its plate in the",
                "remote's menu). Each fires with its own sliders.")
            .defineListAllowEmpty("convergence", CONVERGENCE_DEFAULT, () -> "", entry -> entry instanceof String);
        CONVERGENCE_RING = b.comment("Stellar Convergence: true spreads its weapons in a ring round the crosshair, false puts them all on",
                "it. R in the remote's menu.")
            .define("convergence_ring", false);
        CONVERGENCE_PLATE = b.comment("Stellar Convergence's plate in the remote's menu, shown while it is the selected skill (false: just its",
                "name). V in the remote's menu.")
            .define("convergence_plate", true);
        CONVERGENCE_PLATE_OLD = b.comment("Stellar Convergence's plate in its old look: always shown in the remote's menu, at the addon plate's",
                "size (false: the smaller one, shown while it is the selected skill). T in the remote's menu.")
            .define("convergence_plate_old", false);
        CONVERGENCE_SHAKE = b.comment("The screen shake while a Stellar Convergence is on its way and for 20 s after it hits: CAPPED (no",
                "stronger than one big weapon's, though every weapon shakes), FULL (every weapon's added up) or OFF. X in the remote's menu.")
            .defineEnum("convergence_shake", ConvergenceShake.CAPPED);
        CONVERGENCE_FILM = b.comment("Stellar Convergence's film: PANELS (each weapon's shot frozen into a comic panel, the grid shattering",
                "as they hit) or SPLIT (experimental, heavy on big setups: the screen split into a live part for each weapon). F in the",
                "remote's menu, on Stellar Convergence's card.")
            .defineEnum("convergence_film", ConvergenceFilm.PANELS);
        MENU_PLATES = b.comment("The addon's plates in the remote's menu (its settings, and Stellar Convergence's): false hides them and",
                "their keys. The settings above still apply; change them in this file.")
            .define("menu_plates", true);
        PLATES_FOLDED = b.comment("The plates collapsed to a small tag in the remote's menu (Backspace there collapses and expands them).")
            .define("plates_folded", false);
        LESS_USED_OPEN = b.comment("The \"Less used\" group of the selected skill's settings open (0 in the remote's menu).")
            .define("less_used_open", false);
        b.pop();
        SPEC = b.build();
    }

    private HalleyClientConfig() {
    }

    public static boolean sky() {
        return get(SKY);
    }

    public static void setSky(boolean on) {
        set(SKY, on);
    }

    public static boolean darkenLand() {
        return get(DARKEN_LAND);
    }

    public static void setDarkenLand(boolean on) {
        set(DARKEN_LAND, on);
    }

    public static boolean extraEffects() {
        return get(EXTRA_EFFECTS);
    }

    public static void setExtraEffects(boolean on) {
        set(EXTRA_EFFECTS, on);
    }

    /** Whether Roche's ring has its band, or only its pieces (for a shader pack that draws the band wrong). */
    public static boolean rocheRingBand() {
        return get(ROCHE_RING_BAND);
    }

    public static boolean worldFlashes() {
        return get(WORLD_FLASHES);
    }

    public static void setWorldFlashes(boolean on) {
        set(WORLD_FLASHES, on);
    }

    /** The films' title cards (on by default, also in RimuLib's legacy film style; the user, 2026-11-18). */
    public static boolean titleCards() {
        return get(TITLE_CARDS);
    }

    public static void setTitleCards(boolean on) {
        set(TITLE_CARDS, on);
    }

    public static boolean cometMarker() {
        return get(COMET_MARKER);
    }

    public static void setCometMarker(boolean on) {
        set(COMET_MARKER, on);
    }

    public static void setShaderPacks(PackMode mode) {
        set(SHADER_PACKS, mode);
    }

    /** The plates folded to a small tag in the remote's menu (Backspace; 1.9.0). */
    public static boolean platesFolded() {
        return get(PLATES_FOLDED);
    }

    public static void setPlatesFolded(boolean on) {
        set(PLATES_FOLDED, on);
    }

    /** The selected skill's "Less used" group open (0; 1.9.0). */
    public static boolean lessUsedOpen() {
        return get(LESS_USED_OPEN);
    }

    public static void setLessUsedOpen(boolean on) {
        set(LESS_USED_OPEN, on);
    }

    public static boolean lunaMusic() {
        return get(LUNA_MUSIC);
    }

    public static void setLunaMusic(boolean on) {
        set(LUNA_MUSIC, on);
    }

    /** Your own no-cooldown switch (it only counts where the server allows no-cooldown). */
    public static boolean noCooldown() {
        return get(NO_COOLDOWN);
    }

    public static void setNoCooldown(boolean on) {
        set(NO_COOLDOWN, on);
    }

    /** Your evac switch: true lifts you straight up, false takes you to the crater's edge. */
    public static boolean evacLift() {
        return get(EVAC_LIFT);
    }

    public static void setEvacLift(boolean on) {
        set(EVAC_LIFT, on);
    }

    /** Your Epic mode switch: the moons you call down fall slower (see EpicMode). */
    public static boolean epicMode() {
        return get(EPIC_MODE);
    }

    public static void setEpicMode(boolean on) {
        set(EPIC_MODE, on);
    }

    /** Your units for the films' readouts: miles and feet (true) or kilometres and metres. */
    public static boolean imperial() {
        return get(IMPERIAL);
    }

    public static void setImperial(boolean on) {
        set(IMPERIAL, on);
    }

    /** Whether strikes' music stacks (each keeps playing) or the newest takes over. */
    public static boolean stackMusic() {
        return get(STACK_MUSIC);
    }

    public static void setStackMusic(boolean on) {
        set(STACK_MUSIC, on);
    }

    /** Whether picking a skill in the remote's menu closes it. */
    public static boolean closeMenuOnPick() {
        return get(CLOSE_ON_PICK);
    }

    public static void setCloseMenuOnPick(boolean on) {
        set(CLOSE_ON_PICK, on);
    }

    /** Whether holding right-click with the remote casts again and again (off: once per click). */
    public static boolean holdToCast() {
        return get(HOLD_TO_CAST);
    }

    public static void setHoldToCast(boolean on) {
        set(HOLD_TO_CAST, on);
    }

    /** Your keep-the-moon switch: Luna's moon model stays after it lands. */
    public static boolean keepMoon() {
        return get(KEEP_MOON);
    }

    public static void setKeepMoon(boolean on) {
        set(KEEP_MOON, on);
    }

    /** Megalophobia mode (2.0.0): Roche and JuMBO stay small in the land's sky. */
    public static boolean jumboHoldFarLand() {
        return get(JUMBO_HOLD_FAR_LAND);
    }

    public static boolean megalophobia() {
        return get(MEGALOPHOBIA);
    }

    public static void setMegalophobia(boolean on) {
        set(MEGALOPHOBIA, on);
    }

    /** SA-03's row: JuMBO (true) or Roche (false). */
    public static boolean sa03Jumbo() {
        return get(SA03_JUMBO);
    }

    public static void setSa03Jumbo(boolean jumbo) {
        set(SA03_JUMBO, jumbo);
    }

    /** The sliders kept for one of SA-03's two (comma-separated numbers; empty: its defaults). */
    public static String sa03Sliders(boolean jumbo) {
        return get(jumbo ? SA03_SLIDERS_JUMBO : SA03_SLIDERS_ROCHE);
    }

    public static void setSa03Sliders(boolean jumbo, String values) {
        set(jumbo ? SA03_SLIDERS_JUMBO : SA03_SLIDERS_ROCHE, values);
    }

    /** SA-04's row (2026-12-17 (Fable, C3)): the CME (true) or the solar flare (false). */
    public static boolean sa04Cme() {
        return get(SA04_CME);
    }

    public static void setSa04Cme(boolean cme) {
        set(SA04_CME, cme);
    }

    /** The sliders kept for one of SA-04's two, as {@link #sa03Sliders}. */
    public static String sa04Sliders(boolean cme) {
        return get(cme ? SA04_SLIDERS_CME : SA04_SLIDERS_FLARE);
    }

    public static void setSa04Sliders(boolean cme, String values) {
        set(cme ? SA04_SLIDERS_CME : SA04_SLIDERS_FLARE, values);
    }

    /** Extended cutscenes (2026-12-17 (Fable, C3)): the longer cut of the films that have one; the caster's, sent to the server. */
    public static boolean extendedFilms() {
        return get(EXTENDED_FILMS);
    }

    public static void setExtendedFilms(boolean on) {
        set(EXTENDED_FILMS, on);
    }

    /** Educational mode (2026-12-17 (Fable, C3)): science labels in the films, on this screen only. */
    public static boolean educational() {
        return get(EDUCATIONAL);
    }

    public static void setEducational(boolean on) {
        set(EDUCATIONAL, on);
    }

    public static ImpactFrames impactFrames() {
        return get(IMPACT_FRAMES);
    }

    public static void setImpactFrames(ImpactFrames frames) {
        set(IMPACT_FRAMES, frames);
    }

    /** Stellar Convergence's ticked weapons, by skill id. */
    public static List<String> convergence() {
        return List.copyOf(get(CONVERGENCE));
    }

    public static void setConvergence(List<String> ids) {
        set(CONVERGENCE, List.copyOf(ids));
    }

    /** Stellar Convergence: in a ring round the crosshair (true) or all on it. */
    public static boolean convergenceRing() {
        return get(CONVERGENCE_RING);
    }

    public static void setConvergenceRing(boolean on) {
        set(CONVERGENCE_RING, on);
    }

    /** Stellar Convergence's plate shown in full (true) or folded to its name. */
    public static boolean convergencePlate() {
        return get(CONVERGENCE_PLATE);
    }

    public static void setConvergencePlate(boolean on) {
        set(CONVERGENCE_PLATE, on);
    }

    /** Stellar Convergence's plate in its old look (always shown, bigger) instead of the new one. */
    /** The addon's plates (and their keys) in the remote's menu; false: hidden (menu_plates). */
    public static boolean menuPlates() {
        return get(MENU_PLATES);
    }

    public static boolean convergencePlateOld() {
        return get(CONVERGENCE_PLATE_OLD);
    }

    public static void setConvergencePlateOld(boolean on) {
        set(CONVERGENCE_PLATE_OLD, on);
    }

    public static ConvergenceShake convergenceShake() {
        return get(CONVERGENCE_SHAKE);
    }

    public static void setConvergenceShake(ConvergenceShake shake) {
        set(CONVERGENCE_SHAKE, shake);
    }

    public static ConvergenceFilm convergenceFilm() {
        return get(CONVERGENCE_FILM);
    }

    public static void setConvergenceFilm(ConvergenceFilm film) {
        set(CONVERGENCE_FILM, film);
    }

    /** Sets and saves a switch (kept for this session if the config isn't loaded). */
    /** Whether the page of this family row (e.g. "sa03") has been seen. */
    public static boolean familyTipSeen(String id) {
        return java.util.Arrays.asList(get(FAMILY_TIPS_SEEN).split(",")).contains(id);
    }

    public static void setFamilyTipSeen(String id) {
        if (!familyTipSeen(id)) {
            String was = get(FAMILY_TIPS_SEEN);
            set(FAMILY_TIPS_SEEN, was.isEmpty() ? id : was + "," + id);
        }
    }

    /** The newest version whose changelog has been opened here ("" for none). */
    public static String changelogSeen() {
        return get(CHANGELOG_SEEN);
    }

    public static void setChangelogSeen(String version) {
        set(CHANGELOG_SEEN, version);
    }

    private static <T> void set(ModConfigSpec.ConfigValue<T> value, T on) {
        if (!SPEC.isLoaded()) {
            return;
        }
        try {
            value.set(on);
            value.save();
        } catch (IllegalStateException notLoadedYet) {
            // ignore: it stays at its default
        }
    }

    public static PackMode shaderPacks() {
        if (!SPEC.isLoaded()) {
            return PackMode.AUTO;
        }
        try {
            return SHADER_PACKS.get();
        } catch (IllegalStateException notLoadedYet) {
            return PackMode.AUTO;
        }
    }

    /** The setting's default until the config has loaded (keep_moon's is off). */
    private static <T> T get(ModConfigSpec.ConfigValue<T> value) {
        if (!SPEC.isLoaded()) {
            return value.getDefault();
        }
        try {
            return value.get();
        } catch (IllegalStateException notLoadedYet) {
            return value.getDefault();
        }
    }
}
