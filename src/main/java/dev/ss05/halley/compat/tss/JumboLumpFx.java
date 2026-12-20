package dev.ss05.halley.compat.tss;

import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A lump of mountain JuMBO's blast tore off. */
public record JumboLumpFx(float x, float y, float z, float radius, float vx, float vy, float vz, int block, int seed)
    implements CustomPacketPayload {
    public static final Type<JumboLumpFx> TYPE = new Type<>(HalleyAddon.id("jumbo_lump"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JumboLumpFx> CODEC = StreamCodec.of(
        (buf, value) -> value.write(buf), JumboLumpFx::read);

    @Override
    public Type<JumboLumpFx> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeFloat(this.x);
        buf.writeFloat(this.y);
        buf.writeFloat(this.z);
        buf.writeFloat(this.radius);
        buf.writeFloat(this.vx);
        buf.writeFloat(this.vy);
        buf.writeFloat(this.vz);
        buf.writeVarInt(this.block);
        buf.writeInt(this.seed);
    }

    private static JumboLumpFx read(FriendlyByteBuf buf) {
        return new JumboLumpFx(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
            buf.readFloat(), buf.readVarInt(), buf.readInt());
    }
}
