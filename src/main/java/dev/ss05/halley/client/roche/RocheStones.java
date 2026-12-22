package dev.ss05.halley.client.roche;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.client.render.DynamicMesh;
import dev.ss05.halley.client.render.HalleyPipelines;
import dev.ss05.halley.client.render.ShaderPacks;
import java.util.Optional;
import java.util.OptionalDouble;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3fc;
import org.joml.Vector4f;

/**
 * What of Roche's rain covers what is behind it, for one frame: the solid boulders ({@link RocheChunk}, lit here face by face)
 * and the fire round them. The glow every strike is drawn with only ever adds light, so over a blue sky an orange fire turned
 * white; painted under that glow, it stays orange by day (as the CME's star does, {@code ProximaCmeHeavens}).
 *
 * <p>Drawn at once, with the game's own plain vertex colours, in blocks from the camera. Not with a shader pack on: there the
 * pieces keep the look they had, light alone.
 */
final class RocheStones implements RocheChunk.Out {
    private static final ByteBufferBuilder SOLID_BYTES = new ByteBufferBuilder(1 << 16);
    private static final ByteBufferBuilder COVER_BYTES = new ByteBufferBuilder(1 << 16);
    private static final DynamicMesh SOLID_MESH = new DynamicMesh("SA-03A Roche boulders");
    private static final DynamicMesh COVER_MESH = new DynamicMesh("SA-03A Roche fire");
    private static final int ROUND = 14;
    /** Its ice, and the dark rock in it. */
    private static final int ICE = 0xA6CDE6;
    private static final int ROCK = 0x343A48;
    /** Red-hot, and the hottest of its front. */
    private static final int GLOWING = 0xFF6A1C;
    private static final int WHITE_HOT = 0xFFE0A0;
    /** Set when drawing threw: logged once, then the pieces are light alone again. */
    private static boolean broken;

    private final Vec3 eye;
    private final Vec3 right;
    private final Vec3 up;
    private final double far;
    /** Which way the sun is, how much of its light there is (0 at night), and how light it is at all. */
    private final Vec3 sun;
    private final float sunlight;
    private final float ambient;
    private final BufferBuilder solid = new BufferBuilder(SOLID_BYTES, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
    private final BufferBuilder cover = new BufferBuilder(COVER_BYTES, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
    private final Quaternionf turn = new Quaternionf();
    // the boulder whose faces are coming in now
    private int key;
    private int face;
    private Vec3 front = Vec3.ZERO;
    private float heat;

    private RocheStones(LevelRenderContext frame, ClientLevel level, float partial) {
        CameraRenderState state = frame.levelState().cameraRenderState;
        Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
        Vector3fc left = camera.leftVector();
        Vector3fc above = camera.upVector();
        this.eye = state.pos;
        this.right = new Vec3(-left.x(), -left.y(), -left.z());
        this.up = new Vec3(above.x(), above.y(), above.z());
        // (the same distance CometRenderer pulls its light in to)
        this.far = state.depthFar * 0.9;
        double a = camera.attributeProbe().getValue(EnvironmentAttributes.SUN_ANGLE, partial) * Mth.DEG_TO_RAD;
        this.sun = new Vec3(-Math.sin(a), Math.cos(a), 0.0);
        float light = daylight(partial);
        this.sunlight = 0.65F * day(level, partial);
        this.ambient = 0.06F + 0.36F * light;
    }

    /** How light the sky makes the land now (main's getSkyDarken): about 0.2 at night, 1 by day, with all that dims or lights it. */
    private static float daylight(float partial) {
        return Minecraft.getInstance().gameRenderer.mainCamera().attributeProbe().getValue(EnvironmentAttributes.SKY_LIGHT_FACTOR, partial);
    }

    /** Whether the boulders and the covering fire are drawn: not with a shader pack on. */
    static boolean shown() {
        return !broken && !ShaderPacks.active();
    }

    /** How bright the day is: 0 at night, 1 in full daylight. */
    static float day(ClientLevel level, float partial) {
        double k = Mth.clamp((daylight(partial) - 0.3) / 0.55, 0.0, 1.0);
        return (float) (k * k * (3.0 - 2.0 * k));
    }

    interface Scene {
        void draw(RocheStones out);
    }

    /** Draws a frame's boulders and fire, in a pass of its own on the main target (as {@code CometRenderer}'s light, just before it). */
    static void draw(LevelRenderContext frame, ClientLevel level, float partial, Scene scene) {
        try {
            RocheStones out = new RocheStones(frame, level, partial);
            scene.draw(out);
            out.upload();
        } catch (RuntimeException failed) {
            broken = true;
            HalleyAddon.LOG.error("SA-03A Roche's boulders stopped drawing (its pieces are light alone from now on)", failed);
        }
    }

    private void upload() {
        // (both before the pass opens: nothing may be uploaded inside one)
        boolean stones = SOLID_MESH.upload(this.solid.build());
        boolean fire = COVER_MESH.upload(this.cover.build());
        if (!stones && !fire) {
            return;
        }
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(),
            new Vector4f(1.0F, 1.0F, 1.0F, 1.0F));
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "SA-03A Roche boulders",
            target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            if (stones) {
                pass.setPipeline(RenderSystem.getCompiledPipeline(HalleyPipelines.STONES));
                SOLID_MESH.draw(pass);
            }
            if (fire) {
                pass.setPipeline(RenderSystem.getCompiledPipeline(HalleyPipelines.STONES_FIRE));
                COVER_MESH.draw(pass);
            }
        }
    }

