package dev.ss05.halley;

import dev.ss05.halley.config.ConfigFile;

/**
 * Every tunable number of SS-05, in one place (SS-06's are in {@link MoonConfig}, added to the same file below).
 *
 * <p>Written to {@code config/shooting_star_addition-common.toml} the first time the game starts. Edit that file (or
 * change the defaults here and rebuild) - nothing else in the addon hard-codes these values. The file is read when
 * the game starts and again whenever a world or server starts.
 *
 * <p>The server's values decide everything: the strike reads them when it is fired and sends the sizes to every
 * client with the strike, so players with a different config still see the right crater.
 */
public final class HalleyConfig {
    public static final ConfigFile SPEC = new ConfigFile(HalleyAddon.MOD_ID + "-common.toml");

    private static final ConfigFile.IntValue COOLDOWN_SECONDS;
    private static final ConfigFile.IntValue TRENCH_LENGTH;
    private static final ConfigFile.IntValue TRENCH_WIDTH;
    private static final ConfigFile.IntValue TRENCH_DEPTH;
    private static final ConfigFile.IntValue CRATER_RADIUS;
    private static final ConfigFile.IntValue CRATER_DEPTH;
    private static final ConfigFile.DoubleValue BLAST_REACH;
    private static final ConfigFile.IntValue REACH;
    private static final ConfigFile.BoolValue CARVE_TERRAIN;
    private static final ConfigFile.BoolValue LEAVE_COMET_HEART;
    private static final ConfigFile.BoolValue FROST_RAYS;
    private static final ConfigFile.BoolValue EVACUATE_CREATIVE;
    private static final ConfigFile.BoolValue NO_COOLDOWN;
    private static final ConfigFile.BoolValue NO_COOLDOWN_SURVIVAL;
    private static final ConfigFile.IntValue CHUNKS_PER_TICK;
    private static final ConfigFile.IntValue DEFAULTS_VERSION;
    private static final ConfigFile.DoubleValue MAX_POWER;
    private static final ConfigFile.DoubleValue MAX_DAMAGE;
    private static final ConfigFile.DoubleValue MAX_SPEED;

    static {
        ConfigFile b = SPEC;

        b.section("skill", "Halley: a comet called down onto your crosshair. It comes in low over the horizon in front of",
            "you, touches down beyond the mark, ploughs a trench toward you and detonates on the mark.");
        COOLDOWN_SECONDS = b.defineInRange("cooldown_seconds", 60, 1, 3600,
            "Seconds before Halley can be fired again (the other Stellar Remote skills use 60).",
            "Creative mode always uses 1 second, like the other skills.");
        REACH = b.defineInRange("reach", 420, 32, 1024, "How far away (in blocks) your crosshair can place the mark.");

        b.section("impact", "The shape of the scar. Bigger numbers mean more blocks to cut, so very large values cost more time",
            "on the server tick the comet lands.");
        TRENCH_LENGTH = b.defineInRange("trench_length", 240, 32, 640, "Length of the trench the comet ploughs before it reaches the mark, in blocks.");
        TRENCH_WIDTH = b.defineInRange("trench_width", 40, 8, 64, "Width of the trench where it meets the crater, in blocks (it starts narrower).");
        TRENCH_DEPTH = b.defineInRange("trench_depth", 28, 2, 64, "Depth of the trench at its deepest, in blocks.");
        CRATER_RADIUS = b.defineInRange("crater_radius", 84, 12, 128, "Radius of the crater on the mark, in blocks. Everything inside it is erased.");
        CRATER_DEPTH = b.defineInRange("crater_depth", 32, 4, 96, "Depth of the crater, in blocks.");
        BLAST_REACH = b.defineInRange("blast_reach", 3.4, 1.0, 5.0,
            "How far the shock wave throws, hurts and frosts things, as a multiple of the crater radius.");
        CHUNKS_PER_TICK = b.defineInRange("chunks_per_tick", 12, 1, 64,
            "How many chunks of the trench are cut each tick (the crater cuts twice as many). Higher finishes",
            "big strikes sooner but makes each tick heavier; lower is gentler on a busy server.");
        DEFAULTS_VERSION = b.defineInRange("defaults_version", 1, 1, 99,
            "Which of the addon's default sizes this file was last brought up to; the addon sets it, leave it.",
            "1.9.0 made Halley's crater 1.5x as big and its blast reach much further: a file that still held 1.8's",
            "sizes untouched was moved to the new ones once (a file with sizes of its own is left as it is).");

        b.section("world", "What the strike leaves behind.");
        CARVE_TERRAIN = b.define("carve_terrain", true, "Cut the trench and crater into the world. If false the strike is purely visual and",
            "only hurts creatures (handy on servers that protect their terrain).");
        LEAVE_COMET_HEART = b.define("leave_comet_heart", true,
            "Leave the glowing comet heart crystal in the crater and the frozen trail down the trench.");
        FROST_RAYS = b.define("frost_rays", true, "Paint rays of snow out from the crater, like ejecta round a fresh lunar crater.");

        b.section("safety", "Safety.");
        EVACUATE_CREATIVE = b.define("evacuate_creative_caster", true,
            "Lift a creative-mode caster clear if they stand inside the crater, like the other skills do.");

        MoonConfig.define(b);
        RocheConfig.define(b);
        JumboConfig.define(b);
        ProximaConfig.define(b);
        ProximaCmeConfig.define(b);

        b.section("stellar_remote", "The Stellar Remote itself.");
        NO_COOLDOWN = b.define("no_cooldown", false,
            "Lets players switch off the cooldown of every skill on the Stellar Remote - The Shooting Star's own",
            "as well as Halley and Luna: each can be cast again straight away (Halley and Luna even while one is still",
            "coming down). Each player turns it on or off for themselves in the remote's menu (H, the C key; on by",
            "default). Be careful with this: it lets the most destructive skills be cast back to back.");
        NO_COOLDOWN_SURVIVAL = b.define("no_cooldown_survival", false,
            "Whether survival (and adventure) mode players may use no_cooldown too. If false, only",
            "creative and spectator players can.");
        MAX_POWER = b.defineInRange("max_power", 0.0, 0.0, 10.0,
            "The most Power any player can cast a skill with, as a multiple of that skill's default power",
            "(for Halley and Luna, 1 is their configured size above and 10 is the slider's end). Every skill on the remote,",
            "The Shooting Star's own as well. 0 (the default) means no limit.");
        MAX_DAMAGE = b.defineInRange("max_damage", 0.0, 0.0, 100000.0,
            "The most Damage any skill on the remote can do with each hit. A cast with the slider at",
            "infinity (which erases whatever it hits) is held to this too. 0 (the default) means no limit.");
        MAX_SPEED = b.defineInRange("max_speed", 3.0, 0.3, 3.0,
            "The fastest Speed any skill on the remote can be cast at (the slider goes from 0.3 to 3).");
    }

