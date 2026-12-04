package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1211.api.NetApi;
import cyou.rimuru.rimulib.mc1211.net.RimuPacket;
import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;

/**
 * A lump of mountain JuMBO's blast tore off (2026-12-04, Adam: "It also still didnt tear a mountain apart"): where it was
 * (its middle and how big), the way it was thrown, the block it is mostly made of. The server has already taken it out of
 * the world; each client nearby draws it flying off as one massive piece (client/jumbo/WindParticles.lump), so no
 * hundreds of falling blocks load the server.
 */
public record JumboLumpFx(float x, float y, float z, float radius, float vx, float vy, float vz, int block, int seed) {
    public static final RimuPacket<JumboLumpFx> PACKET = NetApi.packet(HalleyAddon.id("jumbo_lump"), JumboLumpFx.class,
        JumboLumpFx::write, JumboLumpFx::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeFloat(this.x);
        buf.writeFloat(this.y);
        buf.writeFloat(this.z);
        buf.writeFloat(this.radius);
        buf.writeFloat(this.vx);
        buf.writeFloat(this.vy);
        buf.writeFloat(this.vz);
        buf.writeVarInt(this.block);
        buf.writeInt(this.seed);
    }

    private static JumboLumpFx read(FriendlyByteBuf buf) {
        return new JumboLumpFx(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
            buf.readFloat(), buf.readVarInt(), buf.readInt());
    }
}
