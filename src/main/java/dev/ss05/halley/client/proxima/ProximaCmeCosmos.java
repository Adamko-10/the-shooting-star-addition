package dev.ss05.halley.client.proxima;

import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME's film far from Earth (2026-12-17, task C3): the star, the inside of its sphere, the iris, the lens, the
 * long charge, the implosion, the shot and the relay.
 */
public final class ProximaCmeCosmos {
    @Nullable
    private static ShaderInstance shader;

    private ProximaCmeCosmos() {
    }

    public static void setShader(@Nullable ShaderInstance loaded) {
        shader = loaded;
    }

    /** Whether the film is out there at its tick {@code ct}. */
    public static boolean covers(float ct) {
        return false;
    }

    /** From the film's overlay pass, under its captions; {@code ct}: the film's tick, {@code weight}: how much of the view it holds. */
    public static void render(GuiGraphics graphics, ProximaCmeFx fx, float ct, float weight) {
    }
}