    /** Leaving a world: the GPU buffers go (they come back with the next strike). */
    static void release() {
        SOLID_MESH.close();
        COVER_MESH.close();
    }

    // ---- Boulders. ---------------------------------------------------------------------------------------------------

    /**
     * A tumbling boulder of ice and dark rock, {@code radius} blocks. {@code ahead}: the way it flies (its front glows),
     * {@code heat} how hot it is (0: cold ice).
     */
    void boulder(int key, double ticks, double pace, Vec3 at, double radius, Vec3 ahead, float heat) {
        Vec3 rel = at.subtract(this.eye);
        double d = rel.length();
        // pulled in whole when it is past the far plane: the same on screen, behind all loaded land (see GlowBatch)
        double k = d > this.far ? this.far / d : 1.0;
        this.key = key;
        this.face = 0;
        this.front = ahead;
        this.heat = heat;
        RocheChunk.faces(key, RocheChunk.tumble(key, ticks, pace, this.turn), (float) (radius * k), (float) (rel.x * k), (float) (rel.y * k),
            (float) (rel.z * k), this);
    }

    @Override
    public void face(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float nx, float ny, float nz) {
        // two faces in five are dark rock, always the same ones on the same boulder
        boolean rock = Math.floorMod((this.key * 31 + this.face) * 0x9E3779B9 >>> 8, 5) < 2;
        this.face++;
        int base = rock ? ROCK : ICE;
        float light = this.ambient + this.sunlight * (float) Math.max(0.0, nx * this.sun.x + ny * this.sun.y + nz * this.sun.z);
        double ahead = nx * this.front.x + ny * this.front.y + nz * this.front.z;
        // its front white-hot, its flanks red-hot, its back only lit by its own fire
        float glow = this.heat * (float) Mth.clamp(0.22 + 0.95 * ahead, 0.10, 1.0);
        float white = this.heat * (float) Mth.clamp((ahead - 0.45) / 0.5, 0.0, 1.0);
        float r = mix(mix(red(base) * light, red(GLOWING), glow), red(WHITE_HOT), white);
        float g = mix(mix(green(base) * light, green(GLOWING), glow), green(WHITE_HOT), white);
        float b = mix(mix(blue(base) * light, blue(GLOWING), glow), blue(WHITE_HOT), white);
        this.solid.addVertex(ax, ay, az).setColor(r, g, b, 1.0F);
        this.solid.addVertex(bx, by, bz).setColor(r, g, b, 1.0F);
        this.solid.addVertex(cx, cy, cz).setColor(r, g, b, 1.0F);
    }

    // ---- Fire. -------------------------------------------------------------------------------------------------------

