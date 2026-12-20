package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1201.api.NetApi;
import cyou.rimuru.rimulib.mc1201.net.RimuPacket;
import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-17 (Fable, C3): which Proxima CME left something in this world's sky, and how many ticks ago it landed (below 0: there is
 * none). See dev.ss05.halley.world.ProximaCmeSky.
 */
public record ProximaCmeSkyFx(String world, Vec3 target, long seed, int[] params, int since) {
    public static final RimuPacket<ProximaCmeSkyFx> PACKET = NetApi.packet(HalleyAddon.id("cme_sky"), ProximaCmeSkyFx.class,
        ProximaCmeSkyFx::write, ProximaCmeSkyFx::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.world);
        StrikeFx.writeVec3(buf, this.target);
        buf.writeLong(this.seed);
        buf.writeVarIntArray(this.params);
        buf.writeInt(this.since);
    }

    private static ProximaCmeSkyFx read(FriendlyByteBuf buf) {
        return new ProximaCmeSkyFx(buf.readUtf(), StrikeFx.readVec3(buf), buf.readLong(), buf.readVarIntArray(), buf.readInt());
    }
}