    private HalleyConfig() {
    }

    /** An immutable snapshot of the config, taken once per strike. Falls back to the defaults before the config loads. */
    public record Tuning(int cooldownTicks, int reach, int trenchLength, int trenchWidth, int trenchDepth,
                         int craterRadius, int craterDepth, double blastReach, boolean carveTerrain,
                         boolean leaveHeart, boolean frostRays, boolean evacuateCreative) {
        public static final Tuning DEFAULTS = new Tuning(60 * 20, 420, 240, 40, 28, 84, 32, 3.4, true, true, true, true);
    }

    /**
     * When the common config loads: a file still holding 1.8's Halley sizes untouched (trench 30 wide and 22 deep, crater
     * radius 56 and depth 24, blast reach 2.6) gets 1.9.0's bigger ones, once ({@code defaults_version} 1 -> 2). A new
     * file gets 1 too (the key's default, so an older file that lacks it reads the same), already has the new sizes and is
     * only marked.
     */
    public static void upgrade() {
        try {
            if (!SPEC.isLoaded() || DEFAULTS_VERSION.get() >= 2) {
                return;
            }
            if (TRENCH_WIDTH.get() == 30 && TRENCH_DEPTH.get() == 22 && CRATER_RADIUS.get() == 56 && CRATER_DEPTH.get() == 24
                    && Math.abs(BLAST_REACH.get() - 2.6) < 1.0E-6) {
                TRENCH_WIDTH.set(TRENCH_WIDTH.getDefault());
                TRENCH_DEPTH.set(TRENCH_DEPTH.getDefault());
                CRATER_RADIUS.set(CRATER_RADIUS.getDefault());
                CRATER_DEPTH.set(CRATER_DEPTH.getDefault());
                BLAST_REACH.set(BLAST_REACH.getDefault());
                HalleyAddon.LOG.info("Halley's crater and blast moved to 1.9.0's defaults (crater radius {}, depth {}, blast reach {})",
                    CRATER_RADIUS.getDefault(), CRATER_DEPTH.getDefault(), BLAST_REACH.getDefault());
            }
            DEFAULTS_VERSION.set(2);
            SPEC.save();
        } catch (IllegalStateException notLoadedYet) {
            // nothing to bring up to date yet
        }
    }

    public static Tuning tuning() {
        if (!SPEC.isLoaded()) {
            return Tuning.DEFAULTS;
        }
        return new Tuning(
            COOLDOWN_SECONDS.get() * 20,
            REACH.get(),
            TRENCH_LENGTH.get(),
            TRENCH_WIDTH.get(),
            TRENCH_DEPTH.get(),
            CRATER_RADIUS.get(),
            CRATER_DEPTH.get(),
            BLAST_REACH.get(),
            CARVE_TERRAIN.get(),
            LEAVE_COMET_HEART.get(),
            FROST_RAYS.get(),
            EVACUATE_CREATIVE.get());
    }

    /**
     * Whether players may switch the Stellar Remote's cooldowns off ({@code no_cooldown}); false until the config has
     * loaded. Who may, and whether they have, is {@link NoCooldown}'s.
     */
    public static boolean noCooldown() {
        return SPEC.isLoaded() && NO_COOLDOWN.get();
    }

    /** Whether survival players may use {@code no_cooldown} too ({@code no_cooldown_survival}). */
    public static boolean noCooldownSurvival() {
        return SPEC.isLoaded() && NO_COOLDOWN_SURVIVAL.get();
    }

    /**
     * How many chunks of Halley's trench are cut each tick ({@code chunks_per_tick}); the crater cuts twice as many.
     */
    public static int chunksPerTick() {
        return SPEC.isLoaded() ? CHUNKS_PER_TICK.get() : 12;
    }

    /**
     * The server's limits on the remote's sliders ({@code max_power}, {@code max_damage}, {@code max_speed}); 0 for power
     * or damage means no limit.
     */
    public record Limits(float power, float damage, float speed) {
        public static final Limits NONE = new Limits(0.0F, 0.0F, 3.0F);
    }

    public static Limits limits() {
        if (!SPEC.isLoaded()) {
            return Limits.NONE;
        }
        return new Limits((float) (double) MAX_POWER.get(), (float) (double) MAX_DAMAGE.get(), (float) (double) MAX_SPEED.get());
    }
}
