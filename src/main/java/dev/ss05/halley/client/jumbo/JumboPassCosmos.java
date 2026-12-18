package dev.ss05.halley.client.jumbo;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboPass;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.film.JumboPassStoryboard;
import dev.ss05.halley.client.proxima.ProximaCmeOrbit;
import dev.ss05.halley.client.proxima.ProximaCosmos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * <b>FABLE'S FILE.</b> The three space shots of LET IT PASS's film (2026-12-16, task L1): its time coming back, the wave
 * running over the Earth with the clouds shoved ahead of it into a ring round a bald spot, and JuMBO sent off. The same
 * scene, scale and materials as JuMBO's main film ({@link JumboCosmos}: Earth 1 in radius on the origin, the caster's spot at
 * {@code SPOT}); Earth's clouds have a material of their own here (proxima_space.fsh, mode 23). {@code s} is world ticks
 * since L was pressed.
 */
public final class JumboPassCosmos {
    /** The shader's materials: Earth's clouds with the push at work on them, and (JumboCosmos) JuMBO's air seen edge on. */
    private static final int PUSHED_CLOUDS = 23;
    /**
     * The film's Sun: high over the spot, so that the bald spot is in full day (the main film's has just risen there),
     * and from the east, so JuMBO, off to the west, shows Earth more than half of its day side.
     */
    private static final Vec3 SUN = JumboCosmos.EAST.scale(0.72).add(JumboCosmos.SPOT.scale(0.72)).add(JumboCosmos.NORTH.scale(-0.25))
        .normalize();
    /**
     * The Sun JuMBO, its moons and its rim are lit by here: the arrival film's (JumboCosmos.SUN). 2026-12-18 (Fable, round 5;
     * Adam: "make the jumbo model look like it usually does cuz it lowk looks different in the shot where u use repel"): with
     * {@link #SUN} only 36 % of the face shot 2 sees was lit, its lower half dark with the night side's red cells; with this
     * one 79 % (computed, F-notes.md), as the arrival film and the world sky show it. Earth, its clouds and air keep
     * {@link #SUN}, which keeps the bald spot in full day. The two are 41 degrees apart: in shot 7's wide frame Earth and
     * JuMBO are lit from somewhat different ways (computed, unseen).
     */
    private static final Vec3 GIANT_SUN = JumboCosmos.SUN;
    /** How much of the land's extra distance the film draws (the main film's trick, less of it: here it should go far). */
    private static final double SQUEEZE = 0.45;
    private static final Vec3[] PAIR = new Vec3[2];

    private JumboPassCosmos() {
    }

    /** How far JuMBO is drawn from Earth, in Earth radii (30 as it is held). */
    static double distance(double s) {
        double held = seen(0.0);
        return held + (seen(s) - held) * SQUEEZE;
    }

    private static double seen(double s) {
        return JumboPlan.BODY_RADII / Math.sin(Math.toRadians(JumboPass.width(s) * 0.5));
    }

    /** The wave over the Earth: how far it has run from the spot, in radians, at this tick. */
    private static double wave(double s) {
        return 0.05 + (s - (JumboPass.SPACE_WAVE - 2)) * 0.0165;
    }

    /** The bald spot's radius on Earth as the film shows it, in radians (far bigger than the land's, to be seen at all). */
    private static double hole(double s) {
        return 0.03 + 0.33 * (1.0 - Math.exp(-(s - (JumboPass.SPACE_WAVE - 2)) / 30.0));
    }

    private record Camera(Vec3 eye, Vec3 look, Vec3 up, double fov) {
    }

