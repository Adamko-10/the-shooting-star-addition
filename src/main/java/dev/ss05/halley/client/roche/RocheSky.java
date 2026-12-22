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
import dev.ss05.halley.client.proxima.ProximaRender;
import dev.ss05.halley.client.render.DynamicMesh;
import dev.ss05.halley.client.render.HalleyPipelines;
import dev.ss05.halley.client.render.ShaderPacks;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * SA-03A Roche in the land's sky, for everyone in its world (docs/2.0.0-PLAN.md): the ice world as a cold bright star that
 * grows into a world three times as wide as the Moon, lit by the real Sun (by day a whole pale world seen through the air, by
 * night a bright half), its cracks lighting from inside, pulled long toward Earth, then coming apart in a flash into a stream
 * of bright pieces that arcs across the sky and closes into a ring from horizon to horizon ({@link RocheRingBand}, with the
 * pieces on it). Where it is and how big comes from {@link RochePlan} (the previz's orbit hung in the land's sky).
 *
 * <p>Fabric 26.3: the game draws its sky in a pass of its own that nothing of ours can be put into, so this is drawn at the end of the
 * world's main pass ({@link #render}), just inside the far plane: the land hides it, and the game's stars lie under it. With a shader
 * pack on it is handed to the game as plain geometry instead ({@link #submitForShaderPack}).
 */
public final class RocheSky {
    static final Identifier ICE = HalleyAddon.id("textures/roche/ice.png");
    static final Identifier CRACKS = HalleyAddon.id("textures/roche/cracks.png");
    private static final Identifier PIECE = HalleyAddon.id("textures/roche/piece.png");
    /** One soft light, 256 pixels wide: the flash, the star it is at first (art/make_roche_ring.js). */
    private static final Identifier FLASH = HalleyAddon.id("textures/roche/flash.png");
    private static final ByteBufferBuilder BYTES = new ByteBufferBuilder(1 << 18);
    private static final DynamicMesh SKY_MESH = new DynamicMesh("SA-03A Roche sky");
    /** How far off (in blocks) the sky things are drawn: just inside the far plane, so that the land hides them. */
    private static double SKY = 100.0;
    /** Its surface while it is whole: so many quads from pole to pole and round it. */
    private static final int LAT = 28;
    private static final int LON = 56;
    /**
     * Its plates lift off along its glowing cracks from here, from Earth's side round, as in the film ({@link RochePlates}), light coming
     * out from under them; the last ticks before the break they sink back a little (a breath), then the break throws them.
     */
    private static final int LIFT = 480;
    private static final int BREATH = 560;
    /** How far it still moves along its orbit in the land's sky before it breaks up, in radians (it hung quite still). */
    private static final double DRIFT = Math.toRadians(8.0);
    /** How far the way it is pulled is turned off the line of sight, toward the ring's: see {@link #axis}. */
    private static final double TILT = Math.toRadians(60.0);
    /** The pieces that make the stream and the ring, and the finer dust between them. */
    private static final int PIECES = 420;
    private static final int DUST = 900;
    private static boolean failed;
    /** Megalophobia mode: the widest it is drawn in the land's sky, as an angular radius (radians). */
    private static double cap = Math.PI;

    private RocheSky() {
    }

    /** Leaving a world: one frame that failed there must not keep every later world without the ice world and its rings. */
    static void tryAgain() {
        failed = false;
    }

    /** When the world is left: the GPU buffers go (they come back with the next strike). */
    public static void release() {
        SKY_MESH.close();
        RocheStones.release();
        HalleyPipelines.tryAgain();
    }

    /** Fabric's {@code LevelRenderEvents.END_MAIN}: the main pass is over and no render pass is open. */
    public static void render(LevelRenderContext context) {
        if (!ShaderPacks.active()) {
            draw(context, (texture, added, fill) -> {
                BufferBuilder b = new BufferBuilder(BYTES, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                fill.accept(new Quads((x, y, z, u, v, r, g, l, alpha) -> b.addVertex(x, y, z).setUv(u, v).setColor(r, g, l, alpha), false));
                drawMesh(b, texture, added);
            });
        }
    }

    /**
     * Fabric's {@code LevelRenderEvents.COLLECT_SUBMITS}, while a shader pack is on: the same, handed to Minecraft as geometry of its own
     * kinds, which the pack then draws with its programs (what covers as a beacon's beam, light as glowing eyes).
     */
    public static void submitForShaderPack(LevelRenderContext context) {
        if (ShaderPacks.active()) {
            // (each in an order of its own: within one, the game keeps its kinds of geometry in no order at all)
            int[] order = {0};
            draw(context, (texture, added, fill) -> context.submitNodeCollector().order(order[0]++).submitCustomGeometry(context.poseStack(),
                added ? RenderTypes.eyes(texture) : RenderTypes.beaconBeam(texture, true), (pose, out) -> fill.accept(new Quads((x, y, z, u, v, r, g, l, alpha) -> {
                    VertexConsumer corner = out.addVertex(pose, x, y, z).setColor(r, g, l, alpha).setUv(u, v);
                    if (added) {
                        corner.setOverlay(OverlayTexture.NO_OVERLAY);
                    }
                    corner.setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
                }, true))));
        }
    }

    /** Where a layer of the sky goes: its picture, whether it is light added or covers what is behind it, and what fills it. */
    private interface Layers {
        void layer(Identifier texture, boolean added, Consumer<VertexConsumer> fill);
    }

    /**
     * A frame's ice worlds and rings, layer by layer from the back. (What fills a layer may be asked for only later in the frame, with a
     * shader pack, so it is given its numbers here: {@link #cap} is set again as it runs.)
     */
    private static void draw(LevelRenderContext context, Layers out) {
        if (failed || RocheFx.active().isEmpty() && !RocheRings.any() || !FilmView.shows(FilmView.ROCHE)) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
        SKY = Math.max(100.0, context.levelState().cameraRenderState.depthFar * 0.85);
        try {
            Vec3 sun = sun(camera, partial);
            // how much of a day sky is behind it: by day its dark side is sky
            double day = Mth.clamp((sun.y + 0.15) / 0.35, 0.0, 1.0);
            Vector3f left = new Vector3f(camera.leftVector());
            Vector3f up = new Vector3f(camera.upVector());
            double rain = level.getRainLevel(partial);
            // its own small maps are filtered smoothly here too (loaded so as the world was joined: RocheCosmos.preload)
            if (!RocheFx.active().isEmpty()) {
                ProximaRender.mipmap(ICE);
                ProximaRender.mipmap(CRACKS);
            }
            for (RocheFx fx : RocheFx.active()) {
                if (fx.finished(partial) || !fx.arrival.here()) {
                    continue;
                }
                RochePlan plan = fx.plan;
                double t = fx.time(partial);
                // megalophobia mode, eased in as the film ends (the films show everything at its size)
                double small = HalleyClientConfig.megalophobia() ? 1.0 - Mth.clamp(fx.filmWeight(), 0.0F, 1.0F) : 0.0;
                double widest = small > 0.5 ? Math.toRadians(5.0) : Math.PI;
                // (its own flash turns the night behind it to day for a moment: then it is lit as by day)
                double lit = Math.max(day, RocheBurst.daylight(level, partial));
                Vector3fc sky = camera.attributeProbe().getValue(EnvironmentAttributes.SKY_COLOR, partial);
                Vec3 air = lit > 0.0 && t < RochePlan.GONE
                    ? new Vec3(sky.x(), sky.y(), sky.z()) : Vec3.ZERO;
                if (t >= LIFT && t < RochePlan.UNRAVEL + 8) {
                    layer(out, widest, FLASH, false, b -> core(plan, t, lit, b));
                }
                layer(out, widest, ICE, false, b -> body(plan, t, sun, lit, air, b, null));
                layer(out, widest, CRACKS, true, b -> body(plan, t, sun, lit, air, null, b));
                // once its ring is handed over it is drawn from RocheRings (below), as those are: rain hides it bit by bit until then
                if (!fx.ringKept && !RocheRings.cleared(plan)) {
                    double settled = smooth((t - 1100.0) / 280.0);
                    ring(out, widest, plan, t, new RocheRingBand.Look(sun, day, 0.0, (float) (1.0 - rain * settled), small,
                        RocheRings.drift(plan, level, partial), settled, level.getGameTime() + partial), left, up,
                        fx.arrival.seen(RochePlan.UNRAVEL));
                }
                boolean flash = fx.arrival.seen(RochePlan.UNRAVEL);
                layer(out, widest, FLASH, true, b -> {
                    star(plan, t, day, b);
                    jets(plan, t, day, b);
                    if (flash) {
                        flash(plan, t, b);
                    }
                });
            }
            // the rings left after their strikes: thinning from the inner edge, fading at the end
            double now = level.getGameTime() + partial;
            double widest = HalleyClientConfig.megalophobia() ? Math.toRadians(5.0) : Math.PI;
            for (RocheRings.Ring ring : RocheRings.active(level)) {
                if (RocheRings.drawnByStrike(ring, partial)) {
                    continue;
                }
                double thin = ring.thin((long) now);
                float keep = (float) ((1.0 - smooth((thin - 0.85) / 0.15)) * ring.shown(now) * (1.0 - rain));
                ring(out, widest, ring.plan(), RochePlan.RING_KEPT, new RocheRingBand.Look(sun, day, thin * 0.9, keep,
                    HalleyClientConfig.megalophobia() ? 1.0 : 0.0, RocheRings.drift(ring.plan(), level, partial), 1.0, now), left, up, false);
            }
        } catch (RuntimeException | LinkageError broken) {
            fail(broken);
        }
    }

    private static void layer(Layers out, double widest, Identifier texture, boolean added, Consumer<VertexConsumer> fill) {
        out.layer(texture, added, b -> {
            cap = widest;
            try {
                fill.accept(b);
            } catch (RuntimeException | LinkageError broken) {
                fail(broken);
            }
        });
    }

    private static void fail(Throwable broken) {
        if (!failed) {
            failed = true;
            HalleyAddon.LOG.error("SA-03A Roche's ice world stopped drawing in the sky", broken);
        }
    }

    /** The Sun's way from the land (the game turns its sky round the x axis with the time of day). */
    static Vec3 sun(Camera camera, float partial) {
        double a = camera.attributeProbe().getValue(EnvironmentAttributes.SUN_ANGLE, partial) * Mth.DEG_TO_RAD;
        return new Vec3(-Math.sin(a), Math.cos(a), 0.0);
    }

    private static void drawMesh(BufferBuilder b, Identifier image, boolean added) {
        if (!SKY_MESH.upload(b.build())) {
            return;
        }
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(image);
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(),
            new Vector4f(1.0F, 1.0F, 1.0F, 1.0F));
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "SA-03A Roche sky",
                target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setPipeline(RenderSystem.getCompiledPipeline(added ? HalleyPipelines.SKY_LIGHT : HalleyPipelines.MOON_BLEND));
            pass.setUniform("Sampler0", texture.getTextureView(), texture.getSampler());
            SKY_MESH.draw(pass);
        }
    }

    /**
     * Takes the corners four at a time (position, uv, colour, in that order) and passes each quad on. One that reaches out past the far
     * plane (the flash is wide, and flat) is pulled in whole along the line of sight: the same on the screen, and still behind all land.
     * {@code bothSides}: passed on with both windings, for kinds of geometry that leave out what is seen from behind.
     */
    private static final class Quads implements VertexConsumer {
        interface Corner {
            void at(float x, float y, float z, float u, float v, int r, int g, int b, int a);
        }

        private final Corner out;
        private final boolean bothSides;
        private final double most = SKY * 1.1;
        private final float[] at = new float[4 * 5];
        private final int[] rgba = new int[4 * 4];
        private float x;
        private float y;
        private float z;
        private float u;
        private float v;
        private int n;

        Quads(Corner out, boolean bothSides) {
            this.out = out;
            this.bothSides = bothSides;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            int i = this.n * 5;
            this.at[i] = this.x;
            this.at[i + 1] = this.y;
            this.at[i + 2] = this.z;
            this.at[i + 3] = this.u;
            this.at[i + 4] = this.v;
            int c = this.n * 4;
            this.rgba[c] = r;
            this.rgba[c + 1] = g;
            this.rgba[c + 2] = b;
            this.rgba[c + 3] = a;
            if (++this.n == 4) {
                this.n = 0;
                this.quad();
            }
            return this;
        }

        private void quad() {
            double far = 0.0;
            for (int i = 0; i < 20; i += 5) {
                far = Math.max(far, Math.sqrt(this.at[i] * this.at[i] + this.at[i + 1] * this.at[i + 1] + this.at[i + 2] * this.at[i + 2]));
            }
            float k = far > this.most ? (float) (this.most / far) : 1.0F;
            for (int j = 0; j < (this.bothSides ? 8 : 4); j++) {
                int i = (j < 4 ? j : 7 - j) * 5;
                int c = (j < 4 ? j : 7 - j) * 4;
                this.out.at(this.at[i] * k, this.at[i + 1] * k, this.at[i + 2] * k, this.at[i + 3], this.at[i + 4], this.rgba[c], this.rgba[c + 1],
                    this.rgba[c + 2], this.rgba[c + 3]);
            }
        }

        @Override
        public VertexConsumer setColor(int argb) {
            return this.setColor(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24);
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }

    private static double smooth(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    /** The ring at plan tick {@code t}: its band, then its pieces on it. {@code flash}: with the sparks of the break-up. */
    private static void ring(Layers out, double widest, RochePlan plan, double t, RocheRingBand.Look look, Vector3f left, Vector3f up, boolean flash) {
        if (HalleyClientConfig.rocheRingBand()) {
            layer(out, widest, RocheRingBand.TEXTURE, false, b -> RocheRingBand.draw(plan, t, look, SKY, b));
        }
        layer(out, widest, PIECE, true, b -> pieces(plan, t, look, left, up, b, flash));
    }

    // ---- The ice world. ----------------------------------------------------------------------------------------------

    /**
     * The way to it from the land. From when it is big enough to see move until it breaks up it goes on slowly along its orbit;
     * the drift ends at the break, where {@link RochePlan#bodyDirection} has it: the ring's place and every landing go by that.
     */
    private static Vec3 direction(RochePlan plan, double t) {
        Vec3 there = plan.bodyDirection(t);
        double k = Mth.clamp((t - 360.0) / (RochePlan.UNRAVEL - 360.0), 0.0, 1.0);
        double behind = DRIFT * smooth((t - 120.0) / 200.0) * (1.0 - Math.pow(k, 1.5));
        return behind <= 0.0 ? there : there.scale(Math.cos(behind)).subtract(plan.ringSide().scale(Math.sin(behind)));
    }

    /**
     * The way it is pulled long, as drawn here. Truly that is toward Earth's centre, only eight degrees off the line of sight, so
     * from the land its stretch made its outline half a percent longer: nobody could see it. Drawn turned toward the ring's way it
     * is a clear egg (1.19 long at {@link RochePlan#MAX_STRETCH}). The film, from the side, shows it as it is.
     */
    private static Vec3 axis(RochePlan plan, Vec3 dir) {
        Vec3 side = plan.ringSide();
        side = side.subtract(dir.scale(side.dot(dir))).normalize();
        return dir.scale(-Math.cos(TILT)).add(side.scale(Math.sin(TILT)));
    }

    /**
     * The ice world as a sphere {@link #SKY} blocks off, as wide as it looks: pulled long, its cracks glowing blue-white from
     * inside, added on top; then its plates lift off along them ({@link #core} shining between), and the break throws them out,
     * behind the flash. By day it is seen through the air: never darker than the sky ({@code air}, the sky's own colour), its
     * shadows a soft blue.
     */
    private static void body(RochePlan plan, double t, Vec3 sun, double day, Vec3 air, @Nullable VertexConsumer out,
                             @Nullable VertexConsumer glow) {
        double broken = t - RochePlan.UNRAVEL;
        if (t < RochePlan.VISIBLE || broken > 26.0) {
            return;
        }
        Vec3 dir = direction(plan, t);
        double rho = SKY * Math.sin(capped(plan.angularRadius(t)));
        Vec3 centre = dir.scale(SKY);
        Vec3 axis = axis(plan, dir);
        double pull = plan.stretch(t) - 1.0;
        double fade = smooth((t - RochePlan.VISIBLE) / 30.0) * (1.0 - smooth((broken - 6.0) / 20.0));
        // its cracks throb harder as it is pulled toward the break, as in the film (RocheCosmos.iceWorld)
        double crack = plan.crackGlow(t) * fade * (1.0 + 0.45 * smooth((t - RochePlan.STRETCH_FROM)
            / (double) (RochePlan.UNRAVEL - RochePlan.STRETCH_FROM)) * (0.5 + 0.5 * Math.sin(t * 0.75)));
        // by night lit by the Sun, a little more from the land's side than the Sun alone would (it never shows as a thin sliver); by
        // day mostly from the land's side, as JuMBO is (JumboSky.body): a world over the land by day must show whole
        Vec3 light = sun.add(dir.scale(-0.35)).normalize().lerp(sun.scale(0.55).subtract(dir).normalize(), day).normalize();
        // what its dark side is by day: the sky's own colour, a touch lighter, put back up by as much as its picture darkens it
        double[] shade = {dayShade(air.x), dayShade(air.y), dayShade(air.z)};
        // its own frame: a pole on its edge as seen from the land, across its axis; it turns slowly round that
        Vec3 pole = axis.cross(dir).normalize();
        Vec3 east = pole.cross(axis).normalize();
        double spin = t * 0.0009 * Math.PI * 2.0;
        Vec3 fore = axis.scale(Math.cos(spin)).subtract(east.scale(Math.sin(spin)));
        Vec3 aside = axis.scale(Math.sin(spin)).add(east.scale(Math.cos(spin)));
        double alpha = fade * Mth.lerp(day, 1.0, 0.9);
        Skin skin = new Skin(centre, dir, axis, pull, rho, pole, fore, aside, light, shade, day, crack, alpha, out, glow);
        if (t < LIFT) {
            for (int i = 0; i < LAT; i++) {
                for (int j = 0; j < LON; j++) {
                    if (skin.faces(point((i + 0.5) / LAT, (j + 0.5) / LON), 0.02)) {
                        skin.corner(point((i + 1.0) / LAT, (double) j / LON), Vec3.ZERO, (double) j / LON, (i + 1.0) / LAT);
                        skin.corner(point((i + 1.0) / LAT, (j + 1.0) / LON), Vec3.ZERO, (j + 1.0) / LON, (i + 1.0) / LAT);
                        skin.corner(point((double) i / LAT, (j + 1.0) / LON), Vec3.ZERO, (j + 1.0) / LON, (double) i / LAT);
                        skin.corner(point((double) i / LAT, (double) j / LON), Vec3.ZERO, (double) j / LON, (double) i / LAT);
                    }
                }
            }
            return;
        }
        double lifted = 1.0 - 0.4 * smooth((t - BREATH) / 9.0);
        double gone = broken <= 0.0 ? 0.0 : 1.0 - Math.exp(-broken / 12.0);
        List<Plate> plates = PLATES.join();
        for (int i = 0; i < plates.size(); i++) {
            Plate plate = plates.get(i);
            if (!skin.faces(plate.middle, 0.06)) {
                continue;
            }
            // its own way out, all of it together: lifted, first and furthest on the side it is pulled at (Adam, 2026-12-22: "Unzips";
            // the film's numbers), hardly at all on the other, then thrown
            double own = plan.noise(i, 101, 5);
            double far = plan.noise(i, 103, 11);
            Vec3 out1 = skin.turned(plate.middle);
            double e = out1.dot(axis);
            double most = Mth.lerp(smooth((e + 0.75) / 1.6), 0.04, 0.27) * (0.75 + 0.5 * far);
            Vec3 way = out1.scale(rho * (most * lifted * smooth((t - LIFT - 24.0 * (1.0 - e) - 9.0 * own) / 30.0) + (0.9 + 2.0 * far) * gone));
            // two of its triangles to a quad, round its middle
            for (int k = 0; k < RIM; k += 2) {
                skin.corner(plate.middle, way, plate.u, plate.v);
                for (int c = 0; c <= 2; c++) {
                    int at = (k + c) % RIM;
                    skin.corner(plate.rim[at], way, plate.rimU[at], plate.rimV[at]);
                }
            }
        }
    }

    /** What every corner of its surface needs this frame: where it is, how it is lit; {@code out} its picture, {@code glow} its cracks (one of the two). */
    private record Skin(Vec3 centre, Vec3 dir, Vec3 axis, double pull, double rho, Vec3 pole, Vec3 fore, Vec3 aside, Vec3 light, double[] shade,
                        double day, double crack, double alpha, @Nullable VertexConsumer out, @Nullable VertexConsumer glow) {
        /** A point of its own frame ({@link #point}) as the sky has it now. */
        Vec3 turned(Vec3 p) {
            return new Vec3(this.pole.x * p.x + this.fore.x * p.y + this.aside.x * p.z, this.pole.y * p.x + this.fore.y * p.y + this.aside.y * p.z,
                this.pole.z * p.x + this.fore.z * p.y + this.aside.z * p.z);
        }

        private Vec3 at(Vec3 n) {
            double along = n.dot(this.axis) * this.pull;
            return new Vec3(this.centre.x + (n.x + this.axis.x * along) * this.rho, this.centre.y + (n.y + this.axis.y * along) * this.rho,
                this.centre.z + (n.z + this.axis.z * along) * this.rho);
        }

        /** Whether this point is on the half facing the land (it is drawn over the sky, writing no depth). */
        boolean faces(Vec3 p, double past) {
            Vec3 n = this.turned(p);
            return n.dot(this.at(n)) <= this.rho * past;
        }

        void corner(Vec3 p, Vec3 way, double u, double v) {
            Vec3 n = this.turned(p);
            Vec3 at = this.at(n);
            float x = (float) (at.x + way.x);
            float y = (float) (at.y + way.y);
            float z = (float) (at.z + way.z);
            double lit = Math.max(0.0, n.dot(this.light));
            double night = 0.07 + 0.93 * lit;
            // a thin cold rim by day, so it reads as a globe and not as a hole in the blue
            double edge = 1.0 - Math.min(1.0, Math.max(0.0, -n.dot(this.dir)));
            double rim = 0.3 * edge * edge * edge;
            double sunlit = Math.sqrt(lit);
            if (this.out != null) {
                this.out.addVertex(x, y, z).setUv((float) u, (float) v)
                    .setColor(channel(Mth.lerp(this.day, 0.93 * night, Mth.lerp(sunlit, this.shade[0], 1.0) + rim * 0.8)),
                        channel(Mth.lerp(this.day, 0.97 * night, Mth.lerp(sunlit, this.shade[1], 1.0) + rim * 0.95)),
                        channel(Mth.lerp(this.day, night, Mth.lerp(sunlit, this.shade[2], 1.0) + rim)), channel(this.alpha));
            }
            if (this.glow != null && (this.crack > 0.01 || this.day > 0.01)) {
                double g = this.crack * (0.55 + 0.45 * lit);
                // by day there is air in front of its dark cracks too
                double air = 0.45 * this.day * this.alpha;
                this.glow.addVertex(x, y, z).setUv((float) u, (float) v)
                    .setColor(channel(0.45 * g + air * this.shade[0]), channel(0.85 * g + air * this.shade[1]), channel(g + air * this.shade[2]), 255);
            }
        }
    }

    /** How long half its outline is from the land along the way it is pulled, in its own radii ({@link #axis}). */
    private static double outline(double stretch) {
        double s = Math.sin(TILT);
        return Math.sqrt(1.0 + (stretch * stretch - 1.0) * s * s);
    }

    /**
     * What shines out from under its lifting plates: a disc as wide as it is, drawn before them, dim at first and blazing by the
     * break. Its picture is the middle of the flash's, all white. By day ({@code day}) it is nearly white from the start: less would be
     * darker than the plates and the sky, and the gaps between them read as dark lines.
     */
    private static void core(RochePlan plan, double t, double day, VertexConsumer out) {
        double k = smooth((t - LIFT) / (double) (RochePlan.UNRAVEL - LIFT));
        Vec3 dir = direction(plan, t);
        double rho = SKY * Math.sin(capped(plan.angularRadius(t))) * 0.97;
        Vec3 axis = axis(plan, dir);
        Vec3 longer = axis.subtract(dir.scale(axis.dot(dir))).normalize();
        Vec3 across = dir.cross(longer).normalize().scale(rho);
        longer = longer.scale(rho * outline(plan.stretch(t)));
        Vec3 centre = dir.scale(SKY);
        int alpha = channel(smooth((t - LIFT) / 10.0) * (1.0 - smooth((t - RochePlan.UNRAVEL) / 8.0)));
        int steps = 48;
        for (int i = 0; i < steps; i++) {
            for (int c = 0; c < 4; c++) {
                double a = Math.PI * 2.0 * (i + (c == 1 || c == 2 ? 1 : 0)) / steps;
                // whiter toward the middle
                double r = c < 2 ? 0.0 : 1.0;
                Vec3 p = centre.add(longer.scale(Math.cos(a) * r)).add(across.scale(Math.sin(a) * r));
                double g = (0.75 + 0.25 * k) * (1.0 - 0.15 * r);
                out.addVertex((float) p.x, (float) p.y, (float) p.z).setUv(0.5F, 0.5F)
                    .setColor(channel(Mth.lerp(day, g * Mth.lerp(k, 0.5, 0.88) * (1.0 - 0.3 * r), 0.85)),
                        channel(Mth.lerp(day, g * Mth.lerp(k, 0.88, 0.98), 0.97)), channel(Mth.lerp(day, g, 1.0)), alpha);
            }
        }
    }

    /**
     * Jets of vapour off its edge while it is pulled, five at the end it is pulled toward and two at the other: narrow at the foot,
     * wider and gone at the tip, bending the way it is pulled (as the film's, RocheCosmos.scene).
     */
    private static void jets(RochePlan plan, double t, double day, VertexConsumer out) {
        double stay = 1.0 - smooth((t - RochePlan.UNRAVEL) / 10.0);
        if (t < RochePlan.GEYSERS || stay <= 0.0) {
            return;
        }
        Vec3 dir = direction(plan, t);
        double rho = SKY * Math.sin(capped(plan.angularRadius(t)));
        Vec3 axis = axis(plan, dir);
        Vec3 way = axis.subtract(dir.scale(axis.dot(dir))).normalize();
        Vec3 across = dir.cross(way).normalize();
        double half = outline(plan.stretch(t));
        int steps = 8;
        for (int j = 0; j < 7; j++) {
            double grow = smooth((t - RochePlan.GEYSERS - j * 14.0) / 25.0) * stay;
            if (grow <= 0.01) {
                continue;
            }
            double a = (plan.noise(j, 71, 3) - 0.5) * 2.0 + (j < 5 ? 0.0 : Math.PI);
            Vec3 off = way.scale(Math.cos(a)).add(across.scale(Math.sin(a)));
            Vec3 aside = dir.cross(off).normalize();
            double foot = 0.97 / Math.sqrt(Math.cos(a) * Math.cos(a) / (half * half) + Math.sin(a) * Math.sin(a));
            double length = (0.45 + 0.4 * plan.noise(j, 73, 5)) * grow;
            double flicker = 0.8 + 0.2 * Math.sin(t * 1.7 + j * 2.0) * Math.sin(t * 0.61 + j);
            double light = 0.8 * grow * flicker * Mth.lerp(day, 1.0, 0.8);
            Vec3 left = Vec3.ZERO;
            Vec3 right = Vec3.ZERO;
            double before = 0.0;
            for (int s = 0; s <= steps; s++) {
                double k = (double) s / steps;
                Vec3 mid = dir.scale(SKY).add(off.scale(rho * (foot + length * k)))
                    .add(way.scale(rho * 0.2 * k * k * grow * (j < 5 ? 1.0 : -1.0)));
                Vec3 wide = aside.scale(rho * (0.045 + 0.13 * k));
                Vec3 l = mid.subtract(wide);
                Vec3 r = mid.add(wide);
                double here = light * Math.pow(1.0 - k, 1.3);
                if (s > 0) {
                    vapour(out, left, 0.0F, before);
                    vapour(out, right, 1.0F, before);
                    vapour(out, r, 1.0F, here);
                    vapour(out, l, 0.0F, here);
                }
                left = l;
                right = r;
                before = here;
            }
        }
    }

    private static void vapour(VertexConsumer out, Vec3 at, float u, double light) {
        out.addVertex((float) at.x, (float) at.y, (float) at.z).setUv(u, 0.5F)
            .setColor(channel(0.84 * light), channel(0.94 * light), channel(light), 255);
    }

    // ---- Its plates. ----

    /**
     * A plate of its ice, in the world's own frame ({@link #point}): its middle, its edge round that, and where each is on the
     * picture. The plates are the cells whose edges are the big cracks drawn on ice.png and cracks.png, so it comes apart along the
     * lines that glow.
     */
    private record Plate(Vec3 middle, double u, double v, Vec3[] rim, double[] rimU, double[] rimV) {
    }

    /** Corners of a plate's edge (an even number: two of its triangles make one quad). */
    private static final int RIM = 20;
    /** Worked out once, on another thread, while the ice world is still far off: it takes some hundredths of a second. */
    private static final CompletableFuture<List<Plate>> PLATES = CompletableFuture.supplyAsync(RocheSky::plates);

    private static List<Plate> plates() {
        int lat = 70;
        int lon = 140;
        Map<Long, Vec3> cells = new LinkedHashMap<>();
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                // (a row near a pole has as many points as the equator's: each counts for the room it has)
                Vec3 p = point((i + 0.5) / lat, (j + 0.5) / lon);
                cells.merge(cell(p), p.scale(Math.cos(Math.PI * ((i + 0.5) / lat - 0.5))), Vec3::add);
            }
        }
        List<Plate> plates = new ArrayList<>();
        cells.forEach((cell, sum) -> {
            Vec3 middle = sum.normalize();
            if (cell(middle) != cell) {
                return;
            }
            Vec3 a = middle.cross(Math.abs(middle.x) < 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
            Vec3 b = middle.cross(a);
            double u = pictureU(middle);
            Vec3[] rim = new Vec3[RIM];
            double[] rimU = new double[RIM];
            double[] rimV = new double[RIM];
            for (int k = 0; k < RIM; k++) {
                double turn = Math.PI * 2.0 * k / RIM;
                Vec3 way = a.scale(Math.cos(turn)).add(b.scale(Math.sin(turn)));
                // out from its middle as far as the cell goes (it has no bays: halving finds its edge)
                double in = 0.0;
                double out = 0.45;
                for (int s = 0; s < 10; s++) {
                    double mid = (in + out) * 0.5;
                    if (cell(middle.scale(Math.cos(mid)).add(way.scale(Math.sin(mid)))) == cell) {
                        in = mid;
                    } else {
                        out = mid;
                    }
                }
                rim[k] = middle.scale(Math.cos(in)).add(way.scale(Math.sin(in)));
                // on the same side of the picture's seam as its middle (the picture repeats)
                double ru = pictureU(rim[k]);
                rimU[k] = ru - Math.round(ru - u);
                rimV[k] = pictureV(rim[k]);
            }
            plates.add(new Plate(middle, u, pictureV(middle), rim, rimU, rimV));
        });
        return List.copyOf(plates);
    }

    /** The point of the unit sphere that its picture has at {@code v} down and {@code u} across: shares of its pole, fore and aside. */
    private static Vec3 point(double v, double u) {
        double la = Math.PI * (v - 0.5);
        double lo = Math.PI * 2.0 * u;
        return new Vec3(Math.sin(la), Math.cos(la) * Math.cos(lo), Math.cos(la) * Math.sin(lo));
    }

    private static double pictureU(Vec3 p) {
        return Math.atan2(p.z, p.y) / (Math.PI * 2.0);
    }

    private static double pictureV(Vec3 p) {
        return Math.asin(Mth.clamp(p.x, -1.0, 1.0)) / Math.PI + 0.5;
    }

    /**
     * The cell a point of its surface is in, by the same sum the pictures' big cracks are drawn with (sphere(), worley() and hash3()
     * in art/make_roche_textures.js, five cells to a radius): a crack runs wherever two of these cells meet. Should the pictures be
     * made anew with other cells, the plates still lift, only no longer along the drawn lines.
     */
    private static long cell(Vec3 p) {
        double x = p.y * 5.0 + 2.0;
        double y = p.x * 5.0;
        double z = p.z * 5.0;
        int xi = Mth.floor(x);
        int yi = Mth.floor(y);
        int zi = Mth.floor(z);
        double best = Double.MAX_VALUE;
        long cell = 0L;
        for (int cx = xi - 1; cx <= xi + 1; cx++) {
            for (int cy = yi - 1; cy <= yi + 1; cy++) {
                for (int cz = zi - 1; cz <= zi + 1; cz++) {
                    double px = cx + hash(cx, cy, cz) - x;
                    double py = cy + hash(cx + 17, cy, cz) - y;
                    double pz = cz + hash(cx, cy + 31, cz) - z;
                    double d = px * px + py * py + pz * pz;
                    if (d < best) {
                        best = d;
                        cell = cx + 64L << 32 | cy + 64L << 16 | cz + 64L;
                    }
                }
            }
        }
        return cell;
    }

    private static double hash(int x, int y, int z) {
        int h = (int) (x * 374761393L + y * 668265263L + z * 2147483647L);
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFFFFFFL) / 4294967296.0;
    }

    /** The day shade of its dark side for one channel of the sky's colour (its picture is about 0.85 bright on average). */
    private static double dayShade(double air) {
        return Math.min(1.0, (air * 1.04 + 0.03) / 0.85);
    }

    /** An angular size under megalophobia mode's cap: eased into it, so nothing stops growing from one moment to the next. */
    private static double capped(double radius) {
        double half = cap * 0.5;
        return cap >= Math.PI || radius <= half ? radius : half + half * (1.0 - Math.exp(-(radius - half) / half));
    }

    private static int channel(double v) {
        return Mth.clamp((int) Math.round(v * 255.0), 0, 255);
    }

    // ---- Its light: the star it is at first, and the flash of the break-up. ------------------------------------------

    /**
     * The first ten seconds it is only a point: a cold star, brighter than any other, with a glow and four short rays, that gives
     * way to the disc as that grows. By day too (it was a dark dot).
     */
    private static void star(RochePlan plan, double t, double day, VertexConsumer out) {
        double r = capped(plan.angularRadius(t));
        double wide = Math.toDegrees(r) * 2.0;
        double k = smooth((t - RochePlan.VISIBLE) / 30.0) * (1.0 - smooth((wide - 1.0) / 3.0));
        if (k <= 0.003) {
            return;
        }
        k *= Mth.lerp(day, 1.0, 0.85) * (0.92 + 0.08 * Math.sin(t * 0.9) * Math.sin(t * 0.23));
        Vec3 dir = direction(plan, t);
        double glow = SKY * (Math.toRadians(1.1) + r * 1.6);
        facing(out, dir, 0.0, glow, glow, 0.72 * k, 0.9 * k, k);
        for (int i = 0; i < 2; i++) {
            facing(out, dir, Math.PI * (0.25 + 0.5 * i), glow * 2.4, glow * 0.09, 0.6 * k, 0.8 * k, k);
        }
    }

    /**
     * The explosion's flash where it was, swelling and fading.
     * 2026-12-10 (Fable, Adam 12-04 "a bigger explosion ... both 3rd person and cutscene", his click on 12-10: "2x today's on
     * screen"): {@link RochePlan#burstSkyGain} times as wide, so twice the flash he saw although Roche's own disc shrank to 0.50
     * the same day; fading longer ({@link RochePlan#burstFlash}), with a hot core. Megalophobia mode keeps the old size and fade.
     */
    private static void flash(RochePlan plan, double t, VertexConsumer out) {
        double boom = boom(plan, t);
        if (boom <= 0.003) {
            return;
        }
        double r = flashRadius(plan, t);
        Vec3 dir = plan.bodyDirection(RochePlan.UNRAVEL);
        // (ice-blue where it is thin, as the ring of light that runs out of it)
        facing(out, dir, 0.0, r, r, boom * 0.8, boom * 0.92, boom * 1.1);
        if (cap >= Math.PI && RochePlan.BURST_SCALE > 1.0F) {
            // brighter in the middle: a second, smaller flash added over the first
            double hot = boom * Math.min(1.0, RochePlan.burstGain(1.0) - 1.0);
            facing(out, dir, 0.0, r * 0.45, r * 0.45, hot, hot, hot);
        }
    }

    private static double boom(RochePlan plan, double t) {
        return cap < Math.PI ? plan.explosion(t) : plan.burstFlash(t);
    }

    /** The flash's half width in blocks on the sky. */
    private static double flashRadius(RochePlan plan, double t) {
        return SKY * Math.sin(capped(plan.angularRadius(t))) * (1.4 + 2.2 * smooth((t - RochePlan.UNRAVEL) / 40.0))
            * (cap < Math.PI ? 0.7 : RochePlan.burstSkyGain());
    }

    /**
     * A light on the sky at {@code dir}, facing the middle of the sky and not the camera: one as wide as the flash would lean over as
     * the player looks round. {@code turn}: how far it is turned; half its length and half its width in blocks; its colour, 0 to 1.
     */
    private static void facing(VertexConsumer out, Vec3 dir, double turn, double length, double width, double r, double g, double b) {
        // (never straight overhead: the ice world comes in at 28 degrees from there at the least)
        Vec3 level = dir.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 rise = level.cross(dir);
        Vec3 l = level.scale(Math.cos(turn)).add(rise.scale(Math.sin(turn))).scale(length);
        Vec3 w = rise.scale(Math.cos(turn)).subtract(level.scale(Math.sin(turn))).scale(width);
        Vec3 at = dir.scale(SKY);
        double[][] corners = {{-1.0, -1.0}, {1.0, -1.0}, {1.0, 1.0}, {-1.0, 1.0}};
        for (double[] c : corners) {
            Vec3 p = at.add(l.scale(c[0])).add(w.scale(c[1]));
            out.addVertex((float) p.x, (float) p.y, (float) p.z).setUv((float) (c[0] * 0.5 + 0.5), (float) (c[1] * 0.5 + 0.5))
                .setColor(channel(r), channel(g), channel(b), 255);
        }
    }

    // ---- Its pieces: the stream and the ring. ---------------------------------------------------------------------

    /**
     * Each piece lets go of the ice world's near side at its own tick (the plates first, those going furthest round last), and is
     * carried along the sky to its place on the ring's band; fine dust fills the band in behind them. All have arrived as the
     * ring closes ({@link RochePlan#RING_CLOSED}; some were still on their way six seconds later). By day they are pale, by night
     * bright. {@code sparks}: whether the explosion's own are drawn (not for whoever came after it broke up, nor for a kept ring).
     */
    private static void pieces(RochePlan plan, double t, RocheRingBand.Look look, Vector3f left, Vector3f up, VertexConsumer out,
                               boolean sparks) {
        double gain = Mth.lerp(look.day(), 1.0, 0.5) * look.keep() * (1.0 - 0.4 * look.small());
        if (t < RochePlan.PIECES_FROM || gain <= 0.003) {
            return;
        }
        if (sparks && cap >= Math.PI && RochePlan.BURST_SCALE > 1.0F) {
            double boom = boom(plan, t);
            if (boom > 0.003) {
                sparks(plan, t, left, up, out, flashRadius(plan, t), boom);
            }
        }
        Pieces p = Pieces.of(plan);
        Vec3 sun = look.sun();
        double widest = cap >= Math.PI ? 1.0 : Math.sin(cap);
        double cos0 = Math.cos(look.drift());
        double sin0 = Math.sin(look.drift());
        double cos1 = Math.cos(look.drift() - 2.0 * RocheRingBand.SPAN);
        double sin1 = Math.sin(look.drift() - 2.0 * RocheRingBand.SPAN);
        double thrown = cap >= Math.PI ? 0.5 * RochePlan.burstGain(0.6) : 0.5;
        for (int i = 0; i < PIECES + DUST; i++) {
            // thinning: the band empties from its inner edge
            if (t < p.release[i] || p.place[i] < look.thin()) {
                continue;
            }
            boolean dust = i >= PIECES;
            double u2 = p.size[i];
            // its place on the band
            double across = (p.place[i] * 2.0 - 1.0) * RocheRingBand.HALF * (dust ? 1.0 : 0.8) * look.narrow();
            double near = Math.cos(across);
            double off = Math.sin(across);
            // (gone round with the ring: what leaves the band at one end, under the horizon, comes in at the other)
            boolean round = p.along[i] + look.drift() > RocheRingBand.SPAN;
            double a = (p.cos[i] * (round ? cos1 : cos0) - p.sin[i] * (round ? sin1 : sin0)) * near;
            double b = (p.sin[i] * (round ? cos1 : cos0) + p.cos[i] * (round ? sin1 : sin0)) * near;
            double x = p.top.x * a + p.side.x * b + p.normal.x * off;
            double y = p.top.y * a + p.side.y * b + p.normal.y * off;
            double z = p.top.z * a + p.side.z * b + p.normal.z * off;
            double k = smooth((t - p.release[i]) / p.travel[i]);
            if (k < 1.0) {
                // from a spot on the world's face when it let go; those let go near the explosion are first thrown out, then
                // pulled round into the ring
                double spread = Math.min(p.spread[i], widest) * 1.6;
                double burst = (p.release[i] >= RochePlan.UNRAVEL - 30 ? thrown : 0.15) * Math.sin(Math.PI * Math.min(1.0, k * 1.6));
                int j = i * 3;
                double ox = p.off[j];
                double oy = p.off[j + 1];
                double oz = p.off[j + 2];
                double len = Math.sqrt(ox * ox + oy * oy + oz * oz);
                double out0 = len < 1.0E-5 ? 0.0 : burst / len;
                double fx = p.from[j] + ox * spread;
                double fy = p.from[j + 1] + oy * spread;
                double fz = p.from[j + 2] + oz * spread;
                double n = (1.0 - k) / Math.sqrt(fx * fx + fy * fy + fz * fz);
                x = fx * n + x * k + ox * out0;
                y = fy * n + y * k + oy * out0;
                z = fz * n + z * k + oz * out0;
                double l = 1.0 / Math.max(1.0E-6, Math.sqrt(x * x + y * y + z * z));
                x *= l;
                y *= l;
                z *= l;
            }
            // plates are big, the rest small; dust finer still and fainter
            boolean plate = !dust && p.release[i] < RochePlan.PIECES_FROM + 40;
            double size = SKY * Math.toRadians(dust ? 0.12 + 0.1 * u2 : plate ? Mth.lerp(k, 0.9, 0.6) : 0.28 + 0.4 * u2);
            double lit = 0.45 + 0.55 * Math.max(0.0, 0.5 - 0.5 * (x * sun.x + y * sun.y + z * sun.z));
            double strength = gain * lit * (dust ? 0.35 : 0.9) * smooth((t - p.release[i]) / 8.0);
            if (!dust) {
                // each turns in the light at its own pace, and now and then one glints
                strength *= 0.86 + 0.14 * Math.sin(look.clock() * 0.07 * (0.5 + u2) + i);
                double turn = Mth.frac(look.clock() / (300.0 + 260.0 * u2) + p.place[i] * 7.0) / 0.02;
                if (turn < 1.0) {
                    strength *= 1.0 + 1.3 * Math.sin(Math.PI * turn);
                }
            }
            double shadow = look.shadow(x, y, z);
            strength *= 1.0 - 0.94 * shadow;
            double gold = Math.max(look.gold(y), 2.6 * shadow * (1.0 - shadow));
            quad(out, x * SKY, y * SKY, z * SKY, left, up, size, channel(strength), channel(strength * (0.97 - 0.15 * gold)),
                channel(Math.min(1.0, strength * 1.05) * (1.0 - 0.35 * gold)));
        }
    }

    /**
     * What stays the same of a strike's pieces, worked out once for it (for each of 1,320 pieces, every frame, it took 0.7 ms for a
     * ring that does nothing any more): when each lets go and from where, how long it travels, its place on the band.
     */
    private static final class Pieces {
        /** By the plan itself: gone with the strike or the ring that had it. */
        private static final Map<RochePlan, Pieces> KNOWN = new WeakHashMap<>();

        /** The ring's own frame: its highest point, along it, across it (as {@link RochePlan#ringDirection}). */
        final Vec3 top;
        final Vec3 side;
        final Vec3 normal;
        final float[] along = new float[PIECES + DUST];
        final float[] cos = new float[PIECES + DUST];
        final float[] sin = new float[PIECES + DUST];
        /** Across the band, 0 at its inner edge to 1 at its outer one. */
        final float[] place = new float[PIECES + DUST];
        final float[] size = new float[PIECES + DUST];
        final float[] release = new float[PIECES + DUST];
        final float[] travel = new float[PIECES + DUST];
        /** Where the world was as it let go, three numbers each; how wide that looked; its spot on the world's face, off that. */
        final float[] from = new float[(PIECES + DUST) * 3];
        final float[] spread = new float[PIECES + DUST];
        final float[] off = new float[(PIECES + DUST) * 3];

        static Pieces of(RochePlan plan) {
            return KNOWN.computeIfAbsent(plan, Pieces::new);
        }

        private Pieces(RochePlan plan) {
            this.top = plan.ringDirection(0.0, 0.0);
            this.side = plan.ringSide();
            this.normal = this.top.cross(this.side).normalize();
            for (int i = 0; i < PIECES + DUST; i++) {
                float u0 = plan.noise(i, 41, 7);
                float u1 = plan.noise(i, 43, 9);
                float u2 = plan.noise(i, 47, 11);
                double along = (u0 * 2.0 - 1.0) * RocheRingBand.SPAN;
                double far = Math.abs(u0 * 2.0 - 1.0);
                double release = RochePlan.PIECES_FROM + (RochePlan.PIECES_TO - RochePlan.PIECES_FROM) * (0.8 * Math.pow(far, 0.8) + 0.2 * u2);
                if (i >= PIECES) {
                    release = Math.max(release, RochePlan.RING_FROM - 120.0 + 120.0 * far);
                }
                this.along[i] = (float) along;
                this.cos[i] = (float) Math.cos(along);
                this.sin[i] = (float) Math.sin(along);
                this.place[i] = u1;
                this.size[i] = u2;
                this.release[i] = (float) release;
                this.travel[i] = (float) Math.min(70.0 + 150.0 * far, RochePlan.RING_CLOSED - release);
                Vec3 at = direction(plan, release);
                Vec3 jitter = new Vec3(u1 - 0.5, u2 - 0.5, u0 - 0.5);
                Vec3 off = jitter.subtract(at.scale(jitter.dot(at)));
                this.spread[i] = (float) Math.sin(plan.angularRadius(release));
                put(this.from, i, at);
                put(this.off, i, off);
            }
        }

        private static void put(float[] into, int i, Vec3 v) {
            into[i * 3] = (float) v.x;
            into[i * 3 + 1] = (float) v.y;
            into[i * 3 + 2] = (float) v.z;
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
            quad(out, at.x, at.y, at.z, left, up, SKY * Math.toRadians(0.3 + 0.4 * u1), c, c, channel(Math.min(1.0, light * 1.1)));
        }
    }

    /** A square facing the camera, {@code half} blocks to each side. */
    private static void quad(VertexConsumer out, double atX, double atY, double atZ, Vector3f left, Vector3f up, double half, int r, int g, int b) {
        float lx = (float) (left.x() * half);
        float ly = (float) (left.y() * half);
        float lz = (float) (left.z() * half);
        float ux = (float) (up.x() * half);
        float uy = (float) (up.y() * half);
        float uz = (float) (up.z() * half);
        float x = (float) atX;
        float y = (float) atY;
        float z = (float) atZ;
        out.addVertex(x - lx - ux, y - ly - uy, z - lz - uz).setUv(0.0F, 1.0F).setColor(r, g, b, 255);
        out.addVertex(x + lx - ux, y + ly - uy, z + lz - uz).setUv(1.0F, 1.0F).setColor(r, g, b, 255);
        out.addVertex(x + lx + ux, y + ly + uy, z + lz + uz).setUv(1.0F, 0.0F).setColor(r, g, b, 255);
        out.addVertex(x - lx + ux, y - ly + uy, z - lz + uz).setUv(0.0F, 0.0F).setColor(r, g, b, 255);
    }
}
