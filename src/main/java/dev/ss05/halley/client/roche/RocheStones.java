package dev.ss05.halley.client.roche;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.client.render.ShaderPacks;
import dev.ss05.halley.client.render.WorldFrame;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What of Roche's rain covers what is behind it, for one frame: the solid boulders ({@link RocheChunk}, lit here face by face)
 * and the fire round them. The glow every strike is drawn with only ever adds light, so over a blue sky an orange fire turned
 * white; painted under that glow, it stays orange by day (as the CME's star does, {@code ProximaCmeHeavens}).
 *
 * <p>Drawn at once, with the game's own plain vertex colours, in blocks from the camera. Not with a shader pack on: there the
 * pieces keep the look they had, light alone.
 */
final class RocheStones implements RocheChunk.Out {
    /** Reused across frames (1.20.1's BufferBuilder owns and grows its own memory). */
    private static final BufferBuilder SOLID_BUILDER = new BufferBuilder(1 << 16);
    private static final BufferBuilder COVER_BUILDER = new BufferBuilder(1 << 16);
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
    private final BufferBuilder solid = SOLID_BUILDER;
    private final BufferBuilder cover = COVER_BUILDER;
    /** The camera's turn: on 1.20.1 the shared model-view is plain after the particles (as in CometRenderer). */
    private final Matrix4f view;
    private final Quaternionf turn = new Quaternionf();
    // the boulder whose faces are coming in now
    private int key;
    private int face;
    private Vec3 front = Vec3.ZERO;
    private float heat;

    private RocheStones(WorldFrame frame, ClientLevel level, float partial) {
        Camera camera = frame.camera();
        this.view = frame.view();
        Vector3f left = camera.getLeftVector();
        Vector3f above = camera.getUpVector();
        this.eye = camera.getPosition();
        this.right = new Vec3(-left.x, -left.y, -left.z);
        this.up = new Vec3(above.x, above.y, above.z);
        // (the same distance CometRenderer pulls its light in to)
        this.far = Minecraft.getInstance().gameRenderer.getDepthFar() * 0.9;
        double a = level.getTimeOfDay(partial) * Math.PI * 2.0;
        this.sun = new Vec3(-Math.sin(a), Math.cos(a), 0.0);
        float light = level.getSkyDarken(partial);
        this.sunlight = 0.65F * day(level, partial);
        this.ambient = 0.06F + 0.36F * light;
    }

    /** Whether the boulders and the covering fire are drawn: not with a shader pack on. */
    static boolean shown() {
        return !broken && !ShaderPacks.active();
    }

    /** How bright the day is: 0 at night, 1 in full daylight. */
    static float day(ClientLevel level, float partial) {
        double k = Mth.clamp((level.getSkyDarken(partial) - 0.3) / 0.55, 0.0, 1.0);
        return (float) (k * k * (3.0 - 2.0 * k));
    }

    interface Scene {
        void draw(RocheStones out);
    }

    /** Draws a frame's boulders and fire, and leaves the render state as the game had it. */
    static void draw(WorldFrame frame, ClientLevel level, float partial, Scene scene) {
        try {
            RocheStones out = new RocheStones(frame, level, partial);
            SOLID_BUILDER.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            COVER_BUILDER.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            scene.draw(out);
            out.upload();
        } catch (RuntimeException failed) {
            // (a builder left open would throw at its next begin)
            for (BufferBuilder left : new BufferBuilder[]{SOLID_BUILDER, COVER_BUILDER}) {
                if (left.building()) {
                    left.end().release();
                }
            }
            broken = true;
            HalleyAddon.LOG.error("SA-03A Roche's boulders stopped drawing (its pieces are light alone from now on)", failed);
        }
    }

    private void upload() {
        BufferBuilder.RenderedBuffer stones = this.solid.endOrDiscardIfEmpty();
        BufferBuilder.RenderedBuffer fire = this.cover.endOrDiscardIfEmpty();
        if (stones == null && fire == null) {
            return;
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        // the corners are camera-relative: the camera's turn goes onto the model-view for these two draws, or the boulders
        // would swing round with the camera
        PoseStack turned = RenderSystem.getModelViewStack();
        turned.pushPose();
        turned.mulPoseMatrix(this.view);
        RenderSystem.applyModelViewMatrix();
        try {
            if (stones != null) {
                RenderSystem.disableBlend();
                RenderSystem.depthMask(true);
                BufferUploader.drawWithShader(stones);
            }
            if (fire != null) {
                RenderSystem.enableBlend();
                // (the alpha apart, as the game does: with Fabulous graphics this is drawn into a layer laid over the world by it)
                RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                RenderSystem.depthMask(false);
                BufferUploader.drawWithShader(fire);
            }
        } finally {
            turned.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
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
        this.solid.vertex(ax, ay, az).color(r, g, b, 1.0F).endVertex();
        this.solid.vertex(bx, by, bz).color(r, g, b, 1.0F).endVertex();
        this.solid.vertex(cx, cy, cz).color(r, g, b, 1.0F).endVertex();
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
        this.cover.vertex(rel.x * k, rel.y * k, rel.z * k)
            .color(red(rgb), green(rgb), blue(rgb), Mth.clamp(alpha, 0.0F, 1.0F)).endVertex();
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
