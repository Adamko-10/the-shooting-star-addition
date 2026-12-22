package dev.ss05.halley.client;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.config.ConfigFile;
import java.util.List;

/**
 * How SS-05 looks on this computer: {@code config/shooting_star_addition-client.toml}. These only change what you see,
 * never what the strike does, so every player can set them for themselves. Read when the game starts and whenever
 * you join a world.
 */
public final class HalleyClientConfig {
    public static final ConfigFile SPEC = new ConfigFile(HalleyAddon.MOD_ID + "-client.toml");

    /** How to draw while a shader pack is on (see {@code ShaderPacks}). */
    public enum PackMode {
        /** Draw the shader-pack way whenever a shader pack is on. */
        AUTO,
        /** Always draw the shader-pack way, even without one (to compare, or if a pack isn't detected). */
        ALWAYS,
        /** Never: always use SS-05's own shaders (a shader pack then hides the comet and the sky). */
        NEVER
    }

    private static final ConfigFile.BoolValue SKY;
    private static final ConfigFile.BoolValue DARKEN_LAND;
    private static final ConfigFile.BoolValue EXTRA_EFFECTS;
    private static final ConfigFile.BoolValue ROCHE_RING_BAND;
    private static final ConfigFile.BoolValue WORLD_FLASHES;
    private static final ConfigFile.BoolValue COMET_MARKER;
    private static final ConfigFile.EnumValue<PackMode> SHADER_PACKS;
    private static final ConfigFile.BoolValue TITLE_CARDS;
    private static final ConfigFile.BoolValue LUNA_MUSIC;
    private static final ConfigFile.BoolValue NO_COOLDOWN;
    private static final ConfigFile.BoolValue EVAC_LIFT;
    private static final ConfigFile.BoolValue KEEP_MOON;
    private static final ConfigFile.BoolValue MEGALOPHOBIA;
    private static final ConfigFile.BoolValue JUMBO_HOLD_FAR_LAND;
    private static final ConfigFile.BoolValue SA03_JUMBO;
    private static final ConfigFile.StringValue SA03_SLIDERS_ROCHE;
    private static final ConfigFile.StringValue SA03_SLIDERS_JUMBO;
    private static final ConfigFile.BoolValue SA04_CME;
    private static final ConfigFile.StringValue SA04_SLIDERS_FLARE;
    private static final ConfigFile.StringValue SA04_SLIDERS_CME;
    private static final ConfigFile.BoolValue EXTENDED_FILMS;
    private static final ConfigFile.BoolValue EDUCATIONAL;
    private static final ConfigFile.StringValue FAMILY_TIPS_SEEN;
    private static final ConfigFile.StringValue CHANGELOG_SEEN;
    private static final ConfigFile.BoolValue EPIC_MODE;
    private static final ConfigFile.BoolValue IMPERIAL;
    private static final ConfigFile.BoolValue CLOSE_ON_PICK;
    private static final ConfigFile.BoolValue HOLD_TO_CAST;
    private static final ConfigFile.BoolValue STACK_MUSIC;
    private static final ConfigFile.EnumValue<ImpactFrames> IMPACT_FRAMES;
    private static final ConfigFile.StringListValue CONVERGENCE;
    private static final ConfigFile.BoolValue CONVERGENCE_RING;
    private static final ConfigFile.BoolValue CONVERGENCE_PLATE;
    private static final ConfigFile.BoolValue CONVERGENCE_PLATE_OLD;
    private static final ConfigFile.BoolValue MENU_PLATES;
    private static final ConfigFile.BoolValue PLATES_FOLDED;
    private static final ConfigFile.BoolValue LESS_USED_OPEN;
    private static final ConfigFile.EnumValue<ConvergenceShake> CONVERGENCE_SHAKE;
    private static final ConfigFile.EnumValue<ConvergenceFilm> CONVERGENCE_FILM;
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
        ConfigFile b = SPEC;
        b.section("looks", "How Halley and Luna look on this computer. These only change what you see.");
        SKY = b.define("sky", true, "The sky goes dark while the comet comes in (stars, an aurora, the comet lighting up the air),",
            "and hazy with ice after the impact (a halo and sun dogs round the sun).");
        DARKEN_LAND = b.define("darken_land", true, "The land dims under that dark sky, so the comet's light stands out.");
        EXTRA_EFFECTS = b.define("extra_effects", true,
            "Fragments bursting in the sky, ice thrown out of the crater, cracks across the ground,",
            "the shock wall, the heart's beam and glittering air after the impact.");
        WORLD_FLASHES = b.define("world_flashes", true, "The whole world lights up for an instant at touchdown and at the impact.",
            "Turn this off if flashing light bothers you.");
        COMET_MARKER = b.define("comet_marker", true, "An arrow at the edge of the screen pointing at the comet while it's out of view.");
        SHADER_PACKS = b.defineEnum("shader_packs", PackMode.AUTO,
            "Shader packs (Iris) only show what is drawn with Minecraft's own shaders, so while one is on",
            "Halley paints its comet and sky onto textures first and draws those the way the pack expects.",
            "AUTO: do that whenever a shader pack is on. ALWAYS: do it all the time. NEVER: don't (with a",
            "shader pack on, the comet and the sky then won't show).",
            "AUTO only sees Iris (and ports that keep Iris's API). With OptiFine's shaders, set ALWAYS.");
        TITLE_CARDS = b.define("title_cards", true,
            "The skills' title cards in their films (SA-01 HALLEY, SA-02 LUNA, and Proxima's PROXIMA CENTAURI,",
            "DYSON SPHERE, SOLAR FLARE, CORONAL MASS EJECTION and SA-04 PROXIMA). Shown with RimuLib's legacy film style too.");
        ROCHE_RING_BAND = b.define("roche_ring_band", true,
            "SA-03A Roche's ring is drawn as a solid band of ice with its pieces on it. false: only the pieces, as in",
            "2.0.0 (if a shader pack draws the band wrong).");