    /** A soft ball of fire facing the camera: {@code hot} in its middle, {@code cold} toward its edge, gone at the edge. */
    void ball(Vec3 at, double radius, int hot, int cold, float alpha) {
        if (alpha <= 0.004F) {
            return;
        }
        for (int i = 0; i < ROUND; i++) {
            Vec3 a = this.round(i);
            Vec3 b = this.round(i + 1);
            Vec3 a1 = at.add(a.scale(radius * 0.5));
            Vec3 b1 = at.add(b.scale(radius * 0.5));
            Vec3 a2 = at.add(a.scale(radius));
            Vec3 b2 = at.add(b.scale(radius));
            this.triangle(at, hot, alpha, a1, cold, alpha * 0.7F, b1, cold, alpha * 0.7F);
            this.triangle(a1, cold, alpha * 0.7F, a2, cold, 0.0F, b2, cold, 0.0F);
            this.triangle(a1, cold, alpha * 0.7F, b2, cold, 0.0F, b1, cold, alpha * 0.7F);
        }
    }

    private Vec3 round(int i) {
        double a = Math.PI * 2.0 * i / ROUND;
        return this.right.scale(Math.cos(a)).add(this.up.scale(Math.sin(a)));
    }

    /**
     * A tongue of fire from {@code head} to {@code tail}, always facing the camera: widest a little behind its head, licking to and
     * fro ({@code ticks}, each its own way by {@code key}), {@code hot} at the head to {@code cold} at the tip, soft at its sides.
     */
    void tongue(Vec3 head, Vec3 tail, double width, int key, double ticks, int hot, int cold, float alpha) {
        if (alpha <= 0.004F) {
            return;
        }
        int pieces = 9;
        Vec3 axis = tail.subtract(head);
        Vec3 last = null;
        Vec3 lastSide = null;
        for (int i = 0; i <= pieces; i++) {
            float k = (float) i / pieces;
            Vec3 at = head.add(axis.scale(k));
            Vec3 side = axis.cross(this.eye.subtract(at));
            double l = side.length();
            side = l < 1.0E-9 ? this.up : side.scale(1.0 / l);
            double lick = 1.0 + (0.10 + 0.22 * k) * Math.sin(k * 11.0 - ticks * 1.9 + key * 2.4);
            side = side.scale(width * lick * (k < 0.12F ? 0.75 + 2.1 * k : 1.0 - 0.85 * (k - 0.12) / 0.88));
            if (last != null) {
                float k0 = (float) (i - 1) / pieces;
                int c0 = blend(hot, cold, Math.min(1.0F, k0 * 1.5F));
                int c1 = blend(hot, cold, Math.min(1.0F, k * 1.5F));
                float a0 = alpha * (float) Math.pow(1.0 - k0, 1.1);
                float a1 = alpha * (float) Math.pow(1.0 - k, 1.1);
                for (int s = -1; s <= 1; s += 2) {
                    Vec3 out0 = last.add(lastSide.scale(s));
                    Vec3 out1 = at.add(side.scale(s));
                    this.triangle(last, c0, a0, at, c1, a1, out1, cold, 0.0F);
                    this.triangle(last, c0, a0, out1, cold, 0.0F, out0, cold, 0.0F);
                }
            }
            last = at;
            lastSide = side;
        }
    }

    private void triangle(Vec3 a, int rgbA, float alphaA, Vec3 b, int rgbB, float alphaB, Vec3 c, int rgbC, float alphaC) {
        this.corner(a, rgbA, alphaA);
        this.corner(b, rgbB, alphaB);
        this.corner(c, rgbC, alphaC);
    }

    private void corner(Vec3 at, int rgb, float alpha) {
        Vec3 rel = at.subtract(this.eye);
        double d = rel.length();
        double k = d > this.far ? this.far / d : 1.0;
        this.cover.addVertex((float) (rel.x * k), (float) (rel.y * k), (float) (rel.z * k))
            .setColor(red(rgb), green(rgb), blue(rgb), Mth.clamp(alpha, 0.0F, 1.0F));
    }

    // ---- Colours. ----------------------------------------------------------------------------------------------------

    static int blend(int a, int b, float k) {
        return channel(red(a), red(b), k) << 16 | channel(green(a), green(b), k) << 8 | channel(blue(a), blue(b), k);
    }

    private static float mix(float a, float b, float k) {
        return a + (b - a) * k;
    }

    private static float red(int rgb) {
        return (rgb >> 16 & 0xFF) / 255.0F;
    }

    private static float green(int rgb) {
        return (rgb >> 8 & 0xFF) / 255.0F;
    }

    private static float blue(int rgb) {
        return (rgb & 0xFF) / 255.0F;
    }

    private static int channel(float a, float b, float k) {
        return Mth.clamp(Math.round(mix(a, b, k) * 255.0F), 0, 255);
    }
}
