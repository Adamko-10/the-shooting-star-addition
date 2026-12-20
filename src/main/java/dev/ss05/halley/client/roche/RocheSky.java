package dev.ss05.halley.client.roche;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.render.DynamicMesh;
import dev.ss05.halley.client.render.HalleyPipelines;
import dev.ss05.halley.client.render.ShaderPacks;
import java.util.Optional;
import java.util.OptionalDouble;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * SA-03A Roche in the land's sky, for everyone in range (docs/2.0.0-PLAN.md): the ice world as a pale point that grows
 * into a world wider than half the sky, lit by the real Sun (by day only its sunlit part shows, as the Moon's does; by
 * night it is a bright half), its cracks lighting from inside, pulled long toward Earth, then coming apart from its
 * near side into a stream of bright pieces that arcs across the sky and closes into a ring from horizon to horizon.
 * Where it is and how big comes from {@link RochePlan} (the previz's orbit hung in the land's sky).
 *
 * <p>Drawn inside the game's own sky drawing (compat/mixin/LevelRendererSkyMixin, where the stars are drawn), with the
 * game's textured sky shader: so it is behind the clouds and the land with or without a shader pack (a pack swaps in
 * its own sky program and keeps it in its sky). Solid where lit, so packs keep it (one pass, no glow needed).
 */
public final class RocheSky {
    static final Identifier ICE = HalleyAddon.id("textures/roche/ice.png");
    static final Identifier CRACKS = HalleyAddon.id("textures/roche/cracks.png");
    private static final Identifier PIECE = HalleyAddon.id("textures/roche/piece.png");
    private static final ByteBufferBuilder BODY_BYTES = new ByteBufferBuilder(1 << 18);
    private static final ByteBufferBuilder CRACK_BYTES = new ByteBufferBuilder(1 << 18);
    private static final ByteBufferBuilder PIECE_BYTES = new ByteBufferBuilder(1 << 18);
    private static final DynamicMesh SKY_MESH = new DynamicMesh("SA-03A Roche sky");
    /** Drawn just inside the far plane so terrain hides it and open sky shows it. */
    private static double SKY = 100.0;
    private static final int LAT = 28;
    private static final int LON = 56;
    /** The pieces that make the stream and the ring, and the finer dust between them. */
    private static final int PIECES = 420;
    private static final int DUST = 900;
    private static boolean failed;
    /** Megalophobia mode: the widest it is drawn in the land's sky, as an angular radius (radians). */
    private static double cap = Math.PI;

    private RocheSky() {
    }

    public static void release() {
        SKY_MESH.close();
    }

