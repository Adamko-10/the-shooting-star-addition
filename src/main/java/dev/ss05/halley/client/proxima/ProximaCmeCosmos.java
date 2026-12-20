package dev.ss05.halley.client.proxima;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.ProximaCmeClock;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.HalleyClientConfig;
import java.util.function.Consumer;
import java.util.function.DoubleUnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.lwjgl.opengl.GL11;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME's film far from Earth (2026-12-17, task C3, second round: Adam's yes to {@code RETURN/previz/C2b}),
 * from the film's first sight of Proxima ({@link ProximaCmeClock#STAR}) to the gate ({@link ProximaCmeClock#GATE}), on either clock: the
 * long film skims the star, goes up inside the sphere and out through its iris; the short one zooms in on the sphere already being wound.
 * Then the windup ("wind and snap", his pick), the implosion that goes into the shot (2026-12-17: "taking all of the energy and putting it
 * into the blast"), the shot, the relay (long only) and the ride to Earth.
 *
 * <p>Adam, after the first jar: "it has to look identical to the SA-04A one". So the sphere is SA-04A's own: {@link ProximaCosmos}' 980
 * panels, prominences, rings, satellites, lens tiles, glows and backdrop, read from it and drawn with its own shader ({@code proxima_space}),
 * whose additions for this film (the strained seams, the dark inside, the star squeezed in its vertex shader, finer granules close to) are
 * all nothing when their Param is 0, as SA-04A sends them. Over it, in the same shader: the twelve field lines wound and snapped, the
 * ribbons of light spiralling into the one point, the sparks. What the CME adds besides (the rings of shock, the point, the shell of the
 * bounce, the light falling in, the relay lens) is {@code cme_deep}'s.
 *
 * <p>2026-12-17 (Fable, C3, round 3; Adam: "make the travelling way more identical to the original", "it should come from the gate just like
 * the original but obv a bigger beam"): the arrival is SA-04A's own drift past the star, joined into the winding (short) or the surface
 * (long); the film rides beside the shot as SA-04A's does. The stars streak only in SA-04A's backdrop.
 *
 * <p>2026-12-18 (Fable, C3, round 4; Adam picked "A piece of the star" for "the whole shot", and "i liked the old one u did" for the firing):
 * what flies is no beam any more. It tears out of the lens in CME 4's heavy discharge (the thick white-pink blast, its helix, the tiles thrown,
 * the rings, the muzzle glow, the shake), which thins into it within about a second; it leaves slowly and gains SA-04A's speed, and
 * the film rides beside it. Long: the relay catches it, glows and throws it on.
 * 2026-12-18 (round 5; Adam picked "Helix" on CME 7): what flies is the helix ({@link ProximaCmeShapes#helix}, three ribbons of light wound
 * like a drill, the one model in every scene); the discharge's twin helix tightens into its ribbons and its sheaths turn to their pink; at the
 * relay it winds flat onto the lens's near face and is thrown on, unwinding, from the far face.
 *
 * <p>The previz's {@code sphere.js} ({@code drawSphere}), {@code cameras.js} ({@code cmeDeep}, {@code deepCam}, the space branch of
 * {@code filmFrame}) and {@code cme.js} (the deep-space objects), in its units (the star's radius is 1, the shell's 1.55, the lens 2.35
 * out along {@link #AX}, the relay 120) and its seconds (ticks / 20). The windup's curves are {@link ProximaCmeClock}'s. The screen's
 * flashes, pinch, ripple and impact frames are {@link ProximaCmeFx}'s.
 */
public final class ProximaCmeCosmos {
    // what the CME adds (cme_deep.fsh); SA-04A's sphere is drawn with proxima_space, as ProximaCosmos' materials
    private static final int GLOW = 3;
    private static final int BAND = 4;
    private static final int ARCH = 5;
    private static final int TILE = 11;
    private static final int FRAME = 12;
    /** 2026-12-18 (Fable, C3, round 4): CME 4's sheaths of the discharge, back for the firing ("i liked the old one u did"). */
    private static final int BEAM = 14;
    private static final int INFALL = 15;
    private static final int SHOCK = 16;
    private static final int DARKEN = 19;

    private static final Vec3 X = new Vec3(1.0, 0.0, 0.0);
    private static final Vec3 Y = new Vec3(0.0, 1.0, 0.0);
    private static final Vec3 Z = new Vec3(0.0, 0.0, 1.0);
    /** The way the sphere's iris looks (SA-04A's); the mass leaves along it. */
    private static final Vec3 AX = new Vec3(0.55, 0.32, 4.6).normalize();
    private static final Vec3 AXU = AX.cross(Y).normalize();
    private static final Vec3 AXV = AXU.cross(AX).normalize();
    /** Y turned onto {@link #AX} (the previz's AXQ: the relay's tiles, the helix): where X and Z go. */
    private static final Vec3 QX = turn(Y, AX, X);
    private static final Vec3 QZ = turn(Y, AX, Z);
    /** Z turned onto {@link #AX} (AXQZ: the relay's frame): where X and Y go. */
    private static final Vec3 ZX = turn(Z, AX, X);
    private static final Vec3 ZY = turn(Z, AX, Y);
    /** The cap round the axis that opens as the iris (radians from it), as SA-04A's. */
    private static final double CAP = 0.62;
    private static final double LENS_AT = 2.35;
    private static final Vec3 LENS_C = AX.scale(LENS_AT);
    private static final double RELAY = 120.0;
    private static final Vec3 RELAY_C = AX.scale(RELAY);
    /** SA-04A's shot: how fast its head flies (scene units a second); the mass gets there (round 4). */
    private static final double SPEED = 26.0;
    /**
     * 2026-12-18 (Fable, C3, round 4): the coronal mass. Its radius flying: as SA-04A's riding camera sees it (about 2 away, lens 52) it is a
     * fifth of the picture high. It leaves the lens slowly, gaining SA-04A's speed over about {@link #HEAVY} seconds, then makes up the way
     * it lost over the next two (so the long film's relay still catches it on its tick).
     */
    // (2026-12-19, Adam on CME 8: "make it larger": 0.3, was 0.2)
    private static final double MASS = 0.3;
    private static final double HEAVY = 1.0;
    /** Its radius as it tears out of the lens, white-hot, before it swells to {@link #MASS}. */
    private static final double MASS_BORN = 0.05;
    /** CME 4's heavy discharge through the lens (cme_deep's mode 14): gone this long (seconds) after the shot. */
    private static final double DISCHARGE = 1.2;
    /**
     * The helix's pink (ProximaCmeShapes.HELIX_PINK), which the discharge's wake turns into as it closes up into its ribbons (2026-12-18, round 5:
     * it was round 4's orange tail; Adam: no piece of the star, no orange).
     */
    private static final int TAIL_PINK = ProximaCmeShapes.HELIX_PINK;
    /** SA-04A's drift in past the star at the arrival lasts this long (seconds), and is then blended into the next shot over {@link #SETTLE}. */
    private static final double DRIFT = 2.4;
    private static final double SETTLE = 1.2;
    /** Where the two rings stand to wind the star: this far out, this far along the axis each way. */
    private static final double WIND_R = 2.22;
    private static final double WIND_Z = 0.66;
    private static final int LINES = ProximaCmeClock.LINES;
    /** Each half of a field line is drawn through this many steps (the previz's 140: no one sees the difference, Java's frame does). */
    private static final int LINE_STEPS = 80;
    private static final int RIBBONS = 18;
    private static final int RIBBON_STEPS = 56;
    /** A field line at rest, (out from the axis, along it): the star, through the iris, the first ring, the waist, the second ring, the far pole. */
    private static final double[] LINE_Z = {0.94, 1.58, 1.72, WIND_Z, 0.0, -WIND_Z, -1.72, -1.58, -0.94};
    // SA-04A's two rings (ProximaCosmos.proxima): radius, Minecraft's turns, band width, lamp width and dashes, how fast the satellites
    // drift, and which end of the star each winds
    private static final double[] RING_R = {2.25, 2.6};
    private static final double[] RING_AX = {1.25, 1.9};
    private static final double[] RING_AY = {0.2, -0.5};
    private static final double[] RING_AZ = {0.0, 0.4};
    private static final double[] RING_WIDTH = {0.028, 0.018};
    private static final double[] RING_LAMP = {0.03, 0.02};
    private static final float[] RING_DASH = {90.0F, 140.0F};
    private static final double[] RING_DRIFT = {0.08, -0.05};
    private static final double[] RING_SIDE = {1.0, -1.0};
    /** The long film's surface shot: its way over the star, and its heading. */
    private static final Vec3 SKIM = AXU.scale(0.94).add(AXV.scale(0.34)).normalize();
    private static final Vec3 SKIM_F = AX.cross(SKIM).normalize();

    // the previz's sprite colours were sRGB hex, which three.js turns to linear light (for cme_deep, which grades its own pixels); what
    // proxima_space draws takes its colours as they are, as SA-04A's
    private static final int WHITE = 0xFFFFFF;
    private static final int RAY = linear(0xFFD8C4);
    private static final int RELAY_LIGHT = linear(0xFFE2D0);
    private static final float[] LINE_BODY = new float[3];
    private static final float[] LINE_CORE = new float[3];
    private static final float[] RIBBON_BODY = {1.0F, 0.40F, 0.30F};
    private static final float[] RIBBON_CORE = {1.0F, 0.88F, 0.80F};

    // SA-04A's panels, with what this film needs of each: its middle, the way out, how far from the axis, three numbers of its own (the
    // previz's rng(1234)) and the jolt that tears it off the sphere's belt (-1: it holds)
    private static final Vec3[] PANEL_C;
    private static final Vec3[] PANEL_N;
    private static final double[] PANEL_ANGLE;
    private static final double[][] PANEL_R;
    private static final int[] PANEL_TORN;
    // SA-04A's lens tiles, with each one's distance from the lens's middle and two numbers of its own (the previz's hash2 of its place)
    private static final double[] TILE_RAD;
    private static final double[] TILE_Q;
    private static final double[] TILE_Q2;

    /** Each relay tile's six corners, as directions round its axis (the previz's hexagonal prism, turned by AXQ). */
    private static final double[][] HEX = new double[6][3];
    /** One tile's twelve corners this frame. */
    private static final double[][] CORNER = new double[12][3];
    private static final Lens RELAY_LENS;
    private static final Strip HALF_A = new Strip(LINE_STEPS + 1);
    private static final Strip HALF_B = new Strip(LINE_STEPS + 1);
    private static final Strip[] RIBBON = new Strip[RIBBONS];
    private static final double[] RUN = new double[RIBBONS];
    private static final double[] POINT = new double[3];

    @Nullable
    private static ShaderInstance shader;
    /** How many ticks before the scene its still shapes start being built, one a frame (meshAhead). */
    private static final int AHEAD = 40;
    @Nullable
    private static VertexBuffer starMesh;
    @Nullable
    private static VertexBuffer shockMesh;
    @Nullable
    private static VertexBuffer infallMesh;
    @Nullable
    private static VertexBuffer relayFrameMesh;
    @Nullable
    private static VertexBuffer archMesh;
    /** Set once it has failed: it said so in the log and draws nothing more this session. */
    private static boolean broken;
    /** This frame's: the camera's heading, how much the white flashes are toned down. */
    private static Vec3 heading = Z;
    private static double flashes = 1.0;

    private ProximaCmeCosmos() {
    }

    public static void setShader(@Nullable ShaderInstance loaded) {
        shader = loaded;
    }

    /** Whether the film on clock {@code at} is out there at its tick {@code ct}. */
    public static boolean covers(ProximaCmeClock at, float ct) {
        return ct >= at.STAR && ct < at.GATE;
    }

    /** The HUD's PROXIMA · OUTPUT at film tick {@code ct}: the star's light over SA-04A's own (1 = 100 %; the previz's DY.out). */
    public static double output(ProximaCmeClock at, double ct) {
        return starLight(at, ct) / 2.2;
    }

    /** From the film's overlay pass, under its captions; {@code ct}: the film's tick, {@code weight}: how much of the view it holds. */
    public static void render(GuiGraphics graphics, ProximaCmeFx fx, float ct, float weight) {
        ShaderInstance program = shader;
        ShaderInstance space = ProximaCosmos.shader();
        ProximaCmeClock at = fx.plan.at;
        if (program != null && space != null && !broken && ct >= at.STAR - AHEAD && ct < at.STAR) {
            // 2026-12-17 (Fable, C3 review): the still shapes a frame at a time in the last two seconds before the scene, so that the
            // frame it appears in does not stall on building them all (some 30 to 80 ms on the first cast of a session)
            try {
                meshAhead(at.extended);
            } catch (RuntimeException failed) {
                broken = true;
                HalleyAddon.LOG.error("SA-04B Proxima CME's film far from Earth stopped drawing, and stays off until the game restarts", failed);
            }
        }
        if (program == null || space == null || broken || Float.isNaN(ct) || !covers(at, ct) || weight <= 0.5F
            || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return;
        }
        // whatever the overlay pass has drawn so far goes first, then the scene covers it
        graphics.flush();
        Sec s = Sec.of(at);
        double t = ct / 20.0;
        Shot shot = shot(s, t);
        Window window = Minecraft.getInstance().getWindow();
        float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
        Vec3 forward = shot.look.subtract(shot.eye).normalize();
        Vec3 right = forward.cross(shot.up);
        if (right.lengthSqr() < 1.0E-10) {
            right = forward.cross(Math.abs(forward.y) < 0.9 ? Y : X);
        }
        right = right.normalize();
        Vec3 up = right.cross(forward).normalize();
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(shot.fov), aspect, (float) shot.near, 9000.0F);
        Matrix4f view = new Matrix4f().lookAt((float) shot.eye.x, (float) shot.eye.y, (float) shot.eye.z, (float) shot.look.x,
            (float) shot.look.y, (float) shot.look.z, (float) up.x, (float) up.y, (float) up.z);
        ProximaCosmos.Pass pass = new ProximaCosmos.Pass(view, proj, shot.eye, right, up, (float) t);
        heading = forward;
        flashes = HalleyClientConfig.worldFlashes() ? 1.0 : 1.0 / 3.0;

        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.disableCull();
        try {
            // (any not built ahead, as when the film is joined late)
            boolean built;
            do {
                built = meshAhead(s.longCut);
            } while (!built);
            scene(program, space, pass, shot, s, t);
        } catch (RuntimeException failed) {
            broken = true;
            HalleyAddon.LOG.error("SA-04B Proxima CME's film far from Earth stopped drawing, and stays off until the game restarts", failed);
        } finally {
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    // ---- The clock in seconds. ---------------------------------------------------------------------------------------------

    /** A clock's moments in seconds (the previz counts so), and its windup's curves taken in seconds. */
    private static final class Sec {
        private static final Sec SHORT = new Sec(ProximaCmeClock.SHORT);
        private static final Sec LONG = new Sec(ProximaCmeClock.LONG);

        final ProximaCmeClock at;
        final boolean longCut;
        final double arrive;
        final double climb;
        final double inside;
        final double iris;
        final double out;
        final double rings;
        final double jolt0;
        final double hold;
        final double snap;
        final double implosion;
        final double point;
        final double bounce;
        final double fire;
        final double ride;
        final double relayShot;
        final double relayHit;
        final double leaveRelay;
        /** Long: when the mass reaches the relay ({@link #reach}), and when the relay throws it on. */
        final double relayIn;
        final double relayOut;
        final double[] jolts;
        final double[] snaps;
        final double[] snapOf;

        private Sec(ProximaCmeClock at) {
            this.at = at;
            this.longCut = at.extended;
            this.arrive = at.STAR / 20.0;
            this.climb = at.CLIMB / 20.0;
            this.inside = at.INSIDE / 20.0;
            this.iris = at.IRIS / 20.0;
            this.out = at.OUT / 20.0;
            this.rings = at.RINGS / 20.0;
            this.jolt0 = at.JOLT0 / 20.0;
            this.hold = at.HOLD / 20.0;
            this.snap = at.SNAP / 20.0;
            this.implosion = at.IMPLOSION / 20.0;
            this.point = at.POINT / 20.0;
            this.bounce = at.BOUNCE / 20.0;
            this.fire = at.FIRE / 20.0;
            this.ride = at.RIDE / 20.0;
            this.relayShot = at.RELAY_SHOT / 20.0;
            this.relayHit = at.RELAY_HIT / 20.0;
            this.leaveRelay = at.LEAVE_RELAY / 20.0;
            this.relayIn = this.fire + reachedIn(RELAY - LENS_AT);
            this.relayOut = this.relayHit + 0.4;
            this.jolts = new double[at.jolts()];
            for (int i = 0; i < this.jolts.length; i++) {
                this.jolts[i] = at.jolt(i) / 20.0;
            }
            this.snaps = new double[LINES];
            this.snapOf = new double[LINES];
            for (int i = 0; i < LINES; i++) {
                this.snaps[i] = at.snap(i) / 20.0;
                this.snapOf[i] = at.snapOf(i) / 20.0;
            }
        }

        static Sec of(ProximaCmeClock at) {
            return at.extended ? LONG : SHORT;
        }

        double kick(double t) {
            return this.at.kick(t * 20.0);
        }
    }

    // ---- The cameras. -----------------------------------------------------------------------------------------------------

    /** One camera pose; each goes on past its own shot's ends, so that one can be blended into the next ({@link #join}). */
    private record Pose(Vec3 pos, Vec3 look, double fov, Vec3 up) {
        Pose(Vec3 pos, Vec3 look, double fov) {
            this(pos, look, fov, Y);
        }
    }

    /** This frame's camera (shaken), its near plane, the exposure, and how far SA-04A's backdrop draws its stars out into streaks. */
    private record Shot(Vec3 eye, Vec3 look, Vec3 up, double fov, double near, double exposure, double starWarp) {
    }

    /** The space branch of the previz's filmFrame: the camera, its shake, the exposure as the star caves in, the stars in streaks. */
    private static Shot shot(Sec s, double t) {
        ProximaCmeClock at = s.at;
        double ct = t * 20.0;
        Pose p = deepCam(s, t);
        double cv = at.cave(ct);
        double b = t - s.bounce;
        double shake = 0.030 * Math.min(1.0, at.kick(ct)) * smooth((t - s.jolt0 + 0.5) / 4.0) + 0.006 * at.strain(ct)
            + 0.06 * Math.min(1.4, at.snapKick(ct));
        // 2026-12-17 (Fable, C3, round 3): SA-04A's drift in is still; the winding's jolts shake the camera only as it joins the winding
        shake *= settled(s, t);
        double exposure = 1.0;
        if (t >= s.implosion && t < s.fire) {
            shake += b <= 0.0 ? 0.05 * ProximaCmePlan.ramp(t, s.implosion, s.point) * (t < s.point ? 1.0 : 0.0) : 0.24 * Math.exp(-b / 0.3);
            exposure = b <= 0.0 ? lerp(1.0, 0.62, cv) : 1.0;
        }
        // SA-04A's warp: out of the transit's streaks within the first 0.3 of the drift in, then 0.3 while riding beside the shot
        double starWarp = 1.0 - smooth((t - s.arrive) / DRIFT / 0.3);
        if (t >= s.fire) {
            shake += 0.12 * ProximaCmePlan.pulse(t, s.fire, 0.5) + 0.03 * ProximaCmePlan.pulse(t, s.relayHit, 0.5);
            starWarp = 0.3 * riding(s, t);
        }
        Vec3 eye = p.pos;
        if (shake > 1.0E-5) {
            eye = eye.add(new Vec3(Math.sin(t * 61.0), Math.sin(t * 47.0 + 1.0), Math.sin(t * 53.0 + 2.0)).scale(shake));
        }
        double near = t < s.out ? 0.0015 : t < s.fire + 4.0 ? 0.02 : 0.05;
        return new Shot(eye, p.look, p.up, p.fov, near, exposure, starWarp);
    }

    /** How far the arrival's drift has been joined into the next shot (the winding or the surface), 0 to 1. */
    private static double settled(Sec s, double t) {
        return ease5((t - s.arrive - DRIFT + SETTLE / 2.0) / SETTLE);
    }

    /** How much of the camera is riding beside the shot (SA-04A's), 0 to 1: the joins of {@link #deepCam} after the shot. */
    private static double riding(Sec s, double t) {
        double on = ease5((t - s.ride + 0.4) / 1.0);
        if (!s.longCut) {
            return on;
        }
        if (t < s.leaveRelay - 0.4) {
            return on * (1.0 - ease5((t - s.relayShot + 0.6) / 1.4));
        }
        return ease5((t - s.leaveRelay + 0.4) / 1.3);
    }

    /** The whole trip out there as one shot (the previz's deepCam): each part blended into the next, no bare cut. */
    private static Pose deepCam(Sec s, double t) {
        if (t >= s.fire) {
            // 2026-12-17 (Fable, C3, round 3): the shot leaving the lens, then SA-04A's riding camera beside its head (long: to the relay,
            // the relay itself, then beside the next one)
            Pose firing = join(side(), fire(s, t), sramp(t, s.fire, s.fire + 0.4));
            Pose riding = join(firing, rideBeside(head(s, t), smooth((t - s.ride) / 0.4)), ease5((t - s.ride + 0.4) / 1.0));
            if (!s.longCut) {
                return riding;
            }
            if (t < s.leaveRelay - 0.4) {
                // (2026-12-18, first run of round 3: only as the mass gets there; started earlier, the camera overtook it and it was out of the picture)
                return join(riding, relay(s, t), ease5((t - s.relayIn + 0.3) / 0.9));
            }
            return join(relay(s, t), rideBeside(onward(s, t), smooth((t - s.leaveRelay) / 0.4)), ease5((t - s.leaveRelay + 0.4) / 1.3));
        }
        if (!s.longCut) {
            if (t < s.hold - 0.4) {
                return join(drift(s, t), wind(s, t), settled(s, t));
            }
            if (t < s.snap) {
                return join(wind(s, t), hold(s, t), ease5((t - s.hold + 0.4) / 2.0));
            }
        }
        if (t < s.climb) {
            return join(drift(s, t), skim(s, t), settled(s, t));
        }
        if (t < s.inside + 1.0) {
            return join(climb(s, t), inside(s, t), ease5((t - s.inside + 1.2) / 2.2));
        }
        if (t < s.rings + 0.6) {
            return join(inside(s, t), out(s, t), ease5((t - s.iris + 0.4) / 2.2));
        }
        if (t < s.snap) {
            return join(wind(s, t), hold(s, t), ease5((t - s.hold + 0.4) / 2.4));
        }
        if (t < s.implosion) {
            return join(hold(s, t), snapped(s, t), out3((t - s.snap) / 0.7));
        }
        if (t < s.bounce) {
            return join(snapped(s, t), near(), smooth(ProximaCmePlan.ramp(t, s.implosion, s.point + 0.2)));
        }
        // 2026-12-17 (Fable, C3 review): the previz's curve, scaled to land exactly on side() at FIRE (it stopped at 0.989 and jumped the rest)
        return join(near(), side(), Math.min(1.0, (1.0 - Math.exp(-(t - s.bounce) / 0.22)) / (1.0 - Math.exp(-(s.fire - s.bounce) / 0.22))));
    }

    /** A place round the sphere: so many degrees off its axis, so far out, a little over it. */
    private static Vec3 about(double degrees, double distance, double over) {
        double a = Math.toRadians(degrees);
        return AX.scale(Math.cos(a) * distance).add(AXU.scale(Math.sin(a) * distance)).add(AXV.scale(over));
    }

    /**
     * The arrival, on both clocks: SA-04A's own (ProximaCosmos.render's SPACE..IRIS branch), out of the warp, slowing to a wide drift past the
     * star in its shell, over {@link #DRIFT} seconds from STAR.
     */
    private static Pose drift(Sec s, double t) {
        double e = Mth.clamp((t - s.arrive) / DRIFT, 0.0, 1.0);
        double in = 1.0 - Math.pow(1.0 - e, 3.0);
        double a = lerp(-0.35, 0.15, smooth(e));
        double r = lerp(46.0, 7.2, in);
        return new Pose(new Vec3(Math.sin(a) * r, lerp(5.0, 1.0, in), Math.cos(a) * r), Vec3.ZERO, lerp(40.0, 36.0, e));
    }

    private static Vec3 skimUp(double q) {
        return SKIM.add(SKIM_F.scale(lerp(0.0, 0.34, q))).normalize();
    }

    private static Vec3 skimAhead(Vec3 up) {
        return SKIM_F.subtract(up.scale(SKIM_F.dot(up))).normalize();
    }

    /** Long: low over the star, under the arches (from the end of SA-04A's drift in). */
    private static Pose skim(Sec s, double t) {
        double from = s.arrive + DRIFT;
        double q = Mth.clamp((t - from) / (s.climb - from), 0.0, 1.0);
        Vec3 up = skimUp(q);
        Vec3 pos = up.scale(lerp(1.045, 1.03, smooth(q)));
        return new Pose(pos, pos.add(skimAhead(up)).subtract(up.scale(0.16)), 62.0, up);
    }

    /** Long: up off it, the inside of the sphere opening above. */
    private static Pose climb(Sec s, double t) {
        double q = smooth((t - s.climb) / (s.inside - s.climb));
        Vec3 up = skimUp(1.0);
        Vec3 ahead = skimAhead(up);
        Vec3 pos = up.scale(lerp(1.03, 1.30, q));
        return new Pose(pos, pos.add(ahead.scale(lerp(1.0, 0.6, q))).add(up.scale(lerp(-0.16, -0.5, q))), lerp(62.0, 74.0, q), up);
    }

    /** Long: between the star and the wall, round toward the iris. */
    private static Pose inside(Sec s, double t) {
        double a = lerp(1.45, 0.55, ease5((t - s.inside + 0.8) / 5.6));
        Vec3 side = SKIM.subtract(AX.scale(SKIM.dot(AX))).normalize();
        Vec3 up = AX.scale(Math.cos(a)).add(side.scale(Math.sin(a)));
        Vec3 ahead = AX.scale(Math.sin(a)).subtract(side.scale(Math.cos(a)));
        Vec3 pos = up.scale(1.27);
        return new Pose(pos, pos.add(ahead).add(up.scale(lerp(-0.22, -0.05, smooth((t - s.inside) / 4.0)))), 84.0, up);
    }

    /** Long: backwards out through the iris, the star in front all the way; then the whole sphere and its rings. */
    private static Pose out(Sec s, double t) {
        double q = ease5((t - s.out + 1.3) / 5.6);
        Pose w = wind(s, Math.max(t, s.rings));
        return new Pose(AX.scale(1.40).lerp(w.pos, q), Vec3.ZERO, lerp(84.0, w.fov, smooth(q * 1.5)), AXV.lerp(Y, smooth(q)).normalize());
    }

    /** The winding: slowly round it, closing in, shoved by every jolt. */
    private static Pose wind(Sec s, double t) {
        double q = ease5((t - s.rings) / (s.hold - s.rings));
        double d = lerp(7.3, 5.9, q) - 0.10 * s.kick(t);
        return new Pose(about(lerp(24.0, 74.0, q), d, lerp(1.1, 1.9, q)), Vec3.ZERO, 40.0);
    }

    /** Held at full tension: in close, to the star's pinched waist through the torn belt. */
    private static Pose hold(Sec s, double t) {
        double q = smooth((t - s.hold) / (s.snap - s.hold));
        return new Pose(about(lerp(84.0, 92.0, q), lerp(4.6, 3.75, q), lerp(1.2, 0.8, q)), AX.scale(lerp(0.05, 0.0, q)), 44.0);
    }

    /** The snapping: thrown back by the first, a little further by each. */
    private static Pose snapped(Sec s, double t) {
        double back = 0.0;
        for (double j : s.snaps) {
            back += t < j ? 0.0 : 1.0 - Math.exp(-(t - j) / 0.12);
        }
        back /= LINES;
        return new Pose(about(lerp(80.0, 41.0, back), lerp(5.2, 6.5, back), lerp(1.0, 1.3, back)), Vec3.ZERO, lerp(44.0, 48.0, back));
    }

    private static Pose near() {
        return new Pose(about(38.0, 3.9, 0.9), Vec3.ZERO, 40.0);
    }

    private static Pose side() {
        return new Pose(AX.scale(5.0).add(AXU.scale(4.3)).add(AXV.scale(1.3)), Vec3.ZERO, 48.0);
    }

    /** CME 4's side-on look at the shot (2026-12-18, round 4: it leans after the mass a little as it pulls away, so that it stays in the picture). */
    private static Pose fire(Sec s, double t) {
        double along = Math.max(lerp(1.0, 4.2, sramp(t, s.fire, s.fire + 1.6)), 0.6 * (LENS_AT + reach(t - s.fire)));
        return new Pose(side().pos, AX.scale(along), 52.0);
    }

    /**
     * How far the mass has gone from the lens {@code f} seconds after the shot (2026-12-18, Fable, C3, round 4): heavy, it gains SA-04A's speed
     * over about {@link #HEAVY} seconds; from 1.2 to 3.2 s it makes up what that lost, and from there flies at SA-04A's speed exactly.
     */
    private static double reach(double f) {
        if (f <= 0.0) {
            return 0.0;
        }
        return SPEED * (f - HEAVY * (1.0 - Math.exp(-f / HEAVY)) + HEAVY * sramp(f, 1.2, 3.2));
    }

    /** How long after the shot the mass has come {@code way} (scene units) from the lens. */
    private static double reachedIn(double way) {
        double lo = 0.0;
        double hi = 60.0;
        for (int i = 0; i < 60; i++) {
            double mid = 0.5 * (lo + hi);
            if (reach(mid) < way) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return hi;
    }

    /** The mass's middle: out of the lens (long: caught by the relay). */
    private static Vec3 head(Sec s, double t) {
        double reach = reach(t - s.fire);
        return LENS_C.add(AX.scale(s.longCut ? Math.min(reach, RELAY - LENS_AT) : reach));
    }

    /** Long: the mass thrown on from the relay, heavy again. */
    private static Vec3 onward(Sec s, double t) {
        return RELAY_C.add(AX.scale(reach(t - s.relayOut)));
    }

    /**
     * The helix this frame (2026-12-18, Fable, C3, round 5; round 4's coronal mass before it): its middle, radius, how bright (1 flying, about 2
     * white-hot), how much of its length, how far wound into a ring (ProximaCmeShapes.helix); null before the shot. It flies along {@link #AX}.
     */
    private record Mass(Vec3 centre, double size, double bright, double tail, double coil) {
    }

    /** Long: how far before (caught) and after (thrown on) the relay's tiles its coil lies, so that no ribbon cuts through them (half a tile 0.017). */
    private static final double RELAY_GAP = 0.09;

    @Nullable
    private static Mass mass(Sec s, double t) {
        double f = t - s.fire;
        if (f < 0.0) {
            return null;
        }
        // torn out of the lens small and white-hot (bright about 2), swelling to its flying size as it leaves; never longer than the way it has
        // come, so that none of it reaches back into the lens
        double size = lerp(MASS_BORN, MASS, out3(f / 0.9));
        double bright = 1.35 + 0.85 * Math.exp(-f / 0.5);
        double tail = Math.min(sramp(f, 0.05, 1.0), (reach(f) + size) / (ProximaCmeShapes.HELIX_LEN * size));
        if (!s.longCut || t < s.relayIn) {
            Vec3 at = head(s, t);
            if (s.longCut) {
                // (round 5: its head stops at the tiles, not its middle: the round 4 ball sat in the tile plane)
                at = LENS_C.add(AX.scale(Math.min(at.subtract(LENS_C).dot(AX), RELAY - LENS_AT - RELAY_GAP - size)));
            }
            return new Mass(at, size, bright, tail, 0.0);
        }
        if (t < s.relayOut) {
            // caught in the relay (round 5): wound flat onto the lens's near face, glowing brighter until it is thrown on
            double held = sramp(t, s.relayIn, s.relayOut);
            double coil = smooth((t - s.relayIn) / 0.15);
            double r = MASS * lerp(1.0, 0.85, coil);
            return new Mass(RELAY_C.subtract(AX.scale(RELAY_GAP + r * (1.0 - coil))), r, 1.35 + 0.65 * held, lerp(tail, 0.2, coil), coil);
        }
        // thrown on from the far face: it unwinds over 0.3 s, never longer than the way it has come from the tiles
        double on = t - s.relayOut;
        double r = MASS * lerp(0.85, 1.0, out3(on / 0.4));
        double gone = RELAY_GAP + reach(on);
        return new Mass(onward(s, t).add(AX.scale(RELAY_GAP)), r, 1.35 + 0.65 * Math.exp(-on / 0.5),
            Math.max(0.05, Math.min(sramp(on, 0.0, 0.8), gone / (ProximaCmeShapes.HELIX_LEN * r))), 1.0 - smooth(on / 0.3));
    }

    /**
     * SA-04A's riding camera (ProximaCosmos.render, its shot): alongside the head as it flies, from 2.6 to 1.7 behind it ({@code k} 0 to 1),
     * 0.9 to the side, 0.35 up, looking just ahead of it, the lens 62 to 52.
     */
    private static Pose rideBeside(Vec3 head, double k) {
        Vec3 eye = head.subtract(AX.scale(lerp(2.6, 1.7, k))).add(AXU.scale(0.9)).add(AXV.scale(0.35));
        return new Pose(eye, head.add(AX.scale(0.6)), lerp(62.0, 52.0, k));
    }

    /** Long: the relay lens, hit. */
    private static Pose relay(Sec s, double t) {
        double e = smooth((t - s.relayShot) / 2.6);
        return new Pose(RELAY_C.add(AXU.scale(lerp(5.6, 4.6, e))).add(AXV.scale(1.4)).add(AX.scale(lerp(-3.6, -2.6, e))), RELAY_C.add(AX.scale(0.6)), 44.0);
    }

    /** From one moving pose to another, {@code k} of the way: place, way (turned the short way round) and lens together. */
    private static Pose join(Pose a, Pose b, double k) {
        if (k <= 0.0) {
            return a;
        }
        if (k >= 1.0) {
            return b;
        }
        Quaterniond q = facing(a).slerp(facing(b), k, new Quaterniond());
        Vec3 pos = a.pos.lerp(b.pos, k);
        return new Pose(pos, pos.add(rotate(q, new Vec3(0.0, 0.0, -10.0))), lerp(a.fov, b.fov, k), rotate(q, Y));
    }

    /** The turn of a camera at {@code p} (three.js's lookAt: its z away from what it looks at). */
    private static Quaterniond facing(Pose p) {
        Vec3 z = p.pos.subtract(p.look);
        z = z.lengthSqr() < 1.0E-20 ? Z : z.normalize();
        Vec3 x = p.up.cross(z);
        if (x.lengthSqr() < 1.0E-20) {
            z = (Math.abs(p.up.z) > 0.999 ? z.add(1.0E-4, 0.0, 0.0) : z.add(0.0, 0.0, 1.0E-4)).normalize();
            x = p.up.cross(z);
        }
        x = x.normalize();
        return basis(x, z.cross(x), z);
    }

    // ---- The scene. -------------------------------------------------------------------------------------------------------

    private static void scene(ShaderInstance program, ShaderInstance space, ProximaCosmos.Pass p, Shot shot, Sec s, double t) {
        ProximaCmeClock at = s.at;
        double ct = t * 20.0;
        double cv = at.cave(ct);
        double b = t - s.bounce;
        boolean past = b >= 0.0;
        double relit = at.relit(ct);
        // the charge in the lens: the point arriving, the shot, then cooling
        double charge = past ? 1.1 * smooth((t - s.fire + 0.5) / 0.45) * (1.0 - 0.75 * sramp(t, s.fire + 0.8, s.fire + 4.0)) : 0.0;

        // the deep sky: SA-04A's backdrop, its stars drawn out while the film rides beside the mass
        ProximaCosmos.backdropFrame(heading, shot.starWarp);
        ProximaCosmos.backdrop(space, p, 1.0F, 1.0F);
        // the sphere and all round it only while the camera is near (the previz's 40)
        // 2026-12-17 (Fable, C3 review): and from the first frame of the arrival, where the camera starts some 46 out (SA-04A's drift in):
        // else the star and its glows popped in from nothing a few ticks after the scene (SA-04A's film shows it from the start)
        boolean near = p.eye().length() < 40.0 || t < s.arrive + DRIFT;
        Ring[] rings = near ? new Ring[] {ringNow(0, s, t), ringNow(1, s, t)} : null;
        Mass mass = mass(s, t);

        // ---- solid things ----
        ProximaCosmos.opaque();
        if (near) {
            star(space, p, at, ct, cv, b, relit);
            panels(space, p, s, t, cv, b, relit);
            ringsAndSatellites(space, p, rings, t);
            tiles(space, p, s, t, b, charge);
        }
        if (s.longCut) {
            double heat = sramp(t, s.relayHit, s.relayHit + 0.9);
            BufferBuilder bb = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            relayTiles(bb);
            use(program, p, TILE, (float) heat, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, bb);
            use(program, p, FRAME, (float) (heat * 0.8), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, relayFrameMesh);
        }
        // (2026-12-18, round 5: the helix has no solid body; it is all light, in fired())

        // ---- light, added on: SA-04A's ----
        if (near) {
            ProximaCosmos.additive();
            sphereLight(space, p, rings, s, t, cv, b, relit, charge);
            lines(space, p, s, t);
        }
        // ---- the CME's ----
        light();
        cmeLight(program, p, s, t, cv, b, mass);
        // ---- the mass's own light (proxima_space) ----
        fired(space, p, s, t, mass);
        light();

        // ---- over everything ----
        RenderSystem.disableDepthTest();
        if (near) {
            ProximaCosmos.additive();
            RenderSystem.disableDepthTest();
            ribbons(space, p, s, t, cv);
            sparks(space, p, s, t);
            light();
            RenderSystem.disableDepthTest();
        }
        point(program, p, s, t, cv);
        if (shot.exposure < 0.999) {
            // the light falling in: the whole picture darkens with the cave (the previz's exposure, as the screen shows it)
            RenderSystem.blendFunc(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.SRC_COLOR);
            BufferBuilder bb = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            put(bb, -1.0, -1.0, 0.0, 0.0F, 0.0F, 0.0, 0.0, 1.0);
            put(bb, 1.0, -1.0, 0.0, 1.0F, 0.0F, 0.0, 0.0, 1.0);
            put(bb, 1.0, 1.0, 0.0, 1.0F, 1.0F, 0.0, 0.0, 1.0);
            put(bb, -1.0, 1.0, 0.0, 0.0F, 1.0F, 0.0, 0.0, 1.0);
            use(program, p, DARKEN, (float) Math.pow(shot.exposure, 0.45), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, bb);
        }
    }

    /** How bright the star is (proxima_space's Param.x; SA-04A's 2.2): boiling harder as it is wound, out in the implosion, then relit. */
    private static double starLight(ProximaCmeClock at, double ct) {
        double b = (ct - at.BOUNCE) / 20.0;
        if (b >= 0.0) {
            return lerp(0.42, 2.2, at.relit(ct)) + 1.6 * Math.exp(-b / 0.10);
        }
        double sq = at.squeeze(ct);
        return 2.2 * (1.0 + 0.5 * sq + 0.35 * at.kick(ct) * (sq > 0.01 ? 1.0 : 0.0) + 0.6 * at.snapKick(ct)) * (1.0 - 0.6 * at.cave(ct));
    }

    /** SA-04A's star, squeezed at its waist by the windup, caving into a point, left an ember by the shot and coming back. */
    private static void star(ShaderInstance space, ProximaCosmos.Pass p, ProximaCmeClock at, double ct, double cv, double b, double relit) {
        double size = b >= 0.0 ? lerp(0.34, 0.82, relit) * out3(b / 0.25) : 1.0 - 0.985 * cv;
        ProximaCosmos.Pass star = scaled(p, Vec3.ZERO, Math.max(0.004, size));
        ProximaCosmos.set(space, star, ProximaCosmos.STAR, (float) starLight(at, ct), star.time(), (float) (at.squeeze(ct) * (1.0 - cv)), 1.0F);
        // the squeeze's axis (the star has no other use for SunDir)
        space.safeGetUniform("SunDir").set((float) AX.x, (float) AX.y, (float) AX.z);
        ProximaCosmos.draw(space, star, starMesh);
    }

    /** The sphere under the spring: thin at its waist (less than the star), a little longer. */
    private static Vec3 squashed(Vec3 p, double w) {
        double z = p.dot(AX);
        return p.subtract(AX.scale(z)).scale(1.0 - 0.27 * w * Math.exp(-z * z / 0.55)).add(AX.scale(z * (1.0 + 0.09 * w)));
    }

    /**
     * SA-04A's panels, its iris opening from the middle out (SA-04A's own rule); then strained: the seams open, plates buckle at the waist,
     * each jolt and each snap shakes them, the belt is torn off jolt by jolt; the bounce throws them, a tenth for good.
     */
    private static void panels(ShaderInstance space, ProximaCosmos.Pass p, Sec s, double t, double cv, double b, double relit) {
        ProximaCmeClock at = s.at;
        double ct = t * 20.0;
        boolean past = b >= 0.0;
        double open = sramp(t, s.iris, s.iris + 1.7);
        double sq = at.squeeze(ct);
        double strain = at.strain(ct);
        double kick = at.kick(ct);
        double snap = at.snapKick(ct);
        double leak = past ? 1.3 * Math.exp(-b / 0.14) + 0.25 * relit
            : (0.55 * sq + 0.35 * strain + 0.5 * kick * smooth(sq * 4.0) + 0.9 * snap) * (1.0 - cv);
        double thrown = past ? 0.6 * (1.0 - Math.exp(-b / 0.06)) * Math.exp(-b / 0.45) : 0.0;
        float[][] bary = {{1.0F, 0.0F}, {0.0F, 1.0F}, {0.0F, 0.0F}};
        BufferBuilder bb = ProximaCosmos.begin(VertexFormat.Mode.TRIANGLES);
        for (int i = 0; i < ProximaCosmos.PANELS.length; i++) {
            double angle = PANEL_ANGLE[i];
            double o = angle < CAP ? smooth((open * 1.4 - angle / CAP) / 0.4) : 0.0;
            if (o > 0.999) {
                continue;
            }
            double torn = PANEL_TORN[i] < 0 ? -1.0 : t - s.jolts[PANEL_TORN[i]];
            if (torn > 2.6) {
                continue;
            }
            Vec3 c0 = PANEL_C[i];
            Vec3 n = PANEL_N[i];
            double h1 = PANEL_R[i][0];
            double h2 = PANEL_R[i][1];
            double h3 = PANEL_R[i][2];
            double z = c0.dot(AX);
            double waist = Math.exp(-z * z / 0.5);
            boolean gone = past && h1 > 0.9;
            Vec3 tangent = n.subtract(AX.scale(n.dot(AX))).add(1.0E-4, 1.0E-4, 1.0E-4).normalize();
            double shrink = lerp(0.955, 0.0, o) * (1.0 - 0.085 * sq * (0.4 + 0.6 * waist)) * (past ? 1.0 - 0.12 * thrown : 1.0);
            Vec3 lift = n.scale(o * 0.55).add(tangent.scale(o * 0.5));
            double buckle = (h2 > 0.62 ? (h2 - 0.62) * 0.36 * sq * waist : 0.0) + 0.02 * strain * Math.sin(t * (47.0 + 20.0 * h3) + h1 * 40.0)
                + (kick * 0.02 + snap * 0.10) * h3;
            double push = past ? thrown * (0.25 + 0.75 * h2) + (gone ? b * (0.5 + 1.5 * h3) : 0.0) : 0.0;
            Vec3 c = squashed(c0, sq * (1.0 - 0.5 * cv)).scale(1.0 - 0.2 * cv).add(lift).add(n.scale(buckle + push));
            if (torn > 0.0) {
                c = c.add(n.scale(torn * (0.9 + 1.3 * h3))).add(AX.scale(torn * (h1 - 0.5) * 1.2));
            }
            double spin = torn > 0.0 ? torn * (3.0 + 6.0 * h3)
                : past ? (gone ? b * (2.0 + 5.0 * h3) : 1.1 * thrown * (h3 - 0.5)) : (h3 - 0.5) * 0.5 * sq * waist * (h2 > 0.62 ? 1.0 : 0.0);
            double cs = Math.cos(spin);
            double sn = Math.sin(spin);
            Vec3 bi = n.cross(tangent);
            Vec3 nn = n.scale(cs).add(bi.scale(sn));
            double k = torn > 1.6 ? shrink * (1.0 - (torn - 1.6)) : shrink;
            int seed = (int) (ProximaCosmos.PANEL_SEED[i] * 255.0F) << 16;
            for (int corner = 0; corner < 3; corner++) {
                Vec3 d = ProximaCosmos.PANELS[i][corner].subtract(c0).scale(k);
                if (spin != 0.0) {
                    double a = d.dot(bi);
                    double e = d.dot(n);
                    d = d.add(bi.scale(a * cs - e * sn - a)).add(n.scale(-a * sn + e * cs - e));
                }
                ProximaCosmos.vertex(bb, c.add(d), bary[corner][0], bary[corner][1], seed, 1.0F, nn);
            }
        }
        ProximaCosmos.set(space, p, ProximaCosmos.PANEL, (float) leak, (float) (past ? 0.0 : 0.97 * cv), 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, bb);
    }

    /** One of SA-04A's rings this frame: its turn, radius, middle and how far it has spun round its own axis winding the field. */
    private record Ring(Quaterniond turn, double radius, Vec3 centre, double spin) {
        Vec3 at(double a) {
            return rotate(this.turn, new Vec3(Math.cos(a) * this.radius, Math.sin(a) * this.radius, 0.0)).add(this.centre);
        }

        /** Its band's points, a whole turn from where it has spun to. */
        Vec3[] points() {
            Vec3[] out = new Vec3[241];
            for (int i = 0; i <= 240; i++) {
                out[i] = this.at(i / 240.0 * Math.PI * 2.0 + this.spin);
            }
            return out;
        }
    }

    /**
     * SA-04A's ring {@code i} (its own turns, as {@link ProximaCosmos} turns it, and its slow turn about the star), swung round to stand over
     * one end of the star as the windup begins, winding; thrown off the axis by the bounce, tumbling slowly after.
     */
    private static Ring ringNow(int i, Sec s, double t) {
        ProximaCmeClock at = s.at;
        double ct = t * 20.0;
        Vec3 e1 = X.zRot((float) RING_AZ[i]).yRot((float) RING_AY[i]).xRot((float) RING_AX[i]).yRot((float) (t * 0.03));
        Vec3 e2 = Y.zRot((float) RING_AZ[i]).yRot((float) RING_AY[i]).xRot((float) RING_AX[i]).yRot((float) (t * 0.03));
        Vec3 e3 = e1.cross(e2).normalize();
        double k = at.align(ct);
        double cv = at.cave(ct);
        double b = t - s.bounce;
        // round the axis the same way up as it already was, so that it swings over by the shorter way
        double flip = e3.dot(AX) < 0.0 ? -1.0 : 1.0;
        Vec3 f1 = e1.subtract(AX.scale(e1.dot(AX))).normalize();
        Vec3 f3 = AX.scale(flip);
        Quaterniond q = basis(e1, e2, e3).slerp(basis(f1, f3.cross(f1), f3), k, new Quaterniond());
        if (b > 0.0) {
            Vec3 axis = i == 1 ? AXV : AXU;
            q.premul(new Quaterniond().fromAxisAngleRad(axis.x, axis.y, axis.z, (i == 1 ? -1.0 : 1.0) * (0.55 * (1.0 - Math.exp(-b / 0.5)) + 0.05 * b)));
        }
        double kick = b > 0.0 ? 0.5 * (1.0 - Math.exp(-b / 0.25)) : 0.0;
        double radius = lerp(RING_R[i], WIND_R, k) * (1.0 - 0.3 * cv) + kick * (i == 1 ? 1.3 : 0.8);
        double rattle = 0.018 * at.strain(ct) * (t < s.implosion ? 1.0 : 0.0);
        Vec3 centre = AX.scale(RING_SIDE[i] * WIND_Z * k * (1.0 - 0.55 * cv) + RING_SIDE[i] * kick * 1.4)
            .add(AXU.scale(rattle * Math.sin(t * 71.0 + i * 2.0))).add(AXV.scale(rattle * Math.sin(t * 59.0 + i)));
        return new Ring(q, radius, centre, at.turns(ct) * Math.PI * RING_SIDE[i] * flip);
    }

    /** The rings' dark bands and their 160 satellites (SA-04A's). */
    private static void ringsAndSatellites(ShaderInstance space, ProximaCosmos.Pass p, Ring[] rings, double t) {
        BufferBuilder bb = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int r = 0; r < 2; r++) {
            ProximaCosmos.band(bb, p, rings[r].points(), RING_WIDTH[r], 0x120F12, 1.0F, 1.0);
        }
        for (int i = 0; i < 160; i++) {
            int r = i % 2;
            ProximaCosmos.glow(bb, p, rings[r].at(i / 160.0 * Math.PI * 4.0 + t * RING_DRIFT[r] + rings[r].spin), 0.05, 0x59504F, 1.0F);
        }
        ProximaCosmos.set(space, p, ProximaCosmos.SOLID, 0.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, bb);
    }

    /** SA-04A's 127 lens tiles: thrown off the shell by the bounce, caught in their places just before the shot, a sixth knocked loose by it. */
    private static void tiles(ShaderInstance space, ProximaCosmos.Pass p, Sec s, double t, double b, double charge) {
        if (b <= 0.0) {
            return;
        }
        double gather = b / 0.62 * 0.95;
        double f = t - s.fire;
        BufferBuilder bb = ProximaCosmos.begin(VertexFormat.Mode.TRIANGLES);
        for (int i = 0; i < ProximaCosmos.TILE_END.length; i++) {
            double k = smooth((gather - ProximaCosmos.TILE_DELAY[i]) / 0.55);
            if (k <= 0.001) {
                continue;
            }
            Vec3 end = ProximaCosmos.TILE_END[i];
            Vec3 c = ProximaCosmos.TILE_START[i].lerp(end, k).add(AX.scale(Math.sin(k * Math.PI) * 0.4));
            double turn = (1.0 - k) * 4.0 * (TILE_Q[i] - 0.5);
            if (f > 0.0) {
                c = c.add(AX.scale(0.22 * Math.exp(-f * 1.6) * Math.cos(f * 6.0) * (1.0 - 0.4 * TILE_RAD[i])));
                if (TILE_Q[i] < 0.17) {
                    Vec3 outward = end.subtract(AX.scale(LENS_AT)).normalize();
                    c = c.add(outward.scale(f * (0.4 + 1.4 * TILE_Q2[i]))).add(AX.scale(f * (0.2 + 0.5 * TILE_Q2[i])));
                    turn += f * (2.0 + 4.0 * TILE_Q2[i]);
                }
            }
            double cs = Math.cos(turn);
            double sn = Math.sin(turn);
            Vec3 u = AXU.scale(cs).add(AX.scale(sn));
            Vec3 n = AX.scale(cs).subtract(AXU.scale(sn));
            for (int j = 0; j < 6; j++) {
                double a0 = j / 6.0 * Math.PI * 2.0;
                double a1 = (j + 1) / 6.0 * Math.PI * 2.0;
                tileCorner(bb, c, u, n, 0.0, 0.0);
                tileCorner(bb, c, u, n, Math.cos(a0), Math.sin(a0));
                tileCorner(bb, c, u, n, Math.cos(a1), Math.sin(a1));
            }
        }
        ProximaCosmos.set(space, p, ProximaCosmos.TILE, (float) (charge * 1.15), 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, bb);
    }

    private static void tileCorner(BufferBuilder bb, Vec3 c, Vec3 u, Vec3 n, double x, double y) {
        ProximaCosmos.vertex(bb, c.add(u.scale(x * 0.105)).add(AXV.scale(y * 0.105)), (float) (0.5 + 0.5 * x), (float) (0.5 + 0.5 * y), WHITE, 1.0F, n);
    }

    /** SA-04A's glows and prominences and the rings' running lights, as the windup drives them. */
    private static void sphereLight(ShaderInstance space, ProximaCosmos.Pass p, Ring[] rings, Sec s, double t, double cv, double b, double relit,
                                    double charge) {
        ProximaCmeClock at = s.at;
        double ct = t * 20.0;
        boolean past = b >= 0.0;
        double open = sramp(t, s.iris, s.iris + 1.7);
        double fire = ProximaCmePlan.pulse(t, s.fire, 0.35);
        double sq = at.squeeze(ct);
        double snap = at.snapKick(ct);
        double lit = past ? 0.16 + 0.95 * relit : 1.0 - 0.97 * cv;
        glow(space, p, Vec3.ZERO, 4.4, 0xFF4A26, (0.75 + 0.2 * open + 0.25 * fire + 0.15 * sq + 0.3 * snap) * lit);
        glow(space, p, Vec3.ZERO, 11.0, 0xFF1F3A, (0.28 + 0.15 * open + 0.10 * sq) * lit);
        if (charge > 0.0) {
            glow(space, p, LENS_C, 0.6 + 1.4 * charge + 1.2 * fire, 0xFFE6F0, charge * 0.6 + fire * 0.5 * flashes);
        }
        // the prominences, from outside the sphere until the winding has them
        double bands = sramp(t, s.out - 1.6, s.out + 0.4) * (1.0 - sramp(t, s.jolt0, s.jolt0 + 4.0)) * (1.0 - cv);
        if (bands > 0.01) {
            BufferBuilder bb = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            for (int i = 0; i < ProximaCosmos.PROMINENCES.length; i++) {
                Vec3[] arc = ProximaCosmos.PROMINENCES[i];
                double phase = ProximaCosmos.PROMINENCE_PHASE[i];
                double scale = 1.0 + 0.08 * Math.sin(t * 1.3 + phase);
                Vec3[] points = new Vec3[33];
                for (int k = 0; k <= 32; k++) {
                    double q = k / 32.0;
                    points[k] = arc[0].scale((1.0 - q) * (1.0 - q)).add(arc[1].scale(2.0 * q * (1.0 - q))).add(arc[2].scale(q * q)).scale(scale);
                }
                ProximaCosmos.band(bb, p, points, ProximaCosmos.PROMINENCE_WIDTH[i] * scale, 0xFF431D,
                    (float) ((0.55 + 0.25 * Math.sin(t * 0.9 + phase)) * bands), 1.0);
            }
            ProximaCosmos.set(space, p, ProximaCosmos.BAND, 1.6F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(space, p, bb);
        }
        // the running lights, brighter with each jolt and the strain
        double lamps = 1.0 + 1.6 * at.kick(ct) + 1.2 * at.strain(ct);
        for (int r = 0; r < 2; r++) {
            BufferBuilder bb = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.band(bb, p, rings[r].points(), RING_LAMP[r], 0xFF8040, 1.0F, 1.0 / (Math.PI * 2.0 * rings[r].radius));
            ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) (1.6 * lamps), 0.0F, RING_DASH[r], 0.0F);
            ProximaCosmos.draw(space, p, bb);
        }
    }

    // ---- The field lines. -------------------------------------------------------------------------------------------------

    /** What a field line's shape takes from the clock at one moment. */
    private static final class LineShape {
        final double t;
        final double turns;
        final double cave;
        final double tight;
        final double strain;
        /** The points it passes through at rest, out from the axis (the rings and the waist move). */
        final double[] radius;

        LineShape(ProximaCmeClock at, double t) {
            double ct = t * 20.0;
            this.t = t;
            this.turns = at.turns(ct);
            this.cave = at.cave(ct);
            this.tight = at.squeeze(ct);
            this.strain = at.strain(ct);
            double ring = WIND_R * (1.0 - 0.3 * this.cave);
            // the waist drawn in as the rings wind, until at last it bites into the star itself
            double waist = lerp(lerp(2.34, 1.40, smooth(this.turns / 0.8)), 0.60, smooth((this.turns - 0.8) / 0.95))
                - 0.08 * this.tight * smooth((this.turns - 1.2) / 0.5);
            this.radius = new double[] {0.34, 0.60, 1.35, ring, waist, ring, 1.35, 0.60, 0.34};
        }
    }

    /** How far round the axis a place on a line is dragged: not at all on the star, half the turns at each ring, against each other. */
    private static double lineTurn(double s) {
        return s < 0.375 ? smooth(s / 0.375) : s > 0.625 ? -smooth((1.0 - s) / 0.375) : (0.5 - s) / 0.125;
    }

    private static double lineSpline(double[] p, int i, double f) {
        double a = p[Mth.clamp(i - 1, 0, 8)];
        double b = p[Mth.clamp(i, 0, 8)];
        double c = p[Mth.clamp(i + 1, 0, 8)];
        double d = p[Mth.clamp(i + 2, 0, 8)];
        return 0.5 * (2.0 * b + (c - a) * f + (2.0 * a - 5.0 * b + 4.0 * c - d) * f * f + (3.0 * b - a - 3.0 * c + d) * f * f * f);
    }

    /**
     * Line {@code i}, {@code s} of the way along it (from the star's one pole, out through the iris, over both rings, in again at the far
     * pole), into {@code out}; {@code loose}: seconds since it snapped (its two halves whip away).
     */
    private static void linePoint(LineShape w, int i, double s, double loose, double[] out) {
        double a0 = i / (double) LINES * Math.PI * 2.0 + 0.13;
        double x = Mth.clamp(s, 0.0, 1.0) * 8.0;
        int k = Math.min(7, (int) Math.floor(x));
        double f = x - k;
        double r = lineSpline(w.radius, k, f);
        double z = lineSpline(LINE_Z, k, f) * (1.0 - 0.5 * w.cave);
        double ang = a0 + lineTurn(s) * w.turns * Math.PI;
        if (loose > 0.0) {
            double mid = 1.0 - Math.abs(s - 0.5) * 2.0;
            double way = s < 0.5 ? 1.0 : -1.0;
            ang = a0 + lineTurn(s) * w.turns * Math.PI * Math.exp(-loose * 3.2) + way * 2.2 * mid * loose;
            r += mid * (3.2 * loose + 0.5 * Math.sin(s * 40.0 - loose * 34.0) * loose);
            z += way * mid * 2.4 * loose;
        }
        r += 0.012 * w.strain * Math.sin(w.t * 83.0 + s * 60.0 + i * 2.1);
        double cx = Math.cos(ang) * r;
        double cy = Math.sin(ang) * r;
        out[0] = AX.x * z + AXU.x * cx + AXV.x * cy;
        out[1] = AX.y * z + AXU.y * cx + AXV.y * cy;
        out[2] = AX.z * z + AXU.z * cx + AXV.z * cy;
    }

    /** THE WINDUP's twelve field lines, wound by the rings, held, then snapping one by one, each into two halves whipping away. */
    private static void lines(ShaderInstance space, ProximaCosmos.Pass p, Sec s, double t) {
        ProximaCmeClock at = s.at;
        double ct = t * 20.0;
        double grow = at.grow(ct);
        double cv = at.cave(ct);
        double alive = (1.0 - cv) * (t >= s.bounce ? 0.0 : 1.0);
        if (grow <= 0.001 || alive <= 0.01) {
            return;
        }
        LineShape shape = new LineShape(at, t);
        double hot = smooth(shape.turns / ProximaCmeClock.ALL_TURNS);
        double kick = at.kick(ct);
        LINE_BODY[0] = 1.0F;
        LINE_BODY[1] = (float) lerp(0.28, 0.42, hot);
        LINE_BODY[2] = (float) lerp(0.12, 0.20, hot);
        LINE_CORE[0] = 1.0F;
        LINE_CORE[1] = (float) lerp(0.55, 0.80, hot);
        LINE_CORE[2] = (float) lerp(0.34, 0.58, hot);
        double body = lerp(0.07, 0.08, hot) * (1.0 + 0.5 * kick);
        double core = lerp(0.016, 0.018, hot);
        for (int i = 0; i < LINES; i++) {
            double u = t - s.snapOf[i];
            if (u > 0.75) {
                continue;
            }
            double loose = Math.max(0.0, u);
            double fade = (u > 0.0 ? Math.pow(1.0 - u / 0.75, 1.4) : 1.0) * alive;
            double gap = u > 0.0 ? 0.02 + 0.28 * out3(u / 0.6) : 0.0;
            double reach = 0.5 * grow - gap;
            double pulse = (u > 0.0 ? 2.6 * Math.exp(-u / 0.35) : 0.0) + 0.55 + 0.45 * hot + 0.35 * kick
                + 0.4 * shape.strain * Math.abs(Math.sin(t * 19.0 + i));
            // still growing: the tips thin out; snapped: they flare at the break
            DoubleUnaryOperator tip = grow < 0.999 ? q -> Math.min(1.0, (1.0 - q) * 9.0) : u > 0.0 ? q -> 1.0 + 2.0 * q * q : null;
            fill(HALF_A, shape, i, 0.0, reach, loose);
            fill(HALF_B, shape, i, 1.0, 1.0 - reach, loose);
            strands(space, p, body, LINE_BODY, 0.30 * pulse * fade, tip, 1.0F, (float) (5.0 + 10.0 * shape.strain));
            strands(space, p, core, LINE_CORE, 0.8 * pulse * fade, tip, 1.35F, 9.0F);
        }
    }

    private static void fill(Strip strip, LineShape shape, int i, double from, double to, double loose) {
        strip.clear();
        for (int k = 0; k <= LINE_STEPS; k++) {
            linePoint(shape, i, lerp(from, to, k / (double) LINE_STEPS), loose, POINT);
            strip.add(POINT);
        }
    }

    /** One line's two halves as one draw: past full strength the light goes into the gain (a colour's alpha stops at 1). */
    private static void strands(ShaderInstance space, ProximaCosmos.Pass p, double width, float[] rgb, double alpha, @Nullable DoubleUnaryOperator tip,
                                float gain, float flow) {
        double most = HALF_A.peak(alpha, tip);
        if (most <= 0.002) {
            return;
        }
        double over = Math.max(1.0, most);
        BufferBuilder bb = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        HALF_A.emit(bb, p.eye(), width, rgb, alpha, tip, over);
        HALF_B.emit(bb, p.eye(), width, rgb, alpha, tip, over);
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) (gain * over), flow, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, bb);
    }

    /** Where each line breaks: a white flash, a red one, fourteen sparks thrown off it. */
    private static void sparks(ShaderInstance space, ProximaCosmos.Pass p, Sec s, double t) {
        ProximaCmeClock at = s.at;
        double ct = t * 20.0;
        if (at.grow(ct) <= 0.001 || (1.0 - at.cave(ct)) * (t >= s.bounce ? 0.0 : 1.0) <= 0.01) {
            return;
        }
        BufferBuilder bb = null;
        Vec3 eyeWay = p.eye().normalize();
        for (int i = 0; i < LINES; i++) {
            double snapAt = s.snapOf[i];
            double u = t - snapAt;
            if (u <= 0.0 || u > 0.75) {
                continue;
            }
            if (bb == null) {
                bb = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            }
            linePoint(new LineShape(at, snapAt), i, 0.5, 0.0, POINT);
            Vec3 at0 = new Vec3(POINT[0], POINT[1], POINT[2]);
            double f = Math.exp(-u / 0.09);
            double facing = at0.normalize().dot(eyeWay) > -0.15 ? 1.0 : 0.35;
            ProximaCosmos.glow(bb, p, at0, 0.5 + 2.6 * f, 0xFFE9DC, (float) (f * facing * flashes));
            ProximaCosmos.glow(bb, p, at0, 5.5 * f + 0.1, 0xFF5A36, (float) (0.55 * f * facing));
            Vec3 out = at0.normalize().scale(0.7);
            for (int k = 0; k < 14; k++) {
                double a = hash2(i, k) * 6.28;
                double e = hash2(k, i + 9) * 2.0 - 1.0;
                Vec3 d = out.add(new Vec3(Math.cos(a), e, Math.sin(a)).scale(0.8));
                ProximaCosmos.glow(bb, p, at0.add(d.scale(u * (2.2 + 2.4 * hash2(k, 3)))), 0.05, 0xFFC8A0, (float) ((1.0 - u / 0.75) * facing));
            }
        }
        if (bb != null) {
            ProximaCosmos.set(space, p, ProximaCosmos.GLOW, 1.6F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(space, p, bb);
        }
    }

    /**
     * What the star had, on its way (Adam, 2026-12-17: "taking all of the energy and putting it into the blast"): eighteen ribbons of light
     * spiralling into the one point; after the bounce the same ribbons drawn tight along the axis, out through the iris into the lens behind
     * the point, faster and faster till it fires.
     */
    private static void ribbons(ShaderInstance space, ProximaCosmos.Pass p, Sec s, double t, double cv) {
        double in = window(t, s.implosion - 0.15, s.implosion + 0.35, s.point - 0.12, s.point + 0.12);
        double out = window(t, s.bounce + 0.06, s.bounce + 0.3, s.fire - 0.02, s.fire + 0.22);
        if (in <= 0.01 && out <= 0.01) {
            return;
        }
        boolean falling = in > 0.01;
        double way = s.at.pointWay(t * 20.0) * LENS_AT;
        double tighten = lerp(1.0, 0.45, ProximaCmePlan.ramp(t, s.bounce, s.fire));
        for (int i = 0; i < RIBBONS; i++) {
            double a0 = i / (double) RIBBONS * Math.PI * 2.0 + hash2(i, 5) * 0.5;
            double h = (hash2(i, 9) - 0.5) * 2.0;
            double far = 1.0 + 0.5 * hash2(i, 2);
            RUN[i] = (t * (1.1 + hash2(i, 7)) + hash2(i, 3)) % 1.0;
            Strip strip = RIBBON[i];
            strip.clear();
            for (int k = 0; k <= RIBBON_STEPS; k++) {
                double q = k / (double) RIBBON_STEPS;
                double rr;
                double an;
                double along;
                if (falling) {
                    rr = 3.4 * far * Math.pow(1.0 - q, 1.5) * (1.0 - 0.72 * cv);
                    an = a0 + 4.6 * q * q + (t - s.implosion) * (2.2 + 5.0 * cv);
                    along = h * 1.5 * Math.pow(1.0 - q, 1.2) * (1.0 - 0.6 * cv);
                } else {
                    rr = (1.75 * far * Math.pow(1.0 - q, 1.7) + 0.02) * tighten;
                    an = a0 + 5.5 * q + (t - s.bounce) * 11.0;
                    along = lerp(-0.9 + 0.5 * h, way, Math.pow(q, 0.75));
                }
                double cx = Math.cos(an) * rr;
                double cy = Math.sin(an) * rr;
                POINT[0] = AXU.x * cx + AXV.x * cy + AX.x * along;
                POINT[1] = AXU.y * cx + AXV.y * cy + AX.y * along;
                POINT[2] = AXU.z * cx + AXV.z * cy + AX.z * along;
                strip.add(POINT);
            }
        }
        double k = Math.max(in, out);
        boolean tight = out > in;
        ribbonLayer(space, p, tight ? 0.10 : 0.15, RIBBON_BODY, 0.62 * k, 0.35, 0.65, 0.55, 0.9, 0.13);
        ribbonLayer(space, p, tight ? 0.026 : 0.034, RIBBON_CORE, k, 0.25, 0.75, 0.5, 1.1, 0.10);
    }

    /** All eighteen ribbons in one layer: brighter toward the point, a pulse of light running down each. */
    private static void ribbonLayer(ShaderInstance space, ProximaCosmos.Pass p, double width, float[] rgb, double alpha, double base, double rise,
                                    double floor, double surge, double spread) {
        DoubleUnaryOperator[] shade = new DoubleUnaryOperator[RIBBONS];
        double most = 0.0;
        for (int i = 0; i < RIBBONS; i++) {
            double run = RUN[i];
            shade[i] = q -> smooth(q * 4.0) * (base + rise * q) * (floor + surge * Math.exp(-Math.pow((q - run) / spread, 2.0)));
            most = Math.max(most, RIBBON[i].peak(alpha, shade[i]));
        }
        if (most <= 0.002) {
            return;
        }
        double over = Math.max(1.0, most);
        BufferBuilder bb = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = 0; i < RIBBONS; i++) {
            RIBBON[i].emit(bb, p.eye(), width, rgb, alpha, shade[i], over);
        }
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) (1.9 * over), 14.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, bb);
    }

    // ---- What the CME adds: the implosion, the shot, the relay. ------------------------------------------------------------------

    private static void cmeLight(ShaderInstance program, ProximaCosmos.Pass p, Sec s, double t, double cv, double b, @Nullable Mass mass) {
        // the plasma arches, close to the star in the long film's first shots (from outside, SA-04A's prominences)
        double arches = 1.0 - sramp(t, s.out - 1.4, s.out + 0.6);
        if (arches > 0.002) {
            use(program, p, ARCH, (float) arches, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, archMesh());
        }
        // THE IMPLOSION: light falling in from every side, rings closing on the star
        double pull = window(t, s.implosion - 0.3, s.implosion + 0.5, s.point - 0.15, s.point + 0.1);
        if (pull > 0.001) {
            use(program, p, INFALL, (float) ((t - s.implosion) * (1.0 + 1.2 * ProximaCmePlan.ramp(t, s.implosion, s.point))), (float) (pull * 0.5), 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, infallMesh);
        }
        double way = s.at.pointWay(t * 20.0) * LENS_AT;
        double d = s.fire - s.bounce;
        double after = t - s.bounce;
        double sw = Mth.clamp(after / d, 0.0, 1.0);
        BufferBuilder rings = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        if (after > 0.0 && after < d) {
            // ...and after the bounce, closing one after another on the point as it reaches the lens
            for (int i = 0; i < 4; i++) {
                double q = ProximaCmePlan.ramp(sw, 0.28 + i * 0.15, 0.56 + i * 0.145);
                if (q > 0.0 && q < 1.0) {
                    double r = Math.max(0.02, 2.0 * (1.0 - q * q));
                    ProximaCosmos.band(rings, p, ProximaCosmos.circle(AX.scale(Math.max(way, 1.5)), AXU, AXV, r, 128), 0.024 * r,
                        rgb(1.0, 0.395, 0.263), (float) (0.9 * smooth(q * 4.0)), 1.0);
                }
            }
        } else {
            for (int i = 0; i < 4; i++) {
                double q = ProximaCmePlan.ramp(t, s.implosion + 0.05 + i * 0.32, s.implosion + 0.75 + i * 0.28);
                if (q > 0.0 && q < 1.0) {
                    double r = Math.max(0.02, 4.8 * (1.0 - q * q));
                    ProximaCosmos.band(rings, p, ProximaCosmos.circle(Vec3.ZERO, AXU, AXV, r, 128), 0.024 * r, rgb(1.0, 0.395, 0.263),
                        (float) (0.85 * smooth(q * 4.0)), 1.0);
                }
            }
        }
        use(program, p, BAND, 1.9F, 0.0F, 0.0F, 1.0F);
        ProximaCosmos.draw(program, p, rings);
        // the bounce: a shell of light and a hard ring that get a little past the rings, slow, and are dragged back in after the point
        if (after >= 0.0 && after < d) {
            double back = Math.sin(Math.PI * Math.pow(sw, 0.62));
            Vec3 middle = AX.scale(way * sw);
            ProximaCosmos.Pass shell = scaled(p, middle, Math.max(0.001, 0.05 + 3.3 * back));
            use(program, shell, SHOCK, (float) ((after > 0.0 ? 0.62 * (1.0 - 0.3 * sw) * (1.0 - sramp(sw, 0.85, 1.0)) : 0.0) * flashes), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, shell, shockMesh);
            double r = Math.max(0.001, 0.05 + 3.9 * back);
            BufferBuilder bb = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.band(bb, p, ProximaCosmos.circle(middle, AXU, AXV, r, 160), 0.04 * r, rgb(1.0, 0.667, 0.583),
                (float) (after > 0.0 ? 0.9 * (1.0 - sramp(sw, 0.9, 1.0)) : 0.0), 1.0);
            use(program, p, BAND, 2.4F, 0.0F, 0.0F, 1.0F);
            ProximaCosmos.draw(program, p, bb);
        }
        if (t >= s.fire) {
            muzzle(program, p, s, t, mass);
        }
    }

    /**
     * IT FIRES (what the CME adds round the mass, {@link #fired}): CME 4's heavy discharge through the lens ({@link #discharge}), rings of shock
     * thrown off the lens as everything the implosion took in goes out with it; then (long) the relay heating white as the mass hits it.
     */
    private static void muzzle(ShaderInstance program, ProximaCosmos.Pass p, Sec s, double t, @Nullable Mass mass) {
        if (mass != null) {
            discharge(program, p, s, t, mass);
        }
        BufferBuilder rings = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = 0; i < 4; i++) {
            double q = t - s.fire - i * 0.22;
            if (q > 0.0 && q < 1.1) {
                double r = 0.4 + q * 2.4;
                ProximaCosmos.band(rings, p, ProximaCosmos.circle(LENS_C.add(AX.scale(0.3 + q * 4.0)), AXU, AXV, r, 96), 0.05 * r,
                    rgb(1.0, 0.444, 0.5), (float) ((1.0 - q / 1.1) * 0.8), 1.0);
            }
        }
        use(program, p, BAND, 1.8F, 0.0F, 0.0F, 1.0F);
        ProximaCosmos.draw(program, p, rings);
        if (s.longCut) {
            // the relay glows from the moment the mass reaches it, white-hot once it is hit
            double heat = Math.max(sramp(t, s.relayHit, s.relayHit + 0.9), 0.35 * sramp(t, s.relayIn, s.relayIn + 0.15));
            glow(program, p, RELAY_C, 1.5 + 2.5 * heat, 1.5 + 2.5 * heat, RELAY_LIGHT, 0.7 * heat);
        }
    }

    /**
     * 2026-12-18 (Fable, C3, round 4; round 5: the helix, {@link ProximaCmeShapes#helix}) what flies, and SA-04A's muzzle glow on the lens as it
     * tears out. In proxima_space, light added on. (Round 3's SA-04A bands and bolt head are
     * gone: Adam wanted neither a beam nor the old shot.)
     */
    private static void fired(ShaderInstance space, ProximaCosmos.Pass p, Sec s, double t, @Nullable Mass mass) {
        if (mass == null) {
            return;
        }
        ProximaCosmos.additive();
        ProximaCmeShapes.helix(space, p, mass.centre(), AX, mass.size(), t, mass.bright(), mass.tail(), mass.coil(), (float) smooth((t - s.fire) / 0.06));
        double fire = ProximaCmePlan.pulse(t, s.fire, 0.35);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.glow(b, p, LENS_C, 1.6 + 2.5 * fire, 0xFFD6E8, (float) (0.9 * fire * flashes));
        ProximaCosmos.set(space, p, ProximaCosmos.GLOW, 1.4F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
    }

    /**
     * CME 4's heavy discharge (2026-12-18, Fable, C3, round 4, brought back from 9d1c9f0's {@code bolt}: Adam, "readd more windup when the dyson
     * sphere is shooting", "i liked the old one u did"): the thick white-pink blast out of the star through the iris and the lens, in its three
     * sheaths, and its double helix, torn out after the mass. It is the mass's wake, not a beam that goes on: its back end follows the mass out
     * while it thins, so that it closes up into the tail, and it is gone {@link #DISCHARGE} seconds after the shot. cme_deep, light as a screen.
     */
    private static void discharge(ShaderInstance program, ProximaCosmos.Pass p, Sec s, double t, Mass mass) {
        double f = t - s.fire;
        if (f < 0.0 || f > DISCHARGE) {
            return;
        }
        // 2026-12-18 (Fable, C3, round 4 review): CME 4's weight back. Its blast ran out of the lens on 30f + 260f^2.4 and crossed the whole
        // side-on picture in half a second; tied to the slow, heavy mass it was a short stub beside a small ball. Now the blast's front runs
        // on CME 4's curve for its first half second (the mass bursting out of the head of the discharge), the part beyond the mass fading
        // over 0.35 to 0.8 s; its back end stays on the lens until 0.5 s and closes onto the mass's back by 1.2 s; the star-to-lens part burns
        // to about 0.8 s. Still a wake, gone DISCHARGE seconds after the shot, and its sheaths turn to the tail's orange as it closes into it.
        double on = sramp(f, 0.0, 0.08) * (1.0 - sramp(f, 0.6, DISCHARGE));
        double thin = 1.0 - 0.8 * sramp(f, 0.3, DISCHARGE);
        double toTail = sramp(f, 0.6, DISCHARGE);
        double ahead = 1.0 - sramp(f, 0.35, 0.8);
        Vec3 back = mass.centre().subtract(AX.scale(mass.size()));
        Vec3 front = mass.centre().add(AX.scale(mass.size()));
        double cme4 = 30.0 * f + 260.0 * Math.pow(f, 2.4);
        double headAt = Math.max(front.subtract(LENS_C).dot(AX), s.longCut ? Math.min(cme4, RELAY - LENS_AT) : cme4);
        Vec3 from = LENS_C.lerp(back, ease5((f - 0.5) / (DISCHARGE - 0.5)));
        // out of the star through the iris (CME 4's thicker inner part), dying last but one
        beam(program, p, Vec3.ZERO, LENS_C, 0.2 * thin, on * (1.0 - sramp(f, 0.6, 1.0)), toTail);
        // through the lens up to the mass, and on ahead of it while the first of it is still running out
        beam(program, p, from, back, 0.12 * thin, on * 1.15, toTail);
        beam(program, p, front, LENS_C.add(AX.scale(headAt)), 0.12 * thin, on * 1.15 * ahead, toTail);
        double helix = 0.55 * on * sramp(f, 0.1, 0.5) * (1.0 - sramp(f, 0.6, DISCHARGE));
        double backAt = back.subtract(LENS_C).dot(AX);
        double length = Math.min(36.0, lerp(backAt, Math.max(backAt, headAt), ahead));
        double start = from.subtract(LENS_C).dot(AX);
        if (helix > 0.002 && length - start > 0.05) {
            BufferBuilder bb = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            double spin = -t * 7.0;
            for (int strand = 0; strand < 2; strand++) {
                Vec3[] points = new Vec3[421];
                for (int i = 0; i <= 420; i++) {
                    double along = lerp(start, length, i / 420.0);
                    // CME 4's 46 radians over 36 units, counted from the lens so that it does not slide as its back end comes away
                    double a = along / 36.0 * 46.0 + strand * Math.PI;
                    // (round 5: as the wake closes up, its twin helix tightens to the helix's own ribbons' width, 0.78 of its radius, and is them)
                    double wind = lerp(0.5 * thin, 0.78 * mass.size(), toTail);
                    double x = Math.cos(a) * wind;
                    double z = Math.sin(a) * wind;
                    double rx = x * Math.cos(spin) + z * Math.sin(spin);
                    double rz = -x * Math.sin(spin) + z * Math.cos(spin);
                    points[i] = LENS_C.add(QX.scale(rx)).add(AX.scale(along)).add(QZ.scale(rz));
                }
                ProximaCosmos.band(bb, p, points, 0.04, mix(rgb(1.0, 0.333, 0.467), TAIL_PINK, toTail), (float) helix, 1.0);
            }
            use(program, p, BAND, 1.5F, 0.0F, 0.0F, 1.0F);
            ProximaCosmos.draw(program, p, bb);
        }
    }

    /** One sheathed bolt of the discharge from {@code from} to {@code to}: CME 4's three sheaths, and a soft glow round it for the bloom the game hasn't got. */
    private static void beam(ShaderInstance program, ProximaCosmos.Pass p, Vec3 from, Vec3 to, double core, double strength, double toTail) {
        if (strength <= 0.002 || to.subtract(from).dot(AX) <= 0.001) {
            return;
        }
        double[] widths = {1.0, 3.6, 7.0};
        double[] edges = {1.2, 2.2, 3.0};
        double[] gains = {2.3, 1.3, 0.45};
        // (round 4 review: the outer sheaths turn toward the tail as the wake closes into it; round 5: the helix's pink, TAIL_PINK)
        int[] colours = {rgb(1.0, 0.87, 0.826), mix(rgb(1.0, 0.192, 0.231), TAIL_PINK, toTail), mix(rgb(1.0, 0.111, 0.267), TAIL_PINK, toTail)};
        for (int k = 0; k < 3; k++) {
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            cylinder(b, from, to, core * widths[k], 28, colours[k]);
            use(program, p, BEAM, (float) strength, (float) edges[k], (float) gains[k], 0.0F);
            ProximaCosmos.draw(program, p, b);
        }
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.band(b, p, new Vec3[] {from, from.lerp(to, 0.5), to}, core * 12.0, rgb(1.0, 0.55, 0.6), (float) (0.2 * Math.min(1.0, strength)), 1.0);
        use(program, p, BAND, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, b);
    }

    /** An open tube from {@code from} to {@code to}, {@code radius} round: uv.x round it, uv.y along it (CME 4's cylinder, one ring long). */
    private static void cylinder(BufferBuilder out, Vec3 from, Vec3 to, double radius, int sides, int rgb) {
        Vec3 axis = to.subtract(from).normalize();
        Vec3 u = axis.cross(Math.abs(axis.y) < 0.9 ? Y : X).normalize();
        Vec3 v = axis.cross(u).normalize();
        for (int j = 0; j < sides; j++) {
            double a0 = Math.PI * 2.0 * j / sides;
            double a1 = Math.PI * 2.0 * (j + 1) / sides;
            Vec3 n0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 n1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            ProximaCosmos.vertex(out, from.add(n0.scale(radius)), (float) j / sides, 0.0F, rgb, 1.0F, n0);
            ProximaCosmos.vertex(out, from.add(n1.scale(radius)), (j + 1.0F) / sides, 0.0F, rgb, 1.0F, n1);
            ProximaCosmos.vertex(out, to.add(n1.scale(radius)), (j + 1.0F) / sides, 1.0F, rgb, 1.0F, n1);
            ProximaCosmos.vertex(out, to.add(n0.scale(radius)), (float) j / sides, 1.0F, rgb, 1.0F, n0);
        }
    }

    /** The point: all the star had, its thin ray and its stillness; after the bounce it goes out along the axis into the lens, growing. */
    private static void point(ShaderInstance program, ProximaCosmos.Pass p, Sec s, double t, double cv) {
        double ray = t < s.bounce ? Math.pow(cv, 6.0) : 0.0;
        glow(program, p, Vec3.ZERO, 5.5 * ray + 0.001, 0.07, RAY, ray);
        double way = s.at.pointWay(t * 20.0) * LENS_AT;
        double goes = t < s.bounce ? Mth.clamp(cv * 1.2, 0.0, 1.0) : 1.0 - sramp(t, s.fire, s.fire + 0.25);
        double size;
        if (t < s.bounce) {
            boolean held = t >= s.point - 0.4;
            size = lerp(1.5, 0.30 + 0.05 * Math.sin(t * 90.0) * (held ? 1.0 : 0.0), cv);
        } else {
            double full = ProximaCmePlan.ramp(t, s.bounce, s.fire);
            size = 0.55 + 2.6 * ProximaCmePlan.pulse(t, s.bounce, 0.35) * flashes + 1.5 * full * full + 0.16 * full * Math.sin(t * 70.0);
        }
        glow(program, p, AX.scale(way), size, size, WHITE, goes);
    }

    /** The relay lens's tiles, in their places (the previz's hexLens without a shell to fly from). */
    private static void relayTiles(BufferBuilder b) {
        Lens lens = RELAY_LENS;
        for (int i = 0; i < lens.count; i++) {
            for (int top = 0; top < 2; top++) {
                double h = top == 0 ? lens.half : -lens.half;
                for (int c = 0; c < 6; c++) {
                    double[] corner = CORNER[top * 6 + c];
                    corner[0] = lens.centre[i * 3] + HEX[c][0] * lens.radius + AX.x * h;
                    corner[1] = lens.centre[i * 3 + 1] + HEX[c][1] * lens.radius + AX.y * h;
                    corner[2] = lens.centre[i * 3 + 2] + HEX[c][2] * lens.radius + AX.z * h;
                }
            }
            prism(b, (float) lens.radial[i], (float) lens.seed[i]);
        }
    }

    /** The tile in {@link #CORNER}: six sides shaded round (as the previz's cylinder), and its two faces. */
    private static void prism(BufferBuilder b, float heat, float seed) {
        for (int c = 0; c < 6; c++) {
            int n = (c + 1) % 6;
            corner(b, c, heat, seed, HEX[c]);
            corner(b, n, heat, seed, HEX[n]);
            corner(b, 6 + n, heat, seed, HEX[n]);
            corner(b, 6 + c, heat, seed, HEX[c]);
        }
        double[] out = {AX.x, AX.y, AX.z};
        double[] in = {-AX.x, -AX.y, -AX.z};
        int[][] faces = {{0, 1, 2, 3}, {3, 4, 5, 0}, {9, 8, 7, 6}, {6, 11, 10, 9}};
        for (int f = 0; f < 4; f++) {
            for (int c : faces[f]) {
                corner(b, c, heat, seed, f < 2 ? out : in);
            }
        }
    }

    private static void corner(BufferBuilder b, int c, float heat, float seed, double[] n) {
        put(b, CORNER[c][0], CORNER[c][1], CORNER[c][2], heat, seed, n[0], n[1], n[2]);
    }

    // ---- Drawing. -----------------------------------------------------------------------------------------------------------

    /** The pass with everything drawn {@code scale} times as big about {@code centre}; its eye in that thing's own space. */
    private static ProximaCosmos.Pass scaled(ProximaCosmos.Pass p, Vec3 centre, double scale) {
        Matrix4f view = new Matrix4f(p.view()).translate((float) centre.x, (float) centre.y, (float) centre.z).scale((float) scale);
        return new ProximaCosmos.Pass(view, p.proj(), p.eye().subtract(centre).scale(1.0 / scale), p.right(), p.up(), p.time());
    }

    private static void use(ShaderInstance program, ProximaCosmos.Pass p, int mode, float a, float b, float c, float d) {
        program.safeGetUniform("Mode").set((float) mode);
        program.safeGetUniform("Time").set(p.time());
        program.safeGetUniform("CamPos").set((float) p.eye().x, (float) p.eye().y, (float) p.eye().z);
        program.safeGetUniform("CamDir").set((float) heading.x, (float) heading.y, (float) heading.z);
        program.safeGetUniform("Param").set(a, b, c, d);
    }

    /** cme_deep's light added on as a screen, so that layers of it sum the way tone-mapped light does instead of clipping to white. */
    private static void light() {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
    }

    /** One of SA-04A's glows (proxima_space): past an alpha of 1 the rest goes into the gain, as a colour's alpha stops at 1. */
    private static void glow(ShaderInstance space, ProximaCosmos.Pass p, Vec3 centre, double width, int rgb, double strength) {
        if (strength <= 0.002) {
            return;
        }
        double gain = Math.max(1.0, strength);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.glow(b, p, centre, width, rgb, (float) (strength / gain));
        ProximaCosmos.set(space, p, ProximaCosmos.GLOW, (float) gain, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
    }

    /** One of the previz's glow sprites (cme_deep): facing the camera, {@code width} by {@code height}; strengths past 1 go into the gain. */
    private static void glow(ShaderInstance program, ProximaCosmos.Pass p, Vec3 centre, double width, double height, int rgb, double strength) {
        if (strength <= 0.002 || width <= 0.0 || height <= 0.0) {
            return;
        }
        double gain = Math.max(1.0, strength);
        float alpha = (float) (strength / gain);
        Vec3 r = p.right().scale(width * 0.5);
        Vec3 u = p.up().scale(height * 0.5);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.vertex(b, centre.subtract(r).subtract(u), 0.0F, 0.0F, rgb, alpha, Y);
        ProximaCosmos.vertex(b, centre.add(r).subtract(u), 1.0F, 0.0F, rgb, alpha, Y);
        ProximaCosmos.vertex(b, centre.add(r).add(u), 1.0F, 1.0F, rgb, alpha, Y);
        ProximaCosmos.vertex(b, centre.subtract(r).add(u), 0.0F, 1.0F, rgb, alpha, Y);
        use(program, p, GLOW, (float) gain, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, b);
    }

    private static void put(BufferBuilder b, double x, double y, double z, float u, float v, double nx, double ny, double nz) {
        b.addVertex((float) x, (float) y, (float) z).setUv(u, v).setColor(1.0F, 1.0F, 1.0F, 1.0F).setNormal((float) nx, (float) ny, (float) nz);
    }

    /**
     * A band of light through points kept in plain arrays: the field lines and the ribbons are thousands of points a frame, worked out and
     * turned to the camera without a {@link Vec3} for each. As {@link ProximaCosmos#band}: uv.x across, uv.y along (a block a unit).
     */
    private static final class Strip {
        final double[] x;
        final double[] y;
        final double[] z;
        int n;

        Strip(int max) {
            this.x = new double[max];
            this.y = new double[max];
            this.z = new double[max];
        }

        void clear() {
            this.n = 0;
        }

        void add(double[] p) {
            this.x[this.n] = p[0];
            this.y[this.n] = p[1];
            this.z[this.n] = p[2];
            this.n++;
        }

        /** The most light along it: {@code alpha} times its shading at its brightest. */
        double peak(double alpha, @Nullable DoubleUnaryOperator shade) {
            if (shade == null || this.n < 2) {
                return alpha;
            }
            double most = 0.0;
            for (int k = 0; k < this.n; k++) {
                most = Math.max(most, shade.applyAsDouble(k / (double) (this.n - 1)));
            }
            return alpha * most;
        }

        /** Into {@code b} as quads facing {@code eye}, {@code width} across; each point's light {@code alpha} x its shading, over {@code over}. */
        void emit(BufferBuilder b, Vec3 eye, double width, float[] rgb, double alpha, @Nullable DoubleUnaryOperator shade, double over) {
            if (this.n < 2) {
                return;
            }
            double along = 0.0;
            double lastAlong = 0.0;
            float lastLight = 0.0F;
            double lx = 0.0;
            double ly = 0.0;
            double lz = 0.0;
            double rx = 0.0;
            double ry = 0.0;
            double rz = 0.0;
            for (int k = 0; k < this.n; k++) {
                int a = Math.max(k - 1, 0);
                int c = Math.min(k + 1, this.n - 1);
                double tx = this.x[c] - this.x[a];
                double ty = this.y[c] - this.y[a];
                double tz = this.z[c] - this.z[a];
                double ex = eye.x - this.x[k];
                double ey = eye.y - this.y[k];
                double ez = eye.z - this.z[k];
                double sx = ty * ez - tz * ey;
                double sy = tz * ex - tx * ez;
                double sz = tx * ey - ty * ex;
                double len = sx * sx + sy * sy + sz * sz;
                if (len < 1.0E-18) {
                    sx = 1.0;
                    sy = 0.0;
                    sz = 0.0;
                    len = 1.0;
                }
                double half = width * 0.5 / Math.sqrt(len);
                sx *= half;
                sy *= half;
                sz *= half;
                if (k > 0) {
                    double dx = this.x[k] - this.x[k - 1];
                    double dy = this.y[k] - this.y[k - 1];
                    double dz = this.z[k] - this.z[k - 1];
                    along += Math.sqrt(dx * dx + dy * dy + dz * dz);
                }
                float light = (float) (alpha * (shade == null ? 1.0 : shade.applyAsDouble(k / (double) (this.n - 1))) / over);
                double ax = this.x[k] - sx;
                double ay = this.y[k] - sy;
                double az = this.z[k] - sz;
                double cx = this.x[k] + sx;
                double cy = this.y[k] + sy;
                double cz = this.z[k] + sz;
                if (k > 0) {
                    edge(b, lx, ly, lz, 0.0F, lastAlong, rgb, lastLight);
                    edge(b, rx, ry, rz, 1.0F, lastAlong, rgb, lastLight);
                    edge(b, cx, cy, cz, 1.0F, along, rgb, light);
                    edge(b, ax, ay, az, 0.0F, along, rgb, light);
                }
                lx = ax;
                ly = ay;
                lz = az;
                rx = cx;
                ry = cy;
                rz = cz;
                lastAlong = along;
                lastLight = light;
            }
        }

        private static void edge(BufferBuilder b, double x, double y, double z, float u, double v, float[] rgb, float light) {
            b.addVertex((float) x, (float) y, (float) z).setUv(u, (float) v).setColor(rgb[0], rgb[1], rgb[2], Mth.clamp(light, 0.0F, 1.0F))
                .setNormal(0.0F, 1.0F, 0.0F);
        }
    }

    // ---- The shapes that stand still, built once. ------------------------------------------------------------------------------

    /**
     * Builds the next still shape this film needs that is not built yet; true once none is left. The relay's frame and the arches are
     * only the long film's.
     */
    private static boolean meshAhead(boolean longCut) {
        if (starMesh == null) {
            // finer than SA-04A's own star (64 x 128): squeezed, a coarse sphere shows its corners along its outline
            starMesh = bake(VertexFormat.Mode.QUADS, 4800000, (b) -> sphere(b, 1.0, 128, 256));
        } else if (shockMesh == null) {
            shockMesh = bake(VertexFormat.Mode.QUADS, 520000, (b) -> sphere(b, 1.0, 48, 96));
        } else if (infallMesh == null) {
            infallMesh = bake(VertexFormat.Mode.QUADS, 110000, ProximaCmeCosmos::infall);
        } else if (longCut && relayFrameMesh == null) {
            relayFrameMesh = bake(VertexFormat.Mode.QUADS, 120000, ProximaCmeCosmos::relayFrame);
        } else if (longCut && archMesh == null) {
            archMesh();
        } else {
            return true;
        }
        return false;
    }

    /** The arches are seen only in the long film's first shots: built ahead of them (meshAhead), or the first time they are. */
    private static VertexBuffer archMesh() {
        if (archMesh == null) {
            archMesh = bake(VertexFormat.Mode.QUADS, 5000000, ProximaCmeCosmos::arches);
        }
        return archMesh;
    }

    /** A shape into a vertex buffer of its own, through memory of its own that is freed after (the shared one would stay that big). */
    private static VertexBuffer bake(VertexFormat.Mode mode, int bytes, Consumer<BufferBuilder> shape) {
        try (ByteBufferBuilder memory = new ByteBufferBuilder(bytes)) {
            BufferBuilder b = new BufferBuilder(memory, mode, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
            shape.accept(b);
            return ProximaCosmos.upload(b.buildOrThrow());
        }
    }

    /** A sphere on the origin, mapped as {@link ProximaCosmos#sphere} maps it. */
    private static void sphere(BufferBuilder b, double radius, int rows, int columns) {
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < columns; j++) {
                int[][] corners = {{i, j}, {i, j + 1}, {i + 1, j + 1}, {i + 1, j}};
                for (int[] c : corners) {
                    double phi = c[1] / (double) columns * Math.PI * 2.0;
                    double theta = c[0] / (double) rows * Math.PI;
                    Vec3 n = new Vec3(-Math.cos(phi) * Math.sin(theta), Math.cos(theta), Math.sin(phi) * Math.sin(theta));
                    ProximaCosmos.vertex(b, n.scale(radius), (float) c[1] / columns, (float) c[0] / rows, WHITE, 1.0F, n);
                }
            }
        }
    }

    /** The plasma arches: nine round the star and two great ones over the surface shot's path, each a bundle of 11 strands. */
    private static void arches(BufferBuilder b) {
        Mulberry r = new Mulberry(21);
        for (int i = 0; i < 9; i++) {
            Vec3 a = new Vec3(r.next() * 2.0 - 1.0, r.next() * 2.0 - 1.0, r.next() * 2.0 - 1.0).normalize();
            Vec3 side = new Vec3(r.next() * 2.0 - 1.0, r.next() * 2.0 - 1.0, r.next() * 2.0 - 1.0).cross(a).normalize();
            double span = 0.25 + r.next() * 0.35;
            double h = 0.25 + r.next() * 0.5;
            double rad = 0.016 + r.next() * 0.018;
            arch(b, r, a, side, span, h, rad);
        }
        arch(b, r, SKIM.add(SKIM_F.scale(0.5)).normalize(), AX, 0.42, 0.34, 0.012);
        arch(b, r, SKIM.add(SKIM_F.scale(0.85)).normalize(), AX.add(SKIM_F.scale(0.4)).normalize(), 0.3, 0.2, 0.014);
    }

    private static void arch(BufferBuilder b, Mulberry r, Vec3 a, Vec3 side, double span, double h, double rad) {
        Vec3 from = a.subtract(side.scale(span)).normalize();
        Vec3 to = a.add(side.scale(span)).normalize();
        Vec3 mid = a.scale(1.0 + h * 1.35);
        Vec3 wide = side.cross(a).normalize();
        Vec3 up = a.normalize();
        double[] qs = {0.0, 0.12, 0.3, 0.5, 0.7, 0.88, 1.0};
        for (int n = 0; n < 11; n++) {
            double ox = (r.next() - 0.5) * rad * 9.0;
            double oy = (r.next() - 0.5) * rad * 9.0;
            double tw = r.next() * 6.28;
            double seed = r.next();
            Vec3[] points = new Vec3[qs.length];
            for (int i = 0; i < qs.length; i++) {
                double q = qs[i];
                Vec3 p = from.scale((1.0 - q) * (1.0 - q)).add(mid.scale(2.0 * q * (1.0 - q))).add(to.scale(q * q));
                double fan = 0.35 + 1.2 * Math.sin(q * Math.PI);
                points[i] = p.add(wide.scale((ox * Math.cos(tw * q) + oy * Math.sin(tw * q)) * fan))
                    .add(up.scale((oy * Math.cos(tw * q) - ox * Math.sin(tw * q)) * fan * 0.7));
            }
            ProximaCmeShapes.tube(b, curve(points, 72), rad * (0.12 + 0.22 * r.next()), 5, seedRgb(seed), 1.0F);
        }
    }

    /** 900 streaks of light falling into the star from every side (moved in the vertex shader). */
    private static void infall(BufferBuilder b) {
        Mulberry r = new Mulberry(77);
        float[][] corners = {{0.0F, -1.0F}, {1.0F, -1.0F}, {1.0F, 1.0F}, {0.0F, 1.0F}};
        for (int i = 0; i < 900; i++) {
            double z = r.next() * 2.0 - 1.0;
            double a = r.next() * 6.2832;
            double s = Math.sqrt(Math.max(0.0, 1.0 - z * z));
            Vec3 d = new Vec3(s * Math.cos(a), z, s * Math.sin(a));
            int seed = seedRgb(r.next());
            for (float[] c : corners) {
                ProximaCosmos.vertex(b, d, c[0], c[1], seed, 1.0F, d);
            }
        }
    }

    /** The relay lens's frame: a ring, six panels leaning back round it and their struts. */
    private static void relayFrame(BufferBuilder b) {
        torus(b, RELAY_C, ZX, ZY, 1.25, 0.05, 8, 96, WHITE);
        double lean = 0.45;
        for (int i = 0; i < 6; i++) {
            double phi = i / 6.0 * Math.PI * 2.0;
            Vec3 hx = ZX.scale(Math.cos(phi)).add(ZY.scale(Math.sin(phi)));
            Vec3 hy = ZY.scale(Math.cos(phi)).subtract(ZX.scale(Math.sin(phi)));
            Vec3 bx = hx.scale(Math.cos(lean)).add(AX.scale(Math.sin(lean)));
            Vec3 bz = AX.scale(Math.cos(lean)).subtract(hx.scale(Math.sin(lean)));
            ProximaCmeShapes.box(b, RELAY_C.add(hx.scale(1.72)).add(AX.scale(0.12)), bx.scale(0.375), hy.scale(0.25), bz.scale(0.02), WHITE, 1.0F);
            ProximaCmeShapes.box(b, RELAY_C.add(hx.scale(1.05)), hx.scale(0.25), hy.scale(0.015), AX.scale(0.015), WHITE, 1.0F);
        }
    }

    /** A ring as three.js builds a torus: uv.x along it, uv.y round its tube. */
    private static void torus(BufferBuilder b, Vec3 centre, Vec3 ex, Vec3 ey, double radius, double tube, int sides, int segments, int rgb) {
        Vec3 ez = ex.cross(ey).normalize();
        for (int j = 0; j < segments; j++) {
            for (int i = 0; i < sides; i++) {
                int[][] corners = {{j, i}, {j + 1, i}, {j + 1, i + 1}, {j, i + 1}};
                for (int[] c : corners) {
                    double u = (double) c[0] / segments * Math.PI * 2.0;
                    double v = (double) c[1] / sides * Math.PI * 2.0;
                    Vec3 out = ex.scale(Math.cos(u)).add(ey.scale(Math.sin(u)));
                    Vec3 n = out.scale(Math.cos(v)).add(ez.scale(Math.sin(v)));
                    ProximaCosmos.vertex(b, centre.add(out.scale(radius)).add(n.scale(tube)), (float) c[0] / segments, (float) c[1] / sides, rgb,
                        1.0F, n);
                }
            }
        }
    }

    /** Points spaced evenly along three.js's (centripetal) Catmull-Rom curve through {@code p}. */
    private static Vec3[] curve(Vec3[] p, int segments) {
        int samples = 200;
        Vec3[] fine = new Vec3[samples + 1];
        double[] run = new double[samples + 1];
        for (int i = 0; i <= samples; i++) {
            fine[i] = catmullRom(p, (double) i / samples);
            run[i] = i == 0 ? 0.0 : run[i - 1] + fine[i].distanceTo(fine[i - 1]);
        }
        Vec3[] out = new Vec3[segments + 1];
        int at = 0;
        for (int s = 0; s <= segments; s++) {
            double want = run[samples] * s / segments;
            while (at < samples - 1 && run[at + 1] < want) {
                at++;
            }
            double span = run[at + 1] - run[at];
            out[s] = fine[at].lerp(fine[at + 1], span > 1.0E-12 ? Mth.clamp((want - run[at]) / span, 0.0, 1.0) : 0.0);
        }
        return out;
    }

    private static Vec3 catmullRom(Vec3[] p, double t) {
        int l = p.length;
        double x = (l - 1) * t;
        int i = (int) Math.floor(x);
        double w = x - i;
        if (i >= l - 1) {
            i = l - 2;
            w = 1.0;
        }
        Vec3 p0 = i > 0 ? p[i - 1] : p[0].scale(2.0).subtract(p[1]);
        Vec3 p1 = p[i];
        Vec3 p2 = p[i + 1];
        Vec3 p3 = i + 2 < l ? p[i + 2] : p[l - 1].scale(2.0).subtract(p[l - 2]);
        double dt0 = Math.pow(p0.distanceToSqr(p1), 0.25);
        double dt1 = Math.pow(p1.distanceToSqr(p2), 0.25);
        double dt2 = Math.pow(p2.distanceToSqr(p3), 0.25);
        if (dt1 < 1.0E-4) {
            dt1 = 1.0;
        }
        if (dt0 < 1.0E-4) {
            dt0 = dt1;
        }
        if (dt2 < 1.0E-4) {
            dt2 = dt1;
        }
        return new Vec3(spline(p0.x, p1.x, p2.x, p3.x, dt0, dt1, dt2, w), spline(p0.y, p1.y, p2.y, p3.y, dt0, dt1, dt2, w),
            spline(p0.z, p1.z, p2.z, p3.z, dt0, dt1, dt2, w));
    }

    private static double spline(double x0, double x1, double x2, double x3, double dt0, double dt1, double dt2, double w) {
        double t1 = ((x1 - x0) / dt0 - (x2 - x0) / (dt0 + dt1) + (x2 - x1) / dt1) * dt1;
        double t2 = ((x2 - x1) / dt1 - (x3 - x1) / (dt1 + dt2) + (x3 - x2) / dt2) * dt1;
        double c2 = -3.0 * x1 + 3.0 * x2 - 2.0 * t1 - t2;
        double c3 = 2.0 * x1 - 2.0 * x2 + t1 + t2;
        return x1 + t1 * w + c2 * w * w + c3 * w * w * w;
    }

    // ---- The relay lens. ------------------------------------------------------------------------------------------------------

    /** The relay's hex tiles: where each sits, how near the rim it is (0 middle, 1 rim), its own number. The previz's {@code hexLens}. */
    private static final class Lens {
        final int count;
        final double radius;
        final double half;
        final double[] centre;
        final double[] radial;
        final double[] seed;

        Lens(Vec3 middle, int rings, double spacing, double tileR, int seedBase) {
            Mulberry r = new Mulberry(seedBase);
            int n = 3 * rings * (rings + 1) + 1;
            this.count = n;
            this.radius = tileR;
            this.half = tileR * 0.15;
            this.centre = new double[n * 3];
            this.radial = new double[n];
            this.seed = new double[n];
            int i = 0;
            for (int q = -rings; q <= rings; q++) {
                for (int s = -rings; s <= rings; s++) {
                    if (Math.abs(q + s) > rings) {
                        continue;
                    }
                    double x = spacing * (q + s / 2.0);
                    double y = spacing * s * 0.866;
                    Vec3 at = middle.add(AXU.scale(x)).add(AXV.scale(y));
                    // (the previz draws a place on the shell for every tile, even one that never flies: the numbers after it follow)
                    r.next();
                    r.next();
                    r.next();
                    this.centre[i * 3] = at.x;
                    this.centre[i * 3 + 1] = at.y;
                    this.centre[i * 3 + 2] = at.z;
                    this.radial[i] = Math.hypot(x, y) / (rings * spacing);
                    this.seed[i] = r.next();
                    i++;
                }
            }
        }
    }

    // ---- Small sums. ----------------------------------------------------------------------------------------------------------

    /** The previz's random numbers (mulberry32, its {@code rng}), bit for bit, so its layouts come out the same. */
    private static final class Mulberry {
        private int state;

        Mulberry(int seed) {
            this.state = seed;
        }

        double next() {
            this.state += 0x6D2B79F5;
            int t = this.state;
            t = (t ^ (t >>> 15)) * (t | 1);
            t ^= t + (t ^ (t >>> 7)) * (t | 61);
            return ((t ^ (t >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
        }
    }

    /** The previz's hash2: a steady number in [0, 1) for two whole numbers, bit for bit. */
    private static double hash2(int i, int j) {
        int n = i * 374761393 ^ j * 668265263;
        n = (n ^ (n >>> 13)) * 1274126177;
        return ((n ^ (n >>> 16)) & 0xFFFFFFFFL) / 4294967296.0;
    }

    /** The turn whose x, y and z axes go to these (at right angles to each other, of length 1). */
    private static Quaterniond basis(Vec3 x, Vec3 y, Vec3 z) {
        return new Quaterniond().setFromNormalized(new Matrix3d(x.x, x.y, x.z, y.x, y.y, y.z, z.x, z.y, z.z));
    }

    private static Vec3 rotate(Quaterniond q, Vec3 v) {
        Vector3d r = q.transform(new Vector3d(v.x, v.y, v.z));
        return new Vec3(r.x, r.y, r.z);
    }

    /** {@code v} turned as a turn taking {@code from} onto {@code to} would turn it (three.js's setFromUnitVectors). */
    private static Vec3 turn(Vec3 from, Vec3 to, Vec3 v) {
        Vec3 axis = from.cross(to);
        double sin = axis.length();
        double cos = from.dot(to);
        if (sin < 1.0E-9) {
            return cos > 0.0 ? v : v.scale(-1.0);
        }
        Vec3 k = axis.scale(1.0 / sin);
        return v.scale(cos).add(k.cross(v).scale(sin)).add(k.scale(k.dot(v) * (1.0 - cos)));
    }

    /** A number 0 to 1 in a colour's red and green bytes (cme_deep's seedOf). */
    private static int seedRgb(double seed) {
        int q = (int) Math.round(Mth.clamp(seed, 0.0, 1.0) * 65535.0);
        return (q >> 8) << 16 | (q & 0xFF) << 8;
    }

    /** From colour {@code a} to {@code b}, {@code k} of the way. */
    private static int mix(int a, int b, double k) {
        double q = Mth.clamp(k, 0.0, 1.0);
        return rgb(((a >> 16 & 255) * (1.0 - q) + (b >> 16 & 255) * q) / 255.0, ((a >> 8 & 255) * (1.0 - q) + (b >> 8 & 255) * q) / 255.0,
            ((a & 255) * (1.0 - q) + (b & 255) * q) / 255.0);
    }

    private static int rgb(double r, double g, double b) {
        return channel(r) << 16 | channel(g) << 8 | channel(b);
    }

    private static int channel(double x) {
        return (int) Math.round(Mth.clamp(x, 0.0, 1.0) * 255.0);
    }

    /** An sRGB colour as linear light (as three.js reads a hex colour). */
    private static int linear(int srgb) {
        return rgb(decode(srgb >> 16 & 0xFF), decode(srgb >> 8 & 0xFF), decode(srgb & 0xFF));
    }

    private static double decode(int c) {
        double x = c / 255.0;
        return x <= 0.04045 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4);
    }

    private static double smooth(double x) {
        return ProximaCmePlan.smooth(x);
    }

    private static double sramp(double t, double from, double to) {
        return smooth((t - from) / (to - from));
    }

    /** Up from {@code a} to {@code b}, down from {@code c} to {@code d}. */
    private static double window(double t, double a, double b, double c, double d) {
        return sramp(t, a, b) * (1.0 - sramp(t, c, d));
    }

    private static double out3(double x) {
        return 1.0 - Math.pow(1.0 - Mth.clamp(x, 0.0, 1.0), 3.0);
    }

    private static double ease5(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * k * (k * (6.0 * k - 15.0) + 10.0);
    }

    private static double lerp(double a, double b, double k) {
        return a + (b - a) * k;
    }

    static {
        for (int c = 0; c < 6; c++) {
            double theta = c / 6.0 * Math.PI * 2.0;
            Vec3 d = QX.scale(Math.sin(theta)).add(QZ.scale(Math.cos(theta)));
            HEX[c][0] = d.x;
            HEX[c][1] = d.y;
            HEX[c][2] = d.z;
        }
        RELAY_LENS = new Lens(RELAY_C, 4, 0.2, 0.112, 8);
        for (int i = 0; i < RIBBONS; i++) {
            RIBBON[i] = new Strip(RIBBON_STEPS + 1);
        }

        int panels = ProximaCosmos.PANELS.length;
        PANEL_C = new Vec3[panels];
        PANEL_N = new Vec3[panels];
        PANEL_ANGLE = new double[panels];
        PANEL_R = new double[panels][3];
        PANEL_TORN = new int[panels];
        Mulberry own = new Mulberry(1234);
        for (int i = 0; i < panels; i++) {
            Vec3[] f = ProximaCosmos.PANELS[i];
            PANEL_C[i] = f[0].add(f[1]).add(f[2]).scale(1.0 / 3.0);
            PANEL_N[i] = PANEL_C[i].normalize();
            PANEL_ANGLE[i] = Math.acos(Mth.clamp(PANEL_N[i].dot(AX), -1.0, 1.0));
            PANEL_R[i][0] = own.next();
            PANEL_R[i][1] = own.next();
            PANEL_R[i][2] = own.next();
            // the belt round the waist: these are torn off, jolt by jolt from the fifth, and the star shows through
            double z = Math.abs(PANEL_C[i].dot(AX));
            double a = PANEL_R[i][0];
            double b = PANEL_R[i][1];
            PANEL_TORN[i] = z < 0.64 && b < 1.06 - z * 0.75 ? 4 + (int) Math.floor(a * 0.6 * 8.99 + (1.0 - b) * 0.39 * 8.99) : -1;
        }

        int tiles = ProximaCosmos.TILE_END.length;
        TILE_RAD = new double[tiles];
        TILE_Q = new double[tiles];
        TILE_Q2 = new double[tiles];
        int i = 0;
        // in the order ProximaCosmos laid them out
        for (int q = -6; q <= 6; q++) {
            for (int r = -6; r <= 6; r++) {
                if (Math.abs(q + r) > 6) {
                    continue;
                }
                TILE_RAD[i] = Math.hypot(0.2 * (q + r / 2.0), 0.2 * r * 0.866);
                TILE_Q[i] = hash2(q + 40, r + 40);
                TILE_Q2[i] = hash2(q + 80, r + 11);
                i++;
            }
        }
    }
}
