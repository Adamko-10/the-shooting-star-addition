package dev.ss05.halley.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.client.ConvergenceView;
import dev.ss05.halley.client.HalleyFx;
import dev.ss05.halley.client.proxima.ProximaFx;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Draws every running SS-05 strike, once a frame, right after the world's particles (so it sorts with them, also
 * under Fabulous graphics). The quads themselves come from {@link CometVisuals} and {@link CometExtras}. With a shader
 * pack on ({@link ShaderPacks}) the same quads are drawn from the shapes painted onto {@link GlowAtlas}.
 */
public final class CometRenderer {
    /** Reused and grown across frames (1.20.1's BufferBuilder owns and grows its own backing memory). */
    private static final BufferBuilder WORLD_BUILDER = new BufferBuilder(1 << 16);
    private static final BufferBuilder GLARE_BUILDER = new BufferBuilder(1 << 13);
    /** The last frame's camera and view-projection, for the HUD's marker pointing at the comet. */
    private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
    private static Vec3 lastCamera = Vec3.ZERO;

    private CometRenderer() {
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || HalleyFx.active().isEmpty() && !ConvergenceView.any()
            && ProximaFx.active().isEmpty() && dev.ss05.halley.client.proxima.ProximaCmeFx.active().isEmpty() && dev.ss05.halley.client.roche.RocheFx.active().isEmpty()
            && dev.ss05.halley.client.jumbo.JumboFx.active().isEmpty()
            && (Minecraft.getInstance().level == null || !dev.ss05.halley.client.roche.RocheRings.meteorsNow(Minecraft.getInstance().level))
            || !HalleyRenderTypes.ready()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        VIEW_PROJECTION.set(event.getProjectionMatrix()).mul(event.getPoseStack().last().pose());
        lastCamera = eye;
        float partial = event.getPartialTick();
        // anything further out is pulled in along its line of sight to just inside the far plane (see GlowBatch)
        double far = minecraft.gameRenderer.getDepthFar() * 0.9;
        double landRange = minecraft.options.getEffectiveRenderDistance() * 16.0;
        CometVisuals.Land land = new CometVisuals.Land() {
            @Override
            public boolean has(double x, double z) {
                return level.hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
            }

            @Override
            public double surface(double x, double z) {
                int bx = Mth.floor(x);
                int bz = Mth.floor(z);
                if (!level.hasChunk(bx >> 4, bz >> 4)) {
                    return Double.NaN;
                }
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                return y <= level.getMinBuildHeight() ? Double.NaN : y;
            }
        };

        // with a shader pack on, the same quads are drawn from the painted shapes, the way the pack can show them
        boolean pack = ShaderPacks.active();
        if (pack && !GlowAtlas.ready()) {
            return;
        }
        VertexFormat format = pack ? DefaultVertexFormat.NEW_ENTITY : DefaultVertexFormat.POSITION_TEX_COLOR;
        BufferBuilder world = WORLD_BUILDER;
        BufferBuilder glare = GLARE_BUILDER;
        world.begin(VertexFormat.Mode.QUADS, format);
        glare.begin(VertexFormat.Mode.QUADS, format);
        GlowBatch worldBatch = new GlowBatch(pack ? GlowAtlas.sink(world)
            : (x, y, z, u, v, r, g, b, a) -> world.vertex(x, y, z).uv(u, v).color(r, g, b, a).endVertex(),
            eye, camera.getLeftVector(), camera.getUpVector(), far);
        GlowBatch glareBatch = new GlowBatch(pack ? GlowAtlas.sink(glare)
            : (x, y, z, u, v, r, g, b, a) -> glare.vertex(x, y, z).uv(u, v).color(r, g, b, a).endVertex(),
            eye, camera.getLeftVector(), camera.getUpVector(), far);

        for (HalleyFx fx : HalleyFx.active()) {
            if (!fx.finished() && dev.ss05.halley.client.FilmView.shows(dev.ss05.halley.client.FilmView.HALLEY)) {
                fx.render(worldBatch, glareBatch, partial, landRange, land);
            }
        }
        // Proxima's coronal front and shock wave, and Stellar Convergence's own effect, use the same glow shapes
        for (ProximaFx fx : ProximaFx.active()) {
            if (!fx.finished(partial) && dev.ss05.halley.client.FilmView.shows(dev.ss05.halley.client.FilmView.PROXIMA)) {
                fx.render(worldBatch, glareBatch, partial, level);
            }
        }
        // 2026-12-17 (Fable, C3): the CME's light on the land
        for (dev.ss05.halley.client.proxima.ProximaCmeFx fx : dev.ss05.halley.client.proxima.ProximaCmeFx.active()) {
            if (!fx.finished(partial) && dev.ss05.halley.client.FilmView.shows(dev.ss05.halley.client.FilmView.PROXIMA_CME)) {
                fx.render(worldBatch, glareBatch, partial, level);
            }
        }
        // Roche's burning pieces coming down (first what has to cover the sky and the land behind it: that is drawn at once,
        // the light of every strike only at the end)
        for (dev.ss05.halley.client.roche.RocheFx fx : dev.ss05.halley.client.roche.RocheFx.active()) {
            if (!fx.finished(partial) && dev.ss05.halley.client.FilmView.shows(dev.ss05.halley.client.FilmView.ROCHE)) {
                fx.cover(event, partial, land);
                fx.render(worldBatch, glareBatch, partial, land);
            }
        }
        // JuMBO's shockwave: the ring across the sky and the pressure wall (2.0.0)
        for (dev.ss05.halley.client.jumbo.JumboFx fx : dev.ss05.halley.client.jumbo.JumboFx.active()) {
            if (!fx.finished(partial)) {
                fx.render(worldBatch, glareBatch, partial, level);
            }
        }
        // the meteors Roche's ring sheds at night
        if (dev.ss05.halley.client.FilmView.shows(dev.ss05.halley.client.FilmView.ROCHE)) {
            dev.ss05.halley.client.roche.RocheRings.renderMeteors(worldBatch, glareBatch, level, partial);
        }
        for (ConvergenceView view : ConvergenceView.active(level.getGameTime())) {
            if (dev.ss05.halley.client.FilmView.shows(dev.ss05.halley.client.FilmView.CONVERGENCE)) {
                view.render(worldBatch, level.getGameTime() + partial);
            }
        }

        // the quads are camera-relative; in 1.20.1 the camera's rotation is only in the event's PoseStack (the shared
        // model-view is back to identity after the particles), so it is put on the model-view for these two draws
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        try {
            view.mulPoseMatrix(event.getPoseStack().last().pose());
            RenderSystem.applyModelViewMatrix();
            (pack ? HalleyRenderTypes.PACK_GLOW : HalleyRenderTypes.GLOW).end(world, RenderSystem.getVertexSorting());
            (pack ? HalleyRenderTypes.PACK_GLARE : HalleyRenderTypes.GLARE).end(glare, RenderSystem.getVertexSorting());
        } finally {
            view.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    /**
     * Where a world point was on screen last frame: {x, y} from -1..1 (y up), plus 1 if it is behind the camera (then
     * x and y still point the way to turn), or null before anything has been drawn.
     */
    @Nullable
    public static float[] toScreen(Vec3 world) {
        if (lastCamera == Vec3.ZERO) {
            return null;
        }
        Vec3 rel = world.subtract(lastCamera);
        Vector4f clip = VIEW_PROJECTION.transform(new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1.0F));
        // dividing by |w| keeps x and y pointing the right way for points behind the camera too
        float w = Math.max(Math.abs(clip.w), 1.0E-4F);
        return new float[]{clip.x / w, clip.y / w, clip.w <= 1.0E-4F ? 1.0F : 0.0F};
    }
}
