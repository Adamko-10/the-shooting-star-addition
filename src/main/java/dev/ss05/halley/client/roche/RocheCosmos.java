package dev.ss05.halley.client.roche;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.film.RocheShots;
import dev.ss05.halley.client.proxima.ProximaCmeOrbit;
import dev.ss05.halley.client.proxima.ProximaCosmos;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

/**
 * SA-03A Roche's film, its space shots (the approved previz, docs/2.0.0-PLAN.md): a scene of its own drawn over the
 * world from {@link RocheShots#FILM_ORBIT} to {@link RocheShots#FILM_LAND}, with Proxima's space shader, the CME's Earth
 * and a shader of Roche's own (roche_space: the ice, the plates, the ring). Earth sits on the origin, one unit wide in
 * radius; the ice world, its pieces and the ring are where {@link RochePlan} puts them in the land's sky, turned round so the
 * caster's spot on Earth is {@link #SPOT}: what the film shows from orbit is what the land sees. Like the previz, everything
 * is a function of the film's clock alone.
 *
 * <p>What is seen, in one move without a cut ({@link RocheCamera}, 2026-12-22):
 * <ul>
 *   <li>Earth from orbit, pulling out until the whole globe is in frame; then out through streaking stars in a second;</li>
 *   <li>low over the ice world's plains of cracked ice, Earth small over its horizon; straight up until all of it is in;</li>
 *   <li>the title: the ice world large on the right, Earth beyond it growing, the Moon behind;</li>
 *   <li>the Roche limit drawn round Earth, the world's edge touching it (the line turns red from there), crossing;</li>
 *   <li>pulled long toward Earth, its cracks lit blue, jets of vapour off its near side, its plates lifting
 *       ({@link RochePlates}); the blast;</li>
 *   <li>back with the debris round Earth, over the ring as it closes, and up until all of it stands round Earth.</li>
 * </ul>
 */
public final class RocheCosmos {
    private static final ResourceLocation MOON = HalleyAddon.id("textures/luna/surface.png");
    /** The ice world's heights, for light on its ridges (art/make_roche_textures.js). */
    private static final ResourceLocation RELIEF = HalleyAddon.id("textures/roche/relief.png");
    /** Proxima's shader's lit-body material (client/proxima's proxima_space.fsh, mode 12). */
    private static final int BODY = 12;
    // Roche's own shader's materials (roche_space.fsh)
    private static final int ICE = 0;
    private static final int PLATE = 1;
    private static final int CORE = 2;
    private static final int SHEET = 3;
    private static final int SHELL = 4;
    private static final int DISC = 5;
    private static final int SHADE = 6;
    private static final int CHUNK = 7;
    /** The caster's spot on Earth (Kansas, on the CME's Earth), and east and north there. */
    static final Vec3 SPOT = new Vec3(-0.62, 0.62, 0.48).normalize();
    static final Vec3 EAST = new Vec3(0.0, 1.0, 0.0).cross(SPOT).normalize();
    static final Vec3 NORTH = SPOT.cross(EAST).normalize();
    /** The Moon, a little bigger than true and nearer, so it reads in the wide shots (Adam: "make luna a little more visible"). */
    private static final double MOON_RADIUS = 0.38;
    /**
     * The film's solid pieces (client/roche/RocheChunk's shapes, 2026-12-22: they were round white glows), how many of them are
     * big, and the dust between them, which stays light.
     */
    private static final int CHUNKS = 300;
    private static final int BIG_CHUNKS = 20;
    private static final int DUST = 1400;
    /** The world's edge touches the Roche limit's line. */
    private static final int TOUCH = 352;
    /** The film's ring shows from here, growing round Earth both ways, and has closed just before the land sees it closed. */
    private static final int RING_SEEN = 600;
    private static final int RING_ROUND = RochePlan.RING_CLOSED - 20;
    @Nullable
    private static ShaderInstance shader;
    @Nullable
    private static VertexBuffer bodyMesh;
    /** The texture ids given mipmaps; forgotten at every reload ({@link #setShader}). */
    private static final int[] MIPMAPPED = {-1, -1, -1};
    /** Set when the scene threw: it is logged once and drawn no more this session. */
    private static boolean broken;

    private RocheCosmos() {
    }

    /** Roche's own space shader (null until loaded, or if it failed: the film then goes without the plates and the ring's disc). */
    public static void setShader(@Nullable ShaderInstance loaded) {
        shader = loaded;
        // (a reload makes the pictures anew, without their mipmaps, but under their old ids)
        java.util.Arrays.fill(MIPMAPPED, -1);
        // the plates' shapes take a moment to work out: now, on another thread, not in the middle of a film
        Util.backgroundExecutor().execute(RochePlates::prepare);
    }

    /** How much of the ring has closed at film tick {@code ct}, 0 to 1: as it is drawn here, and as the film's captions say. */
    static double closed(double ct) {
        return clamp((ct - RING_SEEN) / (RING_ROUND - RING_SEEN));
    }

    /** Whether the film is in its space shots at film tick {@code ct}: the scene covers the world then. */
    public static boolean covers(float ct) {
        return ct >= RocheShots.FILM_ORBIT && ct < RocheShots.FILM_LAND;
    }

    // ---- Where things are (Earth radii, Earth on the origin). --------------------------------------------------------

    /** A way in the land's frame (x east-ish, y up, z the other way) as a way in the scene. */
    static Vec3 toScene(Vec3 land) {
        return EAST.scale(land.x).add(SPOT.scale(land.y)).add(NORTH.scale(land.z));
    }

