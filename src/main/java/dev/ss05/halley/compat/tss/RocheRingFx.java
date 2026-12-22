package dev.ss05.halley.compat.tss;

import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * A ring SA-03A Roche left in this world's sky: its strike's mark and seed, how many ticks it stays
 * ({@link dev.ss05.halley.RocheParams#FOREVER}: for good; {@link dev.ss05.halley.RocheParams#CLEARED}: it is gone), and the world's
 * game time it formed at (every client is kept on that clock). One packet a ring. See dev.ss05.halley.world.RocheRingSky.
 */
public record RocheRingFx(String world, Vec3 target, long seed, int ticks, long formed) implements CustomPacketPayload {
    public static final Type<RocheRingFx> TYPE = new Type<>(HalleyAddon.id("roche_ring"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RocheRingFx> CODEC = StreamCodec.of(
        (buf, value) -> value.write(buf), RocheRingFx::read);

    @Override
    public Type<RocheRingFx> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.world);
        buf.writeDouble(this.target.x).writeDouble(this.target.y).writeDouble(this.target.z);
        buf.writeLong(this.seed);
        buf.writeInt(this.ticks);
        buf.writeLong(this.formed);
    }

    private static RocheRingFx read(FriendlyByteBuf buf) {
        return new RocheRingFx(buf.readUtf(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readLong(), buf.readInt(), buf.readLong());
    }
}
