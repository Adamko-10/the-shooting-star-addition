package dev.ss05.halley;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * SA-03B JuMBO's settings, in the common config ({@code config/shooting_star_addition-common.toml}) in the section
 * {@code jumbo}; {@link HalleyConfig} builds that file and calls {@link #define}. The server's values decide.
 */
public final class JumboConfig {
    private static ForgeConfigSpec.BooleanValue enabled;
    private static ForgeConfigSpec.IntValue cooldownSeconds;
    private static ForgeConfigSpec.BooleanValue unpauseForAll;
    private static ForgeConfigSpec.IntValue windReach;
    private static ForgeConfigSpec.BooleanValue stripPlants;
    private static ForgeConfigSpec.DoubleValue playerPush;
    private static ForgeConfigSpec.DoubleValue mobPush;
    private static ForgeConfigSpec.IntValue timeOutSeconds;
    private static ForgeConfigSpec.BooleanValue keepInSky;
    private static ForgeConfigSpec.BooleanValue tearMountains;
    private static ForgeConfigSpec.IntValue mountainY;
    private static ForgeConfigSpec.BooleanValue tornadoes;
    private static ForgeConfigSpec.BooleanValue fissures;
    private static ForgeConfigSpec.BooleanValue tideSurge;
    private static ForgeConfigSpec.BooleanValue stampede;
    private static ForgeConfigSpec.BooleanValue splitBeat;

    private JumboConfig() {
    }

    static void define(ForgeConfigSpec.Builder b) {
        b.comment("SA-03B JuMBO: a starless giant bigger than Jupiter brakes Earth's spin. The sun stops for the whole world (the",
                "day cycle is switched off), a wind from the west strips the land round the caster, and the remote freezes JuMBO in",
                "time until someone picks UNPAUSE? (the crash) or REPEL? on the remote, or the time-out passes.").push("jumbo");
        enabled = b.comment("Allow JuMBO at all. If false the remote refuses it.")
            .define("enabled", true);
        cooldownSeconds = b.comment("Seconds before JuMBO can be called again (only one JuMBO can be in a world at a time).")
            .defineInRange("cooldown_seconds", 60, 1, 3600);
        unpauseForAll = b.comment("Let every player pick UNPAUSE? (the crash: every survival player in the world dies and respawns",
                "and a huge crater is dug). If false only operators can.")
            .define("unpause_for_all", false);
        // 2.0.0 (Adam, 2026-11-29: "the destruction isnt powerful enough", his pick "Huge"): 160 -> 300, under a new
        // name so the 160 saved by the earlier test builds doesn't hold it back; 2026-12-01 (Adam: "at least 30 chunks in
        // every direction"): 300 -> 480, a new name again for the same reason; 2026-12-04 (Adam: "make the radius of jumbo's
        // effect like 2 times larger"): 480 -> 960, a new name again
        windReach = b.comment("Out to here from the caster the storm strips leaves, flowers, grass and snow, tears trees and topsoil",
                "loose, and pushes creatures east. Times the remote's Power slider.")
            .defineInRange("destruction_radius", 960, 0, 2000);
        stripPlants = b.comment("Let the wind strip the land (natural leaves, flowers, grass, snow layers; never placed leaves).",
                "If false it only blows.")
            .define("strip_plants", true);
        playerPush = b.comment("The most a gust pushes a player east (survival and adventure only; never the caster), in blocks per",
                "tick. 0 = never.")
            .defineInRange("player_push", 0.35, 0.0, 2.0);
        mobPush = b.comment("How hard the wind pushes mobs, as a multiple of the usual. 0 = never.")
            .defineInRange("mob_push", 1.0, 0.0, 4.0);
        timeOutSeconds = b.comment("With no choice made, JuMBO is repelled by itself this many seconds after it is frozen in time.")
            .defineInRange("time_out_seconds", 600, 30, 36000);
        keepInSky = b.comment("After the crash, keep JuMBO in the sky for good (else it fades after 3 game days).")
            .define("keep_in_sky", false);
        // 2026-12-03, the rework (Adam: "i want it to destroy mountains so like above a certain y level blocks just get
        // absolutely torn in massive chunks", and his picks: tornadoes, earthquakes + fissures, a tide surge, animals
        // stampeding east)
        tearMountains = b.comment("Let the blasts tear massive chunks off the land above mountain_y (they fly east and land).")
            .define("tear_mountains", true);
        mountainY = b.comment("Above this height the blasts tear the land off in massive chunks (sea level is 63).")
            .defineInRange("mountain_y", 100, 64, 320);
        tornadoes = b.comment("Tornadoes in the storm: they lift creatures and tear the top of the land up as they pass.")
            .define("tornadoes", true);
        fissures = b.comment("Earthquakes as the sky stops: fissures tear open in the land, some with lava at the bottom.")
            .define("fissures", true);
        tideSurge = b.comment("The sea surges onto low coasts near players as one of JuMBO's moons is flung past (it runs back).")
            .define("tide_surge", true);
        stampede = b.comment("Animals stampede east ahead of the wind front.")
            .define("stampede", true);
        // 2026-12-16 (Fable, J2; Adam: "like earth splitting and cracking a little", his pick "B: at tick 722"): off by
        // default so that he can compare the two
        splitBeat = b.comment("The ground splits as one beat: the first fissures wait for the second blast, about a second and a",
                "half after the wind's wall hits, with a short run of impact frames. If false they open as the sun stops.",
                "Read by the server and by each player's game: on a server set it the same in both.")
            .define("jumbo_split_beat", false);
        b.pop();
    }

    /** A snapshot of the config, taken when it's needed. Defaults before the config loads. */
    public record Tuning(boolean enabled, int cooldownTicks, boolean unpauseForAll, int windReach, boolean stripPlants,
                         double playerPush, double mobPush, int timeOutTicks, boolean keepInSky, boolean tearMountains,
                         int mountainY, boolean tornadoes, boolean fissures, boolean tideSurge, boolean stampede,
                         boolean splitBeat, boolean land) {
        public static final Tuning DEFAULTS = new Tuning(true, 60 * 20, false, 480, true, 0.35, 1.0, JumboPlan.TIME_OUT, false, true,
            100, true, true, true, true, false, true);

        /** This, leaving the land as it is (griefing is off: {@link Griefing}): the wind, the tornadoes and the stampede stay. */
        public Tuning sparing() {
            return new Tuning(this.enabled, this.cooldownTicks, this.unpauseForAll, this.windReach, false, this.playerPush, this.mobPush,
                this.timeOutTicks, this.keepInSky, false, this.mountainY, this.tornadoes, false, false, this.stampede, this.splitBeat, false);
        }
    }

    public static Tuning tuning() {
        if (!HalleyConfig.SPEC.isLoaded() || enabled == null) {
            return Tuning.DEFAULTS;
        }
        try {
            return new Tuning(enabled.get(), cooldownSeconds.get() * 20, unpauseForAll.get(), windReach.get(), stripPlants.get(),
                playerPush.get(), mobPush.get(), timeOutSeconds.get() * 20, keepInSky.get(), tearMountains.get(), mountainY.get(),
                tornadoes.get(), fissures.get(), tideSurge.get(), stampede.get(), splitBeat.get(), true);
        } catch (IllegalStateException notLoadedYet) {
            return Tuning.DEFAULTS;
        }
    }
}
