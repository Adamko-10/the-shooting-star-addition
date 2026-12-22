package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1201.api.NetApi;
import cyou.rimuru.rimulib.mc1201.net.RimuPacket;
import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

/**
 * A ring SA-03A Roche left in this world's sky: its strike's mark and seed, how many ticks it stays
 * ({@link dev.ss05.halley.RocheParams#FOREVER}: for good; {@link dev.ss05.halley.RocheParams#CLEARED}: it is gone), and the world's
 * game time it formed at (every client is kept on that clock). One packet a ring. See dev.ss05.halley.world.RocheRingSky.
 */
public record RocheRingFx(String world, Vec3 target, long seed, int ticks, long formed) {
    public static final RimuPacket<RocheRingFx> PACKET = NetApi.packet(HalleyAddon.id("roche_ring"), RocheRingFx.class,
        RocheRingFx::write, RocheRingFx::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.world);
        StrikeFx.writeVec3(buf, this.target);
        buf.writeLong(this.seed);
        buf.writeInt(this.ticks);
        buf.writeLong(this.formed);
    }

    private static RocheRingFx read(FriendlyByteBuf buf) {
        return new RocheRingFx(buf.readUtf(), StrikeFx.readVec3(buf), buf.readLong(), buf.readInt(), buf.readLong());
    }
}
