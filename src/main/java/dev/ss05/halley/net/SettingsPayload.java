package dev.ss05.halley.net;

import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client: the server's {@code no_cooldown} and {@code no_cooldown_survival}, and the sizes the remote's menu
 * shows the addon's skills by ({@link Widths}; see {@link ServerSettings}).
 */
public record SettingsPayload(boolean noCooldown, boolean survival, Widths widths) {
    // The old byte-buf API has no protocol negotiation: each wire-format bump gets its own channel id. 8 (2.0.1): the skills'
    // sizes; 2.0.0's was "settings", so a 2.0.0 game on a 2.0.1 server is not sent a packet longer than it reads.
    public static final ResourceLocation ID = HalleyAddon.id("settings_8");

    public static void write(FriendlyByteBuf buf, SettingsPayload payload) {
        buf.writeBoolean(payload.noCooldown());
        buf.writeBoolean(payload.survival());
        payload.widths().write(buf);
    }

    public static SettingsPayload read(FriendlyByteBuf buf) {
        return new SettingsPayload(buf.readBoolean(), buf.readBoolean(), Widths.read(buf));
    }
}
