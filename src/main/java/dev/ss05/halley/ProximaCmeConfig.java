package dev.ss05.halley;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * <b>FABLE'S FILE.</b> SA-04B Proxima CME's tunable numbers (2026-12-17, task C3), in the common config in the sections starting with
 * {@code proxima_cme}; built and read as {@link ProximaConfig} is. The server's values decide.
 */
public final class ProximaCmeConfig {
    private static ForgeConfigSpec.BooleanValue enabled;
    private static ForgeConfigSpec.IntValue cooldownSeconds;
    private static ForgeConfigSpec.IntValue bowlRadius;
    private static ForgeConfigSpec.IntValue charRadius;
    private static ForgeConfigSpec.IntValue scorchRadius;
    private static ForgeConfigSpec.IntValue bowlDepth;
    private static ForgeConfigSpec.BooleanValue carveTerrain;
    private static ForgeConfigSpec.BooleanValue wreckBuildings;
    private static ForgeConfigSpec.IntValue solarResidue;
    private static ForgeConfigSpec.IntValue shelterBlocks;
    private static ForgeConfigSpec.DoubleValue playerKnockback;
    private static ForgeConfigSpec.DoubleValue mobKnockback;
    private static ForgeConfigSpec.IntValue radiationMinutes;
    private static ForgeConfigSpec.BooleanValue permanentRadiation;
    private static ForgeConfigSpec.BooleanValue keepInSky;

    private ProximaCmeConfig() {
    }

    static void define(ForgeConfigSpec.Builder b) {
        b.comment("SA-04B Proxima CME (G on SA-04's card): the same red dwarf, a far bigger shot. A coronal mass ejection comes down",
                "from a gate in the sky as a pillar of plasma and leaves a huge wide bowl, with a wall of fire running out over the land.")
            .push("proxima_cme");
        enabled = b.comment("Allow the CME at all. If false the remote refuses it (the solar flare, SA-04A, has its own switch).")
            .define("enabled", true);
        cooldownSeconds = b.comment("Seconds before SA-04 can be fired again after a CME. Creative mode always uses 1 second, like the other skills.",
                "(A dedicated server does not know which of the row's two was picked when it sets the cooldown: there the flare's counts.)")
            .defineInRange("cooldown_seconds", 60, 1, 3600);
        keepInSky = b.comment("Let what it leaves in the sky stay for its time: Proxima as a bright red star for one game day, the gate cooling",
                "for about five minutes, auroras for three nights, the clouds open over the bowl for a day. False: all of it ends with the strike.")
            .define("keep_in_sky", true);
        b.pop();

        b.comment("How big it is at power 1 (the remote's power slider scales every radius, and the bowl's depth by its square root). Only",
                "loaded land is changed; the rest as it loads.").push("proxima_cme_size");
        bowlRadius = b.comment("Radius of the glassy bowl at ground zero, in blocks. Everything inside it is erased.")
            .defineInRange("bowl_radius", ProximaCmeParams.BOWL, 6, 400);
        bowlDepth = b.comment("How deep the bowl is in its middle, in blocks.")
            .defineInRange("bowl_depth", ProximaCmeParams.DEPTH, 2, 96);
        charRadius = b.comment("Out to here trunks char and the ground turns to blackstone and basalt; creatures are badly hurt and set alight.")
            .defineInRange("char_radius", ProximaCmeParams.CHAR, 10, 1200);
        scorchRadius = b.comment("Out to here the wall of fire runs: leaves, grass, flowers, snow and crops burn away and the topsoil scorches;",
                "creatures are hurt and staggered.")
            .defineInRange("scorch_radius", ProximaCmeParams.SCORCH, 14, 2000);
        b.pop();

        b.comment("What it does to the world and to creatures.").push("proxima_cme_world");
        carveTerrain = b.comment("Change the land (the bowl, its rim, the char, the scorch, the ash). If false it is purely visual and only hurts",
                "creatures.")
            .define("carve_terrain", true);
        wreckBuildings = b.comment("Wreck what is built round the bowl: burnt stumps of wall out to char_radius; further out, to scorch_radius, broken windows,",
                "holes burnt in roofs and charred wood. Chests, furnaces and other blocks that hold things are left. If false buildings stand",
                "untouched outside the bowl (inside it everything is erased either way).")
            .define("wreck_buildings", true);
        solarResidue = b.comment("Clusters of Solar Residue left in the bowl's floor. 0 = none.")
            .defineInRange("solar_residue_clusters", 25, 0, 200);
        shelterBlocks = b.comment("Solid blocks over a creature's head that shelter it from the flash and the wave of fire (glass doesn't count).",
                "Nothing shelters inside the bowl.")
            .defineInRange("shelter_blocks", 4, 1, 32);
        playerKnockback = b.comment("The most the wave pushes a player (survival and adventure only; never the caster), in blocks per tick. 0 = never.")
            .defineInRange("player_knockback", 0.8, 0.0, 4.0);
        mobKnockback = b.comment("How hard the wave throws mobs and items, as a multiple of the usual. 0 = never.")
            .defineInRange("mob_knockback", 1.0, 0.0, 4.0);
        radiationMinutes = b.comment("How long the bowl and 40 blocks round it stay dangerous at power 1, in minutes (longer at higher power); it",
                "fades out over that time. 0 = no radiation. Its damage is radiation_damage in [proxima_world].")
            .defineInRange("radiation_minutes", 25, 0, 1440);
        permanentRadiation = b.comment("Keep the bowl dangerous for good (it never fades; kept across restarts; /ssa zones clear removes it).")
            .define("permanent_radiation", false);
        b.pop();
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
