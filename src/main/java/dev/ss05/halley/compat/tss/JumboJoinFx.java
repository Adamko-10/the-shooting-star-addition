package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1211.api.NetApi;
import cyou.rimuru.rimulib.mc1211.net.RimuPacket;
import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;

/**
 * SA-03B JuMBO for a player who enters its world after the cast (logs in, changes dimension or respawns there; Codex
 * C6): the cast's own effect packet, and the plan tick the strike is at now, so their game starts its effects from
 * there (the giant on its way, the wind while it is held) and skips the moments already past. A packet of its own, so
 * a game that doesn't know it simply isn't sent it.
 */
public record JumboJoinFx(StrikeFx strike, int tick) {
    public static final RimuPacket<JumboJoinFx> PACKET = NetApi.packet(HalleyAddon.id("jumbo_join"), JumboJoinFx.class,
        JumboJoinFx::write, JumboJoinFx::read);

    private void write(FriendlyByteBuf buf) {
        this.strike.write(buf);
        buf.writeVarInt(this.tick);
    }

    private static JumboJoinFx read(FriendlyByteBuf buf) {
        return new JumboJoinFx(StrikeFx.read(buf), buf.readVarInt());
    }
}
