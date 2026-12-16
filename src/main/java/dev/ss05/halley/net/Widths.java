package dev.ss05.halley.net;

import dev.ss05.halley.HalleyConfig;
import dev.ss05.halley.JumboConfig;
import dev.ss05.halley.MoonConfig;
import dev.ss05.halley.ProximaConfig;
import dev.ss05.halley.RocheConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The sizes the remote's menu shows each of the addon's skills by at 1x power (the hint under its power slider, in
 * blocks across: twice these radii): Halley's crater, Luna's moon, Proxima's scorch, Roche's main crater and JuMBO's
 * reach. The server sends its own with {@link SettingsPayload}, so a player on a server whose sizes differ from their
 * own config sees what the server will really do (Codex C26).
 */
public record Widths(int halley, int luna, int proxima, int roche, int jumbo) {
    public static final StreamCodec<ByteBuf, Widths> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, Widths::halley, ByteBufCodecs.VAR_INT, Widths::luna, ByteBufCodecs.VAR_INT, Widths::proxima,
        ByteBufCodecs.VAR_INT, Widths::roche, ByteBufCodecs.VAR_INT, Widths::jumbo, Widths::new);

    /** This game's own config's (a dedicated server's, or a client's before a server has said). */
    public static Widths local() {
        return new Widths(HalleyConfig.tuning().craterRadius(), MoonConfig.tuning().moonRadius(), ProximaConfig.tuning().scorchRadius(),
            RocheConfig.tuning().mainRadius(), JumboConfig.tuning().windReach());
    }
}
