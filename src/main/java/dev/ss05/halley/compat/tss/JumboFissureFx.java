package dev.ss05.halley.compat.tss;

import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A fissure JuMBO's quake tears open right next to a player. */
public record JumboFissureFx(float x0, float z0, float x1, float z1, float width, float depth, boolean lava, int opens, int index)
    implements CustomPacketPayload {
    public static final Type<JumboFissureFx> TYPE = new Type<>(HalleyAddon.id("jumbo_fissure"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JumboFissureFx> CODEC = StreamCodec.of(
        (buf, value) -> value.write(buf), JumboFissureFx::read);

    @Override
    public Type<JumboFissureFx> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeFloat(this.x0);
        buf.writeFloat(this.z0);
        buf.writeFloat(this.x1);
        buf.writeFloat(this.z1);
        buf.writeFloat(this.width);
        buf.writeFloat(this.depth);
        buf.writeBoolean(this.lava);
        buf.writeVarInt(this.opens);
        buf.writeVarInt(this.index);
    }

    private static JumboFissureFx read(FriendlyByteBuf buf) {
        return new JumboFissureFx(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
            buf.readBoolean(), buf.readVarInt(), buf.readVarInt());
    }
}
