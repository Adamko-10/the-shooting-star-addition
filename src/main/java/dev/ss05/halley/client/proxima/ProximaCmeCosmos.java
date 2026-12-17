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
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.HalleyClientConfig;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME's film far from Earth (2026-12-17, task C3): the star, the inside of its sphere, the iris, the lens, the
 * long charge, the implosion, the shot and the relay.
 *
 * <p>The previz Adam approved ({@code RETURN/previz/C2}: {@code cmeDeep} and the film's shots {@code star} to {@code relay} in
 * {@code story.js}, the deep-space half of {@code cme.js}) rebuilt in its own units: the star's radius is 1, the shell's 1.9, the iris
 * looks along {@link #AX}, the lens hangs 3 out along it and the relay lens 120. Its clock is the film's seconds (ticks / 20), its moments
 * {@link ProximaCmePlan}'s. Its random layouts (the arches, the panels, the mirrors, the tiles, the streaks) come from the previz's own
 * random numbers (its {@code rng}, ported), so they lie where they lay there. One shader ({@code cme_deep}), a material per Mode; the
 * backdrop is Proxima's ({@link ProximaCosmos#backdrop}). What stands still is built once into vertex buffers (the shell, the mirrors,
 * which trim themselves in the vertex shader, the ribs, the girders, the arches, the streams); per frame only the tiles, the iris's
 * blades, the bolt and the lights. The previz's screen effects (pinch, ripple, flash, impact frames) are {@link ProximaCmeFx}'s.
 */
public final class ProximaCmeCosmos {
    // the materials (cme_deep.fsh)
    private static final int STAR = 1;
    private static final int SHELL = 2;
    private static final int GLOW = 3;
    private static final int BAND = 4;
    private static final int ARCH = 5;
    private static final int RIB = 6;
    private static final int GIRDER = 7;
    private static final int MIRROR = 8;
    private static final int IRIS = 9;
    private static final int SOLID = 10;
    private static final int TILE = 11;
    private static final int FRAME = 12;
    private static final int STREAM = 13;
    private static final int BEAM = 14;
    private static final int INFALL = 15;
    private static final int SHOCK = 16;
    private static final int WARP = 17;
    private static final int NEBULA = 18;
    private static final int VIGNETTE = 19;

    private static final Vec3 X = new Vec3(1.0, 0.0, 0.0);
    private static final Vec3 Y = new Vec3(0.0, 1.0, 0.0);
    private static final Vec3 Z = new Vec3(0.0, 0.0, 1.0);
    /** The way the sphere's iris looks; the bolt leaves along it. */
    private static final Vec3 AX = new Vec3(0.55, 0.32, 4.6).normalize();
    private static final Vec3 AXU = AX.cross(Y).normalize();
    private static final Vec3 AXV = AXU.cross(AX).normalize();
    /** Y turned onto {@link #AX} (the previz's AXQ: the tiles and the bolt): where X and Z go. */
    private static final Vec3 QX = turn(Y, AX, X);
    private static final Vec3 QZ = turn(Y, AX, Z);
    /** Z turned onto {@link #AX} (AXQZ: the iris, the girders, the relay's frame): where X and Y go. */
    private static final Vec3 ZX = turn(Z, AX, X);
    private static final Vec3 ZY = turn(Z, AX, Y);
    private static final double SHELL_R = 1.9;
    /** The cap round the axis left open for the iris (radians from it). */
    private static final double CAP = 0.5;
    private static final Vec3 IRIS_AT = AX.scale(SHELL_R * Math.cos(CAP));
    private static final double IRIS_R = SHELL_R * Math.sin(CAP) * 1.03;
    private static final Vec3 LENS_C = AX.scale(3.0);
    private static final Vec3 LENS_B = AX.scale(3.36);
    /** Where everything falls in. */
    private static final Vec3 LENS_MID = AX.scale(3.1);
    private static final double RELAY = 120.0;
    private static final Vec3 RELAY_C = AX.scale(RELAY);
    /** The surface shot's way over the star, and its heading. */
    private static final Vec3 SKIM = AXU.scale(0.94).add(AXV.scale(0.34)).normalize();
    private static final Vec3 SKIM_F = AX.cross(SKIM).normalize();

    // the film's moments in seconds (the plan's ticks / 20, as the previz counts)
    private static final double T_STAR = ProximaCmePlan.STAR / 20.0;
    private static final double T_CLIMB = ProximaCmePlan.CLIMB / 20.0;
    private static final double T_INSIDE = ProximaCmePlan.INSIDE / 20.0;
    private static final double T_IRIS_SHOT = ProximaCmePlan.IRIS_SHOT / 20.0;
    private static final double T_IRIS = ProximaCmePlan.IRIS / 20.0;
    private static final double T_GATHER = ProximaCmePlan.GATHER / 20.0;
    private static final double T_CHARGE = ProximaCmePlan.CHARGE / 20.0;
    private static final double T_IMPLOSION = ProximaCmePlan.IMPLOSION / 20.0;
    private static final double T_POINT = ProximaCmePlan.POINT / 20.0;
    private static final double T_BOUNCE = ProximaCmePlan.BOUNCE / 20.0;
    private static final double T_FIRE = ProximaCmePlan.FIRE / 20.0;
    private static final double T_RIDE = ProximaCmePlan.RIDE / 20.0;
    private static final double T_RELAY_SHOT = ProximaCmePlan.RELAY_SHOT / 20.0;
    private static final double T_RELAY_HIT = ProximaCmePlan.RELAY_HIT / 20.0;
    private static final double T_GATE = ProximaCmePlan.GATE / 20.0;
    // moments only the previz has (its seconds, at ticks 516, 576, 980, 988 and 1020): the iris shot swinging round to the side,
    // the bolt going out before the cut to Earth, the relay cooling
    private static final double T_PAN = 25.8;
    private static final double T_PANNED = 28.8;
    private static final double T_BOLT_OUT = 49.0;
    private static final double T_RELAY_COOL = 49.4;
    private static final double T_RELAY_COOLED = 51.0;

    // the previz's sprite colours were sRGB hex, which three.js turns to linear light; the float ones were linear already
    private static final int CORONA = linear(0xFF4A26);
    private static final int HALO = linear(0xFF1F3A);
    private static final int LENS_LIGHT = linear(0xFFE2D0);
    private static final int RAY = linear(0xFFD8C4);
    private static final int WHITE = 0xFFFFFF;

    /** Each hex tile's six corners, as directions round its axis (the previz's hexagonal prism, turned by AXQ). */
    private static final double[][] RING = new double[6][3];
    /** One tile's twelve corners this frame. */
    private static final double[][] CORNER = new double[12][3];
    private static final Lens LENS_FRONT;
    private static final Lens LENS_BACK;
    private static final Lens RELAY_LENS;

