package dev.ss05.halley.client.proxima;

import dev.ss05.halley.ProximaCmeParams;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.render.GlowBatch;
import dev.ss05.halley.client.sky.SkyLook;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/**
 * <b>FABLE'S FILE.</b> SA-04B Proxima CME on a client: what everyone near it sees on the land, hears and feels (2026-12-17, task C3). Its
 * things in the sky are {@link ProximaCmeHeavens}', the film's space shots {@link ProximaCmeCosmos}' and {@link ProximaCmeOrbit}'s.
 */
public final class ProximaCmeFx {
    private static final List<ProximaCmeFx> ACTIVE = new ArrayList<>();

    public final ProximaCmePlan plan;
    public final boolean mine;
    private final MoonFx.Host host;

    public ProximaCmeFx(MoonFx.Host host, int casterId, Vec3 target, long seed, int[] data) {
        this.host = host;
        this.plan = new ProximaCmePlan(target, seed, ProximaCmeParams.decode(data));
        Minecraft minecraft = Minecraft.getInstance();
        this.mine = minecraft.player != null && minecraft.player.getId() == casterId;
        ACTIVE.add(this);
    }

    public static List<ProximaCmeFx> active() {
        return ACTIVE;
    }

    public static void clearAll() {
        for (ProximaCmeFx fx : List.copyOf(ACTIVE)) {
            fx.removed();
        }
        ACTIVE.clear();
    }

    public void removed() {
        ProximaCmeAfter.goOn(this.plan, this.time(0.0F));
        ACTIVE.remove(this);
    }

    /** The strike's clock (ticks since the cast, at the remote's speed slider). */
    public float time(float partial) {
        return this.host.clock(partial);
    }

    /** How much of the screen the film has (0: none). */
    public float filmWeight() {
        return this.host.filmWeight();
    }

    /** The film's clock, or NaN when no film plays. */
    public float filmTime(float partial) {
        return this.host.filmTime(partial);
    }

    public boolean finished(float partial) {
        return this.host.clock(partial) > ProximaCmePlan.DURATION;
    }

    /** From the strike's effect, once for every tick of its clock. */
    public void tick(Minecraft minecraft, ClientLevel level, int t) {
    }

    /** From the client tick, also long after a strike: the storm, the hot bowl. */
    public static void tickAfter() {
    }

    /** What the strike makes of the sky's colour (client/sky/HalleySky draws it); null: nothing. */
    @Nullable
    public SkyLook sky(float partial, Vec3 camera) {
        return null;
    }

    /** The auroras after it, as {@link ProximaFx#aurora}; null: none now. */
    @Nullable
    public static SkyLook aurora(float partial, Vec3 camera) {
        return null;
    }

    /** Its light on the land, in the comet's glow shapes (client/render/CometRenderer). */
    public void render(GlowBatch world, GlowBatch glare, float partial, ClientLevel level) {
    }

    /** The screen, frame by frame. */
    public void screen(MoonFx.Screen screen, float partial) {
    }
}
