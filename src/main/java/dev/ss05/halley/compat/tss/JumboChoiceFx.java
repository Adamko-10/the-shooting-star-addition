package dev.ss05.halley.compat.tss;

import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: a key on JuMBO's card while it is held in time: L (let it pass) or U twice (unpause). */
public record JumboChoiceFx(boolean unpause) implements CustomPacketPayload {
    public static final Type<JumboChoiceFx> TYPE = new Type<>(HalleyAddon.id("jumbo_choice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JumboChoiceFx> CODEC = StreamCodec.of(
        (buf, value) -> value.write(buf), JumboChoiceFx::read);

    @Override
    public Type<JumboChoiceFx> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBoolean(this.unpause);
    }

    private static JumboChoiceFx read(FriendlyByteBuf buf) {
        return new JumboChoiceFx(buf.readBoolean());
    }
}
