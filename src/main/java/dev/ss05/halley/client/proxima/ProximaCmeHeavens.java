package dev.ss05.halley.client.proxima;

import javax.annotation.Nullable;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME over the land, for everyone (2026-12-17, task C3): the red star, the gate with its bolt and its
 * shock wave, the pillar and the wall of fire.
 */
public final class ProximaCmeHeavens {
    @Nullable
    private static ShaderInstance shader;

    private ProximaCmeHeavens() {
    }

    public static void setShader(@Nullable ShaderInstance loaded) {
        shader = loaded;
    }

    /** The world pass. */
    public static void render(RenderLevelStageEvent event) {
    }

    /** Before the GUI: what a shader pack would not let into the world pass. */
    public static void renderLate() {
    }

    /** At a frame's start, with a shader pack on: the sky's things painted onto cards while our own shader can still run. */
    public static void paint(float partial) {
    }

    /** Whether something of it is drawn in the sky pass this frame. */
    public static boolean inSky() {
        return false;
    }

    /** From client/render/SkyPass, with a shader pack on: the painted cards, behind the pack's clouds. */
    public static void renderSkyPass(Matrix4f pose, Vec3 eye, double far) {
    }
}