    @Nullable
    private static ShaderInstance shader;
    @Nullable
    private static VertexBuffer starMesh;
    @Nullable
    private static VertexBuffer shellMesh;
    @Nullable
    private static VertexBuffer ribMesh;
    @Nullable
    private static VertexBuffer girderMesh;
    @Nullable
    private static VertexBuffer irisRingMesh;
    @Nullable
    private static VertexBuffer mirrorMesh;
    @Nullable
    private static VertexBuffer archMesh;
    @Nullable
    private static VertexBuffer streamMesh;
    @Nullable
    private static VertexBuffer infallMesh;
    @Nullable
    private static VertexBuffer warpMesh;
    @Nullable
    private static VertexBuffer shockMesh;
    @Nullable
    private static VertexBuffer relayFrameMesh;
    /** Set once it has failed: it said so in the log and draws nothing more this session. */
    private static boolean broken;
    /** This frame's: the camera's heading, the exposure (the previz's G.exp), how much the white flashes are toned down. */
    private static Vec3 heading = Z;
    private static double exposure = 1.0;
    private static double flashes = 1.0;

    private ProximaCmeCosmos() {
    }

    public static void setShader(@Nullable ShaderInstance loaded) {
        shader = loaded;
    }

    /** Whether the film is out there at its tick {@code ct}. */
    public static boolean covers(float ct) {
        return ct >= ProximaCmePlan.STAR && ct < ProximaCmePlan.GATE;
    }

