package dev.ss05.halley.clienttest;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

/**
 * Dev-only mod: a scripted, automated in-game screenshot harness for Halley and Luna, so an effect can be looked at
 * without a human sitting at the keyboard.
 *
 * <p>Does nothing at all unless the JVM system property {@code ss05.clienttest} is set (the {@code clientTest}
 * Gradle run sets it). See {@link Harness} for the actual state machine; {@link HarnessParams} for the
 * system-property parameters it reads.
 */
@Mod(Ss05ClientTestMod.MOD_ID)
public final class Ss05ClientTestMod {
    public static final String MOD_ID = "ss05_clienttest";

    public Ss05ClientTestMod() {
        if (!HarnessParams.ACTIVE) {
            return;
        }
        // the test runs log from INFO up: the addon's own debug lines too (Roche's landings, counted by tools and eyes)
        org.apache.logging.log4j.core.config.Configurator.setLevel("dev.ss05.halley", org.apache.logging.log4j.Level.DEBUG);
        MinecraftForge.EVENT_BUS.addListener(Harness::onClientTick);
        // Register once the client ticks so screenshots run after every mod's end-of-frame drawing.
        boolean[] armed = {false};
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
            if (!armed[0]) {
                armed[0] = true;
                MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, Harness::onRenderTick);
            }
        });
        MinecraftForge.EVENT_BUS.addListener(Harness::onServerTick);
        Harness.log("harness armed: " + HarnessParams.describe());
    }
}