    /** The ice world's centre at {@code t}. */
    static Vec3 body(RochePlan plan, double t) {
        return SPOT.add(toScene(plan.bodyFromLand(t)));
    }

    /** The ring round Earth: {@code u} through where the world came apart, {@code v} across, its normal, its radius. */
    record Ring(Vec3 u, Vec3 v, Vec3 n, double radius) {
        Vec3 at(double angle, double radius, double across) {
            return this.u.scale(Math.cos(angle) * radius).add(this.v.scale(Math.sin(angle) * radius)).add(this.n.scale(across));
        }
    }

    static Ring ring(RochePlan plan) {
        Vec3 w = body(plan, RochePlan.UNRAVEL);
        Vec3 u = w.normalize();
        Vec3 v = toScene(plan.ringSide());
        v = v.subtract(u.scale(v.dot(u))).normalize();
        return new Ring(u, v, u.cross(v).normalize(), w.length());
    }

    // ---- The scene, frame by frame. ---------------------------------------------------------------------------------

    /** From the film's overlay pass, before its captions: the space shots, over everything (only while the film shows). */
    public static void render(GuiGraphics graphics, RocheFx fx, float partial) {
        ShaderInstance program = ProximaCosmos.shader();
        float ct = fx.filmTime(partial);
        if (broken || program == null || Float.isNaN(ct) || !covers(ct) || fx.filmWeight() <= 0.5F || !FilmView.shows(FilmView.ROCHE)) {
            return;
        }
        graphics.flush();
        RochePlan plan = fx.plan;
        Ring ring = ring(plan);
        Window window = Minecraft.getInstance().getWindow();
        double aspect = (double) window.getWidth() / Math.max(1, window.getHeight());
        RocheCamera.Pose cam = RocheCamera.at(plan, ring, ct, aspect);

        // (1.20.1: so that no shader's own blend is forced over what each part asks for; and a clear needs depth writing on)
        ProximaCosmos.settleBlend();
        RenderSystem.depthMask(true);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.disableCull();
        try {
            ProximaCosmos.textures();
            textures();
            scene(program, shader, pass(cam, aspect, ct), cam, plan, ring, ct, RocheCamera.at(plan, ring, RochePlan.UNRAVEL, aspect).eye());
        } catch (RuntimeException | LinkageError failed) {
            broken = true;
            HalleyAddon.LOG.error("SA-03A Roche's space shots stopped drawing", failed);
            // (1.20.1 has one shared builder: left open, the game's own next drawing would throw)
            BufferBuilder left = com.mojang.blaze3d.vertex.Tesselator.getInstance().getBuilder();
            if (left.building()) {
                left.end().release();
            }
        } finally {
            ProximaCosmos.backdropFrame(ProximaCosmos.UP, 0.0);
            RenderSystem.depthMask(true);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    private static ProximaCosmos.Pass pass(RocheCamera.Pose cam, double aspect, double ct) {
        Vec3 forward = cam.look().subtract(cam.eye()).normalize();
        Vec3 right = safe(forward.cross(cam.up()), EAST);
        Vec3 up = right.cross(forward).normalize();
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(cam.fov()), (float) aspect, (float) cam.near(), (float) cam.far());
        // (along the way it looks, not at a point: a hundred radii out the eye and a point just before it round to the same numbers)
        Matrix4f view = new Matrix4f().lookAlong((float) forward.x, (float) forward.y, (float) forward.z, (float) up.x, (float) up.y, (float) up.z)
            .translate((float) -cam.eye().x, (float) -cam.eye().y, (float) -cam.eye().z);
        return new ProximaCosmos.Pass(view, proj, cam.eye(), right, up, (float) (ct / 20.0));
    }

    /** {@code own}: Roche's shader, or null if it did not load; {@code atBreak}: where the camera is at the blast. */
    private static void scene(ShaderInstance program, @Nullable ShaderInstance own, ProximaCosmos.Pass p, RocheCamera.Pose cam, RochePlan plan,
                              Ring ring, double ct, Vec3 atBreak) {
        ProximaCosmos.backdropFrame(cam.look().subtract(cam.eye()).normalize(), cam.warp());
        ProximaCosmos.backdrop(program, p, 0.0F, 0.8F);

        // Earth, as in Proxima's film, turned so that Kansas lies under the spot (the CME's)
        ProximaCosmos.opaque();
        RenderSystem.setShaderTexture(0, ProximaCosmos.EARTH_DAY);
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        ProximaCosmos.set(program, p, ProximaCosmos.EARTH, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, ProximaCmeOrbit.earthMesh());

        // the Moon, small, behind Earth and over it as the title's camera sees the two
        Vec3 sunSide = RocheCamera.sunSide(ring);
        Vec3 over = sunSide.cross(ring.u).normalize();
        Vec3 moon = ring.u.scale(-9.5).add(sunSide.scale(1.4)).add(over.scale(3.4));
        drawBody(program, p, moon, MOON_RADIUS, null, 1.0, MOON, MOON, 0.0F, 1.0F, 0.0F, 0.0F);

        iceWorld(program, own, p, plan, ring, ct, atBreak);
        chunks(program, own, p, plan, ring, ct);

        // Earth's clouds and air over it, the ring's shadow lying on them
        ProximaCosmos.blended();
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        ProximaCosmos.set(program, p, ProximaCosmos.CLOUDS, 0.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, ProximaCmeOrbit.cloudMesh());
        double closed = closed(ct);
        double thick = smooth((ct - RING_SEEN) / 120.0);
        if (own != null && closed > 0.0) {
            // (a hair over the clouds, so that the two never fight for a pixel)
            ProximaCosmos.Pass here = around(p, Vec3.ZERO, 1.002, null, 1.0);
            set(own, here, SHADE, (float) closed, (float) (0.62 * thick), 0.0F, 0.0F, Vec3.ZERO, ring.u, ring, ring.radius);
            ProximaCosmos.draw(own, here, ProximaCmeOrbit.cloudMesh());
        }
        ProximaCosmos.additive();
        ProximaCosmos.set(program, p, ProximaCosmos.AIR, 0.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, ProximaCosmos.airMesh());

        if (closed > 0.0) {
            disc(program, own, p, ring, closed, thick);
        }
        ProximaCosmos.additive();
        limit(program, p, plan, ring, ct);
        jets(program, p, plan, ring, ct);
        if (own != null && ct >= RochePlates.LIFT && ct < RochePlan.UNRAVEL + 4) {
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            RochePlates.sheets(b, plan, ct, p.eye());
            set(own, p, SHEET, 0.0F, 0.0F, 0.0F, 0.0F, Vec3.ZERO, ring.u, ring, 1.0);
            ProximaCosmos.draw(own, p, b);
        }
        dust(program, p, plan, ring, ct);
        blast(program, own, p, plan, ring, ct);
    }

    /**
     * The ice world: pulled long toward Earth, its cracks lit, then its plates lifting along them and thrown by the blast. How it
     * breaks is {@link RochePlates}' alone; nothing else of the scene knows. Without Roche's own shader it stays one ball in
     * Proxima's old material and is gone, patch by patch, inside the flash.
     */
    private static void iceWorld(ShaderInstance program, @Nullable ShaderInstance own, ProximaCosmos.Pass p, RochePlan plan, Ring ring, double ct,
                                 Vec3 atBreak) {
        double s = ct - RochePlan.UNRAVEL;
        Vec3 w = body(plan, Math.min(ct, RochePlan.UNRAVEL));
        Vec3 toEarth = w.scale(-1.0).normalize();
        double stretch = plan.stretch(ct);
        // its cracks throb harder as it is pulled toward the break
        double throb = 1.0 + 0.45 * smooth((ct - RochePlan.STRETCH_FROM) / (double) (RochePlan.UNRAVEL - RochePlan.STRETCH_FROM))
            * (0.5 + 0.5 * Math.sin(ct * 0.75));
        double glow = plan.crackGlow(Math.min(ct, RochePlan.UNRAVEL)) * throb * (s > 0.0 ? Math.exp(-s / 14.0) : 1.0);
        if (own == null) {
            if (s < 3.0) {
                drawBody(program, p, w, RochePlan.BODY_RADIUS, toEarth, stretch, RocheSky.ICE, RocheSky.CRACKS, (float) (glow * 1.6),
                    (float) (1.0 - smooth((s + 1.0) / 4.0)), 1.0F, 1.0F);
            }
            return;
        }
        ProximaCosmos.opaque();
        RenderSystem.setShaderTexture(0, RocheSky.ICE);
        RenderSystem.setShaderTexture(1, RocheSky.CRACKS);
        RenderSystem.setShaderTexture(2, RELIEF);
        if (ct < RochePlates.LIFT) {
            ProximaCosmos.Pass here = around(p, w, RochePlan.BODY_RADIUS, toEarth, stretch);
            set(own, here, ICE, (float) glow, 0.0F, 0.0F, 0.0F, Vec3.ZERO, toEarth, ring, 1.0);
            ProximaCosmos.draw(own, here, bodyMesh());
            return;
        }
        double heart = RochePlates.coreSize(ct);
        if (heart > 0.01 && RochePlates.core(ct) > 0.0) {
            ProximaCosmos.Pass here = around(p, w, RochePlan.BODY_RADIUS * heart, toEarth, stretch);
            set(own, here, CORE, (float) RochePlates.core(ct), 0.0F, 0.0F, 0.0F, Vec3.ZERO, toEarth, ring, 1.0);
            ProximaCosmos.draw(own, here, bodyMesh());
        }
        RochePlates.place(plan, ring, ct, p.eye(), atBreak);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.TRIANGLES);
        RochePlates.plates(b, p.eye(), s > 0.0);
        set(own, p, PLATE, (float) glow, (float) (0.30 * smooth(s / 40.0)), (float) RochePlates.light(ct), 0.0F, w, toEarth, ring,
            RochePlan.BODY_RADIUS);
        ProximaCosmos.draw(own, p, b);
    }

