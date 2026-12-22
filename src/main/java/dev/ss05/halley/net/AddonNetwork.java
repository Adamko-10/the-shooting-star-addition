package dev.ss05.halley.net;

import dev.ss05.halley.EpicMode;
import dev.ss05.halley.Evac;
import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.NoCooldown;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import dev.ss05.halley.StellarQuartet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The addon's own two small packets (Fabric API's networking): the server's settings to each player (no cooldown, the
 * skills' sizes), and each player's own switch back. Optional both ways (plain {@code PayloadTypeRegistry} registration, no "required
 * channel" handshake), so a game without the addon on the other side still connects.
 */
public final class AddonNetwork {
    private AddonNetwork() {
    }

    /** Registered from the main entrypoint (runs on both the client and a dedicated server). */
    public static void register() {
        PayloadTypeRegistry.playS2C().register(SettingsPayload.TYPE, SettingsPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ChoicePayload.TYPE, ChoicePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ChoicePayload.TYPE, (payload, context) -> {
            NoCooldown.choose(context.player(), payload.noCooldown());
            Evac.choose(context.player(), payload.evacLift());
            EpicMode.choose(context.player(), payload.epic());
            dev.ss05.halley.Families.choose(context.player(), payload.sa03Jumbo(), payload.sa04Cme(), payload.extended());
            StellarQuartet.tell(context.player(), payload.quartet());
        });
    }

    /** Registered from the client entrypoint only, so nothing client-only is loaded on a dedicated server. */
    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(SettingsPayload.TYPE, (payload, context) ->
            ServerSettings.received(payload.noCooldown(), payload.survival(), payload.widths()));
    }

    /** Tells a player the server's settings (as they join, and whenever the config file changes). */
    public static void sendSettings(ServerPlayer player) {
        if (knows(player)) {
            ServerPlayNetworking.send(player, new SettingsPayload(HalleyConfig.noCooldown(), HalleyConfig.noCooldownSurvival(),
                Widths.local()));
        }
    }

    /** Whether this player's game has the addon from 2.0.1 on (it listens for that version's settings; see SettingsPayload). */
    public static boolean knows(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, SettingsPayload.TYPE);
    }

    public static void sendSettingsToAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendSettings(player);
        }
    }
}
