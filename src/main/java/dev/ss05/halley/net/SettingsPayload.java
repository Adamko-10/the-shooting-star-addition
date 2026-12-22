package dev.ss05.halley.net;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Server to client: the server's {@code no_cooldown} and {@code no_cooldown_survival}, and the sizes the remote's menu
 * shows the addon's skills by ({@link Widths}; see {@link ServerSettings}).
 */
public record SettingsPayload(boolean noCooldown, boolean survival, Widths widths) {
    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(noCooldown);
        buf.writeBoolean(survival);
        widths.write(buf);
    }

    public static SettingsPayload read(FriendlyByteBuf buf) {
        return new SettingsPayload(buf.readBoolean(), buf.readBoolean(), Widths.read(buf));
    }
}