    // ---- Its pieces. ------------------------------------------------------------------------------------------------

    /**
     * The smaller pieces: solid chunks of ice and dark rock (RocheChunk: the land's burning pieces are the same shapes), tumbling,
     * lit by the Sun, dark in Earth's shadow. Every seventh slips off the side facing Earth before the blast, the rest are
     * thrown by it; all are carried round Earth to their places on the ring, those going farthest last.
     */
    private static void chunks(ShaderInstance program, @Nullable ShaderInstance own, ProximaCosmos.Pass p, RochePlan plan, Ring ring, double ct) {
        if (ct < RochePlates.LIFT) {
            return;
        }
        Vec3 w = body(plan, RochePlan.UNRAVEL);
        Vec3 toEarth = w.scale(-1.0).normalize();
        Vec3 ahead = p.up().cross(p.right());
        double least = RochePlates.least(ct);
        double after = Math.max(0.0, ct - RochePlan.UNRAVEL);
        double height = height(ct);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.TRIANGLES);
        Faces faces = new Faces(b, p.eye());
        Quaternionf turn = new Quaternionf();
        for (int i = 0; i < CHUNKS; i++) {
            float u0 = plan.noise(i, 41, 7);
            float u1 = plan.noise(i, 43, 9);
            float u2 = plan.noise(i, 47, 11);
            boolean early = i % 7 == 3;
            double since = ct - (early ? 492.0 + 72.0 * u1 : RochePlan.UNRAVEL);
            if (since <= 0.0) {
                continue;
            }
            double far = Math.abs(u0 * 2.0 - 1.0);
            Vec3 way = way(plan, i);
            if (early) {
                way = safe(toEarth.add(way.scale(0.75)), toEarth);
            }
            // from the world to its place on the ring, round Earth, never through it
            double k = smooth(after / (60.0 + 150.0 * far));
            double angle = (way.dot(ring.v) >= 0.0 ? 1.0 : -1.0) * far * Math.PI * k;
            double radius = lerp(ring.radius, ring.radius * (1.0 + (u2 - 0.5) * 0.24), k);
            Vec3 start = way.add(toEarth.scale(way.dot(toEarth) * (plan.stretch(ct) - 1.0))).scale(RochePlan.BODY_RADIUS * (early ? 0.95 : 0.55));
            // thrown by the blast (at most 2.2 Earth radii: Earth's surface is 3.1 away), pulled round into the stream as that dies away
            double thrown = (early ? 0.9 : 1.6 + 2.8 * plan.noise(i, 53, 13)) * RochePlan.BODY_RADIUS
                * (1.0 - Math.exp(-since / (early ? 60.0 : 8.0 + 8.0 * plan.noise(i, 59, 17))));
            Vec3 at = ring.at(angle, radius, (u1 * 2.0 - 1.0) * ring.radius * height * k).add(start.add(way.scale(thrown)).scale(1.0 - k));
            at = RochePlates.clear(at, p.eye(), least);
            double size = (i < BIG_CHUNKS ? 0.05 + 0.04 * u2 : 0.015 + 0.025 * u2 * u2) * smooth(since / 3.0);
            // (behind the camera: not worked out at all)
            if (at.subtract(p.eye()).dot(ahead) < -size * 1.2) {
                continue;
            }
            faces.next(at, plan.noise(i, 61, 19) > 0.68, early ? 0.5 * Math.exp(-since / 20.0) : Math.exp(-after / 14.0), i);
            RocheChunk.faces(i, RocheChunk.tumble(i, ct, 0.8, turn), (float) size, (float) at.x, (float) at.y, (float) at.z, faces);
        }
        ProximaCosmos.opaque();
        if (own != null) {
            set(own, p, CHUNK, 0.0F, 0.0F, 0.0F, 0.0F, w, toEarth, ring, 1.0);
            ProximaCosmos.draw(own, p, b);
        } else {
            ProximaCosmos.set(program, p, ProximaCosmos.SOLID, 0.0F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
        }
    }