    /** From the film's overlay pass, under its captions; {@code ct}: the film's tick, {@code weight}: how much of the view it holds. */
    public static void render(GuiGraphics graphics, ProximaCmeFx fx, float ct, float weight) {
        ShaderInstance program = shader;
        if (program == null || broken || Float.isNaN(ct) || !covers(ct) || weight <= 0.5F || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return;
        }
        // whatever the overlay pass has drawn so far goes first, then the scene covers it
        graphics.flush();
        double t = ct / 20.0;
        Shot shot = shot(t);
        Window window = Minecraft.getInstance().getWindow();
        float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
        Vec3 forward = shot.look.subtract(shot.eye).normalize();
        Vec3 right = forward.cross(shot.up);
        if (right.lengthSqr() < 1.0E-10) {
            right = forward.cross(Math.abs(forward.y) < 0.9 ? Y : X);
        }
        right = right.normalize();
        Vec3 up = right.cross(forward).normalize();
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(shot.fov), aspect, (float) shot.near, (float) shot.far);
        Matrix4f view = new Matrix4f().lookAt((float) shot.eye.x, (float) shot.eye.y, (float) shot.eye.z, (float) shot.look.x,
            (float) shot.look.y, (float) shot.look.z, (float) up.x, (float) up.y, (float) up.z);
        ProximaCosmos.Pass pass = new ProximaCosmos.Pass(view, proj, shot.eye, right, up, (float) t);
        heading = forward;
        exposure = shot.exposure;
        flashes = HalleyClientConfig.worldFlashes() ? 1.0 : 1.0 / 3.0;

        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.disableCull();
        try {
            meshes();
            scene(program, pass, shot, t);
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

    // ---- The cameras. -----------------------------------------------------------------------------------------------------

    /** One frame's camera: where it is (shaken), what it looks at, its up, lens, depth range, exposure, the cave's dark edges. */
    private record Shot(Vec3 eye, Vec3 look, Vec3 up, double fov, double near, double far, double exposure, double vignette,
                        boolean riding) {
    }

    /** The previz's cameras, shot by shot (its {@code frame}: star, inside, iris, charge, implode, fire, relay). */
    private static Shot shot(double t) {
        double ct = t * 20.0;
        double cv = ProximaCmePlan.cave(ct);
        Vec3 eye;
        Vec3 look;
        Vec3 up = Y;
        double fov;
        // near and far for each shot: the surface shot flies 0.03 radii over the star, the relay shot sees 700 out
        double near = 0.01;
        double far = 100.0;
        double exp = 1.0;
        double vignette = 0.0;
        double shake = 0.0;
        boolean riding = false;
        if (t < T_CLIMB) {
            // out of the white, low over the surface, flying under the great arch
            double q = (t - T_STAR) / (T_CLIMB - T_STAR);
            Vec3 over = SKIM.add(SKIM_F.scale(lerp(0.0, 0.34, q))).normalize();
            Vec3 fwd = SKIM_F.subtract(over.scale(SKIM_F.dot(over))).normalize();
            eye = over.scale(lerp(1.045, 1.03, smooth(q)));
            look = eye.add(fwd).subtract(over.scale(0.16));
            up = over;
            fov = 62.0;
            near = 0.0008;
            exp = 0.9;
        } else if (t < T_INSIDE) {
            // then straight up, the star still filling the frame, the inside of the sphere opening above
            double q = smooth((t - T_CLIMB) / (T_INSIDE - T_CLIMB));
            Vec3 over = SKIM.add(SKIM_F.scale(0.34)).normalize();
            Vec3 fwd = SKIM_F.subtract(over.scale(SKIM_F.dot(over))).normalize();
            eye = over.scale(lerp(1.03, 1.62, q));
            look = eye.add(fwd.scale(lerp(1.0, 0.25, q))).add(over.scale(lerp(-0.16, -1.0, q)));
            up = over.lerp(fwd, q * 0.9).normalize();
            fov = lerp(62.0, 70.0, q);
            near = 0.0008;
            exp = 0.9;
        } else if (t < T_IRIS_SHOT) {
            // between the star below and the wall above, sweeping round to the iris
            double a = lerp(1.25, 0.72, smooth((t - T_INSIDE) / (T_IRIS_SHOT - T_INSIDE)));
            Vec3 side = SKIM.subtract(AX.scale(SKIM.dot(AX))).normalize();
            Vec3 over = AX.scale(Math.cos(a)).add(side.scale(Math.sin(a)));
            Vec3 fwd = AX.scale(Math.sin(a)).subtract(side.scale(Math.cos(a)));
            eye = over.scale(1.6);
            look = eye.add(fwd).add(over.scale(0.3));
            up = over;
            fov = 78.0;
            near = 0.002;
        } else if (t < T_CHARGE) {
            // outside, square on to the iris, then round to the side as the tiles fly
            double e = smooth((t - T_IRIS_SHOT) / (T_CHARGE - T_IRIS_SHOT));
            double q = sramp(t, T_PAN, T_PANNED);
            eye = AX.scale(lerp(6.0, 7.4, e)).add(AXU.scale(lerp(0.5, 5.0, q))).add(AXV.scale(lerp(0.2, 1.5, q)));
            look = AX.scale(lerp(1.2, 2.3, q));
            fov = 40.0;
        } else if (t < T_IMPLOSION) {
            // side on, so the bolt will cross the frame; a slow push in, the shake building
            double e = smooth((t - T_CHARGE) / (T_IMPLOSION - T_CHARGE));
            eye = sideCam(e);
            look = AX.scale(lerp(2.2, 2.6, e));
            fov = 46.0;
            shake = 0.004 + 0.02 * smooth(ProximaCmePlan.charge(ct)) + 0.03 * smooth(ProximaCmePlan.over(ct));
        } else if (t < T_FIRE) {
            // the same view, dragged toward the lens as everything else is, thrown back by the bounce
            double b = t - T_BOUNCE;
            double thrown = b > 0.0 ? 1.0 - Math.exp(-b / 0.22) : 0.0;
            Vec3 home = sideCam(1.0);
            Vec3 close = LENS_MID.add(AXU.scale(2.7)).add(AXV.scale(0.75)).add(AX.scale(0.55));
            eye = b <= 0.0 ? home.lerp(close, smooth(ProximaCmePlan.ramp(t, T_IMPLOSION, T_POINT + 0.2))) : close.lerp(home, thrown);
            look = AX.scale(2.6).lerp(LENS_MID, b <= 0.0 ? smooth(ProximaCmePlan.ramp(t, T_IMPLOSION, T_IMPLOSION + 1.0)) : 1.0 - thrown)
                .add(AX.scale(0.3 * thrown));
            fov = b <= 0.0 ? lerp(46.0, 40.0, cv) : lerp(40.0, 52.0, thrown);
            shake = b <= 0.0 ? 0.05 * ProximaCmePlan.ramp(t, T_IMPLOSION, T_POINT) * (t < T_POINT ? 1.0 : 0.0) : 0.22 * Math.exp(-b / 0.3);
            exp = b <= 0.0 ? lerp(1.0, 0.62, cv) : 1.0;
            vignette = b <= 0.0 ? 1.6 * cv : 0.0;
        } else if (t < T_RIDE) {
            // it fires: the same side view for the shot
            eye = sideCam(1.0);
            look = AX.scale(lerp(2.9, 4.6, sramp(t, T_FIRE, T_RIDE)));
            fov = 52.0;
            shake = 0.12 * ProximaCmePlan.pulse(t, T_FIRE, 0.5);
            far = 400.0;
        } else if (t < T_RELAY_SHOT) {
            // riding beside the bolt, the stars in streaks
            double along = lerp(16.0, 72.0, (t - T_RIDE) / (T_RELAY_SHOT - T_RIDE));
            eye = AX.scale(along).add(AXU.scale(2.0)).add(AXV.scale(0.7));
            look = AX.scale(along + 9.0).add(AXU.scale(0.4));
            fov = 60.0;
            shake = 0.012;
            far = 400.0;
            riding = true;
        } else {
            // off the bolt's line, close to the relay lens, a slow push in
            double e = smooth((t - T_RELAY_SHOT) / (T_GATE - T_RELAY_SHOT));
            eye = RELAY_C.add(AXU.scale(lerp(5.6, 4.4, e))).add(AXV.scale(1.4)).add(AX.scale(lerp(-3.4, -2.6, e)));
            look = RELAY_C.add(AX.scale(0.6));
            fov = 44.0;
            shake = 0.03 * ProximaCmePlan.pulse(t, T_RELAY_HIT, 0.5);
            far = 1000.0;
        }
        if (shake > 1.0E-5) {
            eye = eye.add(new Vec3(Math.sin(t * 61.0), Math.sin(t * 47.0 + 1.0), Math.sin(t * 53.0 + 2.0)).scale(shake));
        }
        return new Shot(eye, look, up, fov, near, far, exp, vignette, riding);
    }

    /** The side view of the charge and the shot, {@code q} of the way through its push in. */
    private static Vec3 sideCam(double q) {
        return AX.scale(lerp(5.6, 5.0, q)).add(AXU.scale(lerp(5.2, 4.3, q))).add(AXV.scale(1.3));
    }

    // ---- The scene. -------------------------------------------------------------------------------------------------------

    private static void scene(ShaderInstance program, ProximaCosmos.Pass p, Shot shot, double t) {
        double ct = t * 20.0;
        double ch = smooth(ProximaCmePlan.charge(ct));
        double ov = smooth(ProximaCmePlan.over(ct));
        double cv = ProximaCmePlan.cave(ct);
        double fire = ProximaCmePlan.pulse(t, T_FIRE, 0.4);
        double open = sramp(t, T_IRIS, T_IRIS + 3.0);
        double bounce = ProximaCmePlan.pulse(t, T_BOUNCE, 0.35);
        boolean sphere = t < T_RIDE;

        // the deep sky: Proxima's backdrop (its warp draws the stars out while we ride the bolt), the previz's dust haze over it
        ShaderInstance space = ProximaCosmos.shader();
        if (space != null) {
            ProximaCosmos.backdropFrame(heading, shot.riding ? 0.6 : 0.0);
            ProximaCosmos.backdrop(space, p, 1.0F, 1.0F);
            light();
        } else {
            RenderSystem.disableBlend();
        }
        RenderSystem.disableDepthTest();
        nebula(program, p);

        // ---- solid things ----
        ProximaCosmos.opaque();
        // the star shrinks into itself in the implosion, its arches with it
        double size = 1.0 - 0.42 * cv;
        ProximaCosmos.Pass star = scaled(p, Vec3.ZERO, size);
        if (sphere) {
            double bright = (1.9 + 0.9 * fire) * (1.0 - 0.34 * ch * (1.0 - sramp(t, T_FIRE, T_FIRE + 3.0))) * (1.0 - 0.8 * cv);
            use(program, star, STAR, (float) bright, (float) size, 0.0F, 0.0F);
            ProximaCosmos.draw(program, star, starMesh);
            float lit = (float) ((1.0 - 0.3 * ch) * (1.0 - 0.9 * cv));
            use(program, p, SHELL, lit, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, shellMesh);
            use(program, p, RIB, (float) (1.0 + 5.0 * ch + 4.0 * ov), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, ribMesh);
            use(program, p, GIRDER, 0.0F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, girderMesh);
            use(program, p, SOLID, 0.0F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, irisRingMesh);
            use(program, p, MIRROR, lit, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, mirrorMesh);
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.TRIANGLES);
            irisBlades(b, open);
            use(program, p, IRIS, lit, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
        }
        double brk = t - T_BOUNCE;
        if (sphere && t >= T_GATHER) {
            // the lens: its tiles fly off the shell and lock in, heat from the rim inward, recoil, are wrung into the middle by the
            // implosion, and a sixth of them tumble away glowing after the bounce
            double gather = (t - T_GATHER) / 2.2 * 1.9;
            double recoil = (brk < 0.0 ? 0.0 : 0.42 * Math.exp(-brk * 2.2) * Math.cos(brk * 7.0))
                + (t < T_FIRE ? 0.0 : 0.34 * Math.exp(-(t - T_FIRE) * 1.5) * Math.cos((t - T_FIRE) * 5.0));
            double heat = Math.max(0.0, 0.62 * ch + 0.38 * ov + cv - 0.7 * sramp(t, T_FIRE + 0.6, T_FIRE + 8.0));
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            tiles(b, LENS_FRONT, gather, recoil, cv, brk);
            tiles(b, LENS_BACK, gather, recoil, cv, brk);
            use(program, p, TILE, (float) heat, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
        }
        double relayHeat = sramp(t, T_RELAY_HIT, T_RELAY_HIT + 1.2) * (1.0 - 0.5 * sramp(t, T_RELAY_COOL, T_RELAY_COOLED));
        if (t >= T_FIRE) {
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            tiles(b, RELAY_LENS, 9.0, 0.0, 0.0, -1.0);
            use(program, p, TILE, (float) relayHeat, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
            use(program, p, FRAME, (float) (relayHeat * 0.8), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, relayFrameMesh);
        }

        // ---- light, added on ----
        light();
        if (sphere) {
            // the corona and the halo (the previz's sprites: over the whole picture when the camera skims the star, as there)
            glow(program, p, Vec3.ZERO, 12.0 * (1.0 - 0.7 * cv), HALO, (0.26 + 0.14 * open) * (1.0 - 0.97 * cv));
            glow(program, p, Vec3.ZERO, 4.6 * (1.0 - 0.6 * cv), CORONA, (0.7 + 0.2 * open + 0.2 * fire) * (1.0 - 0.95 * cv));
            use(program, star, ARCH, (float) (1.0 - 0.9 * cv), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, star, archMesh);
            double on = window(t, T_CHARGE, T_CHARGE + 0.8, T_POINT - 0.5, T_POINT) * (0.6 + 0.6 * ov + 1.5 * cv);
            if (on > 0.002) {
                use(program, p, STREAM, (float) on, (float) sramp(t, T_CHARGE, T_CHARGE + 1.6), 0.0F, 0.0F);
                ProximaCosmos.draw(program, p, streamMesh);
            }
        }
        implosion(program, p, t, cv, bounce);
        glow(program, p, LENS_C, 1.2 + 1.2 * ov + 2.5 * fire, LENS_LIGHT, (0.25 * ch + 0.45 * ov) * (1.0 - cv) + 0.6 * fire * flashes);
        if (t >= T_FIRE) {
            bolt(program, p, t);
            glow(program, p, RELAY_C, 1.5 + 2.5 * relayHeat, LENS_LIGHT, 0.7 * relayHeat);
        }
        if (shot.riding) {
            RenderSystem.disableDepthTest();
            use(program, p, WARP, (float) (t * 1.6), 0.7F, 0.8F, 0.0F);
            ProximaCosmos.draw(program, p, warpMesh);
        }
        if (shot.vignette > 0.001) {
            // the light falling in: the picture's edges darken with the cave
            RenderSystem.disableDepthTest();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.SRC_COLOR);
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            put(b, -1.0, -1.0, 0.0, 0.0F, 0.0F, 0.0, 0.0, 1.0);
            put(b, 1.0, -1.0, 0.0, 1.0F, 0.0F, 0.0, 0.0, 1.0);
            put(b, 1.0, 1.0, 0.0, 1.0F, 1.0F, 0.0, 0.0, 1.0);
            put(b, -1.0, 1.0, 0.0, 0.0F, 1.0F, 0.0, 0.0, 1.0);
            use(program, p, VIGNETTE, (float) shot.vignette, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, b);
        }
    }

    /** The dust and far stars' faint haze, so that space is never flat black (the previz's backdrop sphere). */
    private static void nebula(ShaderInstance program, ProximaCosmos.Pass p) {
        RenderSystem.depthMask(false);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        double s = 40.0;
        int[][] faces = {
            {1, -1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1}, {-1, -1, 1, -1, 1, 1, -1, 1, -1, -1, -1, -1},
            {-1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, -1}, {-1, -1, 1, -1, -1, -1, 1, -1, -1, 1, -1, 1},
            {1, -1, 1, 1, 1, 1, -1, 1, 1, -1, -1, 1}, {-1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1, -1},
        };
        Vec3 eye = p.eye();
        for (int[] f : faces) {
            for (int i = 0; i < 12; i += 3) {
                put(b, eye.x + f[i] * s, eye.y + f[i + 1] * s, eye.z + f[i + 2] * s, 0.0F, 0.0F, 0.0, 1.0, 0.0);
            }
        }
        use(program, p, NEBULA, 0.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, b);
    }

    /**
     * THE IMPLOSION, {@link ProximaCmePlan#IMPLOSION} to {@link ProximaCmePlan#FIRE}: 900 streaks of light falling in, four rings closing,
     * the point with its thin ray and its 8 ticks of stillness, then the bounce: a shell of light and a hard ring over the camera.
     */
    private static void implosion(ShaderInstance program, ProximaCosmos.Pass p, double t, double cv, double bounce) {
        double pull = window(t, T_IMPLOSION - 0.4, T_IMPLOSION + 0.5, T_POINT - 0.15, T_POINT + 0.1);
        if (pull > 0.001) {
            use(program, p, INFALL, (float) ((t - T_IMPLOSION) * (1.0 + 1.2 * ProximaCmePlan.ramp(t, T_IMPLOSION, T_POINT))),
                (float) (pull * 1.1), 0.0F, 0.0F);
            ProximaCosmos.draw(program, p, infallMesh);
        }
        BufferBuilder rings = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = 0; i < 4; i++) {
            double q = ProximaCmePlan.ramp(t, T_IMPLOSION + 0.05 + i * 0.32, T_IMPLOSION + 0.75 + i * 0.28);
            if (q > 0.0 && q < 1.0) {
                double r = Math.max(0.02, 4.6 * (1.0 - q * q));
                ProximaCosmos.band(rings, p, ProximaCosmos.circle(LENS_MID, AXU, AXV, r, 128), 0.024 * r, rgb(1.0, 0.395, 0.263),
                    (float) (0.85 * smooth(q * 4.0)), 1.0);
            }
        }
        use(program, p, BAND, 1.9F, 0.0F, 0.0F, 1.0F);
        ProximaCosmos.draw(program, p, rings);

        double s = t - T_BOUNCE;
        if (s >= 0.0 && s < 2.2) {
            double r = Math.max(0.001, 0.1 + s * 9.0);
            ProximaCosmos.Pass shell = scaled(p, LENS_MID, r);
            use(program, shell, SHOCK, (float) ((s > 0.0 ? 3.4 * Math.exp(-s / 0.55) : 0.0) * flashes), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, shell, shockMesh);
            double ring = Math.max(0.001, 0.1 + s * 12.0);
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.band(b, p, ProximaCosmos.circle(LENS_MID, AXU, AXV, ring, 160), 0.04 * ring, rgb(1.0, 0.667, 0.583),
                (float) (s > 0.0 ? Math.exp(-s / 0.5) : 0.0), 1.0);
            use(program, p, BAND, 2.4F, 0.0F, 0.0F, 1.0F);
            ProximaCosmos.draw(program, p, b);
        }
        double ray = t < T_BOUNCE ? Math.pow(cv, 6.0) : 0.0;
        glow(program, p, LENS_MID, 5.5 * ray + 0.001, 0.07, RAY, ray);
        boolean held = t >= T_POINT - 0.4 && t < T_BOUNCE;
        double point = t < T_BOUNCE ? lerp(1.5, 0.34 + 0.05 * Math.sin(t * 90.0) * (held ? 1.0 : 0.0), cv) : 0.5 + 7.0 * bounce * flashes;
        glow(program, p, LENS_MID, point, WHITE, Mth.clamp(cv * 1.2, 0.0, 1.0) + 0.9 * bounce * flashes);
    }

    /** The bolt: a white-hot core in two sheaths, a double helix, rings of shock; then the relay's narrower, brighter one. */
    private static void bolt(ShaderInstance program, ProximaCosmos.Pass p, double t) {
        double on = sramp(t, T_FIRE, T_FIRE + 0.1) * (1.0 - sramp(t, T_BOLT_OUT, T_GATE));
        double length = Math.min(RELAY - 3.0, 520.0 * sramp(t, T_FIRE, T_FIRE + 0.9));
        beam(program, p, LENS_C, 0.12, length, on * 1.15);
        double helix = 0.55 * on * (1.0 - sramp(t, T_RIDE - 0.3, T_RIDE));
        if (helix > 0.002) {
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            double spin = -t * 7.0;
            for (int strand = 0; strand < 2; strand++) {
                Vec3[] points = new Vec3[421];
                for (int i = 0; i <= 420; i++) {
                    double s = i / 420.0;
                    double a = s * 46.0 + strand * Math.PI;
                    // turned about the bolt's own axis (the previz's rotation.y)
                    double x = Math.cos(a) * 0.5;
                    double z = Math.sin(a) * 0.5;
                    double rx = x * Math.cos(spin) + z * Math.sin(spin);
                    double rz = -x * Math.sin(spin) + z * Math.cos(spin);
                    points[i] = LENS_C.add(QX.scale(rx)).add(AX.scale(s * 36.0)).add(QZ.scale(rz));
                }
                ProximaCosmos.band(b, p, points, 0.04, rgb(1.0, 0.333, 0.467), (float) helix, 1.0);
            }
            use(program, p, BAND, 1.5F, 0.0F, 0.0F, 1.0F);
            ProximaCosmos.draw(program, p, b);
        }
        BufferBuilder rings = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = 0; i < 4; i++) {
            double q = t - T_FIRE - i * 0.22;
            if (q > 0.0 && q < 1.1) {
                double r = 0.4 + q * 5.0;
                ProximaCosmos.band(rings, p, ProximaCosmos.circle(LENS_C.add(AX.scale(0.3 + q * 3.0)), QX, QZ, r, 96), 0.05 * r,
                    rgb(1.0, 0.444, 0.5), (float) ((1.0 - q / 1.1) * 0.8), 1.0);
            }
        }
        use(program, p, BAND, 1.8F, 0.0F, 0.0F, 1.0F);
        ProximaCosmos.draw(program, p, rings);
        double relayed = 600.0 * sramp(t, T_RELAY_HIT + 0.5, T_RELAY_HIT + 1.3);
        beam(program, p, RELAY_C, 0.045, relayed, t >= T_RELAY_HIT + 0.5 ? 1.5 : 0.0);
    }

