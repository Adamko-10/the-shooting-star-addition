package dev.ss05.halley.compat.tss;

import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Which Proxima CME left something in this world's sky, and how many ticks ago it landed. */
public record ProximaCmeSkyFx(String world, Vec3 target, long seed, int[] params, int since) implements CustomPacketPayload {
    public static final Type<ProximaCmeSkyFx> TYPE = new Type<>(HalleyAddon.id("cme_sky"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ProximaCmeSkyFx> CODEC = StreamCodec.of(
        (buf, value) -> value.write(buf), ProximaCmeSkyFx::read);

    @Override
    public Type<ProximaCmeSkyFx> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.world);
        buf.writeDouble(this.target.x).writeDouble(this.target.y).writeDouble(this.target.z);
        buf.writeLong(this.seed);
        buf.writeVarIntArray(this.params);
        buf.writeInt(this.since);
    }

    private static ProximaCmeSkyFx read(FriendlyByteBuf buf) {
        return new ProximaCmeSkyFx(buf.readUtf(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readLong(), buf.readVarIntArray(), buf.readInt());
    }
}
