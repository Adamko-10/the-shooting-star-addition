package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1201.api.NetApi;
import cyou.rimuru.rimulib.mc1201.net.RimuPacket;
import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;

/**
 * 2026-12-16 (Fable, L1): where JuMBO's push left its bald spot in this world's clouds, and how many ticks ago (below 0:
 * there is none). See dev.ss05.halley.world.BaldSky.
 */
public record BaldSkyFx(String world, double x, double z, double wide, int age) {
    public static final RimuPacket<BaldSkyFx> PACKET = NetApi.packet(HalleyAddon.id("bald_sky"), BaldSkyFx.class,
        BaldSkyFx::write, BaldSkyFx::read);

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
