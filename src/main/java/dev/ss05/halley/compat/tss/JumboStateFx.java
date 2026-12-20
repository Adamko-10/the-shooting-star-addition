package dev.ss05.halley.compat.tss;

import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** JuMBO's held/passing state, sent to every player. */
public record JumboStateFx(int phase, String world, int sinceLock, int sincePass, int timeOut, boolean pushed, int pusher,
                           double x, double y, double z, float yaw, boolean film) implements CustomPacketPayload {
    public static final Type<JumboStateFx> TYPE = new Type<>(HalleyAddon.id("jumbo_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JumboStateFx> CODEC = StreamCodec.of(
        (buf, value) -> value.write(buf), JumboStateFx::read);

    @Override
    public Type<JumboStateFx> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.phase);
        buf.writeUtf(this.world);
        buf.writeVarInt(this.sinceLock);
        buf.writeVarInt(this.sincePass);
        buf.writeVarInt(this.timeOut);
        buf.writeBoolean(this.pushed);
        buf.writeInt(this.pusher);
        buf.writeDouble(this.x);
        buf.writeDouble(this.y);
        buf.writeDouble(this.z);
        buf.writeFloat(this.yaw);
        buf.writeBoolean(this.film);
    }

    private static JumboStateFx read(FriendlyByteBuf buf) {
        return new JumboStateFx(buf.readVarInt(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
            buf.readBoolean(), buf.readInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readBoolean());
    }
}
