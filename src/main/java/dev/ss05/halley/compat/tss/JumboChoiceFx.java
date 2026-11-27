package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1211.api.NetApi;
import cyou.rimuru.rimulib.mc1211.net.RimuPacket;
import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;

/** Client to server: a key on JuMBO's card while it is held in time: L (let it pass) or U twice (unpause). */
public record JumboChoiceFx(boolean unpause) {
    public static final RimuPacket<JumboChoiceFx> PACKET = NetApi.packet(HalleyAddon.id("jumbo_choice"), JumboChoiceFx.class,
        JumboChoiceFx::write, JumboChoiceFx::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeBoolean(this.unpause);
    }

    private static JumboChoiceFx read(FriendlyByteBuf buf) {
        return new JumboChoiceFx(buf.readBoolean());
    }
}