    /** One bolt from {@code from} along the axis: its three sheaths, and a soft glow round it for the bloom the game hasn't got. */
    private static void beam(ShaderInstance program, ProximaCosmos.Pass p, Vec3 from, double core, double length, double strength) {
        if (strength <= 0.002 || length <= 0.001) {
            return;
        }
        Vec3 to = from.add(AX.scale(length));
        double[] widths = {1.0, 3.6, 7.0};
        double[] edges = {1.2, 2.2, 3.0};
        double[] gains = {2.3, 1.3, 0.45};
        int[] colours = {rgb(1.0, 0.87, 0.826), rgb(1.0, 0.192, 0.231), rgb(1.0, 0.111, 0.267)};
        for (int k = 0; k < 3; k++) {
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCmeShapes.cylinder(b, from, to, core * widths[k], core * widths[k], 28, 1, colours[k], 1.0F);
            use(program, p, BEAM, (float) strength, (float) edges[k], (float) gains[k], 0.0F);
            ProximaCosmos.draw(program, p, b);
        }
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.band(b, p, new Vec3[] {from, from.lerp(to, 0.5), to}, core * 12.0, rgb(1.0, 0.55, 0.6),
            (float) (0.2 * Math.min(1.0, strength)), 1.0);
        use(program, p, BAND, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, p, b);
    }

