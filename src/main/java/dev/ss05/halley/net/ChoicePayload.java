package dev.ss05.halley.net;

import dev.ss05.halley.HalleyAddon;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server: the player's own switches in the Stellar Remote's menu that the server acts on: no cooldown (see
 * {@code NoCooldown}), where the evac takes them (true: straight up; see {@code Evac}) and Luna's Epic mode ({@code EpicMode}); and whether their game has Stellar Quartet ({@code StellarQuartet});
 * the picks of the two-skill rows ({@code Families}) and "Extended cutscenes" (the clock of the strikes they cast, {@code Families.extended}).
 */
public record ChoicePayload(boolean noCooldown, boolean evacLift, boolean epic, boolean quartet, boolean sa03Jumbo,
                            boolean sa04Cme, boolean extended) implements CustomPacketPayload {
    public static final Type<ChoicePayload> TYPE = new Type<>(HalleyAddon.id("no_cooldown"));
    /**
     * 2026-12-17 (Fable, C3): seven switches are one more than the game's {@code StreamCodec.composite} takes, so they go as the
     * bits of one byte (in the order of the record).
     */
    public static final StreamCodec<ByteBuf, ChoicePayload> CODEC = StreamCodec.of(
        (buf, choice) -> buf.writeByte(bit(choice.noCooldown, 0) | bit(choice.evacLift, 1) | bit(choice.epic, 2) | bit(choice.quartet, 3)
            | bit(choice.sa03Jumbo, 4) | bit(choice.sa04Cme, 5) | bit(choice.extended, 6)),
        buf -> {
            int bits = buf.readUnsignedByte();
            return new ChoicePayload((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0, (bits & 16) != 0,
                (bits & 32) != 0, (bits & 64) != 0);
        });

    private static int bit(boolean on, int place) {
        return on ? 1 << place : 0;
    }

    @Override
    public Type<ChoicePayload> type() {
        return TYPE;
    }
}
