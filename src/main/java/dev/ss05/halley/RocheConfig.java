package dev.ss05.halley;

import dev.ss05.halley.config.ConfigFile;

/**
 * SA-03A Roche's tunable numbers, in the common config ({@code config/shooting_star_addition-common.toml}) in the
 * sections starting with {@code roche}; {@link HalleyConfig} builds that file and calls {@link #define}. The server's
 * values decide: the sizes ride along in the effect packet ({@link RocheParams}).
 */
public final class RocheConfig {
    private static ConfigFile.BoolValue enabled;
    private static ConfigFile.IntValue cooldownSeconds;
    private static ConfigFile.IntValue mainRadius;
    private static ConfigFile.IntValue mainDepth;
    private static ConfigFile.IntValue frostRadius;
    private static ConfigFile.BoolValue smallCraters;
    private static ConfigFile.BoolValue carveTerrain;
    private static ConfigFile.BoolValue ringShards;
    private static ConfigFile.DoubleValue playerKnockback;
    private static ConfigFile.DoubleValue mobKnockback;
    private static ConfigFile.IntValue ringDays;
    private static ConfigFile.BoolValue keepRing;

    private RocheConfig() {
    }

    static void define(ConfigFile b) {
        b.section("roche", "SA-03A Roche: a rogue ice world half as wide as Earth crosses Earth's Roche limit and is torn apart; a new ring",
            "forms and burning ice-rock rains on your crosshair: one big crater and up to sixty small ones, with frost.");
        enabled = b.define("enabled", true,
            "Allow Roche at all. If false the remote refuses it.");
        cooldownSeconds = b.defineInRange("cooldown_seconds", 60, 1, 3600,
            "Seconds before Roche can be called again. Creative mode always uses 1 second, like the other skills.");

        b.section("roche_size", "How big it is at power 1 (the remote's power slider scales every radius and distance, and the depths by",
            "its square root). Only loaded land is changed; the rest as it loads.");
        mainRadius = b.defineInRange("main_crater_radius", RocheParams.MAIN, 4, 400,
            "Radius of the main crater at the crosshair, in blocks.");
        mainDepth = b.defineInRange("main_crater_depth", RocheParams.DEPTH, 2, 80,
            "How deep the main crater is in its middle, in blocks.");
        frostRadius = b.defineInRange("frost_radius", RocheParams.FROST, 16, 2000,
            "Out to here frost and snow spread from the mark (in three surges).");
        smallCraters = b.define("small_craters", true,
            "Let the smaller pieces land round the main one (up to sixty; most leave a small crater).");

        b.section("roche_world", "What Roche does to the world and to creatures.");
        carveTerrain = b.define("carve_terrain", true,
            "Change the land (the craters, the rims, the frost). If false Roche is purely visual and only",
            "hurts creatures.");
        ringShards = b.define("ring_shards", true,
            "Leave Ring Shards in the craters (one in each small one, two in a heavy one, a cluster at the foot of Roche's",
            "heart in the main one).");
        playerKnockback = b.defineInRange("player_knockback", 0.6, 0.0, 4.0,
            "The most an impact pushes a player (survival and adventure only; never the caster), in blocks",
            "per tick. 0 = never.");
        mobKnockback = b.defineInRange("mob_knockback", 1.0, 0.0, 4.0,
            "How hard an impact throws mobs, as a multiple of the usual. 0 = never.");
        ringDays = b.defineInRange("ring_days", 3, 1, 100,
            "How many game days the new ring stays in the sky after the strike (it thins night by night, then fades).");
        keepRing = b.define("keep_ring", false,
            "Keep the ring in the sky for good, for everyone in its world (the newest three rings at most).");
    }

    /** A snapshot of the config, taken once per cast. Defaults before the config loads. */
    public record Tuning(boolean enabled, int cooldownTicks, int mainRadius, int mainDepth, int frostRadius, boolean smallCraters,
                         boolean carveTerrain, boolean ringShards, double playerKnockback, double mobKnockback, int ringDays,
                         boolean keepRing) {
        public static final Tuning DEFAULTS = new Tuning(true, 60 * 20, RocheParams.MAIN, RocheParams.DEPTH, RocheParams.FROST,
            true, true, true, 0.6, 1.0, 3, false);
    }

    public static Tuning tuning() {
        if (!HalleyConfig.SPEC.isLoaded() || enabled == null) {
            return Tuning.DEFAULTS;
        }
        try {
            return new Tuning(enabled.get(), cooldownSeconds.get() * 20, mainRadius.get(), mainDepth.get(), frostRadius.get(),
                smallCraters.get(), carveTerrain.get(), ringShards.get(), playerKnockback.get(), mobKnockback.get(), ringDays.get(),
                keepRing.get());
        } catch (IllegalStateException notLoadedYet) {
            return Tuning.DEFAULTS;
        }
    }
}
