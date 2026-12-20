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
 * <b>FABLE'S FILE.</b> The Proxima CME's film near Earth (2026-12-17, task C3): leaving it, the gate taking its time and its shock wave seen
 * from space, and (extended film only) the impact seen from orbit.
 *
 * <p>2026-12-17 (Fable, C3, round 3; Adam: "make the travelling way more identical to the original", "use the same model for everything",
 * "it should come from the gate just like the original but obv a bigger beam"): every shot here is SA-04A's own where SA-04A has one.
 * Earth from orbit and the zoom out are {@link ProximaCosmos#render}'s WARP and SPACE branches word for word on this film's ticks (its
 * altitude, eye, look and lenses, its Sun, the backdrop's streaks and nothing else). The return is SA-04A's held frame of Earth and the gate
 * ({@link ProximaCosmos#GATE}, size 0.42, facing Earth's middle) and what comes in from {@link ProximaCosmos#BEAM_FROM}, held in the gate
 * until it fires; then ours: the gate's shock wave with the whole Earth in the picture, and the dive into the white. The gate is
 * {@link ProximaCmeShapes#gateAt}'s (SA-04A's plates, seams, ring and disc with our heat on them).
 *
 * <p>2026-12-18 (Fable, C3, round 5; Adam picked "Helix"): what comes in is the helix ({@link ProximaCmeShapes#helix}, three ribbons of light
 * wound like a drill, the one model in every scene); it swings onto the gate's axis and dives into the face of the ring, is wound into the
 * ring at CATCH, and at GATE_FIRES starts to push out of the far face. The paragraph below is round 4's (the ball it replaced).
 *
 * <p>2026-12-18 (Fable, C3, round 4; Adam picked "A piece of the star" for "the whole shot"): no beam here any more. The coronal mass
 * (the one model of it in every scene) comes in from
 * {@link ProximaCosmos#BEAM_FROM} with its tail, a point of light growing, plunges into the gate at CATCH and is held in its ring, squeezed and
 * boiling brighter as the gate loads; at GATE_FIRES the gate starts to give, the ball bulging out of the ring toward the spot (round 4
 * review: it is let go once, on the land at PILLAR), the dive going down onto the gate and the ball into the
 * white. It lands only on the land (at IMPACT); the long film's impact from orbit has no beam standing on Earth, only the bright point where it
 * came down and the clouds thrown back from there.
 *
 * <p>It lands on land: this film's Earth is turned on its axis by {@link #CME_EARTH_TURN}, so that the spot SA-04A's scene uses (the
 * Azores on its own Earth) is central Kansas here. Only the meshes turn; the spot, the Sun, the gate and the cameras stay in the scene's
 * space. The scene is Proxima's Earth scene (Earth's radius is 1, on the origin), drawn over the world from the film's overlay pass. Earth,
 * its clouds, its air, the gate and the mass are proxima_space's; the shock wave's shell, the waves over the clouds, the auroras and the
 * glows are cme_orbit's.
 */
public final class ProximaCmeOrbit {
    // cme_orbit.fsh's materials (3 as proxima_space's)
    private static final int GLOW = 3;
    private static final int SHELL = 33;
    private static final int WAVE = 34;
    private static final int AURORA = 35;
    /** proxima_space's Earth clouds shoved aside round {@link #SPOT} (its PUSHED; JumboPassCosmos' PUSHED_CLOUDS). */
    private static final int PUSHED_CLOUDS = 23;

    /** The caster's spot on Earth, as in Proxima's, Roche's and JuMBO's films (proxima_space's PUSHED). */
    static final Vec3 SPOT = new Vec3(-0.62, 0.62, 0.48).normalize();
    /**
     * How far this film's Earth is turned on its axis (SA-04A's is turned -1.95): the spot lands at 38.3 N 98.5 W, central Kansas, where 24
     * of 24 texture samples 6 degrees round it are land (Adam: "make the cme actually land somewhere sensical not the ocean").
     */
    private static final double CME_EARTH_TURN = -0.7637;
    /** SA-04A's pull out drifts a little this way (ProximaCosmos.render). */
    private static final Vec3 DRIFT = new Vec3(0.06, -0.03, 0.05);
    /** SA-04A's gate near Earth: where it hangs, how big, which way it faces (Earth's middle). */
    private static final Vec3 GATE = ProximaCosmos.GATE;
    private static final double GATE_SIZE = 0.42;
    private static final Vec3 GATE_FACING = GATE.scale(-1.0).normalize();
    /** No seams: the gate's seams are drawn before the clouds, as SA-04A draws them, and only its ring and disc after the air. */
    private static final Vec3[][] NO_SEAMS = new Vec3[0][];
    /**
     * 2026-12-18 (Fable, C3, round 4): the coronal mass here. Its radius coming in (the gate ring's own, 0.143: from SA-04A's frame, at the
     * gate, a quarter of the picture high; the riding camera had it at a fifth just before the cut) and held (squeezed to 0.85 of the ring, as it
     * leaves the gate over the land). (Integrator, round 4: falling it stays at 0.85 of the ring up to FLASH, the share it has over the land
     * at FLASH and as it leaves the gate there; P had it swell to 0.95 of the ring, a size jump at the cut.)
     */
    private static final double RING = 0.34 * GATE_SIZE;
    /** It is first seen this many ticks before CATCH, far out toward BEAM_FROM (the land sees it come in over about the last 1.5 s too). */
    private static final double ARRIVES = 30.0;
    /**
     * 2026-12-18 (Fable, C3, round 5; Adam: "make it make sense and fit in the gates"): the helix's way in. It came straight from BEAM_FROM, 66
     * degrees off the gate's axis, sliding sideways into a ring seen face-on. Now it runs in from BEAM_FROM's side, then swings round on a curve ({@link #BEND_REACH} out, 3.1 ring radii) so that its last stretch runs along the gate's
     * axis, from the camera's side, and it dives into the face of the ring (the gate reeling it in: it slows into the ring).
     * 2026-12-18 (Fable, round 5 review P-R1): the straight run came from BEAM_FROM, behind SA-04A's frame, so nothing showed until 12 ticks
     * before the catch, when it popped in at the top edge and its speed dropped 19 times in a tick. Now the whole way in is one curve inside
     * the picture: a point of light far off up on the right (BEAM_FROM's side of the picture, beyond the gate: {@link #COMES_FROM} in the
     * frame's own right, up and forward), growing as it nears, passing the gate's rim well outside the plates (0.4 to 0.5 out, the plates end
     * at 0.19), swinging round {@link #BEND_REACH} in front of the ring and diving into its face along the axis, slowing all the way (no jump).
     */
    private static final double BEND_REACH = 0.45;
    private static final Vec3 COMES_FROM = new Vec3(1.3, 0.6, 2.0);
    private static final Vec3 SWINGS = new Vec3(0.45, 0.2, 0.0);
    /**
     * From GATE_FIRES to FLASH the gate starts to give (it is let go once, on the land, at PILLAR): the coil loosens to {@link #GIVES} wound and is
     * pushed {@link #BULGE} ring radii out of the far face toward the spot, its head showing there. At FLASH both views have it in the ring.
     */
    private static final double GIVES = 0.8;
    private static final double BULGE = 0.25;
    /** SA-04A's frame of Earth and the gate: the eye from, the eye to (over 2 s), and where it looks. */
    private static final Vec3 EYE_FROM = new Vec3(1.15, 0.62, 3.4);
    private static final Vec3 EYE_TO = new Vec3(1.0, 0.55, 3.15);
    private static final Vec3 GATE_LOOK = new Vec3(0.22, 0.24, 0.9);
    /** The waves' sphere, a hair over the clouds (1.008), and the auroras' (auroraO). */
    private static final double WAVE_SHELL = 1.011;
    private static final double AURORA_SHELL = 1.028;
    /** Earth's radius in kilometres, for the altitude readout. */
    private static final double EARTH_KM = 6371.0;
    /** The extended film's impact from orbit: beside the way the mass came down from the gate, square on to it, the gate and the spot both in the picture. */
    private static final Vec3 PILLAR_MID = GATE.add(SPOT).scale(0.5);
    private static final Vec3 PILLAR_WAY = SPOT.subtract(GATE).normalize();
    private static final Vec3 BESIDE = PILLAR_MID.normalize().subtract(PILLAR_WAY.scale(PILLAR_MID.normalize().dot(PILLAR_WAY))).normalize();
    private static final Vec3 ORBIT_EYE = PILLAR_MID.add(BESIDE.scale(2.6));
    private static final Vec3 ORBIT_LOOK = PILLAR_MID.scale(0.75);

    @Nullable
    private static ShaderInstance shader;
    @Nullable
    private static VertexBuffer ball;
    /** This film's own Earth and clouds (SA-04A's meshes, turned by {@link #CME_EARTH_TURN}), uploaded once. */
    @Nullable
    private static VertexBuffer earthMesh;
    @Nullable
    private static VertexBuffer cloudMesh;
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

    /** How high over the spot Earth from orbit is at film tick {@code ct}, in kilometres (SA-04A's altitude, as its HUD reads it). */
    public static double altitude(ProximaCmeClock at, double ct) {
        return ProximaCosmos.altitude(Mth.clamp((ct - at.ORBIT_VIEW) / (at.TRANSIT - at.ORBIT_VIEW), 0.0, 1.0)) * EARTH_KM;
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
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(v.fov()), aspect, (float) v.near(), (float) v.far());
        Matrix4f view = new Matrix4f().lookAt((float) v.eye().x, (float) v.eye().y, (float) v.eye().z, (float) v.look().x,
            (float) v.look().y, (float) v.look().z, (float) up.x, (float) up.y, (float) up.z);
        ProximaCosmos.Pass pass = new ProximaCosmos.Pass(view, proj, v.eye(), right, up, ct / 20.0F);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.disableCull();
        try {
            // SA-04A's backdrop: its stars drawn out into streaks away from the way the camera heads, as far as its warp says
            ProximaCosmos.backdropFrame(forward, v.warp());
            ProximaCosmos.backdrop(space, pass, 0.0F, 0.8F);
            scene(space, orbit, pass, at, ct);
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

    // ---- The cameras. -------------------------------------------------------------------------------------------------------

    /** One frame's camera; {@code warp}: how far the backdrop's stars are drawn out (SA-04A's warp, 0 to 1). */
    private record View(Vec3 eye, Vec3 look, Vec3 up, double fov, double near, double far, double warp) {
        View(Vec3 eye, Vec3 look, double fov) {
            this(eye, look, ProximaCosmos.UP, fov, 0.001, 400.0, 0.0);
        }

        View aimed(Vec3 look) {
            return new View(this.eye, look, this.up, this.fov, this.near, this.far, this.warp);
        }

        View depth(double near, double far) {
            return new View(this.eye, this.look, this.up, this.fov, near, far, this.warp);
        }
    }

    private static View camera(ProximaCmeClock at, double ct) {
        double t = ct / 20.0;
        if (ct < at.STAR) {
            // 2026-12-17 (Fable, C3, round 3): SA-04A's own Earth from orbit and zoom out (ProximaCosmos.render, its ORBIT and WARP
            // branches), word for word, on this film's ticks: from half Earth's radius up (any closer and its images are blurred) pulling back
            // until its curve fills the frame; then on away from it along the same line, faster and faster till it is a point of light, the
            // stars drawing out into streaks. No roll, no streaks but the backdrop's
            if (ct < at.TRANSIT) {
                double q = Mth.clamp((ct - at.ORBIT_VIEW) / (at.TRANSIT - at.ORBIT_VIEW), 0.0, 1.0);
                double alt = ProximaCosmos.altitude(q);
                Vec3 eye = SPOT.scale(1.0 + alt).add(DRIFT.scale(alt));
                return new View(eye, SPOT.scale(1.0 - smooth(q * 1.25)), ProximaCosmos.UP, lerp(62.0, 42.0, smooth(q)), 0.0005, 200.0, 0.0);
            }
            double w = Mth.clamp((ct - at.TRANSIT) / (at.STAR - at.TRANSIT), 0.0, 1.0);
            double alt = ProximaCosmos.altitude(1.0);
            Vec3 end = SPOT.scale(1.0 + alt).add(DRIFT.scale(alt));
            double out = alt * Math.exp(6.5 * w * w);
            return new View(end.scale((1.0 + out) / (1.0 + alt)), Vec3.ZERO, ProximaCosmos.UP, lerp(42.0, 64.0, smooth(w)), 0.0005 * (1.0 + out),
                Math.max(200.0, 4.0 * (1.0 + out)), smooth((w - 0.15) / 0.6));
        }
        if (ct < at.FLASH) {
            // 11. SA-04A's frame of Earth and the gate, reached by the white (the HUD's), only drifting on; back a little as the gate's shock
            //     wave runs over the whole Earth; then down after the falling mass into the white
            View v = ct < at.SHOCK - 2 ? gate(at, ct) : dive(at, ct);
            double hold = at.gateShake(ct);
            // (2026-12-18, round 4: the last jolt is the gate letting the mass go; it was its shot landing 12 ticks later, and nothing lands here now)
            double shake = 0.9 * ProximaCmePlan.pulse(ct, at.CATCH, 5.0) + 0.6 * hold * hold + 1.0 * ProximaCmePlan.pulse(ct, at.SHOCK, 7.0)
                + 1.0 * ProximaCmePlan.pulse(ct, at.GATE_FIRES, 7.0);
            return depth(shaken(v, t, shake), ct < at.GATE_FIRES ? 0.001 : 0.0005);
        }
        // 16. Seen from orbit (extended only): beside the way the mass came down, the gate and the spot in the picture, a slow drift out; then it falls
        //     back down through the hole in the clouds, into the white
        double q = Math.pow(ProximaCmePlan.ramp(ct, at.WAVE_SHOT - 22.0, at.WAVE_SHOT), 2.6);
        View v = join(orbit(at, ct), new View(SPOT.scale(1.05), Vec3.ZERO, 66.0), q);
        return depth(shaken(v, t, 0.8 * ProximaCmePlan.pulse(ct, at.ORBIT, 10.0)), 0.0005);
    }

    /**
     * SA-04A's frame of Earth and the gate (ProximaCosmos.render's last branch): the eye from (1.15, 0.62, 3.4) to (1.0, 0.55, 3.15) over two
     * seconds, looking at (0.22, 0.24, 0.9), the lens 44 to 40. This film holds it longer than SA-04A: the push goes on, slower, to the flash.
     */
    private static View gate(ProximaCmeClock at, double ct) {
        double e = smooth((ct - at.GATE) / 40.0);
        double on = 0.35 * ProximaCmePlan.ramp(ct, at.GATE + 40.0, at.FLASH);
        Vec3 eye = EYE_FROM.lerp(EYE_TO, e).add(EYE_TO.subtract(EYE_FROM).scale(on));
        return new View(eye, GATE_LOOK, lerp(44.0, 40.0, e) - 2.0 * on);
    }

    /**
     * The gate's shock wave from space: back off SA-04A's frame over a second and a half until the wave is seen running round the whole Earth
     * past its limb, the gate still in the middle (Adam, 2026-12-17: "make it also have a shot where its visible from space").
     */
    private static View shock(ProximaCmeClock at, double ct) {
        View wide = new View(EYE_TO.scale(1.3).add(0.0, 0.1, 0.0), GATE_LOOK.scale(0.55), 44.0);
        return join(gate(at, ct), wide, ease5((ct - at.SHOCK + 1.0) / 30.0));
    }

    /**
     * Down after the mass, faster and faster, into the white (C_.dive). 2026-12-18 (Fable, C3, round 4): it ends just behind the
     * mass and over it, looking down past it at the spot (it was the spot itself, with the gate's shot standing on it). (Round 4 review: the
     * mass no longer falls here, it bulges out of the giving gate, so this ends just behind the gate and the ball, looking through them at Earth.)
     */
    private static View dive(ProximaCmeClock at, double ct) {
        double q = Math.pow(ProximaCmePlan.ramp(ct, at.GATE_FIRES, at.FLASH), 2.4);
        Mass m = mass(at, ct, GATE);
        if (m == null || q <= 0.0) {
            return shock(at, ct);
        }
        Vec3 side = m.way().cross(m.centre().normalize());
        side = side.lengthSqr() < 1.0E-8 ? ProximaCosmos.UP : side.normalize();
        // (integrator, round 4: 0.25 aside, was 0.08: the way down is nearly straight at Earth's middle, so "out" was mostly "behind" and the
        // camera sat 0.1 off the tail's axis, among its strands (0.07 to 0.13 off it); from 0.25 aside it looks past the ball, 16 degrees off the middle of the picture)
        Vec3 eye = m.centre().subtract(m.way().scale(0.5)).add(m.centre().normalize().scale(0.1)).add(side.scale(0.25));
        return join(shock(at, ct), new View(eye, m.centre().add(m.way().scale(1.2)), 62.0), q);
    }

    /** Beside the way the mass came down, square on to it, a slow drift out from {@code ORBIT} to the wave. */
    private static View orbit(ProximaCmeClock at, double ct) {
        double e = smooth(ProximaCmePlan.ramp(ct, at.ORBIT, at.WAVE_SHOT));
        return new View(ORBIT_EYE.scale(lerp(1.0, 1.12, e)), ORBIT_LOOK, 46.0);
    }

    /** SA-04A's shake: what it looks at jolted by three quick waves each way, {@code amount} as its shake() (t in seconds). */
    private static View shaken(View v, double t, double amount) {
        if (amount < 0.001) {
            return v;
        }
        Vec3 ahead = v.look().subtract(v.eye());
        Vec3 across = ahead.normalize().cross(ProximaCosmos.UP).normalize();
        Vec3 upward = across.cross(ahead.normalize());
        double jx = Math.sin(t * 71.0) + 0.6 * Math.sin(t * 113.0 + 1.3) + 0.3 * Math.sin(t * 197.0 + 4.1);
        double jy = Math.sin(t * 89.0 + 0.7) + 0.6 * Math.sin(t * 131.0 + 2.1) + 0.3 * Math.sin(t * 173.0 + 0.4);
        return v.aimed(v.look().add(across.scale(jx * amount * ahead.length() * 0.008)).add(upward.scale(jy * amount * ahead.length() * 0.008)));
    }

    /**
     * Its depth range: the near plane a fifth of the way to the nearest thing (Earth's air or the gate's plates), never under {@code least} nor
     * over 10 (the deep sky's cube is 40 round the camera); far past Earth and where the mass comes in from, wherever the camera is.
     */
    private static View depth(View v, double least) {
        double nearest = Math.min(v.eye().length() - 1.06, v.eye().distanceTo(GATE) - 0.6 * GATE_SIZE);
        return v.depth(Mth.clamp(0.2 * nearest, least, 10.0), v.eye().length() + 210.0);
    }

    /**
     * From one moving pose to another, {@code k} of the way (the previz's join): the place along a line, the turn (way and up together)
     * along the shortest arc, the lens blended.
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
            lerp(a.fov(), b.fov(), k), lerp(a.near(), b.near(), k), lerp(a.far(), b.far(), k), lerp(a.warp(), b.warp(), k));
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

    // ---- The scene. -------------------------------------------------------------------------------------------------------

    private static void scene(ShaderInstance space, ShaderInstance orbit, ProximaCosmos.Pass p, ProximaCmeClock at, double ct) {
        double t = ct / 20.0;
        ProximaCosmos.textures();
        ProximaCosmos.opaque();
        RenderSystem.setShaderTexture(0, ProximaCosmos.EARTH_DAY);
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        // SA-04A's Earth with SA-04A's Sun (ProximaCosmos.set writes it), on this film's own turned meshes
        ProximaCosmos.set(space, p, ProximaCosmos.EARTH, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, earthMesh());

        // the gate (SA-04A's, in its place): its plates heating, rattling as it holds the mass; its seams, then (as SA-04A) the clouds over them
        boolean gate = ct >= at.GATE && at.gateThere(ct);
        double heat = at.gateHeat(ct);
        ProximaCosmos.Gate g = null;
        if (gate) {
            double hold = at.gateShake(ct);
            Vec3 rattle = new Vec3(Math.sin(t * 43.0), Math.sin(t * 37.0 + 1.0), Math.sin(t * 51.0 + 2.0)).scale(0.003 * hold * hold);
            g = ProximaCmeShapes.gateAt(at, ct, GATE.add(rattle), GATE_FACING, GATE_SIZE);
            Vec3[][] seams = ProximaCmeShapes.gateSolid(space, p, g, heat);
            ProximaCosmos.additive();
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.gateSeams(b, p, g, seams);
            ProximaCosmos.set(space, p, ProximaCosmos.BAND, (float) (2.0 + 3.0 * heat), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(space, p, b);
        }
        // 2026-12-18 (Fable, C3, round 5): the helix coming in, wound into the ring, giving (all of it light: drawn in light() after the air)
        Mass mass = g == null ? null : mass(at, ct, g.centre());

        // the clouds: before the impact as they are (2026-12-18, round 4: nothing opens, parts or lights a hole in them before it; Adam: "move
        // the clouds after the projectile lands"), after it shoved out into a wall round a clear hole, from the impact on: as far open as over
        // the land (ProximaCmePlan.Sky.clouds, 26 ticks to most of the way), so the long film's cut to orbit 50 ticks later finds it mostly open
        boolean landed = ct > at.IMPACT;
        double w = Math.max(0.0, (ct - at.ORBIT) / 20.0 + 0.25);
        ProximaCosmos.blended();
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        if (landed) {
            ProximaCosmos.set(space, p, PUSHED_CLOUDS, (float) (0.03 + 0.34 * (1.0 - Math.exp(-(ct - at.IMPACT) / 26.0))), 0.0F, 0.0F, 0.0F);
        } else {
            ProximaCosmos.set(space, p, ProximaCosmos.CLOUDS, 0.0F, 0.0F, 0.0F, 0.0F);
        }
        ProximaCosmos.draw(space, p, cloudMesh());
        // a ring of light running over the clouds, orange-red: the gate's shock wave (from its tick, from under the gate over the whole Earth
        // in 3.3 s, the clouds left as they are) and, after the impact, the CME's own from the spot
        double g1 = (ct - at.SHOCK) / 20.0 - 0.25;
        float run = 0.0F;
        float strength = 0.0F;
        Vec3 from = SPOT;
        if (landed) {
            run = (float) (0.04 + 0.46 * w);
            strength = (float) (1.5 * (1.0 - ProximaCmePlan.smooth((w - 3.4) / 1.0)));
        } else if (g1 > 0.0) {
            run = (float) (0.02 + 0.62 * g1);
            strength = (float) (2.6 * (1.0 - ProximaCmePlan.smooth((g1 - 2.2) / 1.1)));
            from = GATE.normalize();
        }
        if (strength > 0.002F) {
            ProximaCosmos.Pass shell = placed(p, Vec3.ZERO, WAVE_SHELL);
            set(orbit, shell, WAVE, run, strength, from);
            ProximaCosmos.draw(orbit, shell, ball());
        }
        ProximaCosmos.additive();
        ProximaCosmos.set(space, p, ProximaCosmos.AIR, 0.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, ProximaCosmos.airMesh());
        if (landed) {
            // the auroras wake round both poles as the wave passes
            double aurora = ProximaCmePlan.smooth((w - 1.0) / 2.2);
            if (aurora > 0.002) {
                ProximaCosmos.Pass shell = placed(p, Vec3.ZERO, AURORA_SHELL);
                set(orbit, shell, AURORA, (float) aurora, 0.0F, SPOT);
                ProximaCosmos.draw(orbit, shell, ball());
            }
            // the bright point where the mass came down (no beam stands on it any more: round 4)
            double since = Math.max(0.0, (ct - at.IMPACT) / 20.0 - 2.4);
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.glow(b, p, SPOT.scale(1.02), 0.26 + 0.34 * Math.exp(-since / 1.2), 0xFFE6CC,
                (float) (0.6 + 0.4 * Math.exp(-since / 1.6)));
            set(orbit, p, GLOW, 1.0F, 0.0F, SPOT);
            ProximaCosmos.draw(orbit, p, b);
        }
        if (g != null) {
            light(space, orbit, p, at, ct, g, heat, mass);
        }
    }

    /** What the gate takes in, holds and lets go, all of it light added on: its ring and disc, the mass's light, its shock wave, its glow. */
    private static void light(ShaderInstance space, ShaderInstance orbit, ProximaCosmos.Pass p, ProximaCmeClock at, double ct,
                              ProximaCosmos.Gate g, double heat, @Nullable Mass mass) {
        double t = ct / 20.0;
        ProximaCosmos.additive();
        // its ring (SA-04A's own brightening as it holds the mass) and its disc of plasma once the mass is in, gone as it folds up
        double disc = ProximaCmePlan.smooth((ct - at.CATCH) / 5.0) * g.open() * g.keep();
        ProximaCmeShapes.gateLight(space, p, g, NO_SEAMS, heat, at.gateHold(ct), disc);

        // 2026-12-18 (Fable, C3, round 5): the helix (ProximaCmeShapes.helix), flying, wound into the ring, giving
        if (mass != null) {
            // (review P-R1: now that its way in is in the picture from the start, it fades up over its first 6 ticks instead of popping in)
            float in = (float) smooth((ct - at.CATCH + ARRIVES) / 6.0);
            ProximaCmeShapes.helix(space, p, mass.centre(), mass.way(), mass.size(), t, mass.bright(), mass.tail(), mass.coil(), in);
            ProximaCosmos.additive();
        }

        // the first shock wave: a shell of light swelling out from the gate past Earth (shockO: 1.15 radii a second, gone in about two)
        double s = (ct - at.SHOCK) / 20.0;
        double shock = s > 0.0 ? 3.2 * Math.exp(-s / 0.6) : 0.0;
        // 2026-12-17 (Fable, C3, first run): gone as it reaches the camera, where its near side was cut off in a hard edge across the picture
        double radius = 0.16 + 1.15 * Math.max(0.0, s);
        shock *= ProximaCmePlan.smooth((p.eye().distanceTo(GATE) - radius) / 0.7);
        if (shock > 0.01) {
            ProximaCosmos.Pass shell = placed(p, GATE, radius);
            set(orbit, shell, SHELL, (float) (0.55 * shock), 0.0F, SPOT);
            ProximaCosmos.draw(orbit, shell, ball());
        }

        // its glow as it heats, flaring at the shock wave and as it fires; and, white-hot, a wider soft one for the bloom the previz had
        double flare = 0.35 * ProximaCmePlan.pulse(ct, at.SHOCK, 6.0) + 0.4 * ProximaCmePlan.pulse(ct, at.GATE_FIRES, 6.0);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.glow(b, p, g.centre(), (0.21 + 0.21 * heat + 0.48 * ProximaCmePlan.pulse(ct, at.SHOCK, 8.0)) * g.keep(), 0xFFD0C0,
            (float) ((0.12 * heat + flare) * g.keep()));
        ProximaCosmos.glow(b, p, g.centre(), 0.64 * g.keep(), 0xFFC8A0, (float) (0.18 * heat * heat));
        set(orbit, p, GLOW, 1.0F, 0.0F, SPOT);
        ProximaCosmos.draw(orbit, p, b);
    }

    // ---- The helix (2026-12-18, Fable, C3, round 5; round 4's coronal mass before it). ------------------------------------

    /**
     * The helix this frame: its middle, the way it flies, its radius, how bright (1 flying, about 2 white-hot), how much of its length there is,
     * how far it is wound into the ring (0 flying, 1 wound: ProximaCmeShapes.helix).
     */
    private record Mass(Vec3 centre, Vec3 way, double size, double bright, double tail, double coil) {
    }

    /** How much of its length shows coming in: short, so that the end of it never comes near the camera behind the gate as it dives. */
    private static final double TAIL_IN = 0.5;

    /**
     * Where the helix is at {@code ct}, the gate's middle being {@code gate}; null while it is not in this scene. In from BEAM_FROM's side over
     * {@link #ARRIVES} ticks on one curve in the picture (review P-R1), past the gate's rim, swung round onto the gate's axis and diving into the face of the
     * ring, slowing into it, its head reaching the ring's plane at CATCH; wound into the ring over WIND_IN ticks (tightening and brightening as
     * the gate loads, ProximaCmeShapes.woundRadius); from GATE_FIRES the gate gives: the coil loosens a little and is pushed {@link #BULGE} ring
     * radii out of the far face toward the spot by FLASH, turning that way (it is let go on the land, at PILLAR).
     */
    @Nullable
    private static Mass mass(ProximaCmeClock at, double ct, Vec3 gate) {
        if (ct < at.CATCH - ARRIVES || ct > at.IMPACT) {
            return null;
        }
        double inSize = ProximaCmeShapes.HELIX_IN * RING;
        if (ct < at.CATCH) {
            // (the head is what runs on the path; its middle is a radius behind it)
            // (review P-R1: one cubic curve in the frame of SA-04A's shot as it stands at CATCH: from far off up on the right, past the gate's rim,
            // round in front of the ring and into its face; slowing all the way, 1 - (1 - x)^1.6, so its speed never jumps)
            Vec3 ahead = GATE_LOOK.subtract(EYE_TO).normalize();
            Vec3 right = ahead.cross(ProximaCosmos.UP).normalize();
            Vec3 up = right.cross(ahead);
            Vec3 bend = gate.subtract(GATE_FACING.scale(BEND_REACH));
            Vec3 into = bend.add(right.scale(SWINGS.x)).add(up.scale(SWINGS.y));
            Vec3 far = gate.add(right.scale(COMES_FROM.x)).add(up.scale(COMES_FROM.y)).add(ahead.scale(COMES_FROM.z));
            double x = ProximaCmePlan.ramp(ct, at.CATCH - ARRIVES, at.CATCH);
            double b = 1.0 - Math.pow(1.0 - x, 1.6);
            double a = 1.0 - b;
            Vec3 head = far.scale(a * a * a).add(into.scale(3.0 * a * a * b)).add(bend.scale(3.0 * a * b * b)).add(gate.scale(b * b * b));
            Vec3 tangent = into.subtract(far).scale(a * a).add(bend.subtract(into).scale(2.0 * a * b)).add(gate.subtract(bend).scale(b * b));
            Vec3 way = tangent.lengthSqr() < 1.0E-12 ? GATE_FACING : tangent.normalize();
            return new Mass(head.subtract(way.scale(inSize)), way, inSize, 1.4, TAIL_IN, 0.0);
        }
        if (ct < at.GATE_FIRES) {
            double hold = at.gateHold(ct);
            double since = ct - at.CATCH;
            double coil = ProximaCmeShapes.woundCoil(since);
            double size = ProximaCmeShapes.woundRadius(hold, since) * RING;
            // pulled in: its middle goes from a radius before the ring's plane into it as it winds
            return new Mass(gate.subtract(GATE_FACING.scale(size * (1.0 - coil))), GATE_FACING, size, 1.4 + 0.9 * hold, lerp(TAIL_IN, 0.2, coil), coil);
        }
        // the gate giving (round 4 review: it is let go once, on the land at PILLAR): the coil loosens and is pushed out of the far face
        Vec3 down = SPOT.subtract(gate).normalize();
        double k = ProximaCmePlan.ramp(ct, at.GATE_FIRES, at.FLASH);
        Vec3 way = GATE_FACING.scale(1.0 - smooth(k)).add(down.scale(smooth(k))).normalize();
        double size = ProximaCmeShapes.woundRadius(at.gateHold(ct), 1.0E3) * RING;
        return new Mass(gate.add(down.scale(BULGE * RING * Math.pow(k, 1.8))), way, size, 1.9 + 0.3 * k, 0.2, lerp(1.0, GIVES, Math.pow(k, 1.5)));
    }

    // ---- Helpers. ---------------------------------------------------------------------------------------------------

    /** One of cme_orbit's materials; {@code centre}: the point on Earth a wave runs out from (its Centre). */
    private static void set(ShaderInstance program, ProximaCosmos.Pass p, int mode, float a, float b, Vec3 centre) {
        ProximaCosmos.set(program, p, mode, a, b, 0.0F, 0.0F);
        program.safeGetUniform("Centre").set((float) centre.x, (float) centre.y, (float) centre.z);
    }

    /** The pass for a unit sphere moved to {@code centre} and made {@code size} in radius (the shader's camera put in its frame). */
    private static ProximaCosmos.Pass placed(ProximaCosmos.Pass p, Vec3 centre, double size) {
        Matrix4f view = new Matrix4f(p.view()).translate((float) centre.x, (float) centre.y, (float) centre.z).scale((float) size);
        return new ProximaCosmos.Pass(view, p.proj(), p.eye().subtract(centre).scale(1.0 / size), p.right(), p.up(), p.time());
    }

    /**
     * This film's Earth: SA-04A's sphere, turned by {@link #CME_EARTH_TURN}.
     * 2026-12-18 (Fable, round 5): public, with cloudMesh(), so JuMBO's two films (client/jumbo JumboCosmos and
     * JumboPassCosmos) stand on the same Earth, central Kansas under the spot (Adam: REPEL's wave "not from a random spot
     * in the ocean"). One mesh for one thing.
     */
    public static VertexBuffer earthMesh() {
        if (earthMesh == null) {
            earthMesh = ProximaCosmos.upload(ProximaCosmos.sphere(1.0, 80, 160, CME_EARTH_TURN));
        }
        return earthMesh;
    }

    /** Its clouds, turned as much (SA-04A's at 1.008). */
    public static VertexBuffer cloudMesh() {
        if (cloudMesh == null) {
            cloudMesh = ProximaCosmos.upload(ProximaCosmos.sphere(1.008, 80, 160, CME_EARTH_TURN));
        }
        return cloudMesh;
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

    private static double smooth(double x) {
        return ProximaCmePlan.smooth(x);
    }

    private static double lerp(double a, double b, double k) {
        return a + (b - a) * k;
    }
}
