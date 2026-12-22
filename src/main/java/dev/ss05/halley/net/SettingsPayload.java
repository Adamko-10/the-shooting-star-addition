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
     * (Fabric's channels carry no version, unlike NeoForge's: 2.0.0's was called "settings" and is five numbers shorter, so 2.0.1's has a name of
     * its own. A 2.0.0 game is then not sent it at all, and {@code Spell.knowsLateStart} asks after the same name.)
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
