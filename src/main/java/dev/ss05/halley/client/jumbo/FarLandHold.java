package dev.ss05.halley.client.jumbo;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.client.HalleyClientConfig;

/**
 * While JuMBO tears up the land, Distant Horizons is asked to stop generating far-off land (2026-12-04, Adam: "i also want
 * a setting on by default that waits to load more chunks around you so you can dedicate more of the cpu to quickly deal
 * the damage to the terrain"). Through Distant Horizons' public API (an API override of its "distant world generation"
 * switch, which never touches the player's saved settings), read by reflection so nothing needs it installed; the
 * override is cleared again afterwards. The game's own loading round the player is left alone (holding that back would
 * make the land round them vanish from view). Client config {@code jumbo_hold_far_land}.
 */
public final class FarLandHold {
    private static boolean held;
    private static boolean broken;

    private FarLandHold() {
    }

    /** Called every client tick: whether far land should be held back now. */
    public static void want(boolean hold) {
        hold &= HalleyClientConfig.jumboHoldFarLand();
        if (hold == held || broken) {
            return;
        }
        try {
            Class<?> delayed = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed");
            Object configs = delayed.getField("configs").get(null);
            if (configs == null) {
                return;
            }
            Class<?> config = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig");
            Class<?> gen = Class.forName("com.seibel.distanthorizons.api.interfaces.config.both.IDhApiWorldGenerationConfig");
            Class<?> value = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue");
            Object generator = config.getMethod("worldGenerator").invoke(configs);
            Object distant = gen.getMethod("enableDistantWorldGeneration").invoke(generator);
            if (hold) {
                value.getMethod("setValue", Object.class).invoke(distant, Boolean.FALSE);
            } else {
                value.getMethod("clearValue").invoke(distant);
            }
            held = hold;
            HalleyAddon.LOG.info(hold ? "SA-03B JuMBO: Distant Horizons' far-land generation paused while the land is torn up."
                : "SA-03B JuMBO: Distant Horizons' far-land generation back as it was.");
        } catch (ClassNotFoundException none) {
            // no Distant Horizons
            broken = true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failed) {
            broken = true;
            HalleyAddon.LOG.warn("SA-03B JuMBO couldn't pause Distant Horizons' far-land generation ({}); it is left as it is.", failed.toString());
        }
    }
}