    /** From StarClientBridge.renderPassHud, under the film's captions. */
    public static void render(GuiGraphics graphics, float s, float weight) {
        ShaderInstance program = ProximaCosmos.shader();
        if (program == null || !JumboPassStoryboard.inSpace(s) || weight <= 0.5F || !FilmView.shows(FilmView.JUMBO)) {
            return;
        }
        graphics.flush();
        Window window = Minecraft.getInstance().getWindow();
        float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
        JumboCosmos.Body body = JumboCosmos.body(JumboPass.direction(s), distance(s));
        Camera cam = camera(body, s, aspect);
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(cam.fov), aspect, 0.05F, 3000.0F);
        Matrix4f view = new Matrix4f().lookAt((float) cam.eye.x, (float) cam.eye.y, (float) cam.eye.z, (float) cam.look.x,
            (float) cam.look.y, (float) cam.look.z, (float) cam.up.x, (float) cam.up.y, (float) cam.up.z);
        Vec3 forward = cam.look.subtract(cam.eye).normalize();
        Vec3 right = forward.cross(cam.up).normalize();
        ProximaCosmos.Pass pass = new ProximaCosmos.Pass(view, proj, cam.eye, right, right.cross(forward).normalize(), s / 20.0F);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.disableCull();
        try {
            ProximaCosmos.backdropFrame(forward, 0.0);
            ProximaCosmos.backdrop(program, pass, 0.0F, 0.8F);
            scene(program, pass, body, s, forward);
        } catch (RuntimeException broken) {
            HalleyAddon.LOG.error("REPEL's space shots stopped drawing", broken);
        } finally {
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    private static Camera camera(JumboCosmos.Body b, double s, double aspect) {
        if (s < JumboPass.WINDUP) {
            // 2. TIME RETURNS: from behind Earth, a slow push in: Earth small on the left, JuMBO whole with its ring of marks.
            double k = JumboPass.smooth((s - JumboPass.SPACE_THAW) / (JumboPass.WINDUP - JumboPass.SPACE_THAW));
            Vec3 eye = JumboCosmos.stand(b, lerp(k, 11.5, 9.6), 27.0, 11.0);
            return new Camera(eye, JumboCosmos.aim(eye, b.centre(), b.pole(), 0.22, 0.0, 52.0, aspect), b.pole(), 52.0);
        }
        Vec3 spot = JumboCosmos.SPOT;
        Vec3 east = JumboCosmos.EAST;
        Vec3 north = JumboCosmos.NORTH;
        if (s < JumboPass.SPACE_SENT) {
            // 6. SEEN FROM SPACE: over the spot, a little to its south-east, drifting back as the wave runs out.
            double k = JumboPass.smooth((s - JumboPass.SPACE_WAVE) / (JumboPass.SPACE_SENT - JumboPass.SPACE_WAVE));
            Vec3 eye = spot.scale(lerp(k, 2.05, 3.0)).add(east.scale(lerp(k, 0.5, 0.95))).add(north.scale(lerp(k, -0.7, -1.0)));
            Vec3 look = spot.scale(lerp(k, 1.0, 0.82)).add(east.scale(lerp(k, 0.02, 0.1))).add(north.scale(-0.06));
            return new Camera(eye, look, north.add(east.scale(-0.25)).normalize(), 44.0);
        }
        // 7. SENT OFF: wide, from the side: Earth with its bald spot at one edge, JuMBO leaving at the other.
        double k = JumboPass.smooth((s - JumboPass.SPACE_SENT) / (JumboPass.DAY - JumboPass.SPACE_SENT));
        Vec3 away = b.away();
        Vec3 over = spot.subtract(away.scale(spot.dot(away))).normalize();
        // (they stand 73 degrees apart, or the bald spot would be round the edge: see round() for what the lens does to them)
        Vec3 eye = away.scale(-0.30).add(over.scale(0.85)).add(away.cross(over).scale(0.43)).normalize().scale(lerp(k, 4.6, 5.3));
        Vec3 toEarth = eye.scale(-1.0).normalize();
        Vec3 toJumbo = b.centre().subtract(eye).normalize();
        Vec3 forward = toEarth.add(toJumbo).normalize();
        Vec3 up = toJumbo.subtract(toEarth).normalize().cross(forward).normalize();
        return new Camera(eye, eye.add(forward), up, 65.0);
    }

    /**
     * The pass with the ball at {@code centre} squeezed just as much as a wide lens draws it out, away from the picture's
     * middle, so that it is round (in the first two test runs both planets were eggs in shot 7). Only where it is drawn is
     * moved: its light is worked out from the round one.
     */
    private static ProximaCosmos.Pass round(ProximaCosmos.Pass p, Vec3 centre, Vec3 forward) {
        Vec3 sight = centre.subtract(p.eye()).normalize();
        double cos = sight.dot(forward);
        Vec3 side = forward.subtract(sight.scale(cos));
        if (cos < 0.5 || side.lengthSqr() < 1.0E-6) {
            return p;
        }
        Vec3 d = side.normalize();
        float q = (float) (cos - 1.0);
        float x = (float) d.x;
        float y = (float) d.y;
        float z = (float) d.z;
        Matrix4f squeeze = new Matrix4f(1.0F + q * x * x, q * x * y, q * x * z, 0.0F, q * x * y, 1.0F + q * y * y, q * y * z, 0.0F,
            q * x * z, q * y * z, 1.0F + q * z * z, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F);
        Matrix4f view = new Matrix4f(p.view()).translate((float) centre.x, (float) centre.y, (float) centre.z).mul(squeeze)
            .translate((float) -centre.x, (float) -centre.y, (float) -centre.z);
        return new ProximaCosmos.Pass(view, p.proj(), p.eye(), p.right(), p.up(), p.time());
    }

    private static void scene(ShaderInstance program, ProximaCosmos.Pass p, JumboCosmos.Body b, double s, Vec3 forward) {
        ProximaCosmos.Pass earth = round(p, Vec3.ZERO, forward);
        ProximaCosmos.Pass giant = round(p, b.centre(), forward);
        boolean pushed = s >= JumboPass.PUSH;
        ProximaCosmos.textures();
        ProximaCosmos.opaque();
        RenderSystem.setShaderTexture(0, ProximaCosmos.EARTH_DAY);
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        // 2026-12-18 (Fable, round 5; Adam: "pick any spot just not a random one pls and not the ocean"): the CME's
        // Kansas-turned Earth, not turned again, so the spot (the beam, the glow, the push in mode 23) is central Kansas,
        // 38.3 N 98.5 W, where the arrival film's Earth also stops (JumboCosmos.ground). The mesh is turned, not the view:
        // mode 23 compares the mesh's own positions with its fixed push centre
        JumboCosmos.set(program, earth, ProximaCosmos.EARTH, 1.0F, 0.0F, 0.0F, 0.0F, SUN);
        ProximaCosmos.draw(program, earth, ProximaCmeOrbit.earthMesh());

        // its colour floods back from the spot the beam had held (the side that faces Earth); its own clock starts again
        double thaw = JumboPass.thawed(s);
        double time = JumboPlan.LOCK + JumboPass.motion(s);
        JumboCosmos.jumbo(program, giant, b, thaw >= 1.0 ? 0.0F : 1.0F, thaw >= 1.0 ? 1.0F : (float) (2.0 + thaw),
            JumboCosmos.turned(JumboPlan.LOCK) - 0.0001125 * JumboPass.motion(s), time, GIANT_SUN);
        JumboCosmos.moons(program, giant, b, time, (float) (0.8 * (1.0 - thaw)), GIANT_SUN);

        ProximaCosmos.blended();
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        if (pushed) {
            float strength = (float) (1.3 * (1.0 - JumboPass.smooth((s - 330.0) / 34.0)));
            JumboCosmos.set(program, earth, PUSHED_CLOUDS, (float) hole(s), (float) wave(s), strength,
                (float) (0.5 * Math.exp(-(s - JumboPass.SPACE_WAVE) / 16.0)), SUN);
        } else {
            JumboCosmos.set(program, earth, ProximaCosmos.CLOUDS, 0.0F, 0.0F, 0.0F, 0.0F, SUN);
        }
        ProximaCosmos.draw(program, earth, ProximaCmeOrbit.cloudMesh());
        ProximaCosmos.additive();
        JumboCosmos.set(program, earth, ProximaCosmos.AIR, 0.0F, 0.0F, 0.0F, 0.0F, SUN);
        ProximaCosmos.draw(program, earth, ProximaCosmos.airMesh());
        ProximaCosmos.Pass shell = JumboCosmos.placed(giant, b.centre(), JumboCosmos.RADIUS);
        JumboCosmos.set(program, shell, JumboCosmos.RIM, 1.0F, (float) (1.0 - thaw), 0.0F, 0.0F, GIANT_SUN);
        ProximaCosmos.draw(program, shell, ProximaCosmos.airMesh());

        Vec3 toEye = p.eye().subtract(b.centre()).normalize();
        Vec3 up = p.up().subtract(toEye.scale(p.up().dot(toEye))).normalize();
        Vec3 right = up.cross(toEye);
        if (!pushed) {
            marks(program, p, b, up, right, s);
        } else {
            // the ring the push knocked out of it, still spreading
            double since = s - JumboPass.PUSH;
            float a = (float) (0.8 * (1.0 - JumboPass.smooth((s - 290.0) / 40.0)));
            BufferBuilder ring = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.band(ring, p, ProximaCosmos.circle(b.centre(), up, right, JumboCosmos.RADIUS * (1.1 + 0.035 * since), 180),
                0.5 + 0.012 * since, 0xFFE2AE, a, 1.0);
            ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.4F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, ring);
            if (s < JumboPass.SPACE_SENT) {
                beam(program, p, b, (float) (1.0 - JumboPass.smooth((s - 250.0) / 22.0)), s);
            }
        }
    }

