package dev.ss05.halley.net;

import dev.ss05.halley.EpicMode;
import dev.ss05.halley.Evac;
import dev.ss05.halley.Families;
import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.NoCooldown;
import dev.ss05.halley.StellarQuartet;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The addon's own two small packets (the old Fabric networking API, plain {@link net.minecraft.resources.ResourceLocation}
 * channels): the server's settings to each player (no cooldown, the skills' sizes), and each player's own switch back.
 * Optional both ways, so a game without the addon on the other side still connects ({@code canSend} is checked before every send).
 *
 * <p>The client's receiver (for {@link SettingsPayload}) is registered separately, from the client entrypoint
 * ({@code HalleyClient}), so nothing client-only loads on a dedicated server.
 */
public final class AddonNetwork {
    private AddonNetwork() {
    }

    /** The server's receiver for a player's own switch (safe on a dedicated server). */
    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(ChoicePayload.ID, (server, player, handler, buf, responseSender) -> {
            ChoicePayload payload = ChoicePayload.read(buf);
            server.execute(() -> {
                NoCooldown.choose(player, payload.noCooldown());
                Evac.choose(player, payload.evacLift());
                EpicMode.choose(player, payload.epic());
                Families.choose(player, payload.sa03Jumbo(), payload.sa04Cme(), payload.extended());
                StellarQuartet.tell(player, payload.quartet());
            });
        });
    }

    /** Tells a player the server's settings (as they join, and whenever the config file changes). */
    public static void sendSettings(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, SettingsPayload.ID)) {
            FriendlyByteBuf buf = PacketByteBufs.create();
            SettingsPayload.write(buf, new SettingsPayload(HalleyConfig.noCooldown(), HalleyConfig.noCooldownSurvival(),
                Widths.local()));
            ServerPlayNetworking.send(player, SettingsPayload.ID, buf);
        } else if (ServerPlayNetworking.canSend(player, SettingsPayload.OLD_ID)) {
            // a 2.0.0 game: its own short packet (a 2.0.1 game listens on both and is sent the long one only)
            FriendlyByteBuf buf = PacketByteBufs.create();
            SettingsPayload.writeOld(buf, HalleyConfig.noCooldown(), HalleyConfig.noCooldownSurvival());
            ServerPlayNetworking.send(player, SettingsPayload.OLD_ID, buf);
        }
    }

    /**
     * Whether this player's addon is 2.0.1 or newer: only it listens on the settings' present channel ({@link SettingsPayload#ID}).
     */
    public static boolean knowsSizes(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, SettingsPayload.ID);
    }

    public static void sendSettingsToAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendSettings(player);
        }
    }
}
