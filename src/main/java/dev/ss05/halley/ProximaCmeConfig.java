package dev.ss05.halley;

import dev.ss05.halley.config.ConfigFile;

/**
 * <b>FABLE'S FILE.</b> SA-04B Proxima CME's tunable numbers (2026-12-17, task C3), in the common config in the sections starting with
 * {@code proxima_cme}; built and read as {@link ProximaConfig} is. The server's values decide.
 */
public final class ProximaCmeConfig {
    private static ConfigFile.BoolValue enabled;
    private static ConfigFile.IntValue cooldownSeconds;
    private static ConfigFile.IntValue bowlRadius;
    private static ConfigFile.IntValue charRadius;
    private static ConfigFile.IntValue scorchRadius;
    private static ConfigFile.IntValue bowlDepth;
    private static ConfigFile.BoolValue carveTerrain;
    private static ConfigFile.BoolValue wreckBuildings;
    private static ConfigFile.IntValue solarResidue;
    private static ConfigFile.IntValue shelterBlocks;
    private static ConfigFile.DoubleValue playerKnockback;
    private static ConfigFile.DoubleValue mobKnockback;
    private static ConfigFile.IntValue radiationMinutes;
    private static ConfigFile.BoolValue permanentRadiation;
    private static ConfigFile.BoolValue keepInSky;

    private ProximaCmeConfig() {
    }

    static void define(ConfigFile b) {
        b.section("proxima_cme", "SA-04B Proxima CME (G on SA-04's card): the same red dwarf, a far bigger shot. A coronal mass ejection comes down",
            "from a gate in the sky as a pillar of plasma and leaves a huge wide bowl, with a wall of fire running out over the land.");
        enabled = b.define("enabled", true,
            "Allow the CME at all. If false the remote refuses it (the solar flare, SA-04A, has its own switch).");
        cooldownSeconds = b.defineInRange("cooldown_seconds", 60, 1, 3600,
            "Seconds before SA-04 can be fired again after a CME. Creative mode always uses 1 second, like the other skills.",
            "(A dedicated server does not know which of the row's two was picked when it sets the cooldown: there the flare's counts.)");
        keepInSky = b.define("keep_in_sky", true,
            "Let what it leaves in the sky stay for its time: Proxima as a bright red star for one game day, the gate cooling",
            "for about five minutes, auroras for three nights, the clouds open over the bowl for a day. False: all of it ends with the strike.");

        b.section("proxima_cme_size", "How big it is at power 1 (the remote's power slider scales every radius, and the bowl's depth by its square root). Only",
            "loaded land is changed; the rest as it loads.");
        bowlRadius = b.defineInRange("bowl_radius", ProximaCmeParams.BOWL, 6, 400,
            "Radius of the glassy bowl at ground zero, in blocks. Everything inside it is erased.");
        bowlDepth = b.defineInRange("bowl_depth", ProximaCmeParams.DEPTH, 2, 96,
            "How deep the bowl is in its middle, in blocks.");
        charRadius = b.defineInRange("char_radius", ProximaCmeParams.CHAR, 10, 1200,
            "Out to here trunks char and the ground turns to blackstone and basalt; creatures are badly hurt and set alight.");
        scorchRadius = b.defineInRange("scorch_radius", ProximaCmeParams.SCORCH, 14, 2000,
            "Out to here the wall of fire runs: leaves, grass, flowers, snow and crops burn away and the topsoil scorches;",
            "creatures are hurt and staggered.");

        b.section("proxima_cme_world", "What it does to the world and to creatures.");
        carveTerrain = b.define("carve_terrain", true,
            "Change the land (the bowl, its rim, the char, the scorch, the ash). If false it is purely visual and only hurts",
            "creatures.");
        wreckBuildings = b.define("wreck_buildings", true,
            "Wreck what is built round the bowl: burnt stumps of wall out to char_radius; further out, to scorch_radius, broken windows,",
            "holes burnt in roofs and charred wood. Chests, furnaces and other blocks that hold things are left. If false buildings stand",
            "untouched outside the bowl (inside it everything is erased either way).");
        solarResidue = b.defineInRange("solar_residue_clusters", 25, 0, 200,
            "Clusters of Solar Residue left in the bowl's floor. 0 = none.");
        shelterBlocks = b.defineInRange("shelter_blocks", 4, 1, 32,
            "Solid blocks over a creature's head that shelter it from the flash and the wave of fire (glass doesn't count).",
            "Nothing shelters inside the bowl.");
        playerKnockback = b.defineInRange("player_knockback", 0.8, 0.0, 4.0,
            "The most the wave pushes a player (survival and adventure only; never the caster), in blocks per tick. 0 = never.");
        mobKnockback = b.defineInRange("mob_knockback", 1.0, 0.0, 4.0,
            "How hard the wave throws mobs and items, as a multiple of the usual. 0 = never.");
        radiationMinutes = b.defineInRange("radiation_minutes", 25, 0, 1440,
            "How long the bowl and 40 blocks round it stay dangerous at power 1, in minutes (longer at higher power); it",
            "fades out over that time. 0 = no radiation. Its damage is radiation_damage in [proxima_world].");
        permanentRadiation = b.define("permanent_radiation", false,
            "Keep the bowl dangerous for good (it never fades; kept across restarts; /ssa zones clear removes it).");
    }

    /** A snapshot of the config, taken once per cast. Defaults before the config loads. */
    public record Tuning(boolean enabled, int cooldownTicks, int bowlRadius, int charRadius, int scorchRadius, int bowlDepth,
                         boolean carveTerrain, boolean wreckBuildings, int residueClusters, int shelterBlocks, double playerKnockback, double mobKnockback,
                         int radiationMinutes, boolean permanentRadiation, boolean keepInSky) {
        public static final Tuning DEFAULTS = new Tuning(true, 60 * 20, ProximaCmeParams.BOWL, ProximaCmeParams.CHAR,
            ProximaCmeParams.SCORCH, ProximaCmeParams.DEPTH, true, true, 25, 4, 0.8, 1.0, 25, false, true);
    }

    public static Tuning tuning() {
        if (!HalleyConfig.SPEC.isLoaded() || enabled == null) {
            return Tuning.DEFAULTS;
        }
        try {
            return new Tuning(enabled.get(), cooldownSeconds.get() * 20, bowlRadius.get(), charRadius.get(), scorchRadius.get(),
                bowlDepth.get(), carveTerrain.get(), wreckBuildings.get(), solarResidue.get(), shelterBlocks.get(), playerKnockback.get(),
                mobKnockback.get(), radiationMinutes.get(), permanentRadiation.get(), keepInSky.get());
        } catch (IllegalStateException notLoadedYet) {
            return Tuning.DEFAULTS;
        }
    }
}
