package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1211.api.NetApi;
import cyou.rimuru.rimulib.mc1211.net.RimuPacket;
import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;

/**
 * SA-03B's state after the cast (held in time, passing, gone), sent to every player: see dev.ss05.halley.JumboState.
 * {@code world} is the dimension it came to; the times are world ticks since the freeze and since it began to pass.
 */
public record JumboStateFx(int phase, String world, int sinceLock, int sincePass, int timeOut) {
    public static final RimuPacket<JumboStateFx> PACKET = NetApi.packet(HalleyAddon.id("jumbo_state"), JumboStateFx.class,
        JumboStateFx::write, JumboStateFx::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.phase);
        buf.writeUtf(this.world);
        buf.writeVarInt(this.sinceLock);
        buf.writeVarInt(this.sincePass);
        buf.writeVarInt(this.timeOut);
    }

    private static JumboStateFx read(FriendlyByteBuf buf) {
        return new JumboStateFx(buf.readVarInt(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }
}
