package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1201.api.NetApi;
import cyou.rimuru.rimulib.mc1201.net.RimuPacket;
import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;

/**
 * A fissure JuMBO's quake tears open right next to a player (2026-12-04, Adam: "i dont see fissures cracks earthquakes"):
 * where it runs, how wide and deep, lava or not, the plan tick it opens and its index (its zigzag comes from it). Every
 * client adds it to the ones it works out from the seed, so its running tips are drawn as the server cuts it.
 */
public record JumboFissureFx(float x0, float z0, float x1, float z1, float width, float depth, boolean lava, int opens, int index) {
    public static final RimuPacket<JumboFissureFx> PACKET = NetApi.packet(HalleyAddon.id("jumbo_fissure"), JumboFissureFx.class,
        JumboFissureFx::write, JumboFissureFx::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeFloat(this.x0);
        buf.writeFloat(this.z0);
        buf.writeFloat(this.x1);
        buf.writeFloat(this.z1);
        buf.writeFloat(this.width);
        buf.writeFloat(this.depth);
        buf.writeBoolean(this.lava);
        buf.writeVarInt(this.opens);
        buf.writeVarInt(this.index);
    }

    private static JumboFissureFx read(FriendlyByteBuf buf) {
        return new JumboFissureFx(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
            buf.readBoolean(), buf.readVarInt(), buf.readVarInt());
    }
}
