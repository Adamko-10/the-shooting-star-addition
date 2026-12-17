package dev.ss05.halley.client.proxima;

import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME's film near Earth (2026-12-17, task C3): leaving it, the transit, the gate taking its time, and the
 * impact seen from orbit.
 */
public final class ProximaCmeOrbit {
    @Nullable
    private static ShaderInstance shader;

    private ProximaCmeOrbit() {
    }

    public static void setShader(@Nullable ShaderInstance loaded) {
        shader = loaded;
    }

    /** Whether the film is near Earth at its tick {@code ct}. */
    public static boolean covers(float ct) {
        return false;
    }

    /** From the film's overlay pass, under its captions; {@code ct}: the film's tick, {@code weight}: how much of the view it holds. */
    public static void render(GuiGraphics graphics, ProximaCmeFx fx, float ct, float weight) {
    }
}