    /** The time lock's marks running round JuMBO: one lit, with a tail, then so fast that they are only a ring. */
    private static void marks(ShaderInstance program, ProximaCosmos.Pass p, JumboCosmos.Body b, Vec3 up, Vec3 right, double s) {
        int head = JumboPass.steps(s);
        float blur = (float) JumboPass.blur(s);
        BufferBuilder marks = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = 0; i < 60; i++) {
            double angle = Math.PI * 2.0 * i / 60.0;
            Vec3 out = up.scale(Math.cos(angle)).add(right.scale(Math.sin(angle)));
            boolean hour = i % 5 == 0;
            float tail = head == 0 ? 0.0F : Math.max(0.0F, 1.0F - Math.floorMod(head - i, 60) / 14.0F);
            PAIR[0] = b.centre().add(out.scale(JumboCosmos.RADIUS * 1.13));
            PAIR[1] = b.centre().add(out.scale(JumboCosmos.RADIUS * (hour ? 1.24 : 1.19)));
            ProximaCosmos.band(marks, p, PAIR, (hour ? 0.42 : 0.24) * (1.0 + 0.8 * tail), tail > 0.5F ? 0xFFFFFF : 0xD8ECFF,
                Math.min(1.0F, ((hour ? 0.95F : 0.6F) * 0.7F + tail) * (1.0F - 0.7F * blur)), 1.0);
        }
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.8F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, marks);
        BufferBuilder ring = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.band(ring, p, ProximaCosmos.circle(b.centre(), up, right, JumboCosmos.RADIUS * 1.06, 180), 0.12, 0xBFDFFF, 0.5F, 1.0);
        if (blur > 0.01F) {
            ProximaCosmos.band(ring, p, ProximaCosmos.circle(b.centre(), up, right, JumboCosmos.RADIUS * 1.185, 180), 2.4, 0xDCE9FF,
                0.75F * blur, 1.0);
        }
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.2F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, ring);
    }

    /** The push's beam, leaving the spot: gold round a white core, and the glow where it stands on the Earth. */
    private static void beam(ShaderInstance program, ProximaCosmos.Pass p, JumboCosmos.Body b, float a, double s) {
        if (a <= 0.004F) {
            return;
        }
        PAIR[0] = JumboCosmos.SPOT;
        PAIR[1] = b.centre().add(JumboCosmos.SPOT.subtract(b.centre()).normalize().scale(JumboCosmos.RADIUS));
        BufferBuilder sheath = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.band(sheath, p, PAIR, 0.075, 0xFFB35C, 0.6F * a, 1.0);
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.2F, 1.5F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, sheath);
        BufferBuilder core = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.band(core, p, PAIR, 0.024, 0xFFFFFF, a, 1.0);
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 2.2F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, core);
        BufferBuilder glow = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        Vec3 at = JumboCosmos.SPOT.add(p.eye().subtract(JumboCosmos.SPOT).normalize().scale(0.1));
        ProximaCosmos.glow(glow, p, at, 0.35 + 0.25 * JumboPass.smooth((s - JumboPass.SPACE_WAVE) / 20.0), 0xFFE9C4, 0.7F * a);
        ProximaCosmos.set(program, p, ProximaCosmos.GLOW, 1.2F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, glow);
    }

    private static double lerp(double k, double a, double b) {
        return a + (b - a) * k;
    }
}
