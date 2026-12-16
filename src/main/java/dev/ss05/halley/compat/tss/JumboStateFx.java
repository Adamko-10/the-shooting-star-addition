package dev.ss05.halley.compat.tss;

import cyou.rimuru.rimulib.mc1211.api.NetApi;
import cyou.rimuru.rimulib.mc1211.net.RimuPacket;
import dev.ss05.halley.HalleyAddon;
import net.minecraft.network.FriendlyByteBuf;

/**
 * SA-03B's state after the cast (held in time, passing, gone), sent to every player: see dev.ss05.halley.JumboState.
 * {@code world} is the dimension it came to; the times are world ticks since the freeze and since it began to pass.
 * 2026-12-16 (Fable, L1): and, once it passes, the push (see JumboPass): {@code pushed} whether it is pushed at all,
 * {@code pusher} the entity that does it (-1: nobody is there), where they stood and which way they faced, {@code film}
 * whether its film plays (someone pressed L; not when the time-out passed).
 */
public record JumboStateFx(int phase, String world, int sinceLock, int sincePass, int timeOut, boolean pushed, int pusher,
                           double x, double y, double z, float yaw, boolean film) {
    public static final RimuPacket<JumboStateFx> PACKET = NetApi.packet(HalleyAddon.id("jumbo_state"), JumboStateFx.class,
        JumboStateFx::write, JumboStateFx::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.phase);
        buf.writeUtf(this.world);
        buf.writeVarInt(this.sinceLock);
        buf.writeVarInt(this.sincePass);
        buf.writeVarInt(this.timeOut);
        buf.writeBoolean(this.pushed);
        buf.writeInt(this.pusher);
        buf.writeDouble(this.x);
        buf.writeDouble(this.y);
        buf.writeDouble(this.z);
        buf.writeFloat(this.yaw);
        buf.writeBoolean(this.film);
    }

    private static JumboStateFx read(FriendlyByteBuf buf) {
        return new JumboStateFx(buf.readVarInt(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
            buf.readBoolean(), buf.readInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readBoolean());
    }
}
