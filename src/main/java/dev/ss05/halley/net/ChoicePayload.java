package dev.ss05.halley.net;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Client to server: the player's own switches in the Stellar Remote's menu that the server acts on: no cooldown (see
 * {@code NoCooldown}), where the evac takes them (true: straight up; see {@code Evac}) and Luna's Epic mode ({@code EpicMode}); and whether their game has Stellar Quartet ({@code StellarQuartet});
 * the picks of the two-skill rows ({@code Families}) and "Extended cutscenes" (the clock of the strikes they cast, {@code Families.extended}).
 */
public record ChoicePayload(boolean noCooldown, boolean evacLift, boolean epic, boolean quartet, boolean sa03Jumbo,
                            boolean sa04Cme, boolean extended) {
    public void write(FriendlyByteBuf buf) {
        buf.writeByte(bit(this.noCooldown, 0) | bit(this.evacLift, 1) | bit(this.epic, 2) | bit(this.quartet, 3)
            | bit(this.sa03Jumbo, 4) | bit(this.sa04Cme, 5) | bit(this.extended, 6));
    }

    public static ChoicePayload read(FriendlyByteBuf buf) {
        int bits = buf.readUnsignedByte();
        return new ChoicePayload((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0, (bits & 16) != 0,
            (bits & 32) != 0, (bits & 64) != 0);
    }

    private static int bit(boolean on, int place) {
        return on ? 1 << place : 0;
    }
}
