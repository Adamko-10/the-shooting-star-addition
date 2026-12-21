package dev.ss05.halley.client.roche;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.film.RocheShots;
import dev.ss05.halley.client.proxima.ProximaCosmos;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * SA-03A Roche's film, its space shots (the approved previz, docs/2.0.0-PLAN.md): a scene of its own drawn over the
 * world from {@link RocheShots#FILM_ORBIT} to {@link RocheShots#FILM_LAND}, with Proxima's space shader and its Earth
 * (client/proxima/ProximaCosmos). Earth sits on the origin, one unit wide in radius; the ice world, its pieces and the
 * ring are where {@link RochePlan} puts them in the land's sky, turned round so the caster's spot on Earth is
 * {@link #SPOT}: what the film shows from orbit is what the land sees. Like the previz, everything is a function of the
 * film's clock alone.
 * <ul>
 *   <li>Earth from orbit, pulling out until the whole globe is in frame;</li>
 *   <li>low over the ice world's plains of cracked ice, Earth small over its horizon;</li>
 *   <li>wide and still: Earth, the Moon behind, the ice world sliding in from the right, half as wide again as Earth;</li>
 *   <li>from above: the Roche limit drawn round Earth, the world's edge touching it (the line turns red), crossing;</li>
 *   <li>side on, close: pulled long toward Earth, its cracks lit blue, jets of vapour off its near side;</li>
 *   <li>wide from above: it comes apart into a stream of pieces curling round Earth;</li>
 *   <li>low from the sunlit side: the stream closing into a ring.</li>
 * </ul>
 */
public final class RocheCosmos {
    private static final ResourceLocation MOON = HalleyAddon.id("textures/luna/surface.png");
    /** The shader's lit-body material (client/proxima's proxima_space.fsh, mode 12). */
    private static final int BODY = 12;
    /** The caster's spot on Earth (as Proxima's film: the Atlantic, Europe and Africa toward the camera). */
    private static final Vec3 SPOT = new Vec3(-0.62, 0.62, 0.48).normalize();
    private static final Vec3 EAST = new Vec3(0.0, 1.0, 0.0).cross(SPOT).normalize();
    private static final Vec3 NORTH = SPOT.cross(EAST).normalize();
    /** The Moon, a little bigger than true and nearer, so it reads in the wide shots (Adam: "make luna a little more visible"). */
    private static final double MOON_RADIUS = 0.38;
    /** The film's pieces, and the dust between them (the previz: 2,600 pieces and 14,000 dust points; fewer here). */
    private static final int PIECES = 700;
    private static final int DUST = 1400;
    @Nullable
    private static VertexBuffer bodyMesh;

    private RocheCosmos() {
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

    private record Camera(Vec3 eye, Vec3 look, Vec3 up, double fov, double near, double far) {
    }

    /** From the film's overlay pass, before its captions: the space shots, over everything (only while the film shows). */
    public static void render(GuiGraphics graphics, RocheFx fx, float partial) {
        ShaderInstance program = ProximaCosmos.shader();
        float ct = fx.filmTime(partial);
        if (program == null || Float.isNaN(ct) || !covers(ct) || fx.filmWeight() <= 0.5F) {
            return;
        }
        graphics.flush();
        RochePlan plan = fx.plan;
        Ring ring = ring(plan);
        Camera cam = camera(plan, ring, ct);
        Window window = Minecraft.getInstance().getWindow();
        float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(cam.fov), aspect, (float) cam.near, (float) cam.far);
        Matrix4f view = new Matrix4f().lookAt((float) cam.eye.x, (float) cam.eye.y, (float) cam.eye.z, (float) cam.look.x,
            (float) cam.look.y, (float) cam.look.z, (float) cam.up.x, (float) cam.up.y, (float) cam.up.z);
        Vec3 forward = cam.look.subtract(cam.eye).normalize();
        Vec3 right = forward.cross(cam.up).normalize();
        ProximaCosmos.Pass pass = new ProximaCosmos.Pass(view, proj, cam.eye, right, right.cross(forward).normalize(), ct / 20.0F);

        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.disableCull();
        try {
            ProximaCosmos.backdropFrame(forward, 0.0);
            ProximaCosmos.backdrop(program, pass, 0.0F, 0.8F);
            scene(program, pass, plan, ring, ct);
        } catch (RuntimeException broken) {
            HalleyAddon.LOG.error("SA-03A Roche's space shots stopped drawing", broken);
        } finally {
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    /** Each space shot's camera (the previz's shot list). */
    private static Camera camera(RochePlan plan, Ring ring, double ct) {
        Vec3 n = ring.n;
        Vec3 dirW = body(plan, RocheShots.FILM_LINE).normalize();
        if (ct < RocheShots.FILM_SURFACE) {
            // 2 (its second half). Earth from orbit: pulling straight out from over the caster's spot until the globe fits
            double q = clamp((ct - RocheShots.FILM_ORBIT) / (RocheShots.FILM_SURFACE - RocheShots.FILM_ORBIT));
            double alt = ProximaCosmos.altitude(q);
            Vec3 eye = SPOT.scale(1.0 + alt).add(EAST.scale(0.06 * alt)).add(NORTH.scale(-0.03 * alt));
            return new Camera(eye, SPOT.scale(1.0 - smooth(q * 1.25)), NORTH, lerp(62.0, 42.0, smooth(q)), 0.0005 + 0.002 * alt, 400.0);
        }
        if (ct < RocheShots.FILM_WIDE) {
            // 3. A world of ice: gliding low over its sunlit plains, Earth a small blue ball just over its horizon
            Vec3 w = body(plan, ct);
            Vec3 toEarth = w.scale(-1.0).normalize();
            Vec3 sun = ProximaCosmos.SUN;
            Vec3 sunSide = safe(sun.subtract(toEarth.scale(sun.dot(toEarth))), n);
            Vec3 across = safe(toEarth.cross(sunSide), EAST);
            double glide = (ct - RocheShots.FILM_SURFACE) / (RocheShots.FILM_WIDE - RocheShots.FILM_SURFACE);
            double turn = Math.toRadians(lerp(-16.0, 16.0, glide));
            Vec3 side = sunSide.scale(Math.cos(turn)).add(across.scale(Math.sin(turn)));
            double rise = Math.toRadians(5.0);
            Vec3 upHere = side.scale(Math.cos(rise)).add(toEarth.scale(Math.sin(rise))).normalize();
            Vec3 eye = w.add(upHere.scale(RochePlan.BODY_RADIUS * 1.012));
            Vec3 along = toEarth.subtract(upHere.scale(toEarth.dot(upHere))).normalize();
            return new Camera(eye, eye.add(along), upHere, 38.0, 0.004, 3000.0);
        }
        if (ct < RocheShots.FILM_LINE) {
            // 4. Bigger than Earth: wide and still, Earth on the left, the Moon small behind, the world sliding in from the right
            // on the Sun's side, so both are seen mostly by day
            Vec3 perp = safe(dirW.cross(n), EAST);
            if (perp.dot(ProximaCosmos.SUN) < 0.0) {
                perp = perp.scale(-1.0);
            }
            Vec3 eye = n.scale(2.5).add(perp.scale(17.0)).add(dirW.scale(-1.5));
            return new Camera(eye, dirW.scale(3.2), n, 42.0, 0.05, 3000.0);
        }
        if (ct < RocheShots.FILM_STRETCH) {
            // 5. The line: from above the ring's plane, looking down on Earth and the line round it; the ice world comes
            //    in from the left (where the next shot keeps it), across the wide frame
            double k = smooth((ct - RocheShots.FILM_LINE) / (RocheShots.FILM_STRETCH - RocheShots.FILM_LINE));
            Vec3 eye = n.scale(lerp(12.5, 11.0, k)).add(dirW.scale(2.4));
            return new Camera(eye, dirW.scale(2.3), safe(dirW.cross(n), EAST), 50.0, 0.05, 3000.0);
        }
        if (ct < RochePlan.UNRAVEL + 18) {
            // 6. Pulled long (2.0.0, Adam: "stretch should be more cinematic"): from behind the world, Earth beyond it, the
            //    camera arcs round to side on while it pushes in, rolling a little; a slow tremor grows as it is pulled;
            //    the last two seconds rush in on its blazing cracks. Then it blows apart in front of the camera: a shake,
            //    a jolt back with the blast, the lens widening
            double k = smooth((ct - RocheShots.FILM_STRETCH) / (RochePlan.UNRAVEL - RocheShots.FILM_STRETCH));
            double rush = smooth((ct - RochePlan.UNRAVEL + 40.0) / 38.0) * (1.0 - smooth((ct - RochePlan.UNRAVEL) / 4.0));
            double blast = smooth((ct - RochePlan.UNRAVEL + 2.0) / 14.0);
            Vec3 w = body(plan, Math.min(ct, RochePlan.UNRAVEL));
            Vec3 toEarth = w.scale(-1.0).normalize();
            Vec3 side = safe(toEarth.cross(n), EAST);
            double arc = Math.toRadians(lerp(-62.0, 4.0, k));
            Vec3 from = side.scale(Math.cos(arc)).add(toEarth.scale(Math.sin(arc))).normalize();
            double dist = lerp(5.6, 3.4, k) - 0.9 * rush + 2.8 * blast;
            Vec3 eye = w.add(from.scale(RochePlan.BODY_RADIUS * dist)).add(n.scale(RochePlan.BODY_RADIUS * lerp(0.9, 0.45, k)));
            // (2026-12-10, Fable: the blast's shake grows with the bigger explosion, half as fast as its size)
            double tremor = (0.01 + 0.05 * k * k) * RochePlan.BODY_RADIUS
                + plan.explosion(ct) * 0.12 * RochePlan.BODY_RADIUS * RochePlan.burstGain(0.5);
            eye = eye.add(n.scale(Math.sin(ct * 2.9) * tremor)).add(toEarth.scale(Math.cos(ct * 3.7) * tremor));
            double roll = Math.toRadians(lerp(-9.0, 3.0, k));
            Vec3 up = n.scale(Math.cos(roll)).add(from.cross(n).scale(Math.sin(roll)));
            return new Camera(eye, w.add(toEarth.scale(RochePlan.BODY_RADIUS * 0.45)), up, 50.0 - 8.0 * rush + 12.0 * blast, 0.03, 3000.0);
        }
        if (ct < RocheShots.FILM_RING) {
            // 7. Unravelling: wide from above, pulling back slowly as the stream grows round Earth
            double k = smooth((ct - RochePlan.UNRAVEL) / (RocheShots.FILM_RING - RochePlan.UNRAVEL));
            Vec3 eye = n.scale(lerp(13.0, 18.5, k)).add(dirW.scale(2.0));
            return new Camera(eye, dirW.scale(0.8), dirW, 50.0, 0.05, 3000.0);
        }
        // 8. A new ring: low from the sunlit side, drifting slowly; the stream closes round Earth
        double k = smooth((ct - RocheShots.FILM_RING) / (RocheShots.FILM_LAND - RocheShots.FILM_RING));
        Vec3 sun = ProximaCosmos.SUN;
        Vec3 flat = safe(sun.subtract(n.scale(sun.dot(n))), ring.u);
        Vec3 across = safe(n.cross(flat), ring.v);
        double a = Math.toRadians(lerp(-12.0, 10.0, k));
        Vec3 eye = flat.scale(Math.cos(a) * 9.0).add(across.scale(Math.sin(a) * 9.0)).add(n.scale(lerp(1.6, 2.2, k)));
        return new Camera(eye, n.scale(-0.4), n, 56.0, 0.05, 3000.0);
    }

    private static void scene(ShaderInstance program, ProximaCosmos.Pass p, RochePlan plan, Ring ring, double ct) {
        // Earth, as in Proxima's film
        ProximaCosmos.textures();
        ProximaCosmos.opaque();
        RenderSystem.setShaderTexture(0, ProximaCosmos.EARTH_DAY);
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        ProximaCosmos.set(program, p, ProximaCosmos.EARTH, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, ProximaCosmos.earthMesh());

        // the Moon, small, behind Earth from the wide shot
        Vec3 perp = safe(body(plan, RocheShots.FILM_LINE).normalize().cross(ring.n), EAST);
        Vec3 moon = perp.scale(-18.0).add(ring.n.scale(-2.2)).add(ring.u.scale(-4.5));
        drawBody(program, p, moon, MOON_RADIUS, null, 1.0, MOON, MOON, 0.0F, 1.0F, 0.0F, 0.0F);

        iceWorld(program, p, plan, ct);

        // Earth's clouds and air over it
        ProximaCosmos.blended();
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        ProximaCosmos.set(program, p, ProximaCosmos.CLOUDS, 0.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, ProximaCosmos.cloudMesh());
        ProximaCosmos.additive();
        ProximaCosmos.set(program, p, ProximaCosmos.AIR, 0.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, ProximaCosmos.airMesh());

        // the Roche limit, drawn round Earth while the world comes up to it; red once its edge touches the line
        if (ct >= RocheShots.FILM_LINE - 10 && ct < RocheShots.FILM_STRETCH) {
            float a = (float) smooth((ct - RocheShots.FILM_LINE + 10) / 24.0);
            boolean touched = ct >= RochePlan.CRACKS;
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.band(b, p, ProximaCosmos.circle(Vec3.ZERO, ring.u, ring.v, RochePlan.LIMIT_RADII, 160), 0.06,
                touched ? 0xFF6A6A : 0x9FD8FF, a, 1.0);
            ProximaCosmos.set(program, p, ProximaCosmos.BAND, 2.6F, 0.0F, 1.6F, 0.0F);
            ProximaCosmos.draw(program, p, b);
        }

        // jets of vapour standing off its near side, bending toward Earth
        if (ct >= RochePlan.GEYSERS && ct < RochePlan.UNRAVEL + 40) {
            Vec3 w = body(plan, ct);
            Vec3 toEarth = w.scale(-1.0).normalize();
            Vec3 side = safe(toEarth.cross(ring.n), EAST);
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            for (int j = 0; j < 7; j++) {
                double grow = smooth((ct - RochePlan.GEYSERS - j * 18.0) / 25.0) * (1.0 - smooth((ct - RochePlan.UNRAVEL - 10.0) / 30.0));
                if (grow <= 0.01) {
                    continue;
                }
                double a = (plan.noise(j, 71, 3) - 0.5) * 2.2;
                double e = (plan.noise(j, 73, 5) - 0.5) * 2.0;
                Vec3 out = toEarth.scale(Math.cos(a) * Math.cos(e)).add(side.scale(Math.sin(a))).add(ring.n.scale(Math.sin(e) * Math.cos(a))).normalize();
                Vec3 base = w.add(out.scale(RochePlan.BODY_RADIUS * plan.stretch(ct) * 0.98));
                Vec3[] line = new Vec3[10];
                for (int s = 0; s < 10; s++) {
                    double k = s / 9.0 * grow;
                    line[s] = base.add(out.scale(RochePlan.BODY_RADIUS * 0.4 * k)).add(toEarth.scale(RochePlan.BODY_RADIUS * 0.22 * k * k));
                }
                ProximaCosmos.band(b, p, line, 0.16 * grow, 0xDDF3FF, (float) (0.5 * grow), 0.5);
            }
            ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.1F, 2.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
        }

        // the faint band of the ring itself, filling in as the stream closes
        double closing = smooth((ct - RochePlan.RING_FROM) / (double) (RochePlan.RING_CLOSED - RochePlan.RING_FROM));
        if (closing > 0.01) {
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            Vec3[] circle = ProximaCosmos.circle(Vec3.ZERO, ring.u, ring.v, ring.radius, 192);
            ProximaCosmos.band(b, p, circle, ring.radius * 0.2, 0x9FB8D6, (float) (0.22 * closing), 1.0);
            ProximaCosmos.band(b, p, circle, ring.radius * 0.07, 0xDCEBFA, (float) (0.25 * closing), 1.0);
            ProximaCosmos.set(program, p, ProximaCosmos.BAND, 0.8F, 1.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
        }

        // its pieces: let go of its near side, carried round Earth to their places on the ring
        if (ct >= RochePlan.PIECES_FROM) {
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            for (int i = 0; i < PIECES + DUST; i++) {
                piece(b, p, plan, ring, ct, i, i >= PIECES);
            }
            ProximaCosmos.set(program, p, ProximaCosmos.GLOW, 1.3F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
        }

        // the explosion (2.0.0, Adam: "explode then all the debris get caught in a ring"): a white-blue flash where it was
        // and a shock ring racing out through the pieces
        // 2026-12-10 (Fable, Adam 12-04 "a bigger explosion ... both 3rd person and cutscene", his click on 12-10: "2x"):
        // RochePlan.BURST_SCALE times as wide (so the shock ring also races out that much faster), fading longer
        // (burstFlash), a little brighter, with sparks. At BURST_SCALE 1 every line here gives the old picture
        double big = RochePlan.burstGain(1.0);
        double boom = plan.burstFlash(ct);
        if (boom > 0.003) {
            Vec3 w = body(plan, RochePlan.UNRAVEL);
            double s = Math.max(0.0, ct - RochePlan.UNRAVEL);
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.glow(b, p, w, RochePlan.BODY_RADIUS * (2.0 + s * 0.12) * big, 0xEAF6FF, (float) boom);
            ProximaCosmos.glow(b, p, w, RochePlan.BODY_RADIUS * (5.0 + s * 0.25) * big, 0x9FD8FF,
                (float) Math.min(1.0, 0.45 * boom * RochePlan.burstGain(0.5)));
            // brighter (the glow is added light, and one glow cannot go past white): the core a second time, and a wide
            // faint halo that lifts the whole frame for a moment. Both have no light at BURST_SCALE 1 (glow draws nothing then)
            ProximaCosmos.glow(b, p, w, RochePlan.BODY_RADIUS * (2.0 + s * 0.12) * big, 0xEAF6FF, (float) (boom * Math.min(1.0, big - 1.0)));
            ProximaCosmos.glow(b, p, w, RochePlan.BODY_RADIUS * (9.0 + s * 0.1) * big, 0x9FD8FF, (float) (0.3 * boom * Math.min(1.0, big - 1.0)));
            sparks(b, p, plan, w, s, boom);
            ProximaCosmos.set(program, p, ProximaCosmos.GLOW, 1.3F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
            BufferBuilder r = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.band(r, p, ProximaCosmos.circle(w, ring.u, ring.v, RochePlan.BODY_RADIUS * (1.2 + s * 0.22) * big, 128),
                (0.05 + 0.004 * s) * big, 0xDCEBFA, (float) Math.min(1.0, 0.8 * boom * RochePlan.burstGain(0.25)), 1.0);
            ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.6F, 1.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, r);
        }
    }

    /**
     * The ice world: pulled long toward Earth, its cracks lit, coming apart patch by patch. How it breaks is only decided here:
     * plates lifting along its glowing cracks belong in a class of their own (client/roche/RochePlates, not made yet), asked
     * from here, with nothing else of the scene knowing.
     */
    private static void iceWorld(ShaderInstance program, ProximaCosmos.Pass p, RochePlan plan, double ct) {
        double intact = plan.intact(ct);
        if (intact > 0.002 && ct >= RochePlan.VISIBLE) {
            Vec3 w = body(plan, ct);
            // its cracks throb harder as it is pulled toward the break
            double throb = 1.0 + 0.45 * smooth((ct - RochePlan.STRETCH_FROM) / (double) (RochePlan.UNRAVEL - RochePlan.STRETCH_FROM))
                * (0.5 + 0.5 * Math.sin(ct * 0.75));
            drawBody(program, p, w, RochePlan.BODY_RADIUS * (0.55 + 0.45 * intact), w.scale(-1.0).normalize(), plan.stretch(ct),
                RocheSky.ICE, RocheSky.CRACKS, (float) (plan.crackGlow(ct) * 1.6 * throb), (float) intact, 1.0F, 1.0F);
        }
    }

    /** One piece (or a grain of dust) where it is at film tick {@code ct}: the same piece as {@link RocheSky} draws. */
    private static void piece(BufferBuilder b, ProximaCosmos.Pass p, RochePlan plan, Ring ring, double ct, int i, boolean dust) {
        float u0 = plan.noise(i, 41, 7);
        float u1 = plan.noise(i, 43, 9);
        float u2 = plan.noise(i, 47, 11);
        double far = Math.abs(u0 * 2.0 - 1.0);
        double release = RochePlan.PIECES_FROM + (RochePlan.PIECES_TO - RochePlan.PIECES_FROM) * (0.8 * Math.pow(far, 0.8) + 0.2 * u2);
        if (dust) {
            release = Math.max(release, RochePlan.RING_FROM - 120.0 + 200.0 * far);
        }
        if (ct < release) {
            return;
        }
        double k = smooth((ct - release) / (50.0 + 110.0 * far));
        // from a spot on the world's near face to its place round the ring: round Earth, never through it
        Vec3 from = body(plan, release);
        Vec3 jitter = new Vec3(u1 - 0.5, u2 - 0.5, u0 - 0.5).scale(RochePlan.BODY_RADIUS * 1.4);
        double angle = (u0 * 2.0 - 1.0) * Math.PI * k;
        double radius = Mth.lerp(k, from.length(), ring.radius * (1.0 + (u2 - 0.5) * 0.25));
        Vec3 at = ring.at(angle, radius, (u1 * 2.0 - 1.0) * ring.radius * 0.09 * k).add(jitter.scale(1.0 - k));
        // the explosion throws the pieces let go near it out first; then they are pulled round into the ring
        // (2026-12-10, Fable: those are thrown further with the bigger explosion. 0.6 of the way, not all of it: thrown
        // 2.2 x 2 body radii, one aimed straight at Earth would reach it)
        double burst = (release >= RochePlan.UNRAVEL - 30 ? 2.2 * RochePlan.burstGain(0.6) : 0.5) * Math.sin(Math.PI * Math.min(1.0, k * 1.6));
        if (jitter.lengthSqr() > 1.0E-9) {
            at = at.add(jitter.normalize().scale(RochePlan.BODY_RADIUS * burst));
        }
        double size = dust ? 0.016 : release < RochePlan.PIECES_FROM + 40 ? 0.07 : 0.025 + 0.04 * u2;
        // lit by the Sun: dim in Earth's shadow
        double lit = 0.35 + 0.65 * smooth((at.normalize().dot(ProximaCosmos.SUN) + 0.25) / 0.4);
        ProximaCosmos.glow(b, p, at, size * 2.0, dust ? 0xBFD4EA : 0xEAF4FF, (float) ((dust ? 0.35 : 0.85) * lit * smooth((ct - release) / 8.0)));
    }

    /**
     * 2026-12-10 (Fable, Adam 12-04 "a bigger explosion", his click on 12-10: "2x"): the bigger explosion's sparks: bright
     * bits thrown out every way from where it broke ({@code w}), quick at first and slowing, gone with the flash
     * ({@code boom}, 0 to 1; {@code s}: ticks since it broke). Only light: they never join the ring (its pieces are the
     * same as before). None at RochePlan.BURST_SCALE 1. The same idea as RocheSky.sparks, in the film's space.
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
            ProximaCosmos.glow(b, p, at, 0.05 + 0.06 * u1, 0xEAF4FF, (float) (boom * (0.5 + 0.5 * u0)));
        }
    }

    /**
     * A lit body (the mode-12 material) drawn as a unit sphere on its own origin: centred on {@code centre}, {@code radius}
     * wide, pulled {@code stretch} times as long along {@code axis} (null: round); the shader's camera put in its own
     * frame, so its lighting and rim are right.
     */
    private static void drawBody(ShaderInstance program, ProximaCosmos.Pass p, Vec3 centre, double radius, @Nullable Vec3 axis,
                                 double stretch, ResourceLocation surface, ResourceLocation glow, float glowGain, float intact, float rim,
                                 float seams) {
        if (bodyMesh == null) {
            bodyMesh = ProximaCosmos.upload(ProximaCosmos.sphere(1.0, 96, 192, 0.0));
        }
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
        ProximaCosmos.Pass here = new ProximaCosmos.Pass(new Matrix4f(p.view()).mul(model), p.proj(), eyeHere, p.right(), p.up(), p.time());
        ProximaCosmos.opaque();
        smooth(surface);
        smooth(glow);
        RenderSystem.setShaderTexture(0, surface);
        RenderSystem.setShaderTexture(1, glow);
        ProximaCosmos.set(program, here, BODY, glowGain, intact, rim, seams);
        ProximaCosmos.draw(program, here, bodyMesh);
    }

    // ---- Helpers. ---------------------------------------------------------------------------------------------------

    /** A texture filtered smoothly (seen close up in the film, the small ice maps would show their texels as blocks). */
    private static void smooth(ResourceLocation image) {
        RenderSystem.bindTexture(Minecraft.getInstance().getTextureManager().getTexture(image).getId());
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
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