    /** How high the stream stands over its plane (a share of the ring's radius): a cloud at first, flat as a ring in the end. */
    private static double height(double ct) {
        return lerp(0.09, 0.016, smooth((ct - 640.0) / 140.0));
    }

    /** Takes a chunk's faces: lights each one here (its shader only breaks the colour up), and leaves out those facing away. */
    private static final class Faces implements RocheChunk.Out {
        private final BufferBuilder b;
        private final Vec3 eye;
        private double red;
        private double green;
        private double blue;
        private double hot;
        private double light;
        private float shift;

        Faces(BufferBuilder b, Vec3 eye) {
            this.b = b;
            this.eye = eye;
        }

        /** The chunk that comes next: ice or dark rock, how hot it still is from the blast, how much of the Sun reaches it past Earth. */
        void next(Vec3 at, boolean rock, double hot, int number) {
            this.red = rock ? 0.33 : 0.78;
            this.green = rock ? 0.35 : 0.89;
            this.blue = rock ? 0.40 : 1.0;
            this.hot = hot;
            double along = at.dot(ProximaCosmos.SUN);
            double off = at.subtract(ProximaCosmos.SUN.scale(along)).length();
            this.light = along < 0.0 ? smooth((off - 0.94) / 0.09) : 1.0;
            this.shift = number * 3.7F;
        }

        @Override
        public void face(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float nx, float ny, float nz) {
            double vx = this.eye.x - ax;
            double vy = this.eye.y - ay;
            double vz = this.eye.z - az;
            double facing = nx * vx + ny * vy + nz * vz;
            if (facing <= 0.0) {
                return;
            }
            facing /= Math.sqrt(vx * vx + vy * vy + vz * vz);
            Vec3 sun = ProximaCosmos.SUN;
            double lit = 0.10 + 1.05 * Math.max(0.0, nx * sun.x + ny * sun.y + nz * sun.z) * this.light;
            double edge = Math.pow(Math.max(0.0, 1.0 - facing), 3.0) * 0.25 * (0.25 + 0.75 * this.light);
            int r = channel(this.red * lit + edge * 0.5 + this.hot * 0.22);
            int g = channel(this.green * lit + edge * 0.7 + this.hot * 0.52);
            int l = channel(this.blue * lit + edge + this.hot * 0.95);
            // (its uv only tells the shader's grain where it is: another bit of it on every face)
            this.shift += 1.3F;
            this.corner(ax, ay, az, 0.0F, 0.0F, r, g, l, nx, ny, nz);
            this.corner(bx, by, bz, 1.0F, 0.0F, r, g, l, nx, ny, nz);
            this.corner(cx, cy, cz, 0.5F, 0.87F, r, g, l, nx, ny, nz);
        }

