package dev.ss05.halley.compat.tss;

import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 2026-12-16 (Fable, L1): where JuMBO's push left its bald spot in this world's clouds, and how many ticks ago (below 0:
 * there is none). See dev.ss05.halley.world.BaldSky.
 */
public record BaldSkyFx(String world, double x, double z, double wide, int age) implements CustomPacketPayload {
    public static final Type<BaldSkyFx> TYPE = new Type<>(HalleyAddon.id("bald_sky"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BaldSkyFx> CODEC = StreamCodec.of(
        (buf, value) -> value.write(buf), BaldSkyFx::read);

    @Override
    public Type<BaldSkyFx> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.world);
        buf.writeDouble(this.x);
        buf.writeDouble(this.z);
        buf.writeDouble(this.wide);
        buf.writeInt(this.age);
    }

    private static BaldSkyFx read(FriendlyByteBuf buf) {
        return new BaldSkyFx(buf.readUtf(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readInt());
    }
}