        b.section("stellar_remote", "Your switches in the Stellar Remote's menu (H). They are saved here when you flip them there.");
        LUNA_MUSIC = b.define("luna_music", true,
            "Play the skills' music: Luna's as the moon comes down, Proxima's as the flare comes in (M in the remote's menu).");
        NO_COOLDOWN = b.define("no_cooldown", true,
            "Cast without cooldowns where the server allows it (its no_cooldown setting; C in the remote's",
            "menu). Has no effect on a server that doesn't allow it.");
        EVAC_LIFT = b.define("evac_lift", true,
            "In creative, standing where your own strike lands: true lifts you straight up above it, false",
            "takes you out to the crater's edge (onto land that is loaded, else up). E in the remote's menu.");
        KEEP_MOON = b.define("keep_moon", false,
            "Luna's moon model stays where it landed instead of crumbling into the block moon, until you switch",
            "this off or leave the world (for filming). L in the remote's menu.");
        MEGALOPHOBIA = b.define("megalophobia", false,
            "Megalophobia mode: SA-03A Roche's ice world and SA-03B JuMBO never look wider than about 10 degrees",
            "in the land's sky (their films stay as they are). 9 on their cards in the remote's menu.");
        JUMBO_HOLD_FAR_LAND = b.define("jumbo_hold_far_land", true,
            "While SA-03B JuMBO tears up the land (from the sky lurching until its wind dies), Distant",
            "Horizons stops generating far-off land for its distant view, so the computer's time goes to the destruction; it is",
            "put back as it was afterwards (your Distant Horizons settings aren't changed). Does nothing without Distant Horizons.");
        SA03_JUMBO = b.define("sa03_jumbo", false,
            "SA-03's row on the remote: false fires SA-03A Roche, true SA-03B JuMBO. G on its card switches it.");
        SA03_SLIDERS_ROCHE = b.define("sa03_sliders_roche", "",
            "SA-03's sliders kept for Roche while the row is set to JuMBO (written by the game).");
        SA03_SLIDERS_JUMBO = b.define("sa03_sliders_jumbo", "",
            "SA-03's sliders kept for JuMBO while the row is set to Roche (written by the game).");
        SA04_CME = b.define("sa04_cme", false,
            "SA-04's row on the remote: false fires SA-04A, Proxima's solar flare, true SA-04B, the CME. G on its card",
            "switches it.");
        SA04_SLIDERS_FLARE = b.define("sa04_sliders_flare", "",
            "SA-04's sliders kept for the solar flare while the row is set to the CME (written by the game).");
        SA04_SLIDERS_CME = b.define("sa04_sliders_cme", "",
            "SA-04's sliders kept for the CME while the row is set to the solar flare (written by the game).");
        // 2026-12-17 (Fable, C3): Adam asked for these two as separate switches that mix freely ("make sure u can mix and
        // match the 2 modes"). Extended changes the strike's own clock, so it is the caster's and goes to the server.
        EXTENDED_FILMS = b.define("extended_films", false,
            "Extended cutscenes: the films that have a longer cut play it (SA-04B's CME: 102 s instead of 59 s, with",
            "more shots). Cooler, but less good for short-form videos. It is yours as the caster: everyone watching your",
            "strike sees its length. The ; key in the remote's menu.");
        EDUCATIONAL = b.define("educational_mode", false,
            "Educational mode: short labels in the films that point out the real science (only on your own screen).",
            "The ' key in the remote's menu.");
        FAMILY_TIPS_SEEN = b.define("family_tips_seen", "",
            "The skill rows whose 'two skills in one' page you have seen (written by the game).");
        CHANGELOG_SEEN = b.define("changelog_seen", "",
            "The newest version whose changelog you have opened (Tab in the remote's menu; written by the game).");
        EPIC_MODE = b.define("epic_mode", false,
            "Luna's Epic mode: the moon you call down falls slower and more ominously (20 s from the alarm to the",
            "impact instead of 16; everyone watching sees it), with the long cut of her music. G in the remote's menu.");
        IMPERIAL = b.define("imperial_units", false,
            "Distances in the films' readouts (altitude, the flare's front, the shock wave): false for kilometres",
            "and metres, true for miles and feet. The - key in the remote's menu.");
        STACK_MUSIC = b.define("stack_music", false,
            "Strikes cast one after another each keep their own music playing (true), or the newest one's music",
            "takes over (false). The = key in the remote's menu.");
        CLOSE_ON_PICK = b.define("close_menu_on_pick", false,
            "Clicking a skill in the remote's menu picks it and closes the menu (true), or the menu stays open",
            "(false, as before). The [ key in the remote's menu.");
        HOLD_TO_CAST = b.define("hold_to_cast", false,
            "Holding right-click with the Stellar Remote casts again and again (true), or once per click (false,",
            "so a held click doesn't fire a skill many times; clicking again still casts again). The ] key in the remote's menu.");
        IMPACT_FRAMES = b.defineEnum("impact_frames", ImpactFrames.FULL,
            "Halley's and Luna's impact frames (the screen flashing to negative at an impact): FULL, SOFT",
            "(fainter) or OFF. F in the remote's menu.");
        CONVERGENCE = b.defineList("convergence", CONVERGENCE_DEFAULT,
            "SA-00 Stellar Convergence: the remote's skills it fires, by id (ticked with 1-9 on its plate in the",
            "remote's menu). Each fires with its own sliders.");
        CONVERGENCE_RING = b.define("convergence_ring", false,
            "Stellar Convergence: true spreads its weapons in a ring round the crosshair, false puts them all on",
            "it. R in the remote's menu.");
        CONVERGENCE_PLATE = b.define("convergence_plate", true,
            "Stellar Convergence's plate in the remote's menu, shown while it is the selected skill (false: just its",
            "name). V in the remote's menu.");
        CONVERGENCE_PLATE_OLD = b.define("convergence_plate_old", false,
            "Stellar Convergence's plate in its old look: always shown in the remote's menu, at the addon plate's",
            "size (false: the smaller one, shown while it is the selected skill). T in the remote's menu.");
        CONVERGENCE_SHAKE = b.defineEnum("convergence_shake", ConvergenceShake.CAPPED,
            "The screen shake while a Stellar Convergence is on its way and for 20 s after it hits: CAPPED (no",
            "stronger than one big weapon's, though every weapon shakes), FULL (every weapon's added up) or OFF. X in the remote's menu.");
        CONVERGENCE_FILM = b.defineEnum("convergence_film", ConvergenceFilm.PANELS,
            "Stellar Convergence's film: PANELS (each weapon's shot frozen into a comic panel, the grid shattering",
            "as they hit) or SPLIT (experimental, heavy on big setups: the screen split into a live part for each weapon). F in the",
            "remote's menu, on Stellar Convergence's card.");
        MENU_PLATES = b.define("menu_plates", true,
            "The addon's plates in the remote's menu (its settings, and Stellar Convergence's): false hides them and",
            "their keys. The settings above still apply; change them in this file.");
        PLATES_FOLDED = b.define("plates_folded", false,
            "The plates collapsed to a small tag in the remote's menu (Backspace there collapses and expands them).");
        LESS_USED_OPEN = b.define("less_used_open", false,
            "The \"Less used\" group of the selected skill's settings open (0 in the remote's menu).");
    }

    private HalleyClientConfig() {
    }

    public static boolean sky() {
        return SKY.get();
    }

    public static void setSky(boolean on) {
        set(SKY, on);
    }

    public static boolean darkenLand() {
        return DARKEN_LAND.get();
    }

    public static void setDarkenLand(boolean on) {
        set(DARKEN_LAND, on);
    }

    public static boolean extraEffects() {
        return EXTRA_EFFECTS.get();
    }

    public static void setExtraEffects(boolean on) {
        set(EXTRA_EFFECTS, on);
    }

    /** Whether Roche's ring has its band, or only its pieces (for a shader pack that draws the band wrong). */
    public static boolean rocheRingBand() {
        return get(ROCHE_RING_BAND);
    }

    public static boolean worldFlashes() {
        return WORLD_FLASHES.get();
    }

    public static void setWorldFlashes(boolean on) {
        set(WORLD_FLASHES, on);
    }

    /** The films' title cards (on by default, also in RimuLib's legacy film style; the user, 2026-11-18). */
    public static boolean titleCards() {
        return TITLE_CARDS.get();
    }

    public static void setTitleCards(boolean on) {
        set(TITLE_CARDS, on);
    }

    public static boolean cometMarker() {
        return COMET_MARKER.get();
    }

    public static void setCometMarker(boolean on) {
        set(COMET_MARKER, on);
    }

    public static void setShaderPacks(PackMode mode) {
        SHADER_PACKS.set(mode);
        SPEC.save();
    }

    /** The plates folded to a small tag in the remote's menu (Backspace; 1.9.0). */
    public static boolean platesFolded() {
        return PLATES_FOLDED.get();
    }

    public static void setPlatesFolded(boolean on) {
        set(PLATES_FOLDED, on);
    }

    /** The selected skill's "Less used" group open (0; 1.9.0). */
    public static boolean lessUsedOpen() {
        return LESS_USED_OPEN.get();
    }

    public static void setLessUsedOpen(boolean on) {
        set(LESS_USED_OPEN, on);
    }

    public static boolean lunaMusic() {
        return LUNA_MUSIC.get();
    }

    public static void setLunaMusic(boolean on) {
        set(LUNA_MUSIC, on);
    }

    /** Your own no-cooldown switch (it only counts where the server allows no-cooldown). */
    public static boolean noCooldown() {
        return NO_COOLDOWN.get();
    }

    public static void setNoCooldown(boolean on) {
        set(NO_COOLDOWN, on);
    }

    /** Your evac switch: true lifts you straight up, false takes you to the crater's edge. */
    public static boolean evacLift() {
        return EVAC_LIFT.get();
    }

    public static void setEvacLift(boolean on) {
        set(EVAC_LIFT, on);
    }

    /** Your Epic mode switch: the moons you call down fall slower (see EpicMode). */
    public static boolean epicMode() {
        return EPIC_MODE.get();
    }

    public static void setEpicMode(boolean on) {
        set(EPIC_MODE, on);
    }

    /** Your units for the films' readouts: miles and feet (true) or kilometres and metres. */
    public static boolean imperial() {
        return IMPERIAL.get();
    }

    public static void setImperial(boolean on) {
        set(IMPERIAL, on);
    }

    /** Whether strikes' music stacks (each keeps playing) or the newest takes over. */
    public static boolean stackMusic() {
        return STACK_MUSIC.get();
    }

    public static void setStackMusic(boolean on) {
        set(STACK_MUSIC, on);
    }

    /** Whether picking a skill in the remote's menu closes it. */
    public static boolean closeMenuOnPick() {
        return CLOSE_ON_PICK.get();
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
        return KEEP_MOON.get();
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
        return IMPACT_FRAMES.get();
    }

    public static void setImpactFrames(ImpactFrames frames) {
        IMPACT_FRAMES.set(frames);
        SPEC.save();
    }

    /** Stellar Convergence's ticked weapons, by skill id. */
    public static List<String> convergence() {
        return List.copyOf(CONVERGENCE.get());
    }

    public static void setConvergence(List<String> ids) {
        CONVERGENCE.set(ids);
        SPEC.save();
    }

    /** Stellar Convergence: in a ring round the crosshair (true) or all on it. */
    public static boolean convergenceRing() {
        return CONVERGENCE_RING.get();
    }

    public static void setConvergenceRing(boolean on) {
        set(CONVERGENCE_RING, on);
    }

    /** Stellar Convergence's plate shown in full (true) or folded to its name. */
    public static boolean convergencePlate() {
        return CONVERGENCE_PLATE.get();
    }

    public static void setConvergencePlate(boolean on) {
        set(CONVERGENCE_PLATE, on);
    }

    /** Stellar Convergence's plate in its old look (always shown, bigger) instead of the new one. */
    /** The addon's plates (and their keys) in the remote's menu; false: hidden (menu_plates). */
    public static boolean menuPlates() {
        return MENU_PLATES.get();
    }

    public static boolean convergencePlateOld() {
        return CONVERGENCE_PLATE_OLD.get();
    }

    public static void setConvergencePlateOld(boolean on) {
        set(CONVERGENCE_PLATE_OLD, on);
    }

    public static ConvergenceShake convergenceShake() {
        return CONVERGENCE_SHAKE.get();
    }

    public static void setConvergenceShake(ConvergenceShake shake) {
        CONVERGENCE_SHAKE.set(shake);
        SPEC.save();
    }

    public static ConvergenceFilm convergenceFilm() {
        return CONVERGENCE_FILM.get();
    }

    public static void setConvergenceFilm(ConvergenceFilm film) {
        CONVERGENCE_FILM.set(film);
        SPEC.save();
    }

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

    private static <T> T get(ConfigFile.Value<T> value) {
        return value.get();
    }

    /** Sets and saves a switch (kept for this session if the config isn't loaded yet). */
    private static void set(ConfigFile.BoolValue value, boolean on) {
        value.set(on);
        SPEC.save();
    }

    private static void set(ConfigFile.StringValue value, String text) {
        value.set(text);
        SPEC.save();
    }

    public static PackMode shaderPacks() {
        return SHADER_PACKS.get();
    }
}
