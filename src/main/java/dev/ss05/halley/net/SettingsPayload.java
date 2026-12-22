package dev.ss05.halley.net;

import dev.ss05.halley.HalleyAddon;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: the server's {@code no_cooldown} and {@code no_cooldown_survival}, and the sizes the remote's menu
 * shows the addon's skills by ({@link Widths}; see {@link ServerSettings}).
 *
 * <p>Fabric's packets carry no version number as NeoForge's do (main's went from 7 to 8 here), so the version is in the
 * name: 2.0.0 listens for "settings", which had no sizes, and never hears this one (it would read a packet of the wrong
 * length). Change the number whenever what this carries, or what it says about the game that listens, changes.
 */
public record SettingsPayload(boolean noCooldown, boolean survival, Widths widths) implements CustomPacketPayload {
    public static final Type<SettingsPayload> TYPE = new Type<>(HalleyAddon.id("settings_8"));
    public static final StreamCodec<ByteBuf, SettingsPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, SettingsPayload::noCooldown, ByteBufCodecs.BOOL, SettingsPayload::survival, Widths.CODEC,
        SettingsPayload::widths, SettingsPayload::new);

    @Override
    public Type<SettingsPayload> type() {
        return TYPE;
    }
}