    // ---- What moves by itself. -----------------------------------------------------------------------------------------------

    /** The iris: two rings of twelve blades turning against each other, each swung out about its own point on the rim. */
    private static void irisBlades(BufferBuilder b, double open) {
        double spread = Math.PI / 6.0 + 0.03;
        for (int layer = 0; layer < 2; layer++) {
            double swing = (layer == 1 ? -1.0 : 1.0) * 1.3 * smooth(Mth.clamp(open * 1.25 - layer * 0.25, 0.0, 1.0));
            double cs = Math.cos(swing);
            double sn = Math.sin(swing);
            for (int i = 0; i < 12; i++) {
                double phi = (i + layer * 0.5) / 12.0 * Math.PI * 2.0;
                for (int s = 0; s < 6; s++) {
                    blade(b, 0.0, 0.0, cs, sn, phi, layer);
                    blade(b, IRIS_R * Math.cos(spread * s / 6.0), IRIS_R * Math.sin(spread * s / 6.0), cs, sn, phi, layer);
                    blade(b, IRIS_R * Math.cos(spread * (s + 1) / 6.0), IRIS_R * Math.sin(spread * (s + 1) / 6.0), cs, sn, phi, layer);
                }
            }
        }
    }

    private static void blade(BufferBuilder b, double px, double py, double cs, double sn, double phi, int layer) {
        double qx = (px - IRIS_R) * cs - py * sn + IRIS_R;
        double qy = (px - IRIS_R) * sn + py * cs;
        double hx = qx * Math.cos(phi) - qy * Math.sin(phi);
        double hy = qx * Math.sin(phi) + qy * Math.cos(phi);
        double z = layer * 0.025;
        put(b, IRIS_AT.x + ZX.x * hx + ZY.x * hy + AX.x * z, IRIS_AT.y + ZX.y * hx + ZY.y * hy + AX.y * z,
            IRIS_AT.z + ZX.z * hx + ZY.z * hy + AX.z * z, (float) px, (float) py, AX.x, AX.y, AX.z);
    }

