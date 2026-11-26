package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1211.api.NetApi;
import cyou.rimuru.rimulib.mc1211.net.RimuPacket;
import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;

/** SA-03B's state after the cast (held in time, passing, gone), sent to every player: see dev.ss05.halley.JumboState. */
public record JumboStateFx(int phase, int ticksLeft, int timeOut) {
    public static final RimuPacket<JumboStateFx> PACKET = NetApi.packet(HalleyAddon.id("jumbo_state"), JumboStateFx.class,
        JumboStateFx::write, JumboStateFx::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.phase);
        buf.writeVarInt(this.ticksLeft);
        buf.writeVarInt(this.timeOut);
    }

    private static JumboStateFx read(FriendlyByteBuf buf) {
        return new JumboStateFx(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }
}
