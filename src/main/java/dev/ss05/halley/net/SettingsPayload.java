package dev.ss05.halley.net;

import dev.ss05.halley.HalleyAddon;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: the server's {@code no_cooldown} and {@code no_cooldown_survival}, and the sizes the remote's menu
 * shows the addon's skills by ({@link Widths}; see {@link ServerSettings}).
 */
public record SettingsPayload(boolean noCooldown, boolean survival, Widths widths) implements CustomPacketPayload {
    /**
     * Not 2.0.0's "settings": Fabric's packets have no version, and a 2.0.0 player would read the longer packet wrong. With
     * an id of its own it goes only to games that know it (2.0.1's: number 8, NeoForge's network version there).
     */
    public static final Type<SettingsPayload> TYPE = new Type<>(HalleyAddon.id("settings_8"));
    public static final StreamCodec<ByteBuf, SettingsPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, SettingsPayload::noCooldown, ByteBufCodecs.BOOL, SettingsPayload::survival, Widths.CODEC,
        SettingsPayload::widths, SettingsPayload::new);

    @Override
    public Type<SettingsPayload> type() {
        return TYPE;
    }
}