    /** A lens's tiles this frame (the previz's tile vertex shader, worked out here: 369 small prisms are cheap). */
    private static void tiles(BufferBuilder b, Lens lens, double gather, double recoil, double pull, double brk) {
        for (int i = 0; i < lens.count; i++) {
            double k = smooth((gather - lens.delay[i]) / 0.55);
            if (k < 0.001) {
                continue;
            }
            double radial = lens.radial[i];
            double seed = lens.seed[i];
            double lift = Math.sin(k * Math.PI) * 0.4 - recoil * (1.0 - 0.3 * radial);
            double cx = lens.start[i * 3] + (lens.end[i * 3] - lens.start[i * 3]) * k + AX.x * lift;
            double cy = lens.start[i * 3 + 1] + (lens.end[i * 3 + 1] - lens.start[i * 3 + 1]) * k + AX.y * lift;
            double cz = lens.start[i * 3 + 2] + (lens.end[i * 3 + 2] - lens.start[i * 3 + 2]) * k + AX.z * lift;
            // the implosion: every tile dragged to the middle, the near ones first, turning as it goes
            double pl = Mth.clamp(pull * 1.5 - 0.5 * radial, 0.0, 1.0);
            if (pl > 0.0) {
                double ox = cx - LENS_MID.x;
                double oy = cy - LENS_MID.y;
                double oz = cz - LENS_MID.z;
                double sw = pl * (1.6 + 1.4 * seed);
                double cos = Math.cos(sw);
                double sin = Math.sin(sw);
                double dot = (AX.x * ox + AX.y * oy + AX.z * oz) * (1.0 - cos);
                double keep = 1.0 - 0.975 * pl;
                double rx = ox * cos + (AX.y * oz - AX.z * oy) * sin + AX.x * dot;
                double ry = oy * cos + (AX.z * ox - AX.x * oz) * sin + AX.y * dot;
                double rz = oz * cos + (AX.x * oy - AX.y * ox) * sin + AX.z * dot;
                cx = LENS_MID.x + rx * keep;
                cy = LENS_MID.y + ry * keep;
                cz = LENS_MID.z + rz * keep;
            }
            double size = 1.0 - 0.75 * pl;
            // some crack loose at the bounce and tumble away, still glowing
            boolean loose = seed <= 0.16 && brk >= 0.0;
            double dx = 0.0;
            double dy = 0.0;
            double dz = 0.0;
            double angle = 0.0;
            if (loose) {
                dx = Math.sin(seed * 90.0) - AX.x * 1.2;
                dy = Math.cos(seed * 57.0) - AX.y * 1.2;
                dz = Math.sin(seed * 33.0) - AX.z * 1.2;
                double len = Math.max(1.0E-6, Math.sqrt(dx * dx + dy * dy + dz * dz));
                dx /= len;
                dy /= len;
                dz /= len;
                double away = brk * (0.5 + 12.0 * seed);
                cx += dx * away;
                cy += dy * away;
                cz += dz * away;
                angle = brk * (3.0 + 20.0 * seed);
            }
            for (int top = 0; top < 2; top++) {
                double h = (top == 0 ? lens.half : -lens.half) * size;
                for (int c = 0; c < 6; c++) {
                    double px = RING[c][0] * lens.radius * size + AX.x * h;
                    double py = RING[c][1] * lens.radius * size + AX.y * h;
                    double pz = RING[c][2] * lens.radius * size + AX.z * h;
                    if (loose) {
                        double cos = Math.cos(angle);
                        double sin = Math.sin(angle);
                        double dot = (dx * px + dy * py + dz * pz) * (1.0 - cos);
                        double rx = px * cos + (dy * pz - dz * py) * sin + dx * dot;
                        double ry = py * cos + (dz * px - dx * pz) * sin + dy * dot;
                        double rz = pz * cos + (dx * py - dy * px) * sin + dz * dot;
                        px = rx;
                        py = ry;
                        pz = rz;
                    }
                    double[] corner = CORNER[top * 6 + c];
                    corner[0] = cx + px;
                    corner[1] = cy + py;
                    corner[2] = cz + pz;
                }
            }
            prism(b, (float) (radial + lens.layer * 0.25), (float) seed);
        }
    }

