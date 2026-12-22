package dev.ss05.halley.net;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.NoCooldown;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.PacketFlow;
import dev.ss05.halley.EpicMode;
import dev.ss05.halley.Evac;
import dev.ss05.halley.StellarQuartet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkProtocol;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

/**
 * The addon's own two small packets (Forge's networking): the server's settings to each player (no cooldown, the skills' sizes), and
 * each player's own switch back. Optional both ways, so a game without the addon on the other side still connects.
 */
public final class AddonNetwork {
    private static SimpleChannel CHANNEL;

    private AddonNetwork() {
    }

    public static void register(IEventBus modBus) {
        // 2: ChoicePayload carries the evac switch too; 3: and Epic mode; 4: and whether Stellar Quartet is installed;
        // 5 (2.0.0): and SA-03's pick (Roche or JuMBO); 6 (2026-12-17): and SA-04's (the solar flare or the CME);
        // 7 (2026-12-17 (Fable, C3)): and "Extended cutscenes" (the CME's 102 s clock instead of 59 s), all seven as one byte;
        // 8 (2.0.1): SettingsPayload carries the skills' sizes (Codex C26)
        CHANNEL = ChannelBuilder.named(HalleyAddon.id("addon"))
            .networkProtocolVersion(8)
            .optional()
            .simpleChannel();

        CHANNEL.messageBuilder(SettingsPayload.class, NetworkProtocol.PLAY)
            .direction(PacketFlow.CLIENTBOUND)
            .encoder(SettingsPayload::write)
            .decoder(SettingsPayload::read)
            .consumerMainThread((payload, context) -> ServerSettings.received(payload.noCooldown(), payload.survival(), payload.widths()))
            .add();

        CHANNEL.messageBuilder(ChoicePayload.class, NetworkProtocol.PLAY)
            .direction(PacketFlow.SERVERBOUND)
            .encoder(ChoicePayload::write)
            .decoder(ChoicePayload::read)
            .consumerMainThread((payload, context) -> {
                if (context.getSender() instanceof ServerPlayer player) {
                    NoCooldown.choose(player, payload.noCooldown());
                    Evac.choose(player, payload.evacLift());
                    EpicMode.choose(player, payload.epic());
                    dev.ss05.halley.Families.choose(player, payload.sa03Jumbo(), payload.sa04Cme(), payload.extended());
                    StellarQuartet.tell(player, payload.quartet());
                }
            })
            .add();
    }

    /** Whether this player's game has our channel, in our version (see Spell.knowsLateStart). */
    public static boolean remotePresent(ServerPlayer player) {
        return CHANNEL.isRemotePresent(player.connection.getConnection());
    }

    /** Tells a player the server's settings (as they join, and whenever the config file changes). */
    public static void sendSettings(ServerPlayer player) {
        if (remotePresent(player)) {
            CHANNEL.send(new SettingsPayload(HalleyConfig.noCooldown(), HalleyConfig.noCooldownSurvival(), Widths.local()),
                PacketDistributor.PLAYER.with(player));
        }
    }

    public static void sendSettingsToAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendSettings(player);
        }
    }

    /** Tells the server this player's own switches (client side only; see client/AdditionPanel). */
    public static void sendChoice(boolean noCooldown, boolean evacLift, boolean epic, boolean quartet, boolean sa03Jumbo,
                                  boolean sa04Cme, boolean extended) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection != null && CHANNEL.isRemotePresent(connection.getConnection())) {
            CHANNEL.send(new ChoicePayload(noCooldown, evacLift, epic, quartet, sa03Jumbo, sa04Cme, extended), PacketDistributor.SERVER.noArg());
        }
    }
}
