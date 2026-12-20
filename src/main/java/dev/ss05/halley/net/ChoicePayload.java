package dev.ss05.halley.net;

import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/**
 * Client to server: the player's own switches in the Stellar Remote's menu that the server acts on: no cooldown (see
 * {@code NoCooldown}), where the evac takes them (true: straight up; see {@code Evac}) and Luna's Epic mode
 * ({@code EpicMode}); whether their game has Stellar Quartet ({@code StellarQuartet}); the picks of the two-skill rows
 * ({@code Families}) and "Extended cutscenes" (the clock of the strikes they cast, {@code Families.extended}).
 */
public record ChoicePayload(boolean noCooldown, boolean evacLift, boolean epic, boolean quartet, boolean sa03Jumbo,
                            boolean sa04Cme, boolean extended) {
    // The old byte-buf API has no protocol negotiation: each wire-format bump gets its own channel id.
    public static final ResourceLocation ID = HalleyAddon.id("no_cooldown_v7");

    public static void write(FriendlyByteBuf buf, ChoicePayload payload) {
        buf.writeByte(bit(payload.noCooldown(), 0) | bit(payload.evacLift(), 1) | bit(payload.epic(), 2)
            | bit(payload.quartet(), 3) | bit(payload.sa03Jumbo(), 4) | bit(payload.sa04Cme(), 5)
            | bit(payload.extended(), 6));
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