    /** Fabric's {@code WorldRenderEvents.END_MAIN} (vanilla renderer). */
    public static void render(LevelRenderContext context) {
        if (failed || ShaderPacks.active() || RocheFx.active().isEmpty() && !RocheRings.any() || !FilmView.shows(FilmView.ROCHE)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Camera camera = minecraft.gameRenderer.mainCamera();
        SKY = Math.max(100.0, context.levelState().cameraRenderState.depthFar * 0.85);
        try {
            double a = camera.attributeProbe().getValue(EnvironmentAttributes.SUN_ANGLE, partial) * Mth.DEG_TO_RAD;
            Vec3 sun = new Vec3(-Math.sin(a), Math.cos(a), 0.0);
            double day = Mth.clamp((sun.y + 0.15) / 0.35, 0.0, 1.0);
            Vector3f left = new Vector3f(camera.leftVector());
            Vector3f up = new Vector3f(camera.upVector());
            for (RocheFx fx : RocheFx.active()) {
                if (fx.finished(partial)) {
                    continue;
                }
                double t = fx.time(partial);
                cap = HalleyClientConfig.megalophobia() && fx.filmWeight() < 0.5F ? Math.toRadians(5.0) : Math.PI;
                BufferBuilder body = new BufferBuilder(BODY_BYTES, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                BufferBuilder cracks = new BufferBuilder(CRACK_BYTES, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                BufferBuilder pieces = new BufferBuilder(PIECE_BYTES, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                body(fx.plan, t, sun, day, body, cracks);
                if (!fx.ringKept) {
                    pieces(fx.plan, t, sun, day, left, up, pieces, 0.0, 1.0F);
                }
                drawMesh(body, ICE, false);
                drawMesh(cracks, CRACKS, true);
                drawMesh(pieces, PIECE, true);
            }
            long now = level.getGameTime();
            for (RocheRings.Ring ring : RocheRings.active(level)) {
                double thin = ring.thin(now);
                float fade = (float) (1.0 - smooth((thin - 0.85) / 0.15));
                BufferBuilder pieces = new BufferBuilder(PIECE_BYTES, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                pieces(ring.plan(), RochePlan.DURATION - 2, sun, day, left, up, pieces, thin * 0.9, fade);
                drawMesh(pieces, PIECE, true);
            }
        } catch (RuntimeException | LinkageError broken) {
            failed = true;
            HalleyAddon.LOG.error("SA-03A Roche's ice world stopped drawing in the sky", broken);
        }
    }

    /** Fabric's {@code WorldRenderEvents.AFTER_ENTITIES} (shader-pack fallback). */
    public static void submitForShaderPack(LevelRenderContext context) {
        if (failed || !ShaderPacks.active() || RocheFx.active().isEmpty() && !RocheRings.any() || !FilmView.shows(FilmView.ROCHE)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Camera camera = minecraft.gameRenderer.mainCamera();
        SKY = Math.max(100.0, context.levelState().cameraRenderState.depthFar * 0.85);
        double a = camera.attributeProbe().getValue(EnvironmentAttributes.SUN_ANGLE, partial) * Mth.DEG_TO_RAD;
        Vec3 sun = new Vec3(-Math.sin(a), Math.cos(a), 0.0);
        double day = Mth.clamp((sun.y + 0.15) / 0.35, 0.0, 1.0);
        Vector3f left = new Vector3f(camera.leftVector());
        Vector3f up = new Vector3f(camera.upVector());
        for (RocheFx fx : RocheFx.active()) {
            if (fx.finished(partial)) {
                continue;
            }
            double t = fx.time(partial);
            cap = HalleyClientConfig.megalophobia() && fx.filmWeight() < 0.5F ? Math.toRadians(5.0) : Math.PI;
            submit(context, ICE, false, out -> body(fx.plan, t, sun, day, out, NOOP));
            submit(context, CRACKS, true, out -> body(fx.plan, t, sun, day, NOOP, out));
            if (!fx.ringKept) {
                submit(context, PIECE, true, out -> pieces(fx.plan, t, sun, day, left, up, out, 0.0, 1.0F));
            }
        }
        long now = level.getGameTime();
        for (RocheRings.Ring ring : RocheRings.active(level)) {
            double thin = ring.thin(now);
            float fade = (float) (1.0 - smooth((thin - 0.85) / 0.15));
            submit(context, PIECE, true, out -> pieces(ring.plan(), RochePlan.DURATION - 2, sun, day, left, up, out, thin * 0.9, fade));
        }
    }

    private static void drawMesh(BufferBuilder b, Identifier tex, boolean add) {
        if (!SKY_MESH.upload(b.build())) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        AbstractTexture texture = minecraft.getTextureManager().getTexture(tex);
        RenderTarget target = minecraft.gameRenderer.mainRenderTarget();
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(),
            new Vector4f(1.0F, 1.0F, 1.0F, 1.0F));
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "SA-03A Roche sky",
                target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setPipeline(RenderSystem.getCompiledPipeline(add ? HalleyPipelines.MOON_EMISSIVE : HalleyPipelines.MOON_BLEND));
            pass.setUniform("Sampler0", texture.getTextureView(), texture.getSampler());
            SKY_MESH.draw(pass);
        }
    }

    private static void submit(LevelRenderContext context, Identifier tex, boolean add, java.util.function.Consumer<VertexConsumer> fill) {
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), add ? RenderTypes.eyes(tex) : RenderTypes.beaconBeam(tex, true), (pose, out) -> {
            fill.accept(new VertexConsumer() {
                private float x, y, z, u, v;
                private int r = 255, g = 255, b = 255, a = 255;
                private final float[] qx = new float[4], qy = new float[4], qz = new float[4], qu = new float[4], qv = new float[4];
                private final int[] qr = new int[4], qg = new int[4], qb = new int[4], qa = new int[4];
                private int n;
                private void flush() {
                    for (int k = 0; k < 8; k++) {
                        int i = k < 4 ? k : 7 - k;
                        VertexConsumer vc = out.addVertex(pose, qx[i], qy[i], qz[i]).setColor(qr[i], qg[i], qb[i], qa[i]).setUv(qu[i], qv[i]);
                        vc.setOverlay(OverlayTexture.NO_OVERLAY);
                        vc.setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
                    }
                    n = 0;
                }
                @Override public VertexConsumer addVertex(float x, float y, float z) { this.x = x; this.y = y; this.z = z; return this; }
                @Override public VertexConsumer setColor(int r, int g, int b, int a) {
                    qx[n] = x; qy[n] = y; qz[n] = z; qu[n] = u; qv[n] = v; qr[n] = r; qg[n] = g; qb[n] = b; qa[n] = a;
                    if (++n == 4) flush();
                    return this;
                }
                @Override public VertexConsumer setColor(int argb) { return setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24); }
                @Override public VertexConsumer setUv(float u, float v) { this.u = u; this.v = v; return this; }
                @Override public VertexConsumer setUv1(int u, int v) { return this; }
                @Override public VertexConsumer setUv2(int u, int v) { return this; }
                @Override public VertexConsumer setUv3(float u, float v) { return this; }
                @Override public VertexConsumer setNormal(float nx, float ny, float nz) { return this; }
                @Override public VertexConsumer setLineWidth(float w) { return this; }
            });
        });
    }

    private static final VertexConsumer NOOP = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setColor(int argb) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setUv3(float u, float v) { return this; }
        @Override public VertexConsumer setNormal(float nx, float ny, float nz) { return this; }
        @Override public VertexConsumer setLineWidth(float w) { return this; }
    };

