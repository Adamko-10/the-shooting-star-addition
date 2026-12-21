package dev.ss05.halley.net;

import dev.ss05.halley.EpicMode;
import dev.ss05.halley.Evac;
import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.NoCooldown;
import dev.ss05.halley.StellarQuartet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The addon's own two small packets (NeoForge's networking): the server's settings to each player (no cooldown, the skills' sizes), and
 * each player's own switch back. Optional both ways, so a game without the addon on the other side still connects.
 */
public final class AddonNetwork {
    private AddonNetwork() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, AddonNetwork::payloads);
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        // 2: ChoicePayload carries the evac switch too; 3: and Epic mode; 4: and whether Stellar Quartet is installed;
        // 5 (2.0.0): and SA-03's pick (Roche or JuMBO); 6 (2026-12-17): and SA-04's (the solar flare or the CME);
        // 7 (2026-12-17 (Fable, C3)): and "Extended cutscenes" (the CME's 102 s clock instead of 59 s), all seven as one byte;
        // 8 (2.0.1): SettingsPayload carries the skills' sizes (Codex C26)
        PayloadRegistrar registrar = event.registrar("8").optional();
        registrar.playToClient(SettingsPayload.TYPE, SettingsPayload.CODEC, (payload, context) -> context.enqueueWork(
            () -> ServerSettings.received(payload.noCooldown(), payload.survival(), payload.widths())));
        registrar.playToServer(ChoicePayload.TYPE, ChoicePayload.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                NoCooldown.choose(player, payload.noCooldown());
                Evac.choose(player, payload.evacLift());
                EpicMode.choose(player, payload.epic());
                dev.ss05.halley.Families.choose(player, payload.sa03Jumbo(), payload.sa04Cme(), payload.extended());
                StellarQuartet.tell(player, payload.quartet());
            }
        }));
    }

    /** Tells a player the server's settings (as they join, and whenever the config file changes). */
    public static void sendSettings(ServerPlayer player) {
        if (player.connection.hasChannel(SettingsPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new SettingsPayload(HalleyConfig.noCooldown(), HalleyConfig.noCooldownSurvival(),
                Widths.local()));
        }
    }

    public static void sendSettingsToAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendSettings(player);
        }
    }
}
