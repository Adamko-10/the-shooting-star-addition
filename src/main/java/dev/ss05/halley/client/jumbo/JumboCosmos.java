package dev.ss05.halley.client.jumbo;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.film.JumboStoryboard;
import dev.ss05.halley.client.proxima.ProximaCmeOrbit;
import dev.ss05.halley.client.proxima.ProximaCosmos;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * <b>FABLE'S FILE.</b> SA-03B JuMBO's film, its space shots (the previz Adam approved on 2026-12-10, the Fable
 * session's {@code RETURN/previz/J1}): a scene of its own drawn over the world while
 * {@link JumboStoryboard#inOrbit} is true, with Proxima's space shader and its Earth (client/proxima/ProximaCosmos),
 * copied in its frame from Roche's film (client/roche/RocheCosmos). The world's camera only waits high over the
 * caster meanwhile.
 * <ul>
 *   <li>3 CLOUD TOPS: high over JuMBO's cloud tops beside its great storm, drifting east and sinking, a dashed ring as
 *       big as Earth standing on the clouds (the HUD writes "EARTH, TO SCALE" over it);</li>
 *   <li>4 THE MARBLE: wide, JuMBO on the right, three-quarter lit, Earth a marble at the left in front of it, four
 *       moons, a slow push (the title card lies low left: nothing but stars there);</li>
 *   <li>5 THE BRAKE: close on Earth, JuMBO filling the frame behind, a slow orbit; Earth's turning (shown sped up)
 *       slows from the BRAKE, its clouds keep going, faint lines of pull run toward JuMBO;</li>
 *   <li>12 TIME LOCK (only if {@link JumboStoryboard#FREEZE_ORBIT}): JuMBO in the middle, Earth small at lower left,
 *       the remote's beam arriving from Earth, JuMBO's colour draining to grey-blue, 60 clock marks ticking on.</li>
 * </ul>
 *
 * <p><b>The frame.</b> Earth sits on the origin, 1 in radius, as in Proxima's and Roche's films. JuMBO is
 * {@link JumboPlan#BODY_RADII} in radius and stands the way the land sees it at the same tick
 * ({@link JumboPlan#direction} from the caster's {@link #SPOT}); its pole and bands are turned as {@link JumboSky}
 * turns them, so from Earth's side its bands lie level. HOW FAR it stands is the land's only at the time lock (49
 * degrees wide, 31 Earth radii from Earth's centre): before that the film draws the extra distance at a tenth
 * ({@link #SQUEEZE}), or Earth and JuMBO would never share a frame with a lens that shows depth. Everything is a
 * function of the film's clock alone.
 *
 * <p><b>What is not the land's.</b> The Sun here is the film's own ({@link #SUN}); JuMBO turns at a quarter of the rate
 * its bands slide in the land's sky ({@link #SPIN}); its moons start from other places than the sky's
 * ({@link #MOON_START}). Each is explained at its constant.
 *
 * <p>2026-12-12 (Fable): written on a PC without The Shooting Star's jars. Compiled with plain javac against NeoForge
 * and RimuLib (no errors in this file); the two new shader modes were compiled and drawn outside the game with this
 * PC's OpenGL driver; the cameras were checked as numbers only (where Earth, JuMBO, the ring and the marks land in the
 * frame). NEVER RUN IN A GAME, and nobody has seen a frame of it there. Every distance, angle, lens, colour and gain
 * below is a first guess.
 */
public final class JumboCosmos {
    private static final ResourceLocation BODY = HalleyAddon.id("textures/jumbo/body.png");
    private static final ResourceLocation STORMS = HalleyAddon.id("textures/jumbo/storms.png");
    /** Luna's own surface, for JuMBO's four moons (the sky's moon.png is a flat 16 x 16 disc: no good on a ball). */
    private static final ResourceLocation MOON = HalleyAddon.id("textures/luna/surface.png");
    /** The shader's materials (proxima_space.fsh): JuMBO's gas, its air seen edge on, and Roche's lit body. */
    private static final int GAS = 20;
    static final int RIM = 22;
    private static final int LIT_BODY = 12;

    /**
     * The caster's spot on Earth, as in Proxima's and Roche's films. 2026-12-18 (round 5): on the Kansas-turned Earth this
     * film and REPEL's draw (ProximaCmeOrbit's meshes), central Kansas once the ground has stopped (see {@link #ground}).
     */
    static final Vec3 SPOT = new Vec3(-0.62, 0.62, 0.48).normalize();
    static final Vec3 EAST = new Vec3(0.0, 1.0, 0.0).cross(SPOT).normalize();
    static final Vec3 NORTH = SPOT.cross(EAST).normalize();
    /**
     * The film's own Sun, as a way in the scene. 2026-12-12 (Fable): in the caster's sky it has just risen, 2 degrees
     * up and 17 south of east, with JuMBO in the west: behind the cameras of shots 4, 5 and 12 and to their left, so
     * JuMBO and Earth are both about three-quarter lit from the upper left, as the previz drew them, and the part of
     * JuMBO seen behind Earth in shot 5 is its day side. The land's Sun is wherever the world's clock has it at the
     * cast, so the two could not agree anyway; ProximaCosmos' own Sun would light JuMBO from behind. A first guess.
     * 2026-12-18 (Fable, round 5; Adam: "make the jumbo model look like it usually does"): open to the package, so REPEL's
     * film (JumboPassCosmos) lights JuMBO, its moons and its rim with this same Sun: one look everywhere.
     */
    static final Vec3 SUN =toScene(new Vec3(Math.cos(Math.toRadians(2.0)) * Math.cos(Math.toRadians(17.0)),
        Math.sin(Math.toRadians(2.0)), Math.cos(Math.toRadians(2.0)) * Math.sin(Math.toRadians(17.0))));
    /** JumboSky's "up" for JuMBO's pole (its frame()), as a way in the scene: the pole is this, squared to our view. */
    private static final Vec3 POLE_HINT = toScene(new Vec3(0.25, 1.0, 0.1).normalize());

    static final double RADIUS = JumboPlan.BODY_RADII;
    /** How far JuMBO stands from the caster at the lock, by how wide the land sees it then (30.1 Earth radii). */
    private static final double LOCK_DISTANCE = seenFrom(JumboPlan.LOCK);
    /**
     * Before the lock, how much of the land's extra distance the film draws. 2026-12-12 (Fable): the land sees JuMBO 5
     * degrees wide at tick 180 (280 Earth radii off) and 12 at 500 (124 off); at those distances Earth "a marble in
     * front of it" and JuMBO "filling the frame behind" (the approved previz) would need a 4-degree lens, which shows
     * no depth at all. At a tenth JuMBO is 55 Earth radii off at 180, 40 at 500 and 30 at the lock, where the film
     * and the land agree exactly. A first guess.
     */
    private static final double SQUEEZE = 0.1;
    /** Where the great storm is in body.png (read off the image: about pixel 97, 97 of 512 x 256). */
    private static final double STORM_U = 0.19;
    private static final double STORM_V = 0.38;
    /**
     * JuMBO's turning, in turns a tick, and how far it has turned at the cast. 2026-12-12 (Fable): a quarter of the
     * 0.00045 JumboSky slides its bands by, the other way round, and a start chosen so that the great storm is in
     * the Sun in shot 3 and faces the camera, lit, in shots 4 and 12 (at the sky's rate it is in the dark in one).
     */
    private static final double SPIN = -0.0001125;
    private static final double TURNED_AT_CAST = 0.359;
    /** The four moons: JumboSky's rings (in JuMBO's radii), speeds (radians a tick) and sizes (in JuMBO's radii). */
    private static final double[] MOON_RING = {1.35, 1.6, 1.95, 2.4};
    private static final double[] MOON_SPEED = {0.0042, 0.0031, 0.0022, 0.0014};
    private static final double[] MOON_SIZE = {0.045, 0.06, 0.04, 0.07};
    /**
     * Where each moon starts on its ring (degrees from the side facing Earth). 2026-12-12 (Fable): not the sky's
     * (m * 1.7 radians). Here Earth lies in the plane of the rings, 31 Earth radii from JuMBO at the lock, and the
     * outer ring is 30: with the sky's start the outer moon stands on top of Earth in shot 12. With these, at the
     * lock two moons stand left of JuMBO and two right, none near Earth.
     */
    private static final double[] MOON_START = {-152.0, 143.6, -0.9, 179.4};
    /**
     * Earth's turning as the film shows it, radians a tick ("shown sped up"; the previz had 0.045). 2026-12-18 (Fable,
     * round 5; Adam: "extend the shot a bit to show the earth slowing down"): 0.035, a turn in 9 s (was 0.02, 16 s), so the
     * slowing from it reads: 0.014 a tick is left at the cut to the land (computed, F-notes.md).
     */
    private static final double EARTH_SPIN = 0.035;
    /** The meridian through the caster's spot that turns with the ground in shot 5 (see {@link #mark}): how wide, what colour. */
    private static final double MERIDIAN_WIDTH = 0.016;
    private static final int MERIDIAN_RGB = 0xFFD9A8;
    /**
     * Where the Earth-size ring's middle is held in shot 3, as shares of the screen's width and height (the previz:
     * 0.33, 0.60): the HUD's label "EARTH, TO SCALE" belongs just above it; the ring is about 0.17 of the height in
     * radius there (JumboFilmHud.SCALE_X / SCALE_Y put the label at 0.33, 0.39: just over its top). On screens wider
     * than 16:9 both stand nearer the middle: see camera(), shot 3.
     */
    public static final float RING_X = 0.33F;
    public static final float RING_Y = 0.60F;
    /** Shot 12: the 60 clock marks tick on over this many ticks (the previz: 44). */
    private static final double MARKS_TICKS = 44.0;
    /** Two points for one straight band (ProximaCosmos.band reads them at once): no array a mark. */
    private static final Vec3[] PAIR = new Vec3[2];
    @Nullable
    private static VertexBuffer bodyMesh;
    @Nullable
    private static VertexBuffer moonMesh;

    private JumboCosmos() {
    }

    /** Whether the film is in its space shots at film tick {@code ct}: the scene covers the world then. */
    public static boolean covers(float ct) {
        return JumboStoryboard.inOrbit(ct);
    }

    // ---- Where things are (Earth radii, Earth on the origin). -------------------------------------------------------

    /** A way in the land's frame (x east, y up, z south, as JumboPlan.direction gives it) as a way in the scene. */
    static Vec3 toScene(Vec3 land) {
        return EAST.scale(land.x).add(SPOT.scale(land.y)).add(NORTH.scale(-land.z));
    }

    /** JuMBO's own clock: it stops dead at the time lock, as in the land's sky. */
    private static double clock(double ct) {
        return Math.min(ct, JumboPlan.LOCK);
    }

    /** How far JuMBO has turned at film tick {@code ct}, in turns. */
    static double turned(double ct) {
        return TURNED_AT_CAST + SPIN * clock(ct);
    }

    /** How frozen it is, 0 to 1: its colour drains over a second and a half from the lock (the previz). */
    private static double frozen(double ct) {
        return smooth((ct - JumboPlan.LOCK) / 30.0);
    }

    /**
     * JuMBO at a film tick: its centre, the way to it from Earth, its pole (squared to that way, as JumboSky does), the
     * way from it toward Earth, and the two ways that finish its frame: {@code side} for its image (near, pole, side
     * are the x, y, z of its sphere) and {@code right}, the right of a camera that looks at it from Earth, pole up.
     */
    record Body(Vec3 centre, Vec3 away, Vec3 pole, Vec3 near, Vec3 side, Vec3 right) {
    }

    /** How far from the caster JuMBO is when the land sees it JumboPlan.width(t) degrees across. */
    private static double seenFrom(double t) {
        return JumboPlan.BODY_RADII / Math.sin(Math.toRadians(Math.max(JumboPlan.width(t), 1.0) * 0.5));
    }

    private static Body body(double ct) {
        double t = clock(ct);
        double distance = LOCK_DISTANCE + (seenFrom(t) - LOCK_DISTANCE) * SQUEEZE;
        return body(JumboPlan.direction(t), distance);
    }

    /** JuMBO this way in the land's sky, this far from the caster's spot. */
    static Body body(Vec3 land, double distance) {
        Vec3 centre = SPOT.add(toScene(land).scale(distance));
        Vec3 away = centre.normalize();
        Vec3 pole = POLE_HINT.subtract(away.scale(POLE_HINT.dot(away))).normalize();
        Vec3 near = away.scale(-1.0);
        return new Body(centre, away, pole, near, near.cross(pole), away.cross(pole));
    }

    /** The way from JuMBO's centre to the spot of its image at (u, v), as ProximaCosmos.sphere maps an image. */
    private static Vec3 onBody(Body b, double u, double v) {
        double phi = u * Math.PI * 2.0;
        double theta = v * Math.PI;
        return b.near.scale(-Math.cos(phi) * Math.sin(theta)).add(b.pole.scale(Math.cos(theta)))
            .add(b.side.scale(Math.sin(phi) * Math.sin(theta)));
    }

    /** The way from JuMBO's centre to its great storm (the shader draws the image turned by the same amount). */
    private static Vec3 storm(Body b, double ct) {
        return onBody(b, STORM_U + turned(ct), STORM_V);
    }

    /** Moon {@code m}'s centre: on its ring near JuMBO's equator, tipped a little, as the sky's rings are. */
    private static Vec3 moon(Body b, double time, int m) {
        double angle = Math.toRadians(MOON_START[m]) + time * MOON_SPEED[m];
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        Vec3 out = b.near.scale(c).add(b.side.scale(s)).add(b.pole.scale(0.18 * s));
        return b.centre.add(out.scale(MOON_RING[m] * RADIUS));
    }

    /**
     * How far Earth has turned by film tick {@code ct} (radians, eastward): steady to the BRAKE, then slowing to a
     * stop at the IMPACT along the plan's own curve of the lurch, stretched over that time. (JumboPlan.lurch itself
     * only runs from tick 544, after the film is back on the land; this is the previz's slowing, and the same shape.
     * If the lurch's curve is ever changed so that it does not start at twice its mean speed, Earth's turning would
     * jump at the BRAKE.) JumboFilmHud.spinLeft (the spin readout) draws the same straight-line slowing on its own: a
     * change to one must be made in the other.
     */
    private static double earthTurn(double ct) {
        if (ct <= JumboPlan.BRAKE) {
            return EARTH_SPIN * ct;
        }
        double braking = JumboPlan.IMPACT - JumboPlan.BRAKE;
        double k = clamp((ct - JumboPlan.BRAKE) / braking);
        return EARTH_SPIN * (JumboPlan.BRAKE
            + braking * 0.5 * JumboPlan.lurch(JumboPlan.LURCH + k * (JumboPlan.IMPACT - JumboPlan.LURCH)));
    }

    /**
     * How far the drawn ground is turned at film tick {@code ct}, on the Kansas-turned Earth (ProximaCmeOrbit.earthMesh):
     * {@link #earthTurn} less where it stops, so it comes to rest at 0, with central Kansas (38.3 N 98.5 W) under
     * {@link #SPOT}. 2026-12-18 (Fable, round 5; Adam: "the repel shouldnt shoot the shockwave from a random spot in the
     * ocean ... and not the ocean"): REPEL's film draws that Earth unturned, and the CME lands on it there, so all three
     * films stand on the same land. Worked out from the constants, so a change to BRAKE or the spin keeps it (it used to
     * stop with China under the spot, and REPEL showed the Azores).
     */
    static double ground(double ct) {
        return earthTurn(ct) - earthTurn(JumboPlan.IMPACT);
    }

    /**
     * Shot 3's ground: the Earth-size ring's middle and the spot on the clouds under it (a way from JuMBO's centre),
     * and the ways "ahead" (north, turned 10 degrees east: the bands run slanting into the distance, not flat across)
     * and "to the right" over the clouds there.
     */
    private record Tops(Vec3 ring, Vec3 foot, Vec3 ahead, Vec3 across) {
    }

    private static Tops tops(Body b, double ct) {
        Vec3 storm = storm(b, ct);
        Vec3 east = b.pole.cross(storm).normalize();
        Vec3 north = storm.cross(east);
        double heading = Math.toRadians(10.0);
        Vec3 ahead = north.scale(Math.cos(heading)).add(east.scale(Math.sin(heading)));
        Vec3 across = east.scale(Math.cos(heading)).subtract(north.scale(Math.sin(heading)));
        // the ring stands 3 Earth radii left of the storm's middle, its lowest point just clear of the clouds
        Vec3 foot = storm.scale(RADIUS).subtract(across.scale(3.0)).normalize();
        return new Tops(b.centre.add(foot.scale(RADIUS + 0.9)), foot, ahead, across);
    }

    // ---- The scene, frame by frame. ---------------------------------------------------------------------------------

    private record Camera(Vec3 eye, Vec3 look, Vec3 up, double fov, double near, double far) {
    }

    /**
     * From StarClientBridge.renderFilmHud, before and outside the film's overlay (UiApi.overlay: letterbox, captions,
     * cards), in window pixels, with its own matrices: the space shots, over everything (only while the film shows).
     * {@code ct} and {@code weight} are the film's clock and how much of the view it holds (JumboFx has no film clock:
     * compat/tss hands them in); {@code partial} is not needed, {@code ct} already carries it.
     */
    public static void render(GuiGraphics graphics, float ct, float weight, float partial) {
        if (!FilmView.shows(FilmView.JUMBO)) {
            return;
        }
        ShaderInstance program = ProximaCosmos.shader();
        if (program == null || Float.isNaN(ct) || !covers(ct) || weight <= 0.5F) {
            return;
        }
        graphics.flush();
        Window window = Minecraft.getInstance().getWindow();
        float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
        Body body = body(ct);
        Camera cam = camera(body, ct, aspect);
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(cam.fov), aspect, (float) cam.near,
            (float) cam.far);
        Matrix4f view = new Matrix4f().lookAt((float) cam.eye.x, (float) cam.eye.y, (float) cam.eye.z,
            (float) cam.look.x, (float) cam.look.y, (float) cam.look.z, (float) cam.up.x, (float) cam.up.y,
            (float) cam.up.z);
        Vec3 forward = cam.look.subtract(cam.eye).normalize();
        Vec3 right = forward.cross(cam.up).normalize();
        ProximaCosmos.Pass pass = new ProximaCosmos.Pass(view, proj, cam.eye, right, right.cross(forward).normalize(),
            ct / 20.0F);

        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.disableCull();
        try {
            ProximaCosmos.backdropFrame(forward, 0.0);
            ProximaCosmos.backdrop(program, pass, 0.0F, 0.8F);
            scene(program, pass, body, ct);
        } catch (RuntimeException broken) {
            HalleyAddon.LOG.error("SA-03B JuMBO's space shots stopped drawing", broken);
        } finally {
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    /** Each space shot's camera (the previz's shot list). Every one moves: the depth is in what slides past what. */
    private static Camera camera(Body b, double ct, double aspect) {
        if (ct < JumboStoryboard.ORBIT_MARBLE) {
            // 3. CLOUD TOPS: 9 Earth radii over the clouds, behind and above the Earth-size ring, looking down past it
            //    at the great storm and on to the curved horizon; drifting to the right (east) and sinking, the ring
            //    held at its place in the frame so the HUD's label stays over it, a narrow lens. (Lower, the horizon
            //    of a world this size is too near: the ring would stand against the sky, not over the clouds.)
            double k = through(ct, JumboStoryboard.FILM_ORBIT, JumboStoryboard.ORBIT_MARBLE);
            Tops tops = tops(b, ct);
            Vec3 over = tops.foot.scale(RADIUS).subtract(tops.ahead.scale(3.9))
                .add(tops.across.scale(lerp(-0.6, 0.6, k))).normalize();
            Vec3 eye = b.centre.add(over.scale(RADIUS + lerp(9.4, 8.4, smooth(k))));
            // solved for 16:9 at most: wider, aim() does not converge (it looks down 65 degrees about `over`). On a
            // wider screen the ring's middle then stands at x = 0.5 + (RING_X - 0.5) * (16/9) / aspect, still at
            // RING_Y; JumboFilmHud moves its label by the same sum.
            Vec3 look = aim(eye, tops.ring, over, RING_X * 2.0 - 1.0, 1.0 - RING_Y * 2.0, 35.0,
                Math.min(aspect, 16.0 / 9.0));
            return new Camera(eye, look, over, 35.0, 0.05, 3000.0);
        }
        if (ct < JumboStoryboard.ORBIT_BRAKE) {
            // 4. THE MARBLE: from beyond Earth, to the right of the line to JuMBO and a little above it: Earth held
            //    at the previz's place (0.27, 0.55 of the frame), JuMBO three-quarter lit on its right, a slow push
            //    that slides Earth across the stars. The lens is 30 degrees, not the previz's 40: at 40 JuMBO, 50
            //    Earth radii behind Earth, would be small, or Earth no marble.
            double k = smooth(through(ct, JumboStoryboard.ORBIT_MARBLE, JumboStoryboard.ORBIT_BRAKE));
            Vec3 eye = stand(b, lerp(40.0, 33.0, k), lerp(32.0, 29.0, k), lerp(7.0, 8.0, k));
            return new Camera(eye, aim(eye, Vec3.ZERO, b.pole, -0.46, -0.10, 30.0, aspect), b.pole, 30.0, 0.5, 3000.0);
        }
        if (ct < JumboStoryboard.FILM_LAND) {
            // 5. THE BRAKE: close on Earth (held left of the middle), JuMBO filling the frame behind it to the upper
            //    right; a slow orbit to the right and up, so JuMBO slides behind Earth. The lens is 22 degrees, not the
            //    previz's 45: JuMBO is 40 Earth radii behind Earth and has to fill the frame.
            double k = through(ct, JumboStoryboard.ORBIT_BRAKE, JumboStoryboard.FILM_LAND);
            Vec3 eye = stand(b, lerp(8.4, 7.4, smooth(k)), lerp(19.0, 27.0, k), lerp(7.0, 10.0, k));
            return new Camera(eye, aim(eye, Vec3.ZERO, b.pole, -0.28, 0.0, 22.0, aspect), b.pole, 22.0, 0.1, 3000.0);
        }
        // 12. TIME LOCK: JuMBO held at the previz's place (0.56, 0.46 of the frame), seen from Earth's side, 16 degrees
        //     to the right of the line from Earth and 8 above it, so Earth is small at lower left and the beam crosses
        //     to JuMBO's face. All but locked off: the previz itself creeps in by a twentieth.
        double k = smooth(through(ct, JumboStoryboard.FREEZE_FROM, JumboStoryboard.FREEZE_TO));
        Vec3 eye = b.centre.add(stand(b, lerp(60.0, 57.0, k), 16.0, 8.0));
        return new Camera(eye, aim(eye, b.centre, b.pole, 0.12, 0.08, 40.0, aspect), b.pole, 40.0, 0.5, 3000.0);
    }

    /**
     * A place {@code distance} out on Earth's side of JuMBO (from Earth's centre in shots 4 and 5, from JuMBO's in
     * shot 12): {@code beta} degrees to the right of the line from JuMBO through Earth, {@code rise} degrees above
     * the plane of JuMBO's equator.
     */
    static Vec3 stand(Body b, double distance, double beta, double rise) {
        double be = Math.toRadians(beta);
        double ri = Math.toRadians(rise);
        return b.near.scale(Math.cos(be) * Math.cos(ri)).add(b.right.scale(Math.sin(be) * Math.cos(ri)))
            .add(b.pole.scale(Math.sin(ri))).scale(distance);
    }

    /**
     * Where to look from {@code eye} so that {@code hold} lands at ({@code nx}, {@code ny}) of the frame (-1 to 1:
     * right and up). Six passes: each takes out most of what the turn of the frame left over in the one before
     * (one pass alone is 0.04 of the height off in shot 3; six are within 0.002). Shot 3 is solved at 16:9 at most
     * (see camera()): at 21:9 and wider it does not converge.
     */
    static Vec3 aim(Vec3 eye, Vec3 hold, Vec3 up, double nx, double ny, double fov, double aspect) {
        double tan = Math.tan(Math.toRadians(fov * 0.5));
        Vec3 to = hold.subtract(eye);
        Vec3 f0 = to.normalize();
        Vec3 r0 = f0.cross(up).normalize();
        Vec3 u0 = r0.cross(f0);
        double wx = nx;
        double wy = ny;
        Vec3 forward = f0;
        for (int i = 0; i < 6; i++) {
            forward = f0.subtract(r0.scale(wx * tan * aspect)).subtract(u0.scale(wy * tan)).normalize();
            Vec3 r = forward.cross(up).normalize();
            Vec3 u = r.cross(forward);
            double depth = to.dot(forward);
            wx += nx - to.dot(r) / depth / (tan * aspect);
            wy += ny - to.dot(u) / depth / tan;
        }
        return eye.add(forward);
    }

    private static void scene(ShaderInstance program, ProximaCosmos.Pass p, Body b, double ct) {
        // Earth, as in Proxima's film, turned as far as it has turned by now. 2026-12-18 (Fable, round 5): on the CME's
        // Kansas-turned meshes (the same sphere and images, turned so the stop leaves Kansas under the spot: ground())
        ProximaCosmos.textures();
        ProximaCosmos.opaque();
        RenderSystem.setShaderTexture(0, ProximaCosmos.EARTH_DAY);
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        double ground = ground(ct);
        ProximaCosmos.Pass land = spun(p, ground);
        set(program, land, ProximaCosmos.EARTH, 1.0F, 0.0F, 0.0F, 0.0F, turnY(SUN, -ground));
        ProximaCosmos.draw(program, land, ProximaCmeOrbit.earthMesh());

        jumbo(program, p, b, ct);
        moons(program, p, b, ct);

        // Earth's clouds, which keep going when the ground slows (the wind the land shots show), and its air
        double sky = EARTH_SPIN * ct - earthTurn(JumboPlan.IMPACT);
        ProximaCosmos.Pass clouds = spun(p, sky);
        ProximaCosmos.blended();
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        set(program, clouds, ProximaCosmos.CLOUDS, 0.0F, 0.0F, 0.0F, 0.0F, turnY(SUN, -sky));
        ProximaCosmos.draw(program, clouds, ProximaCmeOrbit.cloudMesh());
        ProximaCosmos.additive();
        set(program, p, ProximaCosmos.AIR, 0.0F, 0.0F, 0.0F, 0.0F, SUN);
        ProximaCosmos.draw(program, p, ProximaCosmos.airMesh());

        // JuMBO's air seen edge on: a thin line of haze round its limb, on Earth's air shell at JuMBO's size
        ProximaCosmos.Pass shell = placed(p, b.centre, RADIUS);
        set(program, shell, RIM, 1.0F, (float) frozen(ct), 0.0F, 0.0F, SUN);
        ProximaCosmos.draw(program, shell, ProximaCosmos.airMesh());

        if (ct < JumboStoryboard.ORBIT_MARBLE) {
            scaleRing(program, p, b, ct);
        } else if (ct >= JumboStoryboard.ORBIT_BRAKE && ct < JumboStoryboard.FILM_LAND) {
            pull(program, p, b, ct);
            mark(program, p, ct);
        } else if (ct >= JumboStoryboard.FREEZE_FROM) {
            beam(program, p, b, ct);
            marks(program, p, b, ct);
        }
    }

    /**
     * JuMBO: the shader's gas-giant material on a unit sphere turned to its own frame (so the shader's camera and Sun
     * are handed over in that frame). The shader's clock is JuMBO's own, which stops at the lock.
     */
    private static void jumbo(ShaderInstance program, ProximaCosmos.Pass p, Body b, double ct) {
        jumbo(program, p, b, (float) frozen(ct), 1.0F, turned(ct), clock(ct), SUN);
    }

    /**
     * The same, from the numbers themselves (2026-12-16, L1: the film of it passing has its own clock and Sun).
     * {@code detail}: the shader's fine streaks, 1; or from 2 to 3: they are whole, and its colour has come back (2: not yet,
     * 3: all over) from the spot that faces Earth outward. {@code time} in ticks of its own clock.
     */
    static void jumbo(ShaderInstance program, ProximaCosmos.Pass p, Body b, float frozen, float detail, double turned, double time, Vec3 sun) {
        if (bodyMesh == null) {
            bodyMesh = ProximaCosmos.upload(ProximaCosmos.sphere(1.0, 128, 256, 0.0));
        }
        Matrix4f model = new Matrix4f((float) b.near.x, (float) b.near.y, (float) b.near.z, 0.0F,
            (float) b.pole.x, (float) b.pole.y, (float) b.pole.z, 0.0F,
            (float) b.side.x, (float) b.side.y, (float) b.side.z, 0.0F,
            (float) b.centre.x, (float) b.centre.y, (float) b.centre.z, 1.0F).scale((float) RADIUS);
        Vec3 eye = p.eye().subtract(b.centre).scale(1.0 / RADIUS);
        ProximaCosmos.Pass here = new ProximaCosmos.Pass(new Matrix4f(p.view()).mul(model), p.proj(),
            new Vec3(eye.dot(b.near), eye.dot(b.pole), eye.dot(b.side)), p.right(), p.up(), (float) (time / 20.0));
        ProximaCosmos.opaque();
        // seen this close the 512-wide images would show their texels as blocks: smooth here, and put back after, so
        // the land's sky (JumboSky, the same two images) keeps its look
        filter(BODY, GL11.GL_LINEAR);
        filter(STORMS, GL11.GL_LINEAR);
        try {
            RenderSystem.setShaderTexture(0, BODY);
            RenderSystem.setShaderTexture(1, STORMS);
            set(program, here, GAS, 1.0F, frozen, detail, (float) turned,
                new Vec3(sun.dot(b.near), sun.dot(b.pole), sun.dot(b.side)));
            ProximaCosmos.draw(program, here, bodyMesh);
        } finally {
            filter(BODY, GL11.GL_NEAREST);
            filter(STORMS, GL11.GL_NEAREST);
        }
    }

    /** The four moons: small lit balls (Roche's lit-body material), a cold rim on them once JuMBO is frozen. */
    private static void moons(ShaderInstance program, ProximaCosmos.Pass p, Body b, double ct) {
        moons(program, p, b, clock(ct), (float) (0.8 * frozen(ct)), SUN);
    }

    static void moons(ShaderInstance program, ProximaCosmos.Pass p, Body b, double time, float cold, Vec3 sun) {
        if (moonMesh == null) {
            moonMesh = ProximaCosmos.upload(ProximaCosmos.sphere(1.0, 32, 64, 0.0));
        }
        ProximaCosmos.opaque();
        RenderSystem.setShaderTexture(0, MOON);
        RenderSystem.setShaderTexture(1, MOON);
        for (int m = 0; m < MOON_RING.length; m++) {
            ProximaCosmos.Pass here = placed(p, moon(b, time, m), MOON_SIZE[m] * RADIUS);
            set(program, here, LIT_BODY, 0.0F, 1.0F, cold, 0.0F, sun);
            ProximaCosmos.draw(program, here, moonMesh);
        }
    }

    /** Shot 3: a dashed ring as big as Earth, standing on the cloud tops and facing the camera. */
    private static void scaleRing(ShaderInstance program, ProximaCosmos.Pass p, Body b, double ct) {
        // in over a second from 15 ticks into the shot, out over its last half second: as the HUD fades its label
        float a = (float) (0.8 * Math.min(smooth((ct - JumboStoryboard.FILM_ORBIT - 15.0) / 20.0),
            1.0 - smooth((ct - JumboStoryboard.ORBIT_MARBLE + 10.0) / 10.0)));
        if (a <= 0.004F) {
            return;
        }
        BufferBuilder ring = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        Vec3[] round = ProximaCosmos.circle(tops(b, ct).ring, p.right(), p.up(), 1.0, 96);
        ProximaCosmos.band(ring, p, round, 0.07, 0xEBF0FA, a, 1.0);
        // the shader's dashes are a fifth lit: six to an Earth radius, crawling slowly round
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 2.6F, 0.0F, 6.0F, 0.0F);
        ProximaCosmos.draw(program, p, ring);
    }

    /**
     * Shot 5: faint lines of pull from the side of Earth that faces JuMBO, straight toward it: once as steady lines,
     * once as beads running along them toward JuMBO. They come up as the brake begins (the previz: ticks 400 to 450).
     */
    private static void pull(ShaderInstance program, ProximaCosmos.Pass p, Body b, double ct) {
        float a = (float) smooth((ct - (JumboPlan.BRAKE - 40)) / 50.0);
        if (a <= 0.004F) {
            return;
        }
        BufferBuilder lines = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        pullLines(lines, p, b, 0.16F * a);
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, lines);
        BufferBuilder beads = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        pullLines(beads, p, b, 0.4F * a);
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.0F, 0.0F, 1.2F, 0.0F);
        ProximaCosmos.draw(program, p, beads);
    }

    /**
     * Shot 5: a mark that turns with the ground, so the stop is seen against the clouds that keep going (2026-12-18, Fable,
     * round 5; Adam: "extend the shot a bit to show the earth slowing down"). A thin warm great circle through both poles
     * and the caster's spot (central Kansas, where the ground comes to rest under {@link #SPOT}), just over the clouds, and a
     * small glow on the spot itself while it faces the camera. Computed: the spot faces shot 5's camera only from about 320
     * to 410 (the camera stands on the far side of Earth from JuMBO, and the spot faces JuMBO), so the circle is what shows
     * the slowing at the end: some of it is on the face the camera sees at every tick. The far half is hidden by Earth's
     * depth. It comes up over the shot's first second.
     */
    private static void mark(ShaderInstance program, ProximaCosmos.Pass p, double ct) {
        float a = (float) smooth((ct - JumboStoryboard.ORBIT_BRAKE - 4.0) / 20.0);
        if (a <= 0.004F) {
            return;
        }
        // where the spot's ground is now: it reaches SPOT itself as ground() reaches 0
        Vec3 spot = turnY(SPOT, ground(ct));
        Vec3 flat = new Vec3(spot.x, 0.0, spot.z).normalize();
        Vec3 axis = new Vec3(0.0, 1.0, 0.0);
        Vec3[] meridian = ProximaCosmos.circle(Vec3.ZERO, axis, flat, 1.014, 160);
        BufferBuilder line = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.band(line, p, meridian, MERIDIAN_WIDTH, MERIDIAN_RGB, 0.55F * a, 1.0);
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, line);
        // the glow, only while the spot faces the eye (a point on the unit sphere is seen when its dot with the eye is
        // over 1), lifted a tenth toward the eye so the depth test does not cut it
        float facing = (float) clamp((spot.dot(p.eye()) - 1.0) / 0.6);
        if (facing > 0.004F) {
            BufferBuilder glow = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            Vec3 at = spot.add(p.eye().subtract(spot).normalize().scale(0.1));
            ProximaCosmos.glow(glow, p, at, 0.22, MERIDIAN_RGB, 0.8F * a * facing);
            ProximaCosmos.set(program, p, ProximaCosmos.GLOW, 1.2F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, glow);
        }
    }

    private static void pullLines(BufferBuilder out, ProximaCosmos.Pass p, Body b, float alpha) {
        double cone = Math.toRadians(28.0);
        for (int i = 0; i < 9; i++) {
            double round = Math.PI * 2.0 * i / 9.0;
            Vec3 from = b.away.scale(Math.cos(cone)).add(b.right.scale(Math.sin(cone) * Math.cos(round)))
                .add(b.pole.scale(Math.sin(cone) * Math.sin(round))).scale(1.1);
            PAIR[0] = from;
            PAIR[1] = from.add(b.centre.subtract(from).normalize().scale(6.0));
            ProximaCosmos.band(out, p, PAIR, 0.035, 0xFFD2A0, alpha, 1.0);
        }
    }

    /**
     * Shot 12: the remote's beam, from the caster's spot on Earth to the face of JuMBO: a white core in a soft blue
     * sheath, pulses running up it, a glow where it lands; fading to two fifths by the end of the shot (the previz).
     */
    private static void beam(ShaderInstance program, ProximaCosmos.Pass p, Body b, double ct) {
        float a = (float) (1.0 - 0.6 * smooth((ct - (JumboStoryboard.FREEZE_TO - 34)) / 34.0));
        Vec3 lands = b.centre.add(SPOT.subtract(b.centre).normalize().scale(RADIUS));
        PAIR[0] = SPOT;
        PAIR[1] = lands;
        BufferBuilder sheath = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.band(sheath, p, PAIR, 1.5, 0x6FA8FF, 0.45F * a, 1.0);
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.0F, 1.5F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, sheath);
        BufferBuilder core = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.band(core, p, PAIR, 0.45, 0xFFFFFF, a, 1.0);
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 2.2F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, core);
        BufferBuilder ends = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        // lifted one Earth radius toward the eye: centred on the surface, the depth test cut it through its middle
        Vec3 glowAt = lands.add(p.eye().subtract(lands).normalize());
        ProximaCosmos.glow(ends, p, glowAt, 4.0, 0xCFE4FF, 0.7F * a);
        ProximaCosmos.glow(ends, p, SPOT, 0.9, 0xCFE4FF, 0.7F * a);
        ProximaCosmos.set(program, p, ProximaCosmos.GLOW, 1.3F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, ends);
    }

    /**
     * Shot 12: the time lock's ring, ticking on from the top, clockwise as Earth sees it: 60 marks round JuMBO's rim
     * (every fifth a long one) and the thin circle inside them, in JumboSky's colours. The ring faces the eye: the
     * pass's up, squared to the line from the eye to JuMBO, and the right that goes with it. 2026-12-12: facing Earth,
     * as the land's ring does, it lost a third of the circle and parts of marks 36 to 45 behind JuMBO's limb seen from
     * 4.6 to 4.8 JuMBO radii (REVIEW-space S1).
     * 2026-12-12 (Fable, second check): the first fix laid it in the screen's plane (the pass's own up and right).
     * Shot 12 holds JuMBO off the middle, more so on wider screens, so that plane leans against the line of sight:
     * from about 3:1 a part of the thin circle at 1.06 radii went behind the limb again (computed, VERIFY-scene VA1).
     * Squared to the line of sight none of it does up to 5:1; at 16:9 the ring's plane leans by under 5 degrees, which
     * moves a mark by a hundredth of the screen's height at most (computed, unseen).
     */
    private static void marks(ShaderInstance program, ProximaCosmos.Pass p, Body b, double ct) {
        double on = clamp((ct - JumboStoryboard.FREEZE_FROM) / MARKS_TICKS);
        if (on <= 0.0) {
            return;
        }
        // up and right of a ring square to the line from the eye; up x toEye is the camera's right, so mark 0 is still
        // at the top and the marks still run clockwise (the eye is some 58 Earth radii from JuMBO: never a zero vector)
        Vec3 toEye = p.eye().subtract(b.centre).normalize();
        Vec3 up = p.up().subtract(toEye.scale(p.up().dot(toEye))).normalize();
        Vec3 right = up.cross(toEye);
        BufferBuilder marks = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = 0; i < 60; i++) {
            float a = (float) clamp(on * 60.0 - i);
            if (a <= 0.0F) {
                // they tick on in order: none after this one is lit yet
                break;
            }
            double angle = Math.PI * 2.0 * i / 60.0;
            Vec3 out = up.scale(Math.cos(angle)).add(right.scale(Math.sin(angle)));
            boolean hour = i % 5 == 0;
            PAIR[0] = b.centre.add(out.scale(RADIUS * 1.13));
            PAIR[1] = b.centre.add(out.scale(RADIUS * (hour ? 1.24 : 1.19)));
            ProximaCosmos.band(marks, p, PAIR, hour ? 0.42 : 0.24, 0xD8ECFF, a * (hour ? 0.95F : 0.6F), 1.0);
        }
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.8F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, marks);
        BufferBuilder circle = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        Vec3[] round = ProximaCosmos.circle(b.centre, up, right, RADIUS * 1.06, 180);
        ProximaCosmos.band(circle, p, round, 0.12, 0xBFDFFF, (float) (0.5 * on), 1.0);
        ProximaCosmos.set(program, p, ProximaCosmos.BAND, 1.2F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, circle);
    }

    // ---- Helpers. ---------------------------------------------------------------------------------------------------

    /**
     * ProximaCosmos.set, then the Sun as this film has it ({@code sun}: in the frame of what is drawn next; set()
     * always writes Proxima's own, as its backdrop writes its heading there).
     */
    static void set(ShaderInstance program, ProximaCosmos.Pass p, int mode, float a, float b, float c, float d,
                            Vec3 sun) {
        ProximaCosmos.set(program, p, mode, a, b, c, d);
        program.safeGetUniform("SunDir").set((float) sun.x, (float) sun.y, (float) sun.z);
    }

    /** A sphere on the origin turned {@code angle} about Earth's axis: the shader's camera put in its frame. */
    private static ProximaCosmos.Pass spun(ProximaCosmos.Pass p, double angle) {
        Matrix4f view = new Matrix4f(p.view()).rotateY((float) angle);
        return new ProximaCosmos.Pass(view, p.proj(), turnY(p.eye(), -angle), p.right(), p.up(), p.time());
    }

    /** The pass for a unit sphere moved to {@code centre} and made {@code size} in radius (not turned). */
    static ProximaCosmos.Pass placed(ProximaCosmos.Pass p, Vec3 centre, double size) {
        Matrix4f view = new Matrix4f(p.view()).translate((float) centre.x, (float) centre.y, (float) centre.z)
            .scale((float) size);
        Vec3 eye = p.eye().subtract(centre).scale(1.0 / size);
        return new ProximaCosmos.Pass(view, p.proj(), eye, p.right(), p.up(), p.time());
    }

    /** How far through the shot from tick {@code from} to tick {@code to} the film is (0 to 1 inside it). */
    private static double through(double ct, int from, int to) {
        return (ct - from) / (double) (to - from);
    }

    /** {@code v} turned {@code angle} about y, the way Matrix4f.rotateY turns (east on Earth for a positive angle). */
    private static Vec3 turnY(Vec3 v, double angle) {
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        return new Vec3(v.x * c + v.z * s, v.y, v.z * c - v.x * s);
    }

    /** How an image is filtered when drawn ({@code how}: GL_LINEAR smooth, GL_NEAREST the game's own blocks). */
    private static void filter(ResourceLocation image, int how) {
        RenderSystem.bindTexture(Minecraft.getInstance().getTextureManager().getTexture(image).getId());
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, how);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, how);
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
