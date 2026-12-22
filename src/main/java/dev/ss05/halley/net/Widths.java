package dev.ss05.halley.net;

import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.JumboConfig;
import dev.ss05.halley.MoonConfig;
import dev.ss05.halley.ProximaConfig;
import dev.ss05.halley.RocheConfig;
import net.minecraft.network.FriendlyByteBuf;

/**
 * The sizes the remote's menu shows each of the addon's skills by at 1x power (the hint under its power slider, in
 * blocks across: twice these radii): Halley's crater, Luna's moon, Proxima's scorch, Roche's main crater and JuMBO's
 * reach. The server sends its own with {@link SettingsPayload}, so a player on a server whose sizes differ from their
 * own config sees what the server will really do (Codex C26).
 */
public record Widths(int halley, int luna, int proxima, int roche, int jumbo) {
    static Widths read(FriendlyByteBuf buf) {
        // (a record's arguments are worked out from left to right: in the order they were written)
        return new Widths(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.halley);
        buf.writeVarInt(this.luna);
        buf.writeVarInt(this.proxima);
        buf.writeVarInt(this.roche);
        buf.writeVarInt(this.jumbo);
    }

    /** This game's own config's (a dedicated server's, or a client's before a server has said). */
    public static Widths local() {
        return new Widths(HalleyConfig.tuning().craterRadius(), MoonConfig.tuning().moonRadius(), ProximaConfig.tuning().scorchRadius(),
            RocheConfig.tuning().mainRadius(), JumboConfig.tuning().windReach());
    }
}
