package dev.ss05.halley.client.proxima;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.client.FilmView;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME's film near Earth (2026-12-17, task C3): leaving it, the transit, the gate taking its time, and the
 * impact seen from orbit. The approved previz's cmeOrbit() and its shots leave, transit, gate and orbit ({@code RETURN/previz/C2},
 * story.js, cme.js, space.js), rebuilt on its ticks, cameras and curves.
 *
 * <p>The scene is Proxima's Earth scene ({@link ProximaCosmos}: Earth's radius is 1, on the origin, the caster's spot at
 * {@link #SPOT}), drawn over the world from the film's overlay pass. Earth, its clouds and its air are proxima_space's own materials;
 * the gate, its bolt, its shock wave, the pillar, the burning point, the wave and the auroras are cme_orbit's. The previz turned its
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
    /** Across the spot from the Sun's side, and over it (the previz's side and over). */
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
    /** The wave's sphere, a hair over the clouds (1.008), and the auroras' (auroraO). */
    private static final double WAVE_SHELL = 1.011;
    private static final double AURORA_SHELL = 1.028;
    /** Earth's radius in kilometres, for the altitude readout. */
    private static final double EARTH_KM = 6371.0;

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

    /** Whether the film is near Earth at its tick {@code ct}. */
    public static boolean covers(float ct) {
        return ct >= ProximaCmePlan.ORBIT_VIEW && ct < ProximaCmePlan.STAR || ct >= ProximaCmePlan.GATE && ct < ProximaCmePlan.FLASH
            || ct >= ProximaCmePlan.ORBIT && ct < ProximaCmePlan.WAVE_SHOT;
    }

    /** How high over the spot the pull out is at film tick {@code ct} (the second half of leaving Earth), in kilometres. */
    public static double altitude(double ct) {
        return lift(ct) * EARTH_KM;
    }

    /** The same in Earth radii (camOrbitRise: 0.07 at the white punch, 2.1 as the transit starts). */
    private static double lift(double ct) {
        double q = ProximaCmePlan.ramp(ct, ProximaCmePlan.ORBIT_VIEW, ProximaCmePlan.TRANSIT);
        return 0.07 * Math.pow(30.0, q);
    }

    /** From the film's overlay pass, under its captions; {@code ct}: the film's tick, {@code weight}: how much of the view it holds. */
    public static void render(GuiGraphics graphics, ProximaCmeFx fx, float ct, float weight) {
        ShaderInstance orbit = shader;
        ShaderInstance space = ProximaCosmos.shader();
        if (broken || orbit == null || space == null || Float.isNaN(ct) || !covers(ct) || weight <= 0.5F
            || !FilmView.shows(FilmView.PROXIMA_CME)) {
            return;
        }
        // whatever the overlay pass has drawn so far goes first, then the scene covers it
        graphics.flush();
        Window window = Minecraft.getInstance().getWindow();
        float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
        View v = camera(ct);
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
            ProximaCosmos.backdropFrame(forward, v.streaks());
            ProximaCosmos.backdrop(space, pass, 0.0F, 0.8F);
            scene(space, orbit, pass, forward, ct);
            if (v.streaks() > 0.002) {
                double k = ProximaCmePlan.ramp(ct, ProximaCmePlan.TRANSIT, ProximaCmePlan.STAR);
                ProximaCmeCosmos.streaks(ct / 20.0, v.fov(), aspect, 0.05 + 1.2 * k * k, v.streaks() / (0.3 + 0.7 * k * k));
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

    // ---- The cameras (story.js: the cases leave, transit, gate, orbit). ------------------------------------------------

    /** One frame's camera: {@code roll} in radians, {@code streaks} the backdrop's warp (0 to 1). */
    private record View(Vec3 eye, Vec3 look, Vec3 up, double fov, double roll, double near, double far, double streaks) {
    }

    private static View camera(double ct) {
        double t = ct / 20.0;
        if (ct < ProximaCmePlan.TRANSIT) {
            // 2. Leaving Earth, its second half: straight up from the spot, out until the globe fills the frame (camOrbitRise)
            double q = ProximaCmePlan.ramp(ct, ProximaCmePlan.ORBIT_VIEW, ProximaCmePlan.TRANSIT);
            double alt = lift(ct);
            Vec3 eye = SPOT.scale(1.0 + alt).add(DRIFT.scale(alt));
            Vec3 look = SPOT.scale(1.0 - ProximaCmePlan.smooth(q * 1.25));
            return new View(eye, look, ProximaCosmos.UP, lerp(62.0, 42.0, ProximaCmePlan.smooth(q)), 0.0, 0.0005, 200.0, 0.0);
        }
        if (ct < ProximaCmePlan.STAR) {
            // 3. The transit: backing away from Earth faster and faster until it is a point, a slow roll, the stars in streaks
            double k = ProximaCmePlan.ramp(ct, ProximaCmePlan.TRANSIT, ProximaCmePlan.STAR);
            double d = 3.2 * Math.pow(900.0, k * k);
            Vec3 eye = SPOT.scale(d).add(SUN.scale(d * 0.25));
            double far = eye.length();
            double on = ProximaCmePlan.smooth((t - 6.4) / 1.1) * (1.0 - ProximaCmePlan.smooth((t - 9.25) / 0.25));
            // (never nearer a near plane than the deep sky's cube, 40 units round the camera: in the first test run it was cut away at the end)
            return new View(eye, Vec3.ZERO, ProximaCosmos.UP, 42.0, 0.5 * ProximaCmePlan.smooth(k), Mth.clamp((far - 1.1) * 0.2, 0.0005, 10.0),
                far + 210.0, on * (0.3 + 0.7 * k * k));
        }
        if (ct < ProximaCmePlan.FLASH) {
            // 11. The gate takes its time: Earth behind, the gate large in front, a slow push in through the whole hold
            double e = ProximaCmePlan.smooth(ProximaCmePlan.ramp(ct, ProximaCmePlan.GATE, ProximaCmePlan.FLASH));
            Vec3 eye = GATE_AT.add(SPOT.scale(lerp(1.25, 1.0, e))).add(SIDE.scale(lerp(-1.15, -0.85, e))).add(SUN.scale(0.5));
            double hold = ProximaCmePlan.gateShake(ct);
            double shake = 0.004 * hold * hold + 0.03 * ProximaCmePlan.pulse(ct, ProximaCmePlan.SHOCK + 7, 8.0);
            return new View(shaken(eye, t, shake), GATE_AT.subtract(SPOT.scale(0.55)), ProximaCosmos.UP, 44.0, 0.0, 0.005, 200.0, 0.0);
        }
        // 16. Seen from orbit: beside the gate, looking down the pillar at the Earth, a slow drift out
        double e = ProximaCmePlan.smooth(ProximaCmePlan.ramp(ct, ProximaCmePlan.ORBIT, ProximaCmePlan.WAVE_SHOT));
        Vec3 eye = SPOT.scale(lerp(2.35, 2.75, e)).add(SIDE.scale(lerp(-1.35, -1.75, e))).add(OVER.scale(lerp(0.55, 0.75, e)));
        double shake = 0.01 * Math.exp(-(ct - ProximaCmePlan.ORBIT) / 10.0);
        return new View(shaken(eye, t, shake), SPOT.scale(0.55), ProximaCosmos.UP, 46.0, 0.0, 0.005, 200.0, 0.0);
    }

    /** The previz's shake: the camera's place jolted by three quick waves, {@code amount} scene units ({@code t} in seconds). */
    private static Vec3 shaken(Vec3 eye, double t, double amount) {
        if (amount < 1.0E-5) {
            return eye;
        }
        return eye.add(new Vec3(Math.sin(t * 61.0), Math.sin(t * 47.0 + 1.0), Math.sin(t * 53.0 + 2.0)).scale(amount));
    }

    // ---- The scene (cmeOrbit). -------------------------------------------------------------------------------------------

    private static void scene(ShaderInstance space, ShaderInstance orbit, ProximaCosmos.Pass p, Vec3 forward, double ct) {
        double t = ct / 20.0;
        ProximaCosmos.Pass earth = round(p, Vec3.ZERO, forward);
        ProximaCosmos.textures();
        ProximaCosmos.opaque();
        RenderSystem.setShaderTexture(0, ProximaCosmos.EARTH_DAY);
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        set(space, earth, ProximaCosmos.EARTH, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, earth, ProximaCosmos.earthMesh());

        // the gate: it grows out of nothing as it arrives, unfolds, catches the bolt, holds it, heating and rattling
        boolean gate = ct > ProximaCmePlan.GATE;
        double hold = ProximaCmePlan.gateShake(ct);
        double heat = Math.max(0.0, Math.pow(ProximaCmePlan.gateHold(ct), 1.3)
            * (1.0 - 0.75 * ProximaCmePlan.smooth((ct - ProximaCmePlan.IMPACT) / 120.0)));
        double grown = 0.02 + 0.98 * out3((ct - ProximaCmePlan.GATE) / 18.0);
        Vec3 rattle = new Vec3(Math.sin(t * 43.0), Math.sin(t * 37.0 + 1.0), Math.sin(t * 51.0 + 2.0));
        Vec3 centre = GATE_AT.add(rattle.scale(0.004 * hold * hold));
        if (gate) {
            ProximaCosmos.opaque();
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCmeShapes.gate(b, centre, GATE_X, GATE_Y, GATE_Z, GATE_R * grown, ProximaCmePlan.gateOpen(ct), hold, t);
            set(orbit, p, HEAT, (float) heat, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(orbit, p, b);
        }

        // the clouds: before the impact as they are, after it shoved out into a wall round a clear hole (the wave is drawn below)
        boolean landed = ct > ProximaCmePlan.IMPACT;
        double w = Math.max(0.0, (ct - ProximaCmePlan.ORBIT) / 20.0 + 0.25);
        ProximaCosmos.blended();
        RenderSystem.setShaderTexture(1, ProximaCosmos.EARTH_DETAIL);
        if (landed) {
            set(space, earth, PUSHED_CLOUDS, (float) (0.03 + 0.34 * (1.0 - Math.exp(-w / 1.5))), 0.0F, 0.0F, 0.0F);
        } else {
            set(space, earth, ProximaCosmos.CLOUDS, 0.0F, 0.0F, 0.0F, 0.0F);
        }
        ProximaCosmos.draw(space, earth, ProximaCosmos.cloudMesh());
        if (landed) {
            // the second shock wave, orange-red over the clouds (the previz's colour, not LET IT PASS's cream)
            float strength = (float) (1.5 * (1.0 - ProximaCmePlan.smooth((w - 3.4) / 1.0)));
            if (strength > 0.002F) {
                ProximaCosmos.Pass shell = placed(earth, Vec3.ZERO, WAVE_SHELL);
                set(orbit, shell, WAVE, (float) (0.04 + 0.46 * w), strength, 0.0F, 0.0F);
                ProximaCosmos.draw(orbit, shell, ball());
            }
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
            double since = Math.max(0.0, (ct - ProximaCmePlan.IMPACT) / 20.0 - 2.4);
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
        light(orbit, p, ct, centre, grown, heat);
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
    private static void light(ShaderInstance orbit, ProximaCosmos.Pass p, double ct, Vec3 centre, double grown, double heat) {
        double t = ct / 20.0;
        ProximaCosmos.additive();
        // its disc of plasma once the bolt is in, dimming after the impact
        double disc = ProximaCmePlan.smooth((ct - ProximaCmePlan.CATCH) / 8.0)
            * (1.0 - 0.6 * ProximaCmePlan.smooth((ct - ProximaCmePlan.IMPACT - 20.0) / 80.0));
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
        if (ct > ProximaCmePlan.CATCH - 7 && ct < ProximaCmePlan.GATE_FIRES + 4) {
            double length = 60.0 * ProximaCmePlan.smooth((ct - (ProximaCmePlan.CATCH - 7)) / 7.0);
            double a = (1.0 - ProximaCmePlan.smooth((ct - (ProximaCmePlan.GATE_FIRES - 6)) / 10.0)) * (0.8 + 0.2 * Math.sin(t * 31.0));
            beam(orbit, p, GATE_AT, BOLT_IN, length, BOLT_CORE, a);
        }

        // the first shock wave: a shell of light swelling out from the gate
        double s = (ct - ProximaCmePlan.SHOCK) / 20.0;
        double shock = s > 0.0 ? 3.2 * Math.exp(-s / 1.6) : 0.0;
        if (shock > 0.01) {
            ProximaCosmos.Pass shell = placed(p, GATE_AT, 0.3 + s);
            set(orbit, shell, SHELL, (float) (0.55 * shock), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(orbit, shell, ball());
        }

        // the pillar: fired at Earth, standing on it until a few seconds after the impact
        double firing = ct >= ProximaCmePlan.GATE_FIRES ? 1.0 - ProximaCmePlan.smooth((ct - ProximaCmePlan.IMPACT - 8.0) / 64.0) : 0.0;
        double reach = (GATE_AT.length() - 1.0) * ProximaCmePlan.smooth((ct - ProximaCmePlan.GATE_FIRES) / 14.0);
        if (firing > 0.002 && reach > 0.001) {
            beam(orbit, p, GATE_AT, GATE_AT.scale(-1.0).normalize(), reach, PILLAR_CORE, firing * (1.25 + 0.15 * Math.sin(t * 37.0)));
        }

        // its glow, flaring at the shock wave and as it fires; and, white-hot, a wider soft one for the bloom the previz had
        double flare = 0.35 * ProximaCmePlan.pulse(ct, ProximaCmePlan.SHOCK, 6.0)
            + 0.4 * ProximaCmePlan.pulse(ct, ProximaCmePlan.GATE_FIRES, 6.0);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.glow(b, p, GATE_AT, 0.4 + 0.4 * heat + 0.9 * ProximaCmePlan.pulse(ct, ProximaCmePlan.SHOCK, 8.0), 0xFFD0C0,
            (float) (0.12 * heat + flare));
        ProximaCosmos.glow(b, p, GATE_AT, GATE_R * 4.5 * grown, 0xFFC8A0, (float) (0.18 * heat * heat));
        set(orbit, p, GLOW, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(orbit, p, b);
    }

    /**
     * A beam (makeBeam): a white core in a red sheath and a dark outer one, from {@code from} along {@code way} for {@code length},
     * {@code a} how strong; and a soft band round it for the bloom the previz had.
     */
    private static void beam(ShaderInstance orbit, ProximaCosmos.Pass p, Vec3 from, Vec3 way, double length, double core, double a) {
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
    private static void set(ShaderInstance program, ProximaCosmos.Pass p, int mode, float a, float b, float c, float d) {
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

    /** A unit sphere, built once: the wave's, the auroras' and the shock wave's shells. */
    private static VertexBuffer ball() {
        if (ball == null) {
            ball = ProximaCosmos.upload(ProximaCosmos.sphere(1.0, 64, 128, 0.0));
        }
        return ball;
    }

    private static double out3(double x) {
        double k = 1.0 - Math.min(1.0, Math.max(0.0, x));
        return 1.0 - k * k * k;
    }

    private static double lerp(double a, double b, double k) {
        return a + (b - a) * k;
    }
}