        private void corner(float x, float y, float z, float u, float v, int r, int g, int l, float nx, float ny, float nz) {
            this.b.vertex(x, y, z).uv(this.shift + u, v).color(r, g, l, 255).normal(nx, ny, nz).endVertex();
        }
    }

    /** The dust between the pieces: small faint lights, thrown and carried round as they are; none in front of the globe. */
    private static void dust(ShaderInstance program, ProximaCosmos.Pass p, RochePlan plan, Ring ring, double ct) {
        if (ct < RochePlan.UNRAVEL) {
            return;
        }
        double height = height(ct);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = CHUNKS; i < CHUNKS + DUST; i++) {
            float u0 = plan.noise(i, 41, 7);
            float u1 = plan.noise(i, 43, 9);
            float u2 = plan.noise(i, 47, 11);
            double far = Math.abs(u0 * 2.0 - 1.0);
            double since = ct - RochePlan.UNRAVEL - 2.0 - 40.0 * far * u2;
            if (since <= 0.0) {
                continue;
            }
            double k = smooth(since / (60.0 + 140.0 * far));
            double out = RochePlan.BODY_RADIUS * (0.6 + 3.4 * u2) * (1.0 - Math.exp(-since / 14.0));
            Vec3 at = ring.at((u0 * 2.0 - 1.0) * Math.PI * k, lerp(ring.radius, ring.radius * (1.0 + (u2 - 0.5) * 0.25), k),
                (u1 * 2.0 - 1.0) * ring.radius * height * k).add(way(plan, i).scale(out * (1.0 - k)));
            if (beforeEarth(p.eye(), at)) {
                continue;
            }
            // lit by the Sun: dim in Earth's shadow
            double lit = 0.35 + 0.65 * smooth((at.normalize().dot(ProximaCosmos.SUN) + 0.25) / 0.4);
            ProximaCosmos.glow(b, p, at, 0.016, 0xBFD4EA, (float) (0.25 * lit * smooth(since / 8.0)));
        }
        ProximaCosmos.set(program, p, ProximaCosmos.GLOW, 1.3F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, b);
    }

    /** Whether something at {@code at} is seen against the globe. */
    private static boolean beforeEarth(Vec3 eye, Vec3 at) {
        Vec3 way = at.subtract(eye).normalize();
        double along = -eye.dot(way);
        return along > at.distanceTo(eye) && eye.add(way.scale(along)).lengthSqr() < 1.05;
    }

    /** A steady random way for piece {@code i} of this cast, length 1. */
    private static Vec3 way(RochePlan plan, int i) {
        double y = plan.noise(i, 67, 23) * 2.0 - 1.0;
        double a = plan.noise(i, 71, 29) * Math.PI * 2.0;
        double r = Math.sqrt(Math.max(0.0, 1.0 - y * y));
        return new Vec3(r * Math.cos(a), y, r * Math.sin(a));
    }

    // ---- The ring, the limit, the jets, the blast. ------------------------------------------------------------------

    /** The ring itself: a flat disc of ice in bands round Earth, closing both ways from where the world broke. */
    private static void disc(ShaderInstance program, @Nullable ShaderInstance own, ProximaCosmos.Pass p, Ring ring, double closed, double thick) {
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        if (own == null) {
            // Roche's shader did not load: two faint bands, as it was drawn before it had one
            Vec3[] circle = ProximaCosmos.circle(Vec3.ZERO, ring.u, ring.v, ring.radius, 192);
            ProximaCosmos.band(b, p, circle, ring.radius * 0.2, 0x9FB8D6, (float) (0.22 * closed), 1.0);
            ProximaCosmos.band(b, p, circle, ring.radius * 0.07, 0xDCEBFA, (float) (0.25 * closed), 1.0);
            ProximaCosmos.set(program, p, ProximaCosmos.BAND, 0.8F, 1.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
            return;
        }
        int parts = 192;
        for (int i = 0; i < parts; i++) {
            float a0 = (float) i / parts * 2.0F - 1.0F;
            float a1 = (float) (i + 1) / parts * 2.0F - 1.0F;
            ProximaCosmos.vertex(b, ring.at(a0 * Math.PI, ring.radius * 0.875, 0.0), -1.0F, a0, 0xFFFFFF, 1.0F, ring.n);
            ProximaCosmos.vertex(b, ring.at(a0 * Math.PI, ring.radius * 1.125, 0.0), 1.0F, a0, 0xFFFFFF, 1.0F, ring.n);
            ProximaCosmos.vertex(b, ring.at(a1 * Math.PI, ring.radius * 1.125, 0.0), 1.0F, a1, 0xFFFFFF, 1.0F, ring.n);
            ProximaCosmos.vertex(b, ring.at(a1 * Math.PI, ring.radius * 0.875, 0.0), -1.0F, a1, 0xFFFFFF, 1.0F, ring.n);
        }
        ProximaCosmos.blended();
        set(own, p, DISC, (float) closed, (float) (0.85 * thick), 0.0F, 0.0F, Vec3.ZERO, ring.u, ring, ring.radius);
        ProximaCosmos.draw(own, p, b);
    }

    /** The Roche limit, drawn round Earth while the world comes up to it: as its edge touches the line, it turns red from there round. */
    private static void limit(ShaderInstance program, ProximaCosmos.Pass p, RochePlan plan, Ring ring, double ct) {
        double shown = smooth((ct - RocheShots.FILM_LINE + 10.0) / 24.0) * (1.0 - smooth((ct - RocheShots.FILM_STRETCH) / 24.0));
        if (shown <= 0.002) {
            return;
        }
        Vec3 w = body(plan, TOUCH);
        double touch = Math.atan2(w.dot(ring.v), w.dot(ring.u));
        double red = smooth((ct - TOUCH) / 42.0) * Math.PI;
        // bright dashes running along a thin line, then a faint light either side of it; its blue part and its red part
        for (int layer = 0; layer < 3; layer++) {
            double width = layer == 0 ? 0.05 : layer == 1 ? 0.035 : 0.24;
            boolean soft = layer == 2;
            double bright = layer == 0 ? 1.0 : layer == 1 ? 0.55 : 0.4;
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            if (red < Math.PI - 1.0E-3) {
                ProximaCosmos.band(b, p, arc(ring, touch + red, touch + Math.PI * 2.0 - red), width, soft ? 0x3F8FD8 : 0x9FD8FF,
                    (float) (shown * bright), 1.0);
            }
            if (red > 1.0E-3) {
                ProximaCosmos.band(b, p, arc(ring, touch - red, touch + red), width, soft ? 0xFF3A2A : 0xFF5A50,
                    (float) (shown * bright), 1.0);
            }
            ProximaCosmos.set(program, p, ProximaCosmos.BAND, soft ? 0.8F : 2.4F, 0.0F, layer == 0 ? 1.6F : 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
        }
        // the touch itself, and the two sparks that run round from it
        if (ct >= TOUCH) {
            float spark = (float) (0.8 * (1.0 - smooth((ct - TOUCH - 30.0) / 14.0)));
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.glow(b, p, ring.at(touch, RochePlan.LIMIT_RADII, 0.0), 0.9, 0xFF8A70, (float) (0.8 * Math.exp(-(ct - TOUCH) / 12.0)));
            ProximaCosmos.glow(b, p, ring.at(touch - red, RochePlan.LIMIT_RADII, 0.0), 0.34, 0xFFC0B0, spark);
            ProximaCosmos.glow(b, p, ring.at(touch + red, RochePlan.LIMIT_RADII, 0.0), 0.34, 0xFFC0B0, spark);
            ProximaCosmos.set(program, p, ProximaCosmos.GLOW, 1.3F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
        }
    }

    /** A part of the limit's circle, from one angle to another. */
    private static Vec3[] arc(Ring ring, double from, double to) {
        int n = Math.max(2, (int) Math.ceil((to - from) / (Math.PI * 2.0) * 160.0));
        Vec3[] points = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            points[i] = ring.at(lerp(from, to, i / (double) n), RochePlan.LIMIT_RADII, 0.0);
        }
        return points;
    }

    /** Jets of vapour standing off its near side, bending toward Earth: three soft bands each, widening, fading to nothing, flickering. */
    private static void jets(ShaderInstance program, ProximaCosmos.Pass p, RochePlan plan, Ring ring, double ct) {
        if (ct < RochePlan.GEYSERS || ct > RochePlan.UNRAVEL + 6) {
            return;
        }
        Vec3 w = body(plan, Math.min(ct, RochePlan.UNRAVEL));
        Vec3 toEarth = w.scale(-1.0).normalize();
        Vec3 side = safe(toEarth.cross(ring.n), EAST);
        double r = RochePlan.BODY_RADIUS;
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int j = 0; j < 7; j++) {
            double grow = smooth((ct - RochePlan.GEYSERS - j * 18.0) / 25.0) * (1.0 - smooth((ct - RochePlan.UNRAVEL) / 6.0));
            if (grow <= 0.01) {
                continue;
            }
            double a = (plan.noise(j, 71, 3) - 0.5) * 2.2;
            double e = (plan.noise(j, 73, 5) - 0.5) * 2.0;
            Vec3 out = toEarth.scale(Math.cos(a) * Math.cos(e)).add(side.scale(Math.sin(a))).add(ring.n.scale(Math.sin(e) * Math.cos(a))).normalize();
            Vec3 base = w.add(out.add(toEarth.scale(out.dot(toEarth) * (plan.stretch(ct) - 1.0))).scale(r * 0.98));
            for (int f = 0; f < 3; f++) {
                double sway = 0.10 * Math.sin(ct * 0.21 + j * 2.0 + f * 2.1);
                double reach = (1.7 + 0.5 * f) * grow;
                Vec3 lastA = null;
                Vec3 lastB = null;
                float lastAlpha = 0.0F;
                for (int s = 0; s <= 11; s++) {
                    double k = s / 11.0;
                    double l = k * reach;
                    Vec3 at = base.add(out.scale(r * 0.4 * l)).add(toEarth.scale(r * 0.22 * l * l)).add(ring.n.scale(sway * l * l * r));
                    Vec3 along = out.scale(0.4).add(toEarth.scale(0.44 * l)).add(ring.n.scale(2.0 * sway * l));
                    Vec3 half = safe(along.cross(p.eye().subtract(at)), p.right()).scale((0.03 + 0.20 * k) * (0.6 + 0.3 * f) * grow * 0.5);
                    float alpha = (float) (0.42 * grow * Math.pow(1.0 - k, 1.4) * (0.75 + 0.25 * Math.sin(ct * 0.9 + j + f * 1.3 - k * 6.0)));
                    Vec3 one = at.subtract(half);
                    Vec3 two = at.add(half);
                    if (lastA != null) {
                        ProximaCosmos.vertex(b, lastA, 0.0F, 0.0F, 0xDDF3FF, lastAlpha, ProximaCosmos.UP);
                        ProximaCosmos.vertex(b, lastB, 1.0F, 0.0F, 0xDDF3FF, lastAlpha, ProximaCosmos.UP);
                        ProximaCosmos.vertex(b, two, 1.0F, 0.0F, 0xDDF3FF, alpha, ProximaCosmos.UP);
                        ProximaCosmos.vertex(b, one, 0.0F, 0.0F, 0xDDF3FF, alpha, ProximaCosmos.UP);
                    }
                    lastA = one;
                    lastB = two;
                    lastAlpha = alpha;
                }
            }
        }
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.1F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, b);
    }

    /**
     * The light of the break: spilling round the world as its plates open, then the explosion (2.0.0, Adam: "explode then all the
     * debris get caught in a ring"): a white-blue flash where it was and a thin shell of light racing out through the pieces.
     *
     * <p>2026-12-10 (Fable, Adam 12-04 "a bigger explosion ... both 3rd person and cutscene", his click on 12-10: "2x"):
     * RochePlan.BURST_SCALE times as wide (so the shell also races out that much faster), fading longer (burstFlash), a little
     * brighter, with sparks. These sizes are his: they did not change on 2026-12-22.
     */
    private static void blast(ShaderInstance program, @Nullable ShaderInstance own, ProximaCosmos.Pass p, RochePlan plan, Ring ring, double ct) {
        Vec3 w = body(plan, Math.min(ct, RochePlan.UNRAVEL));
        double open = own == null ? 0.0 : smooth((ct - RochePlates.LIFT) / (double) (RochePlates.BREATH - RochePlates.LIFT))
            * (1.0 - smooth((ct - RochePlan.UNRAVEL) / 4.0));
        double boom = plan.burstFlash(ct);
        if (open <= 0.0 && boom <= 0.003) {
            return;
        }
        double big = RochePlan.burstGain(1.0);
        double s = Math.max(0.0, ct - RochePlan.UNRAVEL);
        double r = RochePlan.BODY_RADIUS;
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        if (open > 0.0) {
            float light = (float) (open * Math.min(1.0, RochePlates.core(Math.min(ct, RochePlan.UNRAVEL)) * 0.32));
            ProximaCosmos.glow(b, p, w.add(w.normalize().scale(-r * 0.55)), r * 4.2, 0x3F9CFF, light);
        }
        if (boom > 0.003) {
            ProximaCosmos.glow(b, p, w, r * (2.0 + s * 0.12) * big, 0xEAF6FF, (float) boom);
            ProximaCosmos.glow(b, p, w, r * (5.0 + s * 0.25) * big, 0x9FD8FF, (float) Math.min(1.0, 0.45 * boom * RochePlan.burstGain(0.5)));
            // brighter (the glow is added light, and one glow cannot go past white): the core a second time, and a wide
            // faint halo that lifts the whole frame for a moment. Both have no light at BURST_SCALE 1 (glow draws nothing then)
            ProximaCosmos.glow(b, p, w, r * (2.0 + s * 0.12) * big, 0xEAF6FF, (float) (boom * Math.min(1.0, big - 1.0)));
            ProximaCosmos.glow(b, p, w, r * (9.0 + s * 0.1) * big, 0x9FD8FF, (float) (0.3 * boom * Math.min(1.0, big - 1.0)));
            sparks(b, p, plan, w, s, boom);
        }
        ProximaCosmos.set(program, p, ProximaCosmos.GLOW, 1.3F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, b);
        if (own != null && s > 0.0 && boom > 0.003) {
            ProximaCosmos.Pass here = around(p, w, r * (1.2 + s * 0.22) * big, null, 1.0);
            set(own, here, SHELL, (float) (0.55 * boom), 0.0F, 0.0F, 0.0F, Vec3.ZERO, ring.u, ring, 1.0);
            ProximaCosmos.draw(own, here, bodyMesh());
        }
    }

    /**
     * 2026-12-10 (Fable, Adam 12-04 "a bigger explosion", his click on 12-10: "2x"): the bigger explosion's sparks: bright
     * bits thrown out every way from where it broke ({@code w}), quick at first and slowing, gone with the flash
     * ({@code boom}, 0 to 1; {@code s}: ticks since it broke). Only light: they never join the ring. None at
     * RochePlan.BURST_SCALE 1. The same idea as RocheSky.sparks, in the film's space. (2026-12-22: each half as big, now that
     * the pieces between them are solid.)
     */
    private static void sparks(BufferBuilder b, ProximaCosmos.Pass p, RochePlan plan, Vec3 w, double s, double boom) {
        int n = Math.round(140.0F * (RochePlan.BURST_SCALE - 1.0F));
        if (n <= 0 || s <= 0.0) {
            return;
        }
        double gone = 1.0 - Math.exp(-s / 16.0);
        for (int i = 0; i < n; i++) {
            float u0 = plan.noise(i, 83, 13);
            float u1 = plan.noise(i, 89, 17);
            float u2 = plan.noise(i, 97, 19);
            Vec3 way = new Vec3(u0 - 0.5, u1 - 0.5, u2 - 0.5);
            if (way.lengthSqr() < 1.0E-9) {
                continue;
            }
            // at most 4 body radii out (2.0 Earth radii at 0.50): well short of Earth, 4.1 away
            Vec3 at = w.add(way.normalize().scale(RochePlan.BODY_RADIUS * (1.5 + 2.5 * u2) * gone));
            ProximaCosmos.glow(b, p, at, 0.025 + 0.03 * u1, 0xEAF4FF, (float) (boom * (0.5 + 0.5 * u0)));
        }
    }

    // ---- Helpers. ---------------------------------------------------------------------------------------------------

    private static VertexBuffer bodyMesh() {
        if (bodyMesh == null) {
            bodyMesh = ProximaCosmos.upload(ProximaCosmos.sphere(1.0, 96, 192, 0.0));
        }
        return bodyMesh;
    }

    /** What Roche's own shader is told; {@code core}: the light inside, {@code axis}: from the ice world toward Earth, {@code size}: see there. */
    private static void set(ShaderInstance own, ProximaCosmos.Pass p, int mode, float a, float b, float c, float d, Vec3 core, Vec3 axis, Ring ring,
                            double size) {
        ProximaCosmos.set(own, p, mode, a, b, c, d);
        own.safeGetUniform("Core").set((float) core.x, (float) core.y, (float) core.z);
        own.safeGetUniform("Axis").set((float) axis.x, (float) axis.y, (float) axis.z);
        own.safeGetUniform("RingU").set((float) ring.u.x, (float) ring.u.y, (float) ring.u.z);
        own.safeGetUniform("RingV").set((float) ring.v.x, (float) ring.v.y, (float) ring.v.z);
        own.safeGetUniform("Size").set((float) size);
    }

    /**
     * The scene as a body sees it in its own frame, where it is a unit sphere on the origin: centred on {@code centre},
     * {@code radius} wide, pulled {@code stretch} times as long along {@code axis} (null: round). So its light and its rim are right.
     */
    private static ProximaCosmos.Pass around(ProximaCosmos.Pass p, Vec3 centre, double radius, @Nullable Vec3 axis, double stretch) {
        // the stretch along the axis: I + (s - 1) a a^T (no turn, so the body's frame is the scene's and the Sun's way holds)
        Matrix4f model = new Matrix4f().translate((float) centre.x, (float) centre.y, (float) centre.z);
        Matrix4f pull = new Matrix4f();
        Vec3 eyeHere = p.eye().subtract(centre).scale(1.0 / radius);
        if (axis != null && stretch > 1.0001) {
            float s = (float) (stretch - 1.0);
            Vector3f a = new Vector3f((float) axis.x, (float) axis.y, (float) axis.z);
            pull.m00(1 + s * a.x * a.x).m01(s * a.x * a.y).m02(s * a.x * a.z)
                .m10(s * a.y * a.x).m11(1 + s * a.y * a.y).m12(s * a.y * a.z)
                .m20(s * a.z * a.x).m21(s * a.z * a.y).m22(1 + s * a.z * a.z);
            double back = 1.0 / stretch - 1.0;
            eyeHere = eyeHere.add(axis.scale(eyeHere.dot(axis) * back));
        }
        model.mul(pull).scale((float) radius);
        return new ProximaCosmos.Pass(new Matrix4f(p.view()).mul(model), p.proj(), eyeHere, p.right(), p.up(), p.time());
    }

    /** A lit body in Proxima's mode-12 material: the Moon, and the ice world too if Roche's own shader did not load. */
    private static void drawBody(ShaderInstance program, ProximaCosmos.Pass p, Vec3 centre, double radius, @Nullable Vec3 axis,
                                 double stretch, ResourceLocation surface, ResourceLocation glow, float glowGain, float intact, float rim,
                                 float seams) {
        ProximaCosmos.Pass here = around(p, centre, radius, axis, stretch);
        ProximaCosmos.opaque();
        RenderSystem.setShaderTexture(0, surface);
        RenderSystem.setShaderTexture(1, glow);
        ProximaCosmos.set(program, here, BODY, glowGain, intact, rim, seams);
        ProximaCosmos.draw(program, here, bodyMesh());
    }

    /** The ice world's pictures, smooth close up and mipmapped from afar; the Moon's smooth. */
    private static void textures() {
        ResourceLocation[] images = {RocheSky.ICE, RocheSky.CRACKS, RELIEF};
        for (int i = 0; i < images.length; i++) {
            int id = Minecraft.getInstance().getTextureManager().getTexture(images[i]).getId();
            RenderSystem.bindTexture(id);
            if (MIPMAPPED[i] != id) {
                MIPMAPPED[i] = id;
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 10);
                // (the game allows a plain picture its largest level only: without this none of the smaller ones was ever used)
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LOD, 1000);
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            }
            // (each frame: the sky's drawing may set its own filter on the first two)
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        }
        RenderSystem.bindTexture(Minecraft.getInstance().getTextureManager().getTexture(MOON).getId());
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
    }

    private static int channel(double v) {
        return Mth.clamp((int) Math.round(v * 255.0), 0, 255);
    }

    private static Vec3 safe(Vec3 v, Vec3 otherwise) {
        return v.lengthSqr() < 1.0E-8 ? otherwise : v.normalize();
    }

    private static double smooth(double x) {
        double k = clamp(x);
        return k * k * (3.0 - 2.0 * k);
    }

    private static double clamp(double x) {
        return Mth.clamp(x, 0.0, 1.0);
    }

    private static double lerp(double a, double b, double k) {
        return a + (b - a) * k;
    }
}