    /** The tile in {@link #CORNER}: six sides shaded round (as the previz's cylinder), and its two faces. */
    private static void prism(BufferBuilder b, float heat, float seed) {
        for (int c = 0; c < 6; c++) {
            int n = (c + 1) % 6;
            corner(b, c, heat, seed, RING[c]);
            corner(b, n, heat, seed, RING[n]);
            corner(b, 6 + n, heat, seed, RING[n]);
            corner(b, 6 + c, heat, seed, RING[c]);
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
        program.safeGetUniform("Exposure").set((float) exposure);
        program.safeGetUniform("Param").set(a, b, c, d);
    }

    /** Light added on as a screen, so that layers of it sum the way tone-mapped light does instead of clipping to white. */
    private static void light() {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
    }

    /** One of the previz's glow sprites: facing the camera, {@code width} across; strengths past 1 go into the gain. */
    private static void glow(ShaderInstance program, ProximaCosmos.Pass p, Vec3 centre, double width, int rgb, double strength) {
        glow(program, p, centre, width, width, rgb, strength);
    }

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

    // ---- The shapes that stand still, built once. ------------------------------------------------------------------------------

    private static void meshes() {
        if (relayFrameMesh != null) {
            return;
        }
        starMesh = bake(VertexFormat.Mode.QUADS, 2200000, (b) -> sphere(b, 1.003, 96, 192));
        shellMesh = bake(VertexFormat.Mode.TRIANGLES, 180000, ProximaCmeCosmos::shell);
        ribMesh = bake(VertexFormat.Mode.QUADS, 900000, ProximaCmeCosmos::ribs);
        girderMesh = bake(VertexFormat.Mode.QUADS, 1000000, ProximaCmeCosmos::girders);
        irisRingMesh = bake(VertexFormat.Mode.QUADS, 90000,
            (b) -> torus(b, IRIS_AT, ZX, ZY, IRIS_R, 0.035, 8, 96, Math.PI * 2.0, rgb(0.05, 0.045, 0.05)));
        mirrorMesh = bake(VertexFormat.Mode.QUADS, 410000, ProximaCmeCosmos::mirrors);
        archMesh = bake(VertexFormat.Mode.QUADS, 5000000, ProximaCmeCosmos::arches);
        streamMesh = bake(VertexFormat.Mode.QUADS, 330000, ProximaCmeCosmos::streams);
        infallMesh = bake(VertexFormat.Mode.QUADS, 110000, ProximaCmeCosmos::infall);
        warpMesh();
        shockMesh = bake(VertexFormat.Mode.QUADS, 520000, (b) -> sphere(b, 1.0, 48, 96));
        relayFrameMesh = bake(VertexFormat.Mode.QUADS, 120000, ProximaCmeCosmos::relayFrame);
    }

    private static VertexBuffer warpMesh() {
        if (warpMesh == null) {
            warpMesh = bake(VertexFormat.Mode.QUADS, 80000, ProximaCmeCosmos::warp);
        }
        return warpMesh;
    }

    /**
     * The stars streaking past, over whatever is drawn, for the film's transit ({@link ProximaCmeOrbit}) too: they live in the camera's own space, so
     * they only need its lens ({@code fov} in degrees). {@code length}: how long they are, {@code strength} 0 to 1.
     */
    static void streaks(double seconds, double fov, float aspect, double length, double strength) {
        ShaderInstance program = shader;
        if (program == null || broken || strength <= 0.002) {
            return;
        }
        Matrix4f lens = new Matrix4f().perspective((float) Math.toRadians(fov), aspect, 0.05F, 100.0F);
        ProximaCosmos.Pass p = new ProximaCosmos.Pass(new Matrix4f(), lens, Vec3.ZERO, new Vec3(1.0, 0.0, 0.0), ProximaCosmos.UP, (float) seconds);
        exposure = 1.0;
        light();
        RenderSystem.disableDepthTest();
        use(program, p, WARP, (float) seconds, (float) length, (float) strength, 0.0F);
        ProximaCosmos.draw(program, p, warpMesh());
    }

    /** A shape into a vertex buffer of its own, through memory of its own that is freed after (the shared one would stay that big). */
    private static VertexBuffer bake(VertexFormat.Mode mode, int bytes, Consumer<BufferBuilder> shape) {
        try (ByteBufferBuilder memory = new ByteBufferBuilder(bytes)) {
            BufferBuilder b = new BufferBuilder(memory, mode, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
            shape.accept(b);
            return ProximaCosmos.upload(b.buildOrThrow());
        }
    }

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

    /** The shell: an icosahedron cut as three.js cuts it (detail 9: 2,000 faces), each face shrunk to 95 %, the iris's cap left out. */
    private static void shell(BufferBuilder b) {
        double g = (1.0 + Math.sqrt(5.0)) / 2.0;
        double[][] v = {{-1, g, 0}, {1, g, 0}, {-1, -g, 0}, {1, -g, 0}, {0, -1, g}, {0, 1, g}, {0, -1, -g}, {0, 1, -g},
            {g, 0, -1}, {g, 0, 1}, {-g, 0, -1}, {-g, 0, 1}};
        int[] faces = {0, 11, 5, 0, 5, 1, 0, 1, 7, 0, 7, 10, 0, 10, 11, 1, 5, 9, 5, 11, 4, 11, 10, 2, 10, 7, 6, 7, 1, 8,
            3, 9, 4, 3, 4, 2, 3, 2, 6, 3, 6, 8, 3, 8, 9, 4, 9, 5, 2, 4, 11, 6, 2, 10, 8, 6, 7, 9, 8, 1};
        Mulberry random = new Mulberry(99);
        int cols = 10;
        for (int f = 0; f < faces.length; f += 3) {
            Vec3 a = new Vec3(v[faces[f]][0], v[faces[f]][1], v[faces[f]][2]);
            Vec3 bb = new Vec3(v[faces[f + 1]][0], v[faces[f + 1]][1], v[faces[f + 1]][2]);
            Vec3 c = new Vec3(v[faces[f + 2]][0], v[faces[f + 2]][1], v[faces[f + 2]][2]);
            Vec3[][] grid = new Vec3[cols + 1][];
            for (int i = 0; i <= cols; i++) {
                Vec3 aj = a.lerp(c, (double) i / cols);
                Vec3 bj = bb.lerp(c, (double) i / cols);
                int rows = cols - i;
                grid[i] = new Vec3[rows + 1];
                for (int j = 0; j <= rows; j++) {
                    grid[i][j] = j == 0 && i == cols ? aj : aj.lerp(bj, (double) j / rows);
                }
            }
            for (int i = 0; i < cols; i++) {
                for (int j = 0; j < 2 * (cols - i) - 1; j++) {
                    int k = j / 2;
                    if (j % 2 == 0) {
                        panel(b, random, grid[i][k + 1], grid[i + 1][k], grid[i][k]);
                    } else {
                        panel(b, random, grid[i][k + 1], grid[i + 1][k + 1], grid[i + 1][k]);
                    }
                }
            }
        }
    }

    private static void panel(BufferBuilder b, Mulberry random, Vec3 a, Vec3 bb, Vec3 c) {
        Vec3[] corners = {a.normalize().scale(SHELL_R), bb.normalize().scale(SHELL_R), c.normalize().scale(SHELL_R)};
        Vec3 centre = corners[0].add(corners[1]).add(corners[2]).scale(1.0 / 3.0);
        Vec3 n = centre.normalize();
        int seed = seedRgb(random.next());
        if (Math.acos(Mth.clamp(n.dot(AX), -1.0, 1.0)) < CAP) {
            return;
        }
        float[][] bary = {{1.0F, 0.0F}, {0.0F, 1.0F}, {0.0F, 0.0F}};
        for (int k = 0; k < 3; k++) {
            ProximaCosmos.vertex(b, centre.add(corners[k].subtract(centre).scale(0.95)), bary[k][0], bary[k][1], seed, 1.0F, n);
        }
    }

    /** Eight ribs over the inside from the iris round the far side and back, their pulses running to the iris. */
    private static void ribs(BufferBuilder b) {
        for (int k = 0; k < 8; k++) {
            double a = k / 8.0 * Math.PI;
            Vec3 across = AXU.scale(Math.cos(a)).add(AXV.scale(Math.sin(a)));
            Vec3 ex = AX.scale(Math.cos(0.55)).add(across.scale(Math.sin(0.55)));
            Vec3 ey = AX.scale(-Math.sin(0.55)).add(across.scale(Math.cos(0.55)));
            torus(b, Vec3.ZERO, ex, ey, 1.84, 0.011, 6, 160, Math.PI * 2.0 - 1.1, WHITE);
        }
    }

    /** Six ring girders round the axis, the first the iris's rim. */
    private static void girders(BufferBuilder b) {
        for (double al : new double[] {0.56, 0.8, 1.15, 1.57, 2.05, 2.55}) {
            torus(b, AX.scale(1.84 * Math.cos(al)), ZX, ZY, 1.84 * Math.sin(al), al < 0.6 ? 0.03 : 0.009, 6, 240, Math.PI * 2.0, WHITE);
        }
    }

    /** 3,600 mirrors facing the star, on a spiral over the inside (the iris's cap and the far pole left bare, as in the previz). */
    private static void mirrors(BufferBuilder b) {
        Mulberry random = new Mulberry(404);
        int total = 3600;
        int made = 0;
        for (int i = 0; i < total * 1.2 && made < total; i++) {
            double z = 1.0 - 2.0 * (i + 0.5) / (total * 1.2);
            double a = i * 2.39996;
            double s = Math.sqrt(Math.max(0.0, 1.0 - z * z));
            Vec3 d = new Vec3(s * Math.cos(a), z, s * Math.sin(a));
            if (Math.acos(Mth.clamp(d.dot(AX), -1.0, 1.0)) < 0.62) {
                continue;
            }
            int seed = seedRgb(random.next());
            ProximaCosmos.vertex(b, d, -0.5F, -0.5F, seed, 1.0F, d);
            ProximaCosmos.vertex(b, d, 0.5F, -0.5F, seed, 1.0F, d);
            ProximaCosmos.vertex(b, d, 0.5F, 0.5F, seed, 1.0F, d);
            ProximaCosmos.vertex(b, d, -0.5F, 0.5F, seed, 1.0F, d);
            made++;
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

    /** Six streams of plasma from the star's face under the iris out to the lens's rim. */
    private static void streams(BufferBuilder b) {
        for (int i = 0; i < 6; i++) {
            double a = i / 6.0 * Math.PI * 2.0 + 0.3;
            Vec3 out = AXU.scale(Math.cos(a)).add(AXV.scale(Math.sin(a)));
            Vec3[] points = {AX.scale(0.76).add(out.scale(0.65)).normalize(), AX.scale(1.5).add(out.scale(0.62)),
                AX.scale(2.3).add(out.scale(1.25)), AX.scale(2.98).add(out.scale(1.56))};
            ProximaCmeShapes.tube(b, curve(points, 60), 0.06, 8, WHITE, 1.0F);
        }
    }

    /** 900 streaks of light falling into the lens from every side (moved in the vertex shader). */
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

    /** 700 streaks of starlight for riding the bolt (moved in the vertex shader, in the camera's own space). */
    private static void warp(BufferBuilder b) {
        Mulberry r = new Mulberry(31);
        double[][] corners = {{0.0, -0.5}, {1.0, -0.5}, {1.0, 0.5}, {0.0, 0.5}};
        for (int i = 0; i < 700; i++) {
            float angle = (float) (r.next() * 6.2832);
            float phase = (float) r.next();
            int seed = seedRgb(r.next());
            for (double[] c : corners) {
                ProximaCosmos.vertex(b, new Vec3(c[0], c[1], 0.0), angle, phase, seed, 1.0F, Z);
            }
        }
    }

    /** The relay lens's frame: a ring, six panels leaning back round it and their struts. */
    private static void relayFrame(BufferBuilder b) {
        torus(b, RELAY_C, ZX, ZY, 1.25, 0.05, 8, 96, Math.PI * 2.0, WHITE);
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

    /**
     * A ring (or an arc of one, {@code arc} radians from {@code ex} toward {@code ey}) as three.js builds a torus: uv.x along it,
     * uv.y round its tube.
     */
    private static void torus(BufferBuilder b, Vec3 centre, Vec3 ex, Vec3 ey, double radius, double tube, int sides, int segments, double arc,
                              int rgb) {
        Vec3 ez = ex.cross(ey).normalize();
        for (int j = 0; j < segments; j++) {
            for (int i = 0; i < sides; i++) {
                int[][] corners = {{j, i}, {j + 1, i}, {j + 1, i + 1}, {j, i + 1}};
                for (int[] c : corners) {
                    double u = (double) c[0] / segments * arc;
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

    // ---- The lenses. ----------------------------------------------------------------------------------------------------------

    /**
     * A lens of hex tiles: where each starts (on the shell, or where it stays), where it locks in, when it sets off, how near the rim it
     * is (0 middle, 1 rim), its own number. The previz's {@code hexLens}, with its random numbers.
     */
    private static final class Lens {
        final int count;
        final double radius;
        final double half;
        final int layer;
        final double[] start;
        final double[] end;
        final double[] delay;
        final double[] radial;
        final double[] seed;

        Lens(Vec3 centre, int rings, double spacing, double tileR, int layer, int seedBase, boolean fromShell) {
            Mulberry r = new Mulberry(seedBase);
            int n = 3 * rings * (rings + 1) + 1;
            this.count = n;
            this.radius = tileR;
            this.half = tileR * 0.15;
            this.layer = layer;
            this.start = new double[n * 3];
            this.end = new double[n * 3];
            this.delay = new double[n];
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
                    Vec3 at = centre.add(AXU.scale(x)).add(AXV.scale(y));
                    double rad = Math.hypot(x, y) / (rings * spacing);
                    Vec3 shell = new Vec3(r.next() * 2.0 - 1.0, r.next() * 2.0 - 1.0, r.next() * 2.0 - 1.0).normalize().lerp(AX, 0.55)
                        .normalize().scale(SHELL_R * 0.98);
                    Vec3 from = fromShell ? shell : at;
                    this.start[i * 3] = from.x;
                    this.start[i * 3 + 1] = from.y;
                    this.start[i * 3 + 2] = from.z;
                    this.end[i * 3] = at.x;
                    this.end[i * 3 + 1] = at.y;
                    this.end[i * 3 + 2] = at.z;
                    this.delay[i] = fromShell ? r.next() * 0.35 + rad * 0.5 + layer * 0.35 : -9.0;
                    this.radial[i] = rad;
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

    private static double lerp(double a, double b, double k) {
        return a + (b - a) * k;
    }

    static {
        for (int c = 0; c < 6; c++) {
            double theta = c / 6.0 * Math.PI * 2.0;
            Vec3 d = QX.scale(Math.sin(theta)).add(QZ.scale(Math.cos(theta)));
            RING[c][0] = d.x;
            RING[c][1] = d.y;
            RING[c][2] = d.z;
        }
        LENS_FRONT = new Lens(LENS_C, 8, 0.19, 0.105, 0, 5, true);
        LENS_BACK = new Lens(LENS_B, 5, 0.21, 0.118, 1, 6, true);
        RELAY_LENS = new Lens(RELAY_C, 4, 0.2, 0.112, 0, 8, false);
    }
}