    private static double smooth(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    // ---- The ice world. ----------------------------------------------------------------------------------------------

    /**
     * The ice world as a sphere {@link #SKY} blocks off, as wide as it looks: pulled long toward Earth, its patches
     * going one by one from its near side as it unravels; its cracks glowing blue-white from inside, added on top.
     */
    private static void body(RochePlan plan, double t, Vec3 sun, double day, VertexConsumer out, VertexConsumer glow) {
        double intact = plan.intact(t);
        if (t < RochePlan.VISIBLE || intact <= 0.001) {
            return;
        }
        Vec3 dir = plan.bodyDirection(t);
        // it shrinks as it comes apart (what is left is a smaller and smaller clump)
        double rho = SKY * Math.sin(Math.min(plan.angularRadius(t), cap)) * (0.5 + 0.5 * intact);
        Vec3 centre = dir.scale(SKY);
        Vec3 axis = plan.earthward(t);
        double stretch = plan.stretch(t);
        float fade = (float) smooth((t - RochePlan.VISIBLE) / 30.0);
        float crack = (float) plan.crackGlow(t);
        // lit by the Sun, a little more from the land's side than the Sun alone would (it never shows as a thin sliver)
        Vec3 light = sun.add(dir.scale(-0.35)).normalize();
        // its own frame: a pole across its axis, so it turns slowly
        Vec3 pole = axis.cross(new Vec3(0.0, 1.0, 0.0));
        pole = pole.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : pole.normalize();
        Vec3 east = pole.cross(axis).normalize();
        double spin = t * 0.0009;
        for (int i = 0; i < LAT; i++) {
            double lat0 = Math.PI * ((double) i / LAT - 0.5);
            double lat1 = Math.PI * ((double) (i + 1) / LAT - 0.5);
            for (int j = 0; j < LON; j++) {
                double lon0 = Math.PI * 2.0 * j / LON;
                double lon1 = Math.PI * 2.0 * (j + 1) / LON;
                Vec3 mid = unit(pole, axis, east, (lat0 + lat1) * 0.5, (lon0 + lon1) * 0.5);
                Vec3 midAt = place(centre, mid, axis, rho, stretch);
                // only the half facing the land (it is drawn over the sky, writing no depth)
                if (mid.dot(midAt) > rho * 0.02) {
                    continue;
                }
                // it comes apart patch by patch, a little sooner on the side facing Earth (whole patches go: never a hollow shell)
                float key = (float) ((1.0 - mid.dot(axis)) * 0.5 * 0.25 + plan.noise(i / 2, j / 2, 91) * 0.75);
                if (key < 1.0 - intact) {
                    continue;
                }
                double[][] corners = {{lat1, lon0}, {lat1, lon1}, {lat0, lon1}, {lat0, lon0}};
                for (double[] c : corners) {
                    Vec3 n = unit(pole, axis, east, c[0], c[1]);
                    Vec3 at = place(centre, n, axis, rho, stretch);
                    double lit = Math.max(0.0, n.dot(light));
                    // by day its dark side stays a faint grey-blue disc (2026-12-03: see-through, only the lit crescent
                    // showed until the cracks lit up, and he read that as the world being cut off)
                    double bright = 0.07 + 0.2 * day + (0.93 - 0.2 * day) * lit;
                    float alpha = fade * (float) Mth.lerp(day, 1.0, Mth.clamp(0.6 + lit * 2.6, 0.0, 1.0));
                    float u = (float) (c[1] / (Math.PI * 2.0) + spin);
                    float v = (float) (c[0] / Math.PI + 0.5);
                    out.addVertex((float) at.x, (float) at.y, (float) at.z).setUv(u, v)
                        .setColor(channel(0.93 * bright), channel(0.97 * bright), channel(1.0 * bright), Math.round(alpha * 255.0F));
                    if (crack > 0.01F) {
                        float g = crack * fade * (float) (0.55 + 0.45 * lit);
                        glow.addVertex((float) at.x, (float) at.y, (float) at.z).setUv(u, v)
                            .setColor(channel(0.45 * g), channel(0.85 * g), channel(1.0 * g), 255);
                    }
                }
            }
        }
    }

    /** A point on the unit sphere in the ice world's own frame (its pole across its axis toward Earth). */
    private static Vec3 unit(Vec3 pole, Vec3 axis, Vec3 east, double lat, double lon) {
        double c = Math.cos(lat);
        return pole.scale(Math.sin(lat)).add(axis.scale(c * Math.cos(lon))).add(east.scale(c * Math.sin(lon)));
    }

    /** Where a point of its surface is, the sphere pulled {@code stretch} times as long along its axis toward Earth. */
    private static Vec3 place(Vec3 centre, Vec3 n, Vec3 axis, double rho, double stretch) {
        return centre.add(n.add(axis.scale(n.dot(axis) * (stretch - 1.0))).scale(rho));
    }

    private static int channel(double v) {
        return Mth.clamp((int) Math.round(v * 255.0), 0, 255);
    }

    // ---- Its pieces: the stream and the ring. ---------------------------------------------------------------------

    /**
     * Each piece lets go of the ice world's near side at its own tick (the plates first, those going furthest round last),
     * and is carried along the sky to its place on the ring's band; fine dust fills the band in behind them. By day they
     * are pale, by night bright; they fade at the end of the strike (stage 2 keeps the ring for days).
     */
    private static void pieces(RochePlan plan, double t, Vec3 sun, double day, Vector3f left, Vector3f up, VertexConsumer out,
                               double thin, float keep) {
        if (t < RochePlan.PIECES_FROM) {
            return;
        }
        float gain = (float) Mth.lerp(day, 1.0, 0.5) * keep;
        if (gain <= 0.003F) {
            return;
        }
        // the explosion's flash where it was, swelling and fading over two seconds
        // 2026-12-10 (Fable, Adam 12-04 "a bigger explosion ... both 3rd person and cutscene", his click on 12-10: "2x"):
        // RochePlan.BURST_SCALE times as wide, fading longer (burstFlash), a hot core and sparks on top. At BURST_SCALE 1
        // every line here gives the old picture. Megalophobia mode keeps the old size: it is there to keep the sky small
        // (and the old 44-tick fade: its flash is the old explosion(t) untouched).
        // 2026-12-10 (Fable, Adam's click "2x today's on screen"): burstSkyGain, not burstGain: twice the flash he
        // sees today, although Roche's own disc shrank to 0.50 the same day (the sum is in RochePlan.burstSkyGain)
        double big = cap < Math.PI ? 1.0 : RochePlan.burstSkyGain();
        double boom = big > 1.0 ? plan.burstFlash(t) : plan.explosion(t);
        if (boom > 0.003) {
            double r = SKY * Math.sin(Math.min(plan.angularRadius(t), cap)) * (1.4 + 2.2 * smooth((t - RochePlan.UNRAVEL) / 40.0)) * big;
            int c = channel(boom * keep);
            quad(out, plan.bodyDirection(t).scale(SKY), left, up, r, c, c, channel(Math.min(1.0, boom * keep * 1.1)));
            // (after a helper's audit, 2026-12-10): the hot core and the sparks belong to the BIGGER explosion only, so
            // they ask BURST_SCALE, not "big": big is also above 1 just because Roche shrank (burstSkyGain puts the old
            // size back), and with BURST_SCALE 1 the old look must come back whatever the radius is
            if (big > 1.0 && RochePlan.BURST_SCALE > 1.0F) {
                // brighter in the middle: a second, smaller flash added over the first
                int hot = channel(boom * keep * Math.min(1.0, RochePlan.burstGain(1.0) - 1.0));
                quad(out, plan.bodyDirection(t).scale(SKY), left, up, r * 0.45, hot, hot, hot);
                sparks(plan, t, left, up, out, r, boom * keep);
            }
        }
        double span = Math.toRadians(106.0);
        double width = Math.toRadians(RochePlan.RING_WIDTH) * 0.5;
        for (int i = 0; i < PIECES + DUST; i++) {
            boolean dust = i >= PIECES;
            float u0 = plan.noise(i, 41, 7);
            float u1 = plan.noise(i, 43, 9);
            float u2 = plan.noise(i, 47, 11);
            double along = (u0 * 2.0 - 1.0) * span;
            // thinning: the band empties from its inner edge
            if (u1 < thin) {
                continue;
            }
            double across = (u1 * 2.0 - 1.0) * width * (dust ? 1.0 : 0.8);
            double far = Math.abs(along) / span;
            double release = RochePlan.PIECES_FROM + (RochePlan.PIECES_TO - RochePlan.PIECES_FROM) * (0.8 * Math.pow(far, 0.8) + 0.2 * u2);
            if (dust) {
                release = Math.max(release, RochePlan.RING_FROM - 120.0 + 200.0 * far);
            }
            if (t < release) {
                continue;
            }
            double travel = 70.0 + 150.0 * far;
            double k = smooth((t - release) / travel);
            // from a spot on the world's face when it let go to its place on the band
            Vec3 from = plan.bodyDirection(release);
            double spread = Math.sin(Math.min(plan.angularRadius(release), cap)) * 0.8;
            Vec3 jitter = new Vec3(u1 - 0.5, u2 - 0.5, u0 - 0.5).scale(spread * 2.0);
            Vec3 off = jitter.subtract(from.scale(jitter.dot(from)));
            from = from.add(off).normalize();
            Vec3 to = plan.ringDirection(along, across);
            // the explosion: pieces let go near it are first thrown out, then pulled round into the ring
            // (2026-12-10, Fable: those are thrown further with the bigger explosion; not in megalophobia mode)
            double burst = (release >= RochePlan.UNRAVEL - 30 ? 0.5 * (big > 1.0 ? RochePlan.burstGain(0.6) : 1.0) : 0.15)
                * Math.sin(Math.PI * Math.min(1.0, k * 1.6));
            Vec3 outward = off.lengthSqr() < 1.0E-9 ? Vec3.ZERO : off.normalize();
            Vec3 dir = from.scale(1.0 - k).add(to.scale(k)).add(outward.scale(burst)).normalize();
            Vec3 at = dir.scale(SKY);
            // plates are big, the rest small; dust finer still and fainter
            double size = SKY * Math.toRadians(dust ? 0.12 + 0.1 * u2 : (release < RochePlan.PIECES_FROM + 40 ? 0.9 : 0.28 + 0.4 * u2));
            float lit = (float) (0.45 + 0.55 * Math.max(0.0, dir.dot(sun) * -0.5 + 0.5));
            float strength = gain * lit * (dust ? 0.35F : 0.9F) * (float) smooth((t - release) / 8.0);
            int c = channel(strength);
            int g = channel(strength * 0.97);
            int b = channel(Math.min(1.0, strength * 1.05));
            quad(out, at, left, up, size, c, g, b);
        }
    }

    /**
     * 2026-12-10 (Fable, Adam 12-04 "a bigger explosion", his click on 12-10: "2x"): the bigger explosion's sparks: bright
     * bits thrown out across the sky from where it broke, quick at first and slowing, gone with the flash. Only light:
     * they never join the ring (its pieces are the same as before). Only called when RochePlan.BURST_SCALE is above 1.
     * {@code reach}: the flash's half width in blocks; {@code light}: the flash's brightness, 0 to 1.
     */
    private static void sparks(RochePlan plan, double t, Vector3f left, Vector3f up, VertexConsumer out, double reach, double light) {
        double s = t - RochePlan.UNRAVEL;
        int n = Math.round(90.0F * (RochePlan.BURST_SCALE - 1.0F));
        if (n <= 0 || s <= 0.0) {
            return;
        }
        Vec3 centre = plan.bodyDirection(t);
        double gone = 1.0 - Math.exp(-s / 14.0);
        for (int i = 0; i < n; i++) {
            float u0 = plan.noise(i, 83, 13);
            float u1 = plan.noise(i, 89, 17);
            float u2 = plan.noise(i, 97, 19);
            // a way across the line of sight (the sky is a shell: there is no nearer or further)
            Vec3 way = new Vec3(u0 - 0.5, u1 - 0.5, u2 - 0.5);
            Vec3 off = way.subtract(centre.scale(way.dot(centre)));
            if (off.lengthSqr() < 1.0E-9) {
                continue;
            }
            Vec3 at = centre.scale(SKY).add(off.normalize().scale(reach * (0.2 + 0.4 * u2) * gone)).normalize().scale(SKY);
            int c = channel(light * (0.5 + 0.5 * u0));
            quad(out, at, left, up, SKY * Math.toRadians(0.3 + 0.4 * u1), c, c, channel(Math.min(1.0, light * 1.1)));
        }
    }

    /** A square facing the camera, {@code half} blocks to each side. */
    private static void quad(VertexConsumer out, Vec3 at, Vector3f left, Vector3f up, double half, int r, int g, int b) {
        float lx = (float) (left.x() * half);
        float ly = (float) (left.y() * half);
        float lz = (float) (left.z() * half);
        float ux = (float) (up.x() * half);
        float uy = (float) (up.y() * half);
        float uz = (float) (up.z() * half);
        float x = (float) at.x;
        float y = (float) at.y;
        float z = (float) at.z;
        out.addVertex(x - lx - ux, y - ly - uy, z - lz - uz).setUv(0.0F, 1.0F).setColor(r, g, b, 255);
        out.addVertex(x + lx - ux, y + ly - uy, z + lz - uz).setUv(1.0F, 1.0F).setColor(r, g, b, 255);
        out.addVertex(x + lx + ux, y + ly + uy, z + lz + uz).setUv(1.0F, 0.0F).setColor(r, g, b, 255);
        out.addVertex(x - lx + ux, y - ly + uy, z - lz + uz).setUv(0.0F, 0.0F).setColor(r, g, b, 255);
    }
}
