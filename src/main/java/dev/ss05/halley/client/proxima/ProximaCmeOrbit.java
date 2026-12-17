package dev.ss05.halley.client.proxima;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.ProximaCmeClock;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.client.FilmView;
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
 * <b>FABLE'S FILE.</b> The Proxima CME's film near Earth (2026-12-17, task C3): leaving it, the transit, the gate taking its time and
 * its shock wave seen from space, and (extended film only) the impact seen from orbit. The approved previz's cmeOrbit() and its
 * cameras ({@code RETURN/previz/C2b}: story.js, cameras.js, cme.js, space.js), on the cast's clock ({@link ProximaCmePlan#at}).
 *
 * <p>2026-12-17 (Fable, C3, second round): no bare cuts. The pull out from the spot runs on into the transit, the gate is reached out
 * of the streaks from far off ({@code arrive}), the camera backs off the gate until the whole Earth is in the picture as its shock
 * wave runs over it ({@code shock}), and dives after the gate's shot into the white; from orbit it falls back down through the hole
 * in the clouds. Each is the previz's {@code join}: place, way and lens blended over a stretch of time, both poses going on.
 *
 * <p>The scene is Proxima's Earth scene ({@link ProximaCosmos}: Earth's radius is 1, on the origin, the caster's spot at
 * {@link #SPOT}), drawn over the world from the film's overlay pass. Earth, its clouds and its air are proxima_space's own materials;
 * the gate, its bolt, its shock wave, the pillar, the burning point, the waves and the auroras are cme_orbit's. The previz turned its
 * Earth and the spot together by 0.82 radians about the axis (its CASTER_TURN), so the land under the spot is the same; every way read
 * off it is turned back by as much ({@link #fromPreviz}), so that its Sun stands 35 degrees up over the spot here too.
 */
public final class ProximaCmeOrbit {
    // cme_orbit.fsh's materials (3 and 4 as proxima_space's)
    private static final int GLOW = 3;
    private static final int BAND = 4;
    private static final int HEAT = 30;
    private static final int DISC = 31;
    private static final int BEAM = 32;
    private static final int SHELL = 33;
    private static final int WAVE = 34;
    private static final int AURORA = 35;
    /** proxima_space's Earth clouds shoved aside round {@link #SPOT} (its PUSHED; JumboPassCosmos' PUSHED_CLOUDS). */
    private static final int PUSHED_CLOUDS = 23;

    /** The previz's CASTER_TURN: how far it turned its Earth and the spot about the axis. */
    private static final double PREVIZ_TURN = 0.82;
    /** The caster's spot on Earth, as in Proxima's, Roche's and JuMBO's films (proxima_space's PUSHED). */
    static final Vec3 SPOT = new Vec3(-0.62, 0.62, 0.48).normalize();
    /** The previz's Sun: 35 degrees up over the spot, the terminator in view from the side. */
    private static final Vec3 SUN = fromPreviz(new Vec3(-1.0, 0.28, 0.55).normalize());
    /** Across the spot from the Sun's side, and over it (the previz's gateSide and over). */
    private static final Vec3 SIDE = SPOT.cross(SUN).normalize();
    private static final Vec3 OVER = SIDE.cross(SPOT).normalize();
    /** The pull out from the spot drifts a little this way (camOrbitRise's). */
    private static final Vec3 DRIFT = fromPreviz(new Vec3(0.06, -0.03, 0.05));
    /** The gate near Earth: where it hangs, its inner ring's radius, and its frame (turned to face Earth, as Object3D.lookAt turns it). */
    private static final Vec3 GATE_AT = SPOT.scale(2.25);
    private static final double GATE_R = 0.27;
    private static final Vec3 GATE_Z = SPOT.scale(-1.0);
    private static final Vec3 GATE_X = ProximaCosmos.UP.cross(GATE_Z).normalize();
    private static final Vec3 GATE_Y = GATE_Z.cross(GATE_X);
    /** Where the bolt comes in from (BOLT_IN). */
    private static final Vec3 BOLT_IN = SPOT.scale(0.55).subtract(SUN.scale(0.5)).add(SIDE.scale(0.7)).normalize();
    /** The beams' white cores (the bolt's, the pillar's); their two sheaths are 3.6 and 7 times as thick (makeBeam). */
    private static final double BOLT_CORE = 0.022;
    private static final double PILLAR_CORE = 0.018;
    /** The waves' sphere, a hair over the clouds (1.008), and the auroras' (auroraO). */
    private static final double WAVE_SHELL = 1.011;
    private static final double AURORA_SHELL = 1.028;
    /** Earth's radius in kilometres, for the altitude readout. */
    private static final double EARTH_KM = 6371.0;
    /** The orbit shot's pose at its start (C_.orbit at e 0): the gate's shock wave is seen from a little further out than this. */
    private static final Vec3 ORBIT_EYE = SPOT.scale(2.35).add(SIDE.scale(-1.35)).add(OVER.scale(0.55));
    private static final Vec3 ORBIT_LOOK = SPOT.scale(0.55);

    @Nullable
    private static ShaderInstance shader;
    @Nullable
    private static VertexBuffer ball;
    /** Set when the scene threw: it is logged once and drawn no more this session. */
    private static boolean broken;

    private ProximaCmeOrbit() {
    }

    public static void setShader(@Nullable ShaderInstance loaded) {
        shader = loaded;
    }

    /** Whether the film is near Earth at its tick {@code ct}, on the clock {@code at}. */
    public static boolean covers(ProximaCmeClock at, float ct) {
        return ct >= at.ORBIT_VIEW && ct < at.STAR || ct >= at.GATE && ct < at.FLASH || ct >= at.ORBIT && ct < at.WAVE_SHOT;
    }

    /** How high over the spot the pull out is at film tick {@code ct} (the second half of leaving Earth), in kilometres. */
    public static double altitude(ProximaCmeClock at, double ct) {
        return lift(Mth.clamp((ct - at.ORBIT_VIEW) / (at.TRANSIT - at.ORBIT_VIEW), 0.0, 1.0)) * EARTH_KM;
    }

    /** The same in Earth radii, {@code q} of the way from the white punch to the transit (camOrbitRise: 0.07 to 2.1). */
    private static double lift(double q) {
        return 0.07 * Math.pow(30.0, q);
    }

    /** From the film's overlay pass, under its captions; {@code ct}: the film's tick, {@code weight}: how much of the view it holds. */
    public static void render(GuiGraphics graphics, ProximaCmeFx fx, float ct, float weight) {
        ShaderInstance orbit = shader;
        ShaderInstance space = ProximaCosmos.shader();
        ProximaCmeClock at = fx.plan.at;
        if (broken || orbit == null || space == null || Float.isNaN(ct) || !covers(at, ct) || weight <= 0.5F
            || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return;
        }
        // whatever the overlay pass has drawn so far goes first, then the scene covers it
        graphics.flush();
        Window window = Minecraft.getInstance().getWindow();
        float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
        View v = camera(at, ct);
        Vec3 forward = v.look().subtract(v.eye()).normalize();
        Vec3 across = forward.cross(v.up());
        Vec3 right = across.lengthSqr() < 1.0E-8 ? forward.cross(new Vec3(1.0, 0.0, 0.0)).normalize() : across.normalize();
        Vec3 up = right.cross(forward).normalize();
        // the roll turns the picture about the way it looks (three.js' camera.rotateZ)
        Vec3 rolledUp = up.scale(Math.cos(v.roll())).subtract(right.scale(Math.sin(v.roll())));
        Vec3 rolledRight = forward.cross(rolledUp).normalize();
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(v.fov()), aspect, (float) v.near(), (float) v.far());
        Matrix4f view = new Matrix4f().lookAt((float) v.eye().x, (float) v.eye().y, (float) v.eye().z, (float) v.look().x,
            (float) v.look().y, (float) v.look().z, (float) rolledUp.x, (float) rolledUp.y, (float) rolledUp.z);
        ProximaCosmos.Pass pass = new ProximaCosmos.Pass(view, proj, v.eye(), rolledRight, rolledUp, ct / 20.0F);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.disableCull();
        try {
            // the backdrop's stars drawn out along the way it looks as much as the streaks are long
            ProximaCosmos.backdropFrame(forward, v.warp() * Math.min(1.0, 0.25 + 0.6 * v.warpLength()));
            ProximaCosmos.backdrop(space, pass, 0.0F, 0.8F);
            scene(space, orbit, pass, forward, at, ct);
            if (v.warp() > 0.002) {
                ProximaCmeCosmos.streaks(v.warpTime(), v.fov(), aspect, v.warpLength(), v.warp());
            }
        } catch (RuntimeException failed) {
            broken = true;
            HalleyAddon.LOG.error("The Proxima CME's film near Earth stopped drawing", failed);
        } finally {
            ProximaCosmos.backdropFrame(ProximaCosmos.UP, 0.0);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    // ---- The cameras (cameras.js: filmFrame's leave/transit, gate and orbit cases; C_.arrive, gate, shock, dive, orbit, fall). --

    /**
     * One frame's camera: {@code roll} in radians; the stars streaking past: {@code warp} how strongly (0 to 1), {@code warpLength} how
     * long, {@code warpTime} their clock (the previz's warpUni: uA, uLen, uT).
     */
    private record View(Vec3 eye, Vec3 look, Vec3 up, double fov, double roll, double near, double far, double warp, double warpLength,
                        double warpTime) {
        View(Vec3 eye, Vec3 look, double fov) {
            this(eye, look, ProximaCosmos.UP, fov, 0.0, 0.005, 200.0, 0.0, 0.0, 0.0);
        }

        View lens(double fov) {
            return new View(this.eye, this.look, this.up, fov, this.roll, this.near, this.far, this.warp, this.warpLength, this.warpTime);
        }

        View at(Vec3 eye) {
            return new View(eye, this.look, this.up, this.fov, this.roll, this.near, this.far, this.warp, this.warpLength, this.warpTime);
        }

        View depth(double near, double far) {
            return new View(this.eye, this.look, this.up, this.fov, this.roll, near, far, this.warp, this.warpLength, this.warpTime);
        }

        View rolled(double roll) {
            return new View(this.eye, this.look, this.up, this.fov, roll, this.near, this.far, this.warp, this.warpLength, this.warpTime);
        }

        View streaks(double warp, double length, double time) {
            return new View(this.eye, this.look, this.up, this.fov, this.roll, this.near, this.far, warp, length, time);
        }
    }

    private static View camera(ProximaCmeClock at, double ct) {
        double t = ct / 20.0;
        if (ct < at.STAR) {
            // 2 and 3. Straight up off the spot until the globe fills the frame (camOrbitRise, going on past the transit's start), run
            //    into the transit: backing away from Earth faster and faster until it is a point, a slow roll, the stars in streaks
            double u = (ct - at.ORBIT_VIEW) / (at.TRANSIT - at.ORBIT_VIEW);
            double k = ProximaCmePlan.ramp(ct, at.TRANSIT, at.STAR);
            double d = 3.2 * Math.pow(900.0, k * k);
            View away = new View(SPOT.scale(d).add(SUN.scale(d * 0.25)), Vec3.ZERO, 42.0);
            View v = join(rise(Math.min(u, 1.35)), away, ease5((ct - at.TRANSIT + 16.0) / 24.0));
            // 2026-12-17 (Fable, C3): the short film has no white at the arrival but runs straight on into the zoom on the sphere,
            // which is not rolled: there the roll goes out and back, so the two meet (the previz rolled to 0.5 and let it go there)
            double roll = at.extended ? 0.5 * ProximaCmePlan.smooth(k) : 0.5 * Math.sin(Math.PI * k);
            double length = at.STAR - at.TRANSIT;
            double warp = ProximaCmePlan.smooth((ct - at.TRANSIT - 0.11 * length) / (0.32 * length))
                * (at.extended ? 1.0 - ProximaCmePlan.smooth((ct - at.STAR + 5.0) / 5.0) : 1.0);
            double far = v.eye().length();
            // (never nearer a near plane than the deep sky's cube, 40 units round the camera: in the first test run it was cut away)
            return v.rolled(roll).depth(Mth.clamp((far - 1.1) * 0.2, 0.0005, 10.0), far + 210.0).streaks(warp, 0.05 + 1.2 * k * k, t);
        }
        if (ct < at.FLASH) {
            // 11. Out of the streaks to Earth, which grows from a point; Earth behind, the gate large in front; back off it as its shock
            //     wave runs over the whole Earth; then down after its shot into the white
            double arrive = at.extended ? 46.0 : 42.0;
            View v = ct < at.GATE + arrive ? arrive(at, ct, arrive) : ct < at.SHOCK - 2 ? gate(at, ct) : dive(at, ct);
            double hold = at.gateShake(ct);
            double shake = 0.004 * hold * hold + 0.03 * ProximaCmePlan.pulse(ct, at.SHOCK + 7, 8.0);
            double warp = 1.0 - ProximaCmePlan.smooth((ct - at.GATE - 4.0) / 26.0);
            double length = 1.3 * (1.0 - ProximaCmePlan.ramp(ct, at.GATE, at.GATE + 32.0));
            return depth(v.at(shaken(v.eye(), t, shake)), ct < at.GATE_FIRES ? 0.005 : 0.002).streaks(warp, length, t * 1.6);
        }
        // 16. Seen from orbit (extended only): beside the gate, looking down the pillar at the Earth, a slow drift out; then it falls
        //     back down through the hole in the clouds, into the white
        double q = Math.pow(ProximaCmePlan.ramp(ct, at.WAVE_SHOT - 22.0, at.WAVE_SHOT), 2.6);
        View v = join(orbit(at, ct), new View(SPOT.scale(1.05), Vec3.ZERO, 66.0), q);
        return depth(v.at(shaken(v.eye(), t, 0.01 * Math.exp(-(ct - at.ORBIT) / 10.0))), 0.002);
    }

    /** camOrbitRise at {@code q}: straight up from the spot, looking down at it, then at Earth's middle as the globe fills the frame. */
    private static View rise(double q) {
        double alt = lift(q);
        Vec3 eye = SPOT.scale(1.0 + alt).add(DRIFT.scale(alt));
        return new View(eye, SPOT.scale(1.0 - ProximaCmePlan.smooth(q * 1.25)), lerp(62.0, 42.0, ProximaCmePlan.smooth(q)));
    }

    /** The gate's shot: Earth behind, the gate large in front, a slow push in from {@code GATE} to the flash (C_.gate). */
    private static View gate(ProximaCmeClock at, double ct) {
        double e = ProximaCmePlan.smooth(ProximaCmePlan.ramp(ct, at.GATE, at.FLASH));
        Vec3 eye = GATE_AT.add(SPOT.scale(lerp(1.25, 1.0, e))).add(SIDE.scale(lerp(-1.15, -0.85, e))).add(SUN.scale(0.5));
        return new View(eye, GATE_AT.subtract(SPOT.scale(0.55)), 44.0);
    }

    /** Out of the streaks: the gate's shot from 420 radii further back, closing in over {@code ticks} (C_.arrive). */
    private static View arrive(ProximaCmeClock at, double ct, double ticks) {
        View g = gate(at, ct);
        double q = Mth.clamp((ct - at.GATE) / ticks, 0.0, 1.0);
        double far = 420.0 * Math.pow(1.0 - q, 4.0) + 1.2 * Math.pow(1.0 - q, 2.0);
        return g.at(g.eye().add(g.eye().subtract(g.look()).normalize().scale(far))).lens(lerp(60.0, 44.0, ProximaCmePlan.smooth(q)));
    }

    /**
     * The gate's shock wave from space: back and up off the gate over a second and a half, until the whole Earth is in the picture and
     * the wave runs over it, as REPEL's push is seen (C_.shock; Adam, 2026-12-17: "make it also have a shot where its visible from space").
     */
    private static View shock(ProximaCmeClock at, double ct) {
        View wide = new View(ORBIT_EYE.scale(1.12).add(SIDE.scale(-0.25)), ORBIT_LOOK.scale(0.35), 46.0);
        return join(gate(at, ct), wide, ease5((ct - at.SHOCK + 1.0) / 30.0));
    }

    /** Down after the gate's shot, faster and faster, to just over the spot, into the white (C_.dive). */
    private static View dive(ProximaCmeClock at, double ct) {
        double q = Math.pow(ProximaCmePlan.ramp(ct, at.GATE_FIRES, at.FLASH), 2.4);
        return join(shock(at, ct), new View(SPOT.scale(1.10).add(SIDE.scale(-0.02)), Vec3.ZERO, 62.0), q);
    }

    /** Beside the gate, looking down the pillar at the Earth, a slow drift out from {@code ORBIT} to the wave (C_.orbit). */
    private static View orbit(ProximaCmeClock at, double ct) {
        double e = ProximaCmePlan.smooth(ProximaCmePlan.ramp(ct, at.ORBIT, at.WAVE_SHOT));
        Vec3 eye = SPOT.scale(lerp(2.35, 2.75, e)).add(SIDE.scale(lerp(-1.35, -1.75, e))).add(OVER.scale(lerp(0.55, 0.75, e)));
        return new View(eye, ORBIT_LOOK, 46.0);
    }

    /**
     * Its depth range: the near plane a fifth of the way to the nearest thing (Earth's air or the gate), never under {@code least} nor over
     * 10 (the deep sky's cube is 40 round the camera); far past Earth wherever the camera is (the arrival starts 420 radii out).
     */
    private static View depth(View v, double least) {
        double nearest = Math.min(v.eye().length() - 1.06, v.eye().distanceTo(GATE_AT) - 2.2 * GATE_R);
        return v.depth(Mth.clamp(0.2 * nearest, least, 10.0), v.eye().length() + 210.0);
    }

    /**
     * From one moving pose to another, {@code k} of the way (the previz's join): the place along a line, the turn (way and up together)
     * along the shortest arc, the lens and roll blended.
     */
    private static View join(View a, View b, double k) {
        if (k <= 0.0) {
            return a;
        }
        if (k >= 1.0) {
            return b;
        }
        Quaterniond turn = frame(a).slerp(frame(b), k);
        Vector3d way = turn.transform(new Vector3d(0.0, 0.0, -1.0));
        Vector3d up = turn.transform(new Vector3d(0.0, 1.0, 0.0));
        Vec3 eye = a.eye().lerp(b.eye(), k);
        double reach = Mth.lerp(k, a.look().distanceTo(a.eye()), b.look().distanceTo(b.eye()));
        return new View(eye, eye.add(new Vec3(way.x, way.y, way.z).scale(Math.max(1.0E-3, reach))), new Vec3(up.x, up.y, up.z),
            lerp(a.fov(), b.fov(), k), lerp(a.roll(), b.roll(), k), lerp(a.near(), b.near(), k), lerp(a.far(), b.far(), k),
            lerp(a.warp(), b.warp(), k), lerp(a.warpLength(), b.warpLength(), k), lerp(a.warpTime(), b.warpTime(), k));
    }

    /** A camera's turn: the rotation taking its own axes (right, up, back) to the scene's. */
    private static Quaterniond frame(View v) {
        Vec3 forward = v.look().subtract(v.eye()).normalize();
        Vec3 across = forward.cross(v.up());
        Vec3 right = across.lengthSqr() < 1.0E-10 ? forward.cross(new Vec3(1.0, 0.0, 0.0)).normalize() : across.normalize();
        Vec3 up = right.cross(forward);
        Matrix3d axes = new Matrix3d(right.x, right.y, right.z, up.x, up.y, up.z, -forward.x, -forward.y, -forward.z);
        return new Quaterniond().setFromNormalized(axes);
    }

    /** The previz's shake: the camera's place jolted by three quick waves, {@code amount} scene units ({@code t} in seconds). */
    private static Vec3 shaken(Vec3 eye, double t, double amount) {
        if (amount < 1.0E-5) {
            return eye;
        }
        return eye.add(new Vec3(Math.sin(t * 61.0), Math.sin(t * 47.0 + 1.0), Math.sin(t * 53.0 + 2.0)).scale(amount));
    }

    // ---- The scene (cmeOrbit). -------------------------------------------------------------------------------------------

    private static void scene(ShaderInstance space, ShaderInstance orbit,
                              ProximaCosmos.Pass p, Vec3 forward, ProximaCmeClock at, double ct) {
        double t = ct / 20.0;
        ProximaCosmos.Pass earth = round(p, Vec3.ZERO, forward);
        ProximaCosmos.textures();
        ProximaCosmos.opaque();
        RenderSystem.setShaderTexture(0, ProximaCosmos.EARTH_DAY);
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        set(space, earth, ProximaCosmos.EARTH, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, earth, ProximaCosmos.earthMesh());

        // the gate: it grows out of nothing as it arrives, unfolds, catches the bolt, holds it, heating and rattling
        boolean gate = ct > at.GATE;
        double hold = at.gateShake(ct);
        double heat = Math.max(0.0, Math.pow(at.gateHold(ct), 1.3) * (1.0 - 0.75 * ProximaCmePlan.smooth((ct - at.IMPACT) / 120.0)));
        double grown = 0.02 + 0.98 * out3((ct - at.GATE) / 18.0);
        Vec3 rattle = new Vec3(Math.sin(t * 43.0), Math.sin(t * 37.0 + 1.0), Math.sin(t * 51.0 + 2.0));
        Vec3 centre = GATE_AT.add(rattle.scale(0.004 * hold * hold));
        if (gate) {
            ProximaCosmos.opaque();
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCmeShapes.gate(b, centre, GATE_X, GATE_Y, GATE_Z, GATE_R * grown, at.gateOpen(ct), hold, t);
            set(orbit, p, HEAT, (float) heat, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(orbit, p, b);
        }

        // the clouds: before the impact as they are (the gate's shock wave leaves them where they are: Adam, 2026-12-17, "the big beam
        // will actually move the clouds"), after it shoved out into a wall round a clear hole
        boolean landed = ct > at.IMPACT;
        double w = Math.max(0.0, (ct - at.ORBIT) / 20.0 + 0.25);
        ProximaCosmos.blended();
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        if (landed) {
            set(space, earth, PUSHED_CLOUDS, (float) (0.03 + 0.34 * (1.0 - Math.exp(-w / 1.5))), 0.0F, 0.0F, 0.0F);
        } else {
            set(space, earth, ProximaCosmos.CLOUDS, 0.0F, 0.0F, 0.0F, 0.0F);
        }
        ProximaCosmos.draw(space, earth, ProximaCosmos.cloudMesh());
        // a ring of light running over the clouds, orange-red: the gate's shock wave (from its tick, over the whole Earth in 3.3 s, the
        // clouds left as they are) and, after the impact, the CME's own (the previz's colour, not LET IT PASS's cream)
        double g1 = (ct - at.SHOCK) / 20.0 - 0.25;
        float run = 0.0F;
        float strength = 0.0F;
        if (landed) {
            run = (float) (0.04 + 0.46 * w);
            strength = (float) (1.5 * (1.0 - ProximaCmePlan.smooth((w - 3.4) / 1.0)));
        } else if (g1 > 0.0) {
            run = (float) (0.02 + 0.62 * g1);
            strength = (float) (2.6 * (1.0 - ProximaCmePlan.smooth((g1 - 2.2) / 1.1)));
        }
        if (strength > 0.002F) {
            ProximaCosmos.Pass shell = placed(earth, Vec3.ZERO, WAVE_SHELL);
            set(orbit, shell, WAVE, run, strength, 0.0F, 0.0F);
            ProximaCosmos.draw(orbit, shell, ball());
        }
        ProximaCosmos.additive();
        set(space, earth, ProximaCosmos.AIR, 0.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, earth, ProximaCosmos.airMesh());
        if (landed) {
            // the auroras wake round both poles as the wave passes
            double aurora = ProximaCmePlan.smooth((w - 1.0) / 2.2);
            if (aurora > 0.002) {
                ProximaCosmos.Pass shell = placed(earth, Vec3.ZERO, AURORA_SHELL);
                set(orbit, shell, AURORA, (float) aurora, 0.0F, 0.0F, 0.0F);
                ProximaCosmos.draw(orbit, shell, ball());
            }
            // the burning point where the pillar stands
            double since = Math.max(0.0, (ct - at.IMPACT) / 20.0 - 2.4);
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.glow(b, earth, SPOT.scale(1.02), 0.26 + 0.34 * Math.exp(-since / 1.2), 0xFFE6CC,
                (float) (0.6 + 0.4 * Math.exp(-since / 1.6)));
            set(orbit, earth, GLOW, 1.0F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(orbit, earth, b);
        }
        if (!gate) {
            point(orbit, p);
            return;
        }
        light(orbit, p, at, ct, centre, grown, heat);
    }

    /** The transit: Earth, too small to draw, stays a faint point of light (the previz's bloom kept it). */
    private static void point(ShaderInstance orbit, ProximaCosmos.Pass p) {
        double far = p.eye().length();
        float shown = (float) (0.5 * ProximaCmePlan.smooth((far - 25.0) / 80.0));
        if (shown <= 0.004F) {
            return;
        }
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.glow(b, p, Vec3.ZERO, far * 0.006, 0xCFE0FF, shown);
        set(orbit, p, GLOW, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(orbit, p, b);
    }

    /** What the gate sends out, all of it light added on: its disc, the bolt, the shock wave, the pillar, its glow. */
    private static void light(ShaderInstance orbit, ProximaCosmos.Pass p, ProximaCmeClock at, double ct,
                              Vec3 centre, double grown, double heat) {
        double t = ct / 20.0;
        ProximaCosmos.additive();
        // its disc of plasma once the bolt is in, dimming after the impact
        double disc = ProximaCmePlan.smooth((ct - at.CATCH) / 8.0) * (1.0 - 0.6 * ProximaCmePlan.smooth((ct - at.IMPACT - 20.0) / 80.0));
        if (disc > 0.002) {
            double r = GATE_R * 0.97 * grown;
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            Vec3 x = GATE_X.scale(r);
            Vec3 y = GATE_Y.scale(r);
            ProximaCosmos.vertex(b, centre.subtract(x).subtract(y), -1.0F, -1.0F, 0xFFFFFF, 1.0F, GATE_Z);
            ProximaCosmos.vertex(b, centre.add(x).subtract(y), 1.0F, -1.0F, 0xFFFFFF, 1.0F, GATE_Z);
            ProximaCosmos.vertex(b, centre.add(x).add(y), 1.0F, 1.0F, 0xFFFFFF, 1.0F, GATE_Z);
            ProximaCosmos.vertex(b, centre.subtract(x).add(y), -1.0F, 1.0F, 0xFFFFFF, 1.0F, GATE_Z);
            set(orbit, p, DISC, (float) disc, (float) heat, 0.0F, 0.0F);
            ProximaCosmos.draw(orbit, p, b);
        }

        // the bolt, caught: it comes in from the star's side and is held until the gate fires
        if (ct > at.CATCH - 7 && ct < at.GATE_FIRES + 4) {
            double length = 60.0 * ProximaCmePlan.smooth((ct - (at.CATCH - 7)) / 7.0);
            double a = (1.0 - ProximaCmePlan.smooth((ct - (at.GATE_FIRES - 6)) / 10.0)) * (0.8 + 0.2 * Math.sin(t * 31.0));
            beam(orbit, p, GATE_AT, BOLT_IN, length, BOLT_CORE, a);
        }

        // the first shock wave: a shell of light swelling out from the gate past Earth (shockO: 1.15 radii a second, gone in about two)
        double s = (ct - at.SHOCK) / 20.0;
        double shock = s > 0.0 ? 3.2 * Math.exp(-s / 0.6) : 0.0;
        // 2026-12-17 (Fable, C3, first run): gone as it reaches the camera, where its near side was cut off in a hard edge across the picture
        shock *= ProximaCmePlan.smooth((p.eye().distanceTo(GATE_AT) - (0.3 + 1.15 * s)) / 0.7);
        if (shock > 0.01) {
            ProximaCosmos.Pass shell = placed(p, GATE_AT, 0.3 + 1.15 * s);
            set(orbit, shell, SHELL, (float) (0.55 * shock), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(orbit, shell, ball());
        }

        // the pillar: fired at Earth, standing on it until a few seconds after the impact
        double firing = ct >= at.GATE_FIRES ? 1.0 - ProximaCmePlan.smooth((ct - at.IMPACT - 8.0) / 64.0) : 0.0;
        double reach = (GATE_AT.length() - 1.0) * ProximaCmePlan.smooth((ct - at.GATE_FIRES) / 14.0);
        if (firing > 0.002 && reach > 0.001) {
            beam(orbit, p, GATE_AT, GATE_AT.scale(-1.0).normalize(), reach, PILLAR_CORE, firing * (1.25 + 0.15 * Math.sin(t * 37.0)));
        }

        // its glow, flaring at the shock wave and as it fires; and, white-hot, a wider soft one for the bloom the previz had
        double flare = 0.35 * ProximaCmePlan.pulse(ct, at.SHOCK, 6.0) + 0.4 * ProximaCmePlan.pulse(ct, at.GATE_FIRES, 6.0);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.glow(b, p, GATE_AT, 0.4 + 0.4 * heat + 0.9 * ProximaCmePlan.pulse(ct, at.SHOCK, 8.0), 0xFFD0C0,
            (float) (0.12 * heat + flare));
        ProximaCosmos.glow(b, p, GATE_AT, GATE_R * 4.5 * grown, 0xFFC8A0, (float) (0.18 * heat * heat));
        set(orbit, p, GLOW, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(orbit, p, b);
    }

    /**
     * A beam (makeBeam): a white core in a red sheath and a dark outer one, from {@code from} along {@code way} for {@code length},
     * {@code a} how strong; and a soft band round it for the bloom the previz had.
     */
    private static void beam(ShaderInstance orbit, ProximaCosmos.Pass p, Vec3 from, Vec3 way, double length,
                             double core, double a) {
        if (a <= 0.002) {
            return;
        }
        Vec3 to = from.add(way.scale(length));
        double[] radius = {core, core * 3.6, core * 7.0};
        for (int part = 0; part < 3; part++) {
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCmeShapes.cylinder(b, from, to, radius[part], radius[part], 28, 1, 0xFFFFFF, 1.0F);
            set(orbit, p, BEAM, (float) a, part, (float) length, 0.0F);
            ProximaCosmos.draw(orbit, p, b);
        }
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.band(b, p, new Vec3[] {from, from.lerp(to, 0.5), to}, core * 10.0, 0xFF5A7A, (float) Math.min(1.0, 0.25 * a), 1.0);
        set(orbit, p, BAND, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(orbit, p, b);
    }

    // ---- Helpers. ---------------------------------------------------------------------------------------------------

    /** ProximaCosmos.set, then this film's Sun (set() always writes Proxima's own; cme_orbit has no Sun and ignores it). */
    private static void set(ShaderInstance program, ProximaCosmos.Pass p, int mode, float a, float b,
                            float c, float d) {
        ProximaCosmos.set(program, p, mode, a, b, c, d);
        program.safeGetUniform("SunDir").set((float) SUN.x, (float) SUN.y, (float) SUN.z);
    }

    /** A way read off the previz, turned into this scene (three.js' applyAxisAngle about y by minus its CASTER_TURN). */
    private static Vec3 fromPreviz(Vec3 v) {
        double c = Math.cos(-PREVIZ_TURN);
        double s = Math.sin(-PREVIZ_TURN);
        return new Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c);
    }

    /** The pass for a unit sphere moved to {@code centre} and made {@code size} in radius (the shader's camera put in its frame). */
    private static ProximaCosmos.Pass placed(ProximaCosmos.Pass p, Vec3 centre, double size) {
        Matrix4f view = new Matrix4f(p.view()).translate((float) centre.x, (float) centre.y, (float) centre.z).scale((float) size);
        return new ProximaCosmos.Pass(view, p.proj(), p.eye().subtract(centre).scale(1.0 / size), p.right(), p.up(), p.time());
    }

    /**
     * The pass with the ball at {@code centre} squeezed as much as a wide lens draws it out away from the picture's middle, so that
     * it is round (JumboPassCosmos' round): only where it is drawn moves, its light is worked out from the round one.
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

    /** A unit sphere, built once: the waves', the auroras' and the shock wave's shells. */
    private static VertexBuffer ball() {
        if (ball == null) {
            ball = ProximaCosmos.upload(ProximaCosmos.sphere(1.0, 64, 128, 0.0));
        }
        return ball;
    }

    /** The previz's ease5: smootherstep, still at both ends. */
    private static double ease5(double x) {
        double k = Math.max(0.0, Math.min(1.0, x));
        return k * k * k * (k * (6.0 * k - 15.0) + 10.0);
    }

    private static double out3(double x) {
        double k = 1.0 - Math.min(1.0, Math.max(0.0, x));
        return 1.0 - k * k * k;
    }

    private static double lerp(double a, double b, double k) {
        return a + (b - a) * k;
    }
}
