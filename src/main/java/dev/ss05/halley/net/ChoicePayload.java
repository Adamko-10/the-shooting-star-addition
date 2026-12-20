package dev.ss05.halley.net;

import dev.ss05.halley.HalleyAddon;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server: the player's own switches in the Stellar Remote's menu that the server acts on.
 */
public record ChoicePayload(boolean noCooldown, boolean evacLift, boolean epic, boolean quartet, boolean sa03Jumbo,
                            boolean sa04Cme, boolean extended) implements CustomPacketPayload {
    public static final Type<ChoicePayload> TYPE = new Type<>(HalleyAddon.id("choice_v7"));
    public static final StreamCodec<ByteBuf, ChoicePayload> CODEC = ByteBufCodecs.BYTE.map(
        bits -> new ChoicePayload((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0,
            (bits & 16) != 0, (bits & 32) != 0, (bits & 64) != 0),
        p -> (byte) ((p.noCooldown ? 1 : 0) | (p.evacLift ? 2 : 0) | (p.epic ? 4 : 0) | (p.quartet ? 8 : 0)
            | (p.sa03Jumbo ? 16 : 0) | (p.sa04Cme ? 32 : 0) | (p.extended ? 64 : 0)));

    @Override
    public Type<ChoicePayload> type() {
        return TYPE;
    }
}
