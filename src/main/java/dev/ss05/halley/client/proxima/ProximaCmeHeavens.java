package dev.ss05.halley.client.proxima;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.ProximaCmeClock;
import dev.ss05.halley.ProximaCmePlan;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.render.FilmEye;
import dev.ss05.halley.client.render.GlowAtlas;
import dev.ss05.halley.client.render.GlowBatch;
import dev.ss05.halley.client.render.HalleyRenderTypes;
import dev.ss05.halley.client.render.ShaderPacks;
import dev.ss05.halley.client.render.Shapes;
import dev.ss05.halley.client.render.SkyPass;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME over the land, for everyone (2026-12-17, task C3): the red star, the gate with its bolt and its
 * shock wave, the pillar and the wall of fire. The previz Adam approved as shown ({@code RETURN/previz/C2b}: {@code cmeLand} in
 * story.js, "the land" in cme.js, the reel {@code cme_ground}) rebuilt in the world on the clock of its plan ({@link ProximaCmePlan#at}:
 * the 59 s film's or the extended one's, whichever the caster had), with its own shader ({@code cme_heavens}, a material per mode). What is drawn comes from {@link ProximaCmeAfter#sight}, so whoever joins after
 * the strike still sees the star.
 *
 * <p>2026-12-17 (Fable, C3, round 3; Adam: "use the same model for everything ... especially the gate", "it should come from the gate just like
 * the original but obv a bigger beam"): the gate, the beam it catches and the pillar it fires are SA-04A's, drawn with its own shader
 * ({@code proxima_space}, {@link ProximaCosmos#shader}) as its skyGate draws them: the gate in its own units, its plates, seams, ring and disc
 * ({@link ProximaCmeShapes#gateSolid}, {@link ProximaCmeShapes#gateLight}), the crimson and white bands with {@link ProximaCosmos#bolt}'s head.
 * Our own on top: the plates' heat, the ring brightening as it holds, a rattle, the heat's glow. The gate is only ever a running strike's
 * ({@link ProximaCmeAfter#gate}).
 *
 * <p>Drawn after the particles with the world's depth, in blocks round the camera. The star stands infinitely far off: it is drawn
 * just inside the far plane, in its fixed way. The gate is shrunk toward the camera when the far plane is nearer than it (the same
 * on screen); the beam, the shock wave, the pillar and the wall are pulled in vertex by vertex instead.
 *
 * <p>With a shader pack on our shader can't draw in the world pass: the star and the gate are painted onto cards at the frame's
 * start and drawn in the sky pass behind the pack's clouds (or, above the clouds, drawn before the GUI), and the beam, the shock
 * wave, the pillar and the wall are drawn from the comet's glow shapes ({@link GlowAtlas}), simpler but with the world's depth.
 */
public final class ProximaCmeHeavens {
    // the shader's materials (cme_heavens.fsh)
    private static final int GLOW = 3;
    private static final int BAND = 4;
    private static final int SPRITE = 30;
    private static final int RING = 31;
    private static final int COVER = 32;
    private static final int SHELL = 35;
    private static final int WALL = 39;
    private static final int BURN = 40;
    private static final int AIR = 41;
    private static final int SMOKE = 42;
    /** What of a sky thing is drawn: all of it, only what covers the sky (a card's cover), only its light (a card's light). */
    private static final int ALL = 0;
    private static final int COVER_ONLY = 1;
    private static final int LIGHT_ONLY = 2;
    /**
     * 2026-12-17 (Fable, C3, round 3): SA-04A's numbers for the gate and its beam (ProximaCosmos.skyGate). Its ring is {@link #RING_OF} of the
     * gate's size; the beam streaks in from {@link #STREAK} of those units off (its widths {@link #STREAK_SHEATH}, {@link #STREAK_CORE}, its head
     * {@link #STREAK_HEAD} long) over {@link #ARRIVE} ticks (its 0.55 s), cut into {@link #STREAK_POINTS} points closer together near the gate.
     */
    private static final double RING_OF = 0.34;
    private static final double STREAK = 30.0;
    // 2026-12-17 (Fable, C3, round 3, review): SA-04A's 0.12 / 0.03 / 0.35 times the space film's 1.6 (Adam: "obv a bigger beam"), so the beam
    // into the gate is the same size over the land as from orbit, also for players who never see the film.
    private static final double BIGGER = 1.6;
    private static final double STREAK_SHEATH = 0.12 * BIGGER;
    private static final double STREAK_CORE = 0.03 * BIGGER;
    private static final double STREAK_HEAD = 0.35 * BIGGER;
    private static final double ARRIVE = 11.0;
    private static final int STREAK_POINTS = 40;
    /**
     * The pillar in SA-04A's look (its refocused beam: a crimson sheath, a white-pink core 0.28 of its width, ProximaCosmos.bolt at its front), but
     * THE event: its sheath fills the gate's ring where it leaves it ({@link #PILLAR_FILLS} of its width) and widens to {@link #PILLAR_FOOT} of the
     * bowl's radius at the mark, as the pillar before it did. Cut into {@link #PILLAR_POINTS} along.
     */
    private static final double PILLAR_FILLS = 0.95;
    private static final double PILLAR_FOOT = 1.9;
    private static final double CORE_SHARE = 0.014 / 0.05;
    private static final int PILLAR_POINTS = 32;
    private static final int SHEATH_RGB = 0xB31A33;
    private static final int CORE_RGB = 0xFFE0EE;
    /** The wall of fire and the burning band at its foot: columns round it, rows up it, the band's half-width. */
    private static final int AROUND = 160;
    private static final int WALL_ROWS = 12;
    private static final double BAND_HALF = 20.0;
    /**
     * The gate's shock wave: how bright its shell is (the previz's 3.0 was graded by its bloom and tone curve: half of it here), how
     * thick its ring on the clouds is (the previz's torus: 3.5 % of its radius each way, 3 blocks up and down), and over how many blocks
     * round the eye its light is held back as it passes.
     */
    private static final double SHELL_LIGHT = 1.5;
    private static final double CLOUD_RING = 0.035;
    private static final double CLOUD_RING_HIGH = 3.0;
    private static final double PASSING = 110.0;
    /** The ring's colour on the clouds (the previz's 1.9, 1.5, 1.5, its gain apart). */
    private static final int RING_PINK = 0xFFC9C9;
    /** A card's sky things are painted this far from its camera (the star's card), and the cards' sides fade over their outer 30 %. */
    private static final double PAINT_DISTANCE = 100.0;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final Matrix4f IDENTITY = new Matrix4f();
    private static final float[] TRIANGLE_AT = {-1.0F, 0.0F, 1.0F};
    private static final float[] TRIANGLE = {0.0F, 1.0F, 0.0F};
    /** Brighter at the edges, as the previz's sheath is (its rim). */
    private static final float[] RIM_AT = {-1.0F, -0.8F, 0.0F, 0.8F, 1.0F};
    private static final float[] RIM = {0.0F, 1.0F, 0.35F, 1.0F, 0.0F};
    private static final double[] COS = new double[AROUND + 1];
    private static final double[] SIN = new double[AROUND + 1];
    private static final double[] RAW = new double[AROUND];
    private static final double[] FOOT = new double[AROUND];
    private static final double[] FOOT_IN = new double[AROUND];
    private static final double[] FOOT_OUT = new double[AROUND];
    private static final double[] AIR_FOOT = new double[AROUND];
    private static final ByteBufferBuilder GLOW_BYTES = new ByteBufferBuilder(1 << 16);
    private static final ByteBufferBuilder CARD_BYTES = new ByteBufferBuilder(1 << 14);
    /** Where SA-04A's plates are worked out for the glow shapes of a shader pack, and thrown away. */
    private static final ByteBufferBuilder SCRATCH_BYTES = new ByteBufferBuilder(1 << 12);
    private static final CardTarget STAR_LIGHT = new CardTarget(1024, false);
    private static final CardTarget STAR_COVER = new CardTarget(512, false);
    private static final CardTarget GATE_LIGHT = new CardTarget(1024, true);
    private static final CardTarget GATE_COVER = new CardTarget(1024, true);

    static {
        for (int i = 0; i <= AROUND; i++) {
            double a = Math.PI * 2.0 * i / AROUND;
            COS[i] = Math.cos(a);
            SIN[i] = Math.sin(a);
        }
    }

    @Nullable
    private static ShaderInstance shader;
    /** Set when drawing threw: logged once, and nothing is drawn again (a broken scene must not take the game down with it). */
    private static boolean broken;
    @Nullable
    private static VertexBuffer shellMesh;
    /** The shader's clock (the plan's seconds), the last fog's end (for the frame start), and whether solids are drawn black. */
    private static float seconds;
    private static float fogEnd = 192.0F;
    private static boolean painting;
    private static boolean blackSolids;
    /** The cards painted at this frame's start (null: none). */
    @Nullable
    private static Card starCard;
    @Nullable
    private static Card gateCard;

    private ProximaCmeHeavens() {
    }

    public static void setShader(@Nullable ShaderInstance loaded) {
        shader = loaded;
    }

    /** A camera for one draw: its turn and lens, where it stands, its screen's right and up, and how far off things may be put. */
    private record View(Matrix4f view, Matrix4f proj, Vec3 eye, Vec3 right, Vec3 up, double far) {
    }

    /**
     * What may be seen from here: the star (an overworld sky, not under water, not blind), the gate and its light (not blind, not
     * in lava), how much fog and rain dim the star, how bright the day is (the dark disc under the star), and the flashes' share.
     */
    private record Look(boolean sky, boolean open, float fade, float day, float flash) {
    }

    /** A painted card: where it hangs (null: infinitely far, the star), its facing and sides, its half-size, its two textures. */
    private record Card(@Nullable Vec3 at, Vec3 forward, Vec3 right, Vec3 up, double half, CardTarget light, CardTarget cover) {
    }

    // ---- The world pass. ---------------------------------------------------------------------------------------------------

    /** The world pass. */
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || broken) {
            return;
        }
        ShaderInstance program = shader;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (program == null || level == null) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        List<ProximaCmeAfter.Sight> sights = ProximaCmeAfter.sights(partial);
        for (ProximaCmeAfter.Sight sight : sights) {
            if (filmInSpace(sight, partial)) {
                return;
            }
        }
        if (sights.isEmpty()) {
            return;
        }
        fogEnd = RenderSystem.getShaderFogEnd();
        Camera camera = event.getCamera();
        Look look = look(level, camera, partial);
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        View view = new View(new Matrix4f(event.getModelViewMatrix()), new Matrix4f(event.getProjectionMatrix()), camera.getPosition(),
            new Vec3(-left.x, -left.y, -left.z), new Vec3(up.x, up.y, up.z), minecraft.gameRenderer.getDepthFar() * 0.9);
        try {
            if (ShaderPacks.active()) {
                for (int i = 0; i < sights.size() && GlowAtlas.ready(); i++) {
                    packed(sights.get(i), starOf(sights, i), i == 0, ProximaCmeAfter.gate(sights, i), look, view, camera, level);
                }
                return;
            }
            RenderSystem.disableCull();
            try {
                for (int i = 0; i < sights.size(); i++) {
                    ProximaCmeAfter.Sight sight = sights.get(i);
                    seconds = (float) (sight.t() / 20.0);
                    ProximaCmeAfter.Sight star = starOf(sights, i);
                    if (look.sky() && star != null) {
                        star(program, view, star, look, view.far() * 0.85, ALL);
                    }
                    if (look.open()) {
                        if (ProximaCmeAfter.gate(sights, i)) {
                            gate(program, view, sight, look, ALL);
                            gateLights(program, view, sight, look);
                        }
                        shockWave(program, view, sight, look, level);
                    }
                    smoke(program, view, sight, level);
                    pillar(view, sight);
                    wave(program, view, sight, level);
                }
            } finally {
                restore();
            }
        } catch (RuntimeException | LinkageError failed) {
            fail(failed);
        }
    }

    /**
     * Whose star is drawn with the {@code i}th sight: there is one Proxima, so only the first's, and while that one has not kindled yet the
     * one an older CME left, fading out as it does; null: none.
     */
    @Nullable
    private static ProximaCmeAfter.Sight starOf(List<ProximaCmeAfter.Sight> sights, int i) {
        ProximaCmeAfter.Sight sight = sights.get(i);
        if (i == 0) {
            return sight;
        }
        float left = 1.0F - (float) ProximaCmePlan.smooth(sights.getFirst().t() / 140.0);
        return left <= 0.0F || i > 1 ? null : new ProximaCmeAfter.Sight(sight.plan(), sight.t(), sight.left() * left, sight.live());
    }

    /** Whether a film of this very CME holds the screen in space now (then nothing of the land is seen). */
    private static boolean filmInSpace(ProximaCmeAfter.Sight sight, float partial) {
        ProximaCmeFx live = sight.live();
        return live != null && live.inSpace(partial);
    }

    private static Look look(ClientLevel level, Camera camera, float partial) {
        boolean blind = camera.getEntity() instanceof LivingEntity living
            && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS));
        FogType fluid = camera.getFluidInCamera();
        boolean sky = !blind && fluid == FogType.NONE && level.effects().skyType() == DimensionSpecialEffects.SkyType.NORMAL;
        boolean open = !blind && (fluid == FogType.NONE || fluid == FogType.WATER);
        // fog and rain dim it only a little: it is the brightest thing in the sky
        float fade = (1.0F - 0.35F * level.getRainLevel(partial)) * (0.7F + 0.3F * (float) ProximaCmePlan.smooth(fogEnd / 96.0));
        float day = (float) ProximaCmePlan.smooth((level.getSkyDarken(partial) - 0.3) / 0.55);
        return new Look(sky, open, fade, day, HalleyClientConfig.worldFlashes() ? 1.0F : 1.0F / 3.0F);
    }

    // ---- Proxima in the sky. -------------------------------------------------------------------------------------------------

    private static boolean starShown(ProximaCmeAfter.Sight sight, Look look) {
        ProximaCmeClock at = sight.plan().at;
        double rq = ProximaCmePlan.ramp(sight.t(), at.BOUNCE, at.BOUNCE + 32);
        return at.starBright(sight.t()) * sight.left() * look.fade() >= 0.002 || rq > 0.0 && rq < 1.0;
    }

    /**
     * Proxima Centauri, {@code distance} blocks off along its way (it is infinitely far: only the angles count). The previz's
     * sprites stood 200,000 blocks off with a size of 200,000 times a number, so each is that number times the distance across:
     * the halo, the white core, two crossed rays, the ring that opens round it at the bounce; under them a soft dark red disc, so
     * that the added light reads against a blue sky.
     */
    private static void star(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, Look look, double distance, int part) {
        double t = sight.t();
        ProximaCmeClock at = sight.plan().at;
        double pb = at.starBright(t) * sight.left() * look.fade();
        double rq = ProximaCmePlan.ramp(t, at.BOUNCE, at.BOUNCE + 32);
        boolean ring = rq > 0.0 && rq < 1.0;
        boolean lit = pb >= 0.002;
        if (!lit && !ring) {
            return;
        }
        Vec3 way = sight.plan().starDirection().scale(distance);
        ProximaCosmos.Pass pass = pass(v, Vec3.ZERO);
        if (part != LIGHT_ONLY && lit) {
            float cover = (float) (0.55 * Math.min(1.0, pb * 1.6) * look.day());
            if (cover > 0.004F) {
                BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
                double r = distance * (0.015 + 0.15 * pb);
                sprite(b, way, v.right(), v.up(), r, r, 0x7A1014, cover);
                // and in its middle the red of the star itself: light added to a blue day sky only ever makes it whiter (the first test run)
                double red = distance * (0.016 + 0.055 * Math.min(1.0, pb));
                sprite(b, way, v.right(), v.up(), red, red, 0xFF2E16, (float) (Math.min(1.0, pb * 5.0) * look.day()));
                blended();
                set(program, COVER, IDENTITY, 0.0, 1.0F, 0.0F, 0.0F, 0.0F);
                ProximaCosmos.draw(program, pass, b);
            }
        }
        if (part == COVER_ONLY) {
            return;
        }
        additive();
        if (lit) {
            double flicker = 0.9 + 0.1 * Math.sin(t / 20.0 * 23.0);
            double halo = distance * (0.04 + 0.52 * pb) * 0.5;
            double core = distance * (0.02 + 0.19 * pb) * 0.5;
            double thin = distance * 0.034 * 0.5;
            float ray = (float) Math.min(1.0, 0.9 * pb);
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            boolean day = look.day() > 0.5;
            sprite(b, way, v.right(), v.up(), halo, halo, day ? 0xFF7A50 : 0xFFB9A0, (float) (Math.min(1.0, pb * (day ? 0.8 : 1.6)) * flicker));
            // by day it is a red star until it blazes, then white-hot in its middle
            double white = day ? ProximaCmePlan.smooth((pb - 0.45) / 0.5) : 1.0;
            sprite(b, way, v.right(), v.up(), core, core, 0xFFFFFF, (float) (Math.min(1.0, pb * 2.5) * white));
            sprite(b, way, v.right(), v.up(), distance * 1.7 * pb * 0.5, thin, 0xFF8A70, ray);
            sprite(b, way, v.right(), v.up(), thin, distance * 1.2 * pb * 0.5, 0xFF8A70, ray);
            set(program, SPRITE, IDENTITY, 0.0, 1.0F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, pass, b);
        }
        if (ring) {
            double half = distance * (0.02 + 1.5 * out3(rq)) * 0.5;
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            sprite(b, way, v.right(), v.up(), half, half, 0xFFB0A0, (float) (0.9 * (1.0 - rq) * sight.left() * look.fade() * look.flash()));
            set(program, RING, IDENTITY, 0.0, 1.0F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, pass, b);
        }
    }

    // ---- The gate. -------------------------------------------------------------------------------------------------------------

    /**
     * 2026-12-17 (Fable, C3, round 3): where this frame's gate is drawn. SA-04A's gate is drawn in its own units (ProximaCosmos.skyGate: its ring
     * {@link #RING_OF} of them), so {@code size} is the ring's radius in blocks / 0.34. {@code pass}: proxima_space's camera in those units,
     * the gate's middle at their origin; {@code model}: cme_heavens' place for what is drawn round it in blocks; {@code centre}: its middle in
     * blocks from the camera (rattled); {@code k}: how far it is shrunk toward the camera, if the far plane is nearer (the same on screen).
     */
    private record GateFrame(ProximaCosmos.Gate gate, ProximaCosmos.Pass pass, Matrix4f model, Vec3 centre, double size, double k) {
        /** How much a point {@code at} (in the gate's units) has to be pulled in toward the camera to lie within {@code far} blocks: 1 if not at all. */
        double shrink(Vec3 at, double far) {
            double d = this.centre.add(at.scale(this.size)).length() * this.k;
            return d <= far ? 1.0 : far / d;
        }

        /** The point {@code at} pulled in so (the same on screen). */
        Vec3 within(Vec3 at, double far) {
            double s = this.shrink(at, far);
            return s >= 1.0 ? at : this.centre.add(at.scale(this.size)).scale(s).subtract(this.centre).scale(1.0 / this.size);
        }
    }

    private static GateFrame gateFrame(View v, ProximaCmeAfter.Sight sight) {
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        ProximaCmeClock at = plan.at;
        double size = plan.gateRadius() / RING_OF;
        // facing the mark, as SA-04A's faces its ground; its plates go with the strike's fade (left)
        ProximaCosmos.Gate g = ProximaCmeShapes.gateAt(at, t, Vec3.ZERO, plan.pillarDirection(), 1.0);
        g = new ProximaCosmos.Gate(g.centre(), g.x(), g.y(), g.z(), g.size(), g.spin(), g.since(), g.open(), g.keep() * sight.left());
        // ours: it rattles while it holds the bolt, its middle shaken a little (1 % of its size)
        double s = t / 20.0;
        double shake = at.gateShake(t) * size * 0.01;
        Vec3 rattle = g.x().scale(Math.sin(s * 37.0)).add(g.y().scale(Math.sin(s * 41.0 + 1.3))).add(g.z().scale(0.5 * Math.sin(s * 29.0 + 2.1)))
            .scale(shake);
        Vec3 centre = plan.gatePosition().add(rattle).subtract(v.eye());
        // (its folded plates reach out to half its size, the heat's glow to three quarters)
        double k = Math.min(1.0, v.far() * 0.9 / Math.max(1.0, centre.length() + size * 0.8));
        Vec3 c = centre.scale(k);
        Matrix4f view = new Matrix4f(v.view()).translate((float) c.x, (float) c.y, (float) c.z).scale((float) (size * k));
        ProximaCosmos.Pass pass = new ProximaCosmos.Pass(view, v.proj(), centre.scale(-1.0 / size), v.right(), v.up(), (float) s);
        Matrix4f model = new Matrix4f().translate((float) c.x, (float) c.y, (float) c.z).scale((float) k);
        return new GateFrame(g, pass, model, centre, size, k);
    }

    /**
     * 2026-12-17 (Fable, C3, round 3): the gate over the land, SA-04A's (ProximaCosmos.skyGate): its 16 plates unfolding and turning slowly, going from
     * their dark metal to white-hot with its heat (ours), their seams, its ring glowing brighter as it holds the bolt (SA-04A's own formula, by
     * {@link ProximaCmeClock#gateHold}), its disc of plasma once the bolt is in, the flash it appears in; then ours: a soft glow of its heat round
     * it. The caller has made sure it is a running strike's ({@link ProximaCmeAfter#gate}). For a shader pack's card: the cover gets only its
     * plates (as SA-04A's coverOnly), the light all of it with the plates black (they only hide what is behind them there).
     */
    private static void gate(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, Look look, int part) {
        ShaderInstance space = ProximaCosmos.shader();
        if (space == null) {
            return;
        }
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        ProximaCmeClock at = plan.at;
        GateFrame f = gateFrame(v, sight);
        ProximaCosmos.Gate g = f.gate();
        double heat = at.gateHeat(t);
        opaque();
        Vec3[][] seams;
        if (blackSolids) {
            ProximaCosmos.set(space, f.pass(), ProximaCosmos.SOLID, 0.0F, 0.0F, 0.0F, 0.0F);
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            seams = ProximaCosmos.gatePlates(b, g, 0x000000);
            ProximaCosmos.draw(space, f.pass(), b);
        } else {
            seams = ProximaCmeShapes.gateSolid(space, f.pass(), g, heat);
        }
        if (part == COVER_ONLY) {
            return;
        }
        spaceAdditive();
        // the disc as SA-04A's (in over its 0.25 s once the bolt is caught), going as the gate folds up
        double disc = ProximaCmePlan.smooth((t - at.CATCH) / 5.0) * g.open() * g.keep();
        ProximaCmeShapes.gateLight(space, f.pass(), g, seams, heat, at.gateHold(t), disc);
        // appearing in a flash, as SA-04A's (1.2 of its units across, 0xFFE6EE), as its plates come
        double flash = ProximaCmePlan.smooth((t - at.GATE) / 6.0) * (1.0 - ProximaCmePlan.smooth((t - at.GATE - 6.0) / 12.0)) * sight.left();
        if (flash > 0.002) {
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            ProximaCosmos.glow(b, f.pass(), Vec3.ZERO, 1.2, 0xFFE6EE, (float) (flash * look.flash()));
            ProximaCosmos.set(space, f.pass(), ProximaCosmos.GLOW, 1.6F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(space, f.pass(), b);
        }
        // ours: a soft glow round it as it heats (the previz's bloom), 2.2 of its ring's radius
        additive();
        float glow = (float) ((0.5 * heat + 0.25 * disc) * g.open() * g.keep());
        int colour = heatRgb(heat);
        if (glow > 0.004F && colour != 0) {
            double r = plan.gateRadius() * 2.2;
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            sprite(b, Vec3.ZERO, v.right(), v.up(), r, r, colour, glow);
            set(program, GLOW, f.model(), 0.0, 1.0F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, pass(v, Vec3.ZERO), b);
        }
    }

    /**
     * 2026-12-17 (Fable, C3, round 3): the gate's light: the beam from the star as SA-04A's (its streak into the gate, crimson and white bands with
     * {@link ProximaCosmos#bolt}'s head riding its front as it arrives, ending as the gate catches it), then held, feeding the gate, until it fires
     * (ours); and the ring of light off the gate as it vents (its shock wave is {@link #shockWave}'s). It comes from the star, which hangs where
     * {@link ProximaCmePlan#starDirection} says, high and behind the caster (SA-04A, which has no star in its sky, streaks it in from above and
     * behind its gate); 30 of the gate's units long, so out past the far plane, where it is pulled in, as it runs on to the star on screen.
     */
    private static void gateLights(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, Look look) {
        ShaderInstance space = ProximaCosmos.shader();
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        ProximaCmeClock at = plan.at;
        double fade = streak(at, t) * sight.left();
        if (space != null && fade > 0.002) {
            GateFrame f = gateFrame(v, sight);
            double far = v.far() * 0.95;
            Vec3 way = plan.starDirection();
            Vec3 from = way.scale(STREAK);
            Vec3 head = from.scale(1.0 - arrive(at, t));
            // 2026-12-17 (Fable, C3, round 3, review): drawn in blocks round the camera as the pillar is, each band's corner pulled in on its
            // own (taper), so the beam narrows with distance on screen as far as the star, and its flow runs over the true distances. Pulling
            // in only the points and keeping the widths made everything past the far plane one thick bar that stopped short of the star.
            Vec3[] line = streakPoints(f, from, head);
            double[] sheath = new double[line.length];
            double[] core = new double[line.length];
            java.util.Arrays.fill(sheath, STREAK_SHEATH * f.size());
            java.util.Arrays.fill(core, STREAK_CORE * f.size());
            ProximaCosmos.Pass p = pass(v, Vec3.ZERO);
            spaceAdditive();
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            taper(b, p, line, sheath, SHEATH_RGB, (float) fade, 1.0 / f.size(), far);
            taper(b, p, line, core, 0xFFD5E6, (float) fade, 1.0 / f.size(), far);
            ProximaCosmos.set(space, p, ProximaCosmos.BAND, 1.5F, 3.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(space, p, b);
            // its head, until a tick after the gate catches it (SA-04A: 0.05 s)
            if (t < at.CATCH + 1.0) {
                ProximaCosmos.bolt(space, f.pass(), f.within(head, far), way.scale(-1.0), STREAK_HEAD * f.shrink(head, far), t / 20.0);
            }
        }
        Vec3 rel = plan.gatePosition().subtract(v.eye());
        double gq = ProximaCmePlan.ramp(t, at.SHOCK, at.SHOCK + 30);
        if (gq > 0.0 && gq < 1.0) {
            double half = ventRing(plan, gq);
            double k = Math.min(1.0, v.far() * 0.9 / Math.max(1.0, rel.length() + half));
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            additive();
            sprite(b, rel.scale(k), v.right(), v.up(), half * k, half * k, 0xFFD0C8, (float) (0.55 * (1.0 - gq * gq) * look.flash() * sight.left()));
            set(program, RING, IDENTITY, 0.0, 1.0F, 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, pass(v, Vec3.ZERO), b);
        }
    }

    /**
     * The beam's points from {@code from} to its {@code head} (given in the gate's units), ever closer together toward the head, returned in
     * blocks from the camera and not pulled in ({@link #taper} pulls each corner in).
     */
    private static Vec3[] streakPoints(GateFrame f, Vec3 from, Vec3 head) {
        Vec3[] line = new Vec3[STREAK_POINTS];
        double total = Math.pow(1.2, STREAK_POINTS - 1) - 1.0;
        for (int i = 0; i < STREAK_POINTS; i++) {
            double q = (Math.pow(1.2, STREAK_POINTS - 1 - i) - 1.0) / total;
            line[i] = f.centre().add(head.add(from.subtract(head).scale(q)).scale(f.size()));
        }
        return line;
    }

    /** How far the beam has come from the star, 0 to 1: over SA-04A's 0.55 s, ending as the gate catches it. */
    private static double arrive(ProximaCmeClock at, double t) {
        return ProximaCmePlan.smooth((t - at.CATCH + ARRIVE) / ARRIVE);
    }

    /**
     * How strongly the beam shows: from its arrival until the gate fires over the land (then gone within half a second).
     * 2026-12-17 (Fable, C3, round 3, review): over the land the gate fires at PILLAR, not at GATE_FIRES (the space shot's moment): faded by
     * GATE_FIRES it left the gate idle through the whole flash shot, nothing going in, nothing coming out.
     */
    private static double streak(ProximaCmeClock at, double t) {
        return t > at.CATCH - ARRIVE - 1.0 ? 1.0 - ProximaCmePlan.smooth((t - at.PILLAR + 2.0) / 10.0) : 0.0;
    }

    /**
     * The half-size of the ring of light off the gate as it vents, {@code gq} 0 to 1 of the way: from 2.1 to 29 of the gate's ring radii across
     * (the first build's 200 to 2,800 blocks round its gate of 96).
     */
    private static double ventRing(ProximaCmePlan plan, double gq) {
        return plan.gateRadius() * (200.0 + 2600.0 * out3(gq)) / 96.0 * 0.5;
    }

    // ---- The gate's shock wave, for everyone. -------------------------------------------------------------------------------------

    /**
     * 2026-12-17 (Fable, C3): THE GATE'S SHOCK WAVE, seen by everyone without a film (Adam: "add a shockwave visible from 3rd person no
     * cutscene when the relay processes all the energy"; the previz's cmeLand, shockG, shockCloud and shockLand). The first build's swelled
     * 130 blocks a tick and nobody saw it; now a shell of light swells out from the gate at {@link ProximaCmePlan#SHOCK_SPEED}, a ring of
     * light runs out over the cloud layer where it goes through it (the clouds stay where they are: "the shockwave from the gate thing
     * shouldnt move the clouds ... then the big beam will actually move the clouds"), and where it comes down onto the land a low wall of
     * white air runs out over it. As it passes the eye its light is held back, so that the picture never goes white. Looks only.
     */
    private static void shockWave(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, Look look, ClientLevel level) {
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        double shown = plan.shockShown(t) * sight.left();
        if (shown < 0.004) {
            return;
        }
        // 2026-12-17 (Fable, C3 review): its whites a third as strong with reduced flashes, as the gate's own flash and the shell before it
        double dim = look.flash();
        Vec3 gate = plan.gatePosition();
        Vec3 rel = gate.subtract(v.eye());
        double radius = plan.shockRadius(t);
        double close = passing(radius, rel.length());
        double far = v.far() * 0.95;
        ProximaCosmos.Pass pass = pass(v, Vec3.ZERO);
        additive();
        Matrix4f model = new Matrix4f().translate((float) rel.x, (float) rel.y, (float) rel.z).scale((float) radius);
        set(program, SHELL, model, far, (float) (SHELL_LIGHT * shown * (1.0 - 0.9 * close) * dim), 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, pass, shellMesh());
        double clouds = level.effects().getCloudHeight();
        double rc = Double.isNaN(clouds) ? 0.0 : plan.shockRing(t, clouds);
        float ring = (float) Math.min(1.0, 1.6 * shown);
        if (rc > 1.0 && ring > 0.004F) {
            double y = clouds + 3.0 - v.eye().y;
            double inner = rc * (1.0 - CLOUD_RING);
            double outer = rc * (1.0 + CLOUD_RING);
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            for (int i = 0; i < AROUND; i++) {
                // flat over the clouds, and a ribbon standing round it so that it still shows edge on, toward the horizon
                put(b, rel.x + COS[i] * inner, y, rel.z + SIN[i] * inner, 0.0F, 0.0F, RING_PINK);
                put(b, rel.x + COS[i + 1] * inner, y, rel.z + SIN[i + 1] * inner, 0.0F, 0.0F, RING_PINK);
                put(b, rel.x + COS[i + 1] * outer, y, rel.z + SIN[i + 1] * outer, 1.0F, 0.0F, RING_PINK);
                put(b, rel.x + COS[i] * outer, y, rel.z + SIN[i] * outer, 1.0F, 0.0F, RING_PINK);
                put(b, rel.x + COS[i] * rc, y - CLOUD_RING_HIGH, rel.z + SIN[i] * rc, 0.0F, 0.0F, RING_PINK);
                put(b, rel.x + COS[i + 1] * rc, y - CLOUD_RING_HIGH, rel.z + SIN[i + 1] * rc, 0.0F, 0.0F, RING_PINK);
                put(b, rel.x + COS[i + 1] * rc, y + CLOUD_RING_HIGH, rel.z + SIN[i + 1] * rc, 1.0F, 0.0F, RING_PINK);
                put(b, rel.x + COS[i] * rc, y + CLOUD_RING_HIGH, rel.z + SIN[i] * rc, 1.0F, 0.0F, RING_PINK);
            }
            set(program, BAND, IDENTITY, far, 1.9F * ring * (float) ((1.0 - 0.6 * close) * dim), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, pass, b);
        }
        double air = airShown(plan, t, sight.left()) * (1.0 - 0.5 * close) * dim;
        double rg = plan.shockRing(t, plan.target.y);
        if (rg <= 1.0 || air < 0.004) {
            return;
        }
        double high = airHeight(plan, t);
        sample(level, gate.x, gate.z, rg, plan.target.y, AIR_FOOT);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        double ey = v.eye().y;
        // blended, so drawn from the far side round to the near one, as the wall of fire
        int far0 = Mth.positiveModulo((int) Math.floor((Math.atan2(rel.z, rel.x) / (Math.PI * 2.0)) * AROUND), AROUND);
        for (int n = 0; n < AROUND; n++) {
            int step = (n + 1) / 2;
            int i = Math.floorMod(n % 2 == 0 ? far0 + step : far0 - step, AROUND);
            int j = (i + 1) % AROUND;
            float u0 = (float) i / AROUND;
            float u1 = (i + 1.0F) / AROUND;
            double top = rg * 1.02;
            put(b, rel.x + COS[i] * rg, AIR_FOOT[i] - 14.0 - ey, rel.z + SIN[i] * rg, u0, 0.0F);
            put(b, rel.x + COS[i + 1] * rg, AIR_FOOT[j] - 14.0 - ey, rel.z + SIN[i + 1] * rg, u1, 0.0F);
            put(b, rel.x + COS[i + 1] * top, AIR_FOOT[j] - 14.0 + high - ey, rel.z + SIN[i + 1] * top, u1, 1.0F);
            put(b, rel.x + COS[i] * top, AIR_FOOT[i] - 14.0 + high - ey, rel.z + SIN[i] * top, u0, 1.0F);
        }
        blended();
        set(program, AIR, IDENTITY, far, (float) air, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, pass, b);
    }

    /** How much of the shock wave's light is held back {@code radius} blocks out from the gate with the eye {@code away} from it: 1 right at the eye. */
    private static double passing(double radius, double away) {
        double k = (radius - away) / PASSING;
        return Math.exp(-k * k);
    }

    /** The wall of white air on the land: the previz's 0.85, gone between 1.6 and 3.2 s after the gate vents. */
    private static double airShown(ProximaCmePlan plan, double t, float left) {
        double since = t - plan.at.SHOCK;
        return since <= 0.0 ? 0.0 : 0.85 * (1.0 - ProximaCmePlan.smooth((since - 32.0) / 32.0)) * left;
    }

    /** How high the wall of air stands (from 14 blocks under the land): 56 as it lands, settling to 26. */
    private static double airHeight(ProximaCmePlan plan, double t) {
        return 26.0 + 30.0 * Math.exp(-Math.max(0.0, t - plan.at.SHOCK - 18.0) / 20.0);
    }

    // ---- The pillar. -----------------------------------------------------------------------------------------------------------

    /** A unit vector square to {@code way}. */
    private static Vec3 across(Vec3 way) {
        return way.cross(Math.abs(way.y) < 0.9 ? UP : new Vec3(1.0, 0.0, 0.0)).normalize();
    }

    /**
     * 2026-12-17 (Fable, C3, round 3): the pillar from the gate onto the mark, filling down from its clock's {@code PILLAR} to the impact
     * ({@link ProximaCmePlan#pillarFill}), in SA-04A's look (its beam refocused onto the land, ProximaCosmos.earth: a flowing crimson sheath, a
     * white-pink core, {@link ProximaCosmos#bolt}'s head at its front) but THE event, far bigger than that: its sheath fills the gate's ring where
     * it leaves it and widens to the bowl's width at the mark ({@link #sheathWidth}); its core swells for a moment at the impact. Both fade as the
     * camera comes inside them (a band turned to face the camera would fill the view there). Drawn with proxima_space, in blocks round the camera.
     */
    private static void pillar(View v, ProximaCmeAfter.Sight sight) {
        ShaderInstance space = ProximaCosmos.shader();
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        double alive = plan.pillarShown(t) * sight.left();
        double fill = plan.pillarFill(t);
        if (space == null || alive <= 0.004 || fill <= 1.0E-4) {
            return;
        }
        Vec3 top = plan.gatePosition().subtract(v.eye());
        Vec3 down = plan.pillarDirection();
        double length = plan.pillarLength();
        double far = v.far() * 0.95;
        double hit = coreSwell(plan.at, t);
        Vec3[] line = new Vec3[PILLAR_POINTS + 1];
        double[] sheath = new double[PILLAR_POINTS + 1];
        double[] core = new double[PILLAR_POINTS + 1];
        for (int i = 0; i <= PILLAR_POINTS; i++) {
            double q = fill * i / PILLAR_POINTS;
            // (a quarter of its width on past both ends, where it fades out: {@link #taper}; on the land its end is under the ground)
            double past = i == 0 ? -0.25 * sheathWidth(plan, 0.0) : i == PILLAR_POINTS ? 0.25 * sheathWidth(plan, fill) : 0.0;
            line[i] = top.add(down.scale(q * length + past));
            sheath[i] = sheathWidth(plan, q);
            core[i] = sheath[i] * CORE_SHARE * hit;
        }
        // the camera inside it: the nearest point of its axis and how wide it is there
        double along = Mth.clamp(-top.dot(down), 0.0, length * fill);
        double axis = top.add(down.scale(along)).length();
        double wide = sheathWidth(plan, along / length) * 0.5;
        float outer = (float) (alive * ProximaCmePlan.smooth((axis - wide * 0.9) / (wide * 0.3)));
        float inner = (float) (alive * ProximaCmePlan.smooth((axis - wide * CORE_SHARE * hit) / 12.0));
        ProximaCosmos.Pass p = pass(v, Vec3.ZERO);
        // its flow as long as SA-04A's on its beam: by the gate's units
        double perUnit = RING_OF / plan.gateRadius();
        spaceAdditive();
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        taper(b, p, line, sheath, SHEATH_RGB, outer, perUnit, far);
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, 1.6F, 3.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        taper(b, p, line, core, CORE_RGB, inner, perUnit, far);
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, 2.4F, 3.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        if (fill < 0.999 && outer > 0.01F) {
            // (pulled in with its size, as the bands: the same on screen)
            Vec3 head = top.add(down.scale(fill * length));
            double s = pull(head, far).length() / Math.max(1.0E-6, head.length());
            ProximaCosmos.bolt(space, p, head.scale(s), down, headSize(plan, fill) * s, seconds);
        }
    }

    /** The sheath's width {@code q} of the way down (0 the gate, 1 the mark): the gate's ring filled, out to the bowl's width. */
    private static double sheathWidth(ProximaCmePlan plan, double q) {
        return Mth.lerp(q, 2.0 * plan.gateRadius() * PILLAR_FILLS, PILLAR_FOOT * plan.params.bowlRadius());
    }

    /** The core's swell at the impact: 2.4 times as wide as it lands, back within a third of a second. */
    private static double coreSwell(ProximaCmeClock at, double t) {
        return t >= at.IMPACT ? 1.0 + 1.4 * ProximaCmePlan.pulse(t, at.IMPACT, 6.0) : 1.0;
    }

    /**
     * The head's size at its front: 1.4 times the sheath's width there, as SA-04A's refocused beam (head 0.07 on a 0.05 sheath) and the space
     * film's pillar have it, but no longer than its trail fits into what has come down (it trails 3.2 of its size behind it).
     * 2026-12-17 (Fable, C3, round 3, review): was 1.0 times the sheath, so the head was smaller beside its beam than from orbit.
     */
    private static double headSize(ProximaCmePlan plan, double fill) {
        return Math.min(HEAD_OF_SHEATH * sheathWidth(plan, fill), Math.max(plan.gateRadius() * 0.4, fill * plan.pillarLength() / 3.2));
    }

    /** SA-04A's head against its sheath: 0.07 / 0.05. */
    private static final double HEAD_OF_SHEATH = 0.07 / 0.05;

    /**
     * SA-04A's band ({@link ProximaCosmos#band}) with a width of its own at each point, each corner pulled in toward the camera to within
     * {@code far} (the same on screen): {@code p}'s eye is the camera, at the origin.
     */
    private static void taper(BufferBuilder b, ProximaCosmos.Pass p, Vec3[] points, double[] widths, int rgb, float alpha, double perUnit, double far) {
        if (alpha <= 0.002F || points.length < 2) {
            return;
        }
        Vec3 lastA = null;
        Vec3 lastB = null;
        double along = 0.0;
        double lastAlong = 0.0;
        float lastLit = 0.0F;
        for (int i = 0; i < points.length; i++) {
            Vec3 tangent = points[Math.min(i + 1, points.length - 1)].subtract(points[Math.max(i - 1, 0)]);
            Vec3 side = tangent.cross(p.eye().subtract(points[i]));
            if (side.lengthSqr() < 1.0E-18) {
                side = p.right();
            }
            side = side.normalize().scale(widths[i] * 0.5);
            // 2026-12-18 (Fable, C3, round 3, first run): it fades out at both ends over half its width; cut off square, a beam this wide
            // drew a straight edge across the sky at its head and across the gate's disc
            double end = Math.min(points[i].distanceTo(points[0]) / (widths[0] * 0.5),
                points[i].distanceTo(points[points.length - 1]) / (widths[points.length - 1] * 0.5));
            float lit = alpha * (float) ProximaCmePlan.smooth(end);
            if (i > 0) {
                along += points[i].distanceTo(points[i - 1]) * perUnit;
            }
            Vec3 a = pull(points[i].subtract(side), far);
            Vec3 c = pull(points[i].add(side), far);
            if (lastA != null) {
                ProximaCosmos.vertex(b, lastA, 0.0F, (float) lastAlong, rgb, lastLit, UP);
                ProximaCosmos.vertex(b, lastB, 1.0F, (float) lastAlong, rgb, lastLit, UP);
                ProximaCosmos.vertex(b, c, 1.0F, (float) along, rgb, lit, UP);
                ProximaCosmos.vertex(b, a, 0.0F, (float) along, rgb, lit, UP);
            }
            lastLit = lit;
            lastA = a;
            lastB = c;
            lastAlong = along;
        }
    }

    /** A point round the camera pulled in along the line of sight to within {@code far} blocks. */
    private static Vec3 pull(Vec3 at, double far) {
        double d = at.length();
        return d > far ? at.scale(far / d) : at;
    }

    // ---- The wall of fire. -----------------------------------------------------------------------------------------------------

    /** How strong the wall is at radius {@code wr}: gone by the scorch's edge. */
    private static double waveShown(ProximaCmeAfter.Sight sight, double wr) {
        double scorch = sight.plan().params.scorchRadius();
        return wr <= 0.0 ? 0.0 : (1.0 - ProximaCmePlan.smooth((wr - scorch + 30.0) / 30.0)) * sight.left();
    }

    /**
     * The wall of fire leaving the bowl's rim, leaning outward (its top 1.18 times as far out), dark smoke under a bright ragged
     * crown and a hot foot, blended so that it hides what stands behind it; its foot 8 blocks under the land all round. Behind it,
     * a band of fire on the ground 40 blocks wide, added.
     */
    private static void wave(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, ClientLevel level) {
        ProximaCmePlan plan = sight.plan();
        double t = sight.t();
        double wr = plan.waveRadius(t);
        double shown = waveShown(sight, wr);
        if (shown < 0.004) {
            return;
        }
        double wh = plan.waveHeight(wr);
        feet(level, plan, wr);
        double far = v.far() * 0.95;
        ProximaCosmos.Pass pass = pass(v, Vec3.ZERO);
        double cx = plan.target.x - v.eye().x;
        double cz = plan.target.z - v.eye().z;
        double ey = v.eye().y;
        if (t - plan.at.IMPACT > ProximaCmePlan.WAVE_DELAY) {
            double inner = Math.max(1.0, wr - BAND_HALF);
            double outer = wr + BAND_HALF;
            BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
            for (int i = 0; i < AROUND; i++) {
                int j = (i + 1) % AROUND;
                put(b, cx + COS[i] * inner, FOOT_IN[i] + 0.4 - ey, cz + SIN[i] * inner, 0.0F, -1.0F);
                put(b, cx + COS[i + 1] * inner, FOOT_IN[j] + 0.4 - ey, cz + SIN[i + 1] * inner, 0.0F, -1.0F);
                put(b, cx + COS[i + 1] * wr, FOOT[j] + 0.4 - ey, cz + SIN[i + 1] * wr, 0.0F, 0.0F);
                put(b, cx + COS[i] * wr, FOOT[i] + 0.4 - ey, cz + SIN[i] * wr, 0.0F, 0.0F);
                put(b, cx + COS[i] * wr, FOOT[i] + 0.4 - ey, cz + SIN[i] * wr, 0.0F, 0.0F);
                put(b, cx + COS[i + 1] * wr, FOOT[j] + 0.4 - ey, cz + SIN[i + 1] * wr, 0.0F, 0.0F);
                put(b, cx + COS[i + 1] * outer, FOOT_OUT[j] + 0.4 - ey, cz + SIN[i + 1] * outer, 0.0F, 1.0F);
                put(b, cx + COS[i] * outer, FOOT_OUT[i] + 0.4 - ey, cz + SIN[i] * outer, 0.0F, 1.0F);
            }
            additive();
            set(program, BURN, IDENTITY, far, (float) (1.2 * shown), 0.0F, 0.0F, 0.0F);
            ProximaCosmos.draw(program, pass, b);
        }
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        // blended, so drawn from the far side round to the near one (from outside, the near side covers the far side)
        int far0 = Mth.positiveModulo((int) Math.floor((Math.atan2(cz, cx) / (Math.PI * 2.0)) * AROUND), AROUND);
        for (int n = 0; n < AROUND; n++) {
            int step = (n + 1) / 2;
            int i = Math.floorMod(n % 2 == 0 ? far0 + step : far0 - step, AROUND);
            int j = (i + 1) % AROUND;
            float u0 = (float) i / AROUND;
            float u1 = (i + 1.0F) / AROUND;
            for (int r = 0; r < WALL_ROWS; r++) {
                float h0 = (float) r / WALL_ROWS;
                float h1 = (r + 1.0F) / WALL_ROWS;
                double r0 = wr * (1.0 + 0.18 * h0);
                double r1 = wr * (1.0 + 0.18 * h1);
                put(b, cx + COS[i] * r0, FOOT[i] - 8.0 + h0 * wh - ey, cz + SIN[i] * r0, u0, h0);
                put(b, cx + COS[i + 1] * r0, FOOT[j] - 8.0 + h0 * wh - ey, cz + SIN[i + 1] * r0, u1, h0);
                put(b, cx + COS[i + 1] * r1, FOOT[j] - 8.0 + h1 * wh - ey, cz + SIN[i + 1] * r1, u1, h1);
                put(b, cx + COS[i] * r1, FOOT[i] - 8.0 + h1 * wh - ey, cz + SIN[i] * r1, u0, h1);
            }
        }
        blended();
        set(program, WALL, IDENTITY, far, (float) shown, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, pass, b);
    }

    /**
     * 2026-12-17 (Fable, C3, second run): the smoke lying on the land inside the wall of fire, the bowl glowing up through it, blown off from
     * the camera toward the mark between some six and ten seconds after the impact. The bowl and the burnt land round it are over a thousand chunk sections changed at
     * once, and the game rebuilds them from the camera outward: for some three seconds the film, looking down from over the wall, saw square
     * holes in the bowl and green land behind the fire. Only for who looks from above: low down the wall hides all that by itself, and
     * someone standing in it gets no ceiling. (Not with a shader pack: what is drawn there can only add light.)
     */
    private static void smoke(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, ClientLevel level) {
        ProximaCmePlan plan = sight.plan();
        double since = sight.t() - plan.at.IMPACT;
        double wr = plan.waveRadius(sight.t());
        // 2026-12-17 (Fable, C3, fourth run): it goes with the wall of fire, no longer by itself before that
        double thick = ProximaCmePlan.smooth((since - ProximaCmePlan.WAVE_DELAY) / 10.0)
            * ProximaCmePlan.smooth((v.eye().y - plan.target.y - 20.0) / 30.0) * waveShown(sight, wr);
        if (thick < 0.01 || wr <= 1.0) {
            return;
        }
        double cx = plan.target.x - v.eye().x;
        double cz = plan.target.z - v.eye().z;
        // (in the order the game rebuilds the land: from the camera outward)
        double cleared = since < 115.0 ? 0.0 : 1.1 * (Math.hypot(cx, cz) + wr) * Math.pow((since - 115.0) / 85.0, 2.4);
        // 2026-12-17 (Fable, C3, fourth run): but only as far as the game draws the land. Past that there is nothing but the sky's colour, and
        // it stood as a pink gap between the land's edge and the wall of fire: the smoke stays there (whole from where the fog begins)
        cleared = Math.min(cleared, Math.max(1.0, 0.9 * Minecraft.getInstance().gameRenderer.getRenderDistance() - 24.0));
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        // rings from the mark to the wall's foot, 8 blocks over the old land or whatever stands higher (the bowl itself is under it)
        double[] low = FOOT_IN;
        double[] high = FOOT_OUT;
        sample(level, plan.target.x, plan.target.z, 1.0, plan.target.y, low);
        for (int ring = 0; ring < 6; ring++) {
            double r0 = wr * ring / 6.0;
            double r1 = wr * (ring + 1) / 6.0;
            sample(level, plan.target.x, plan.target.z, r1, plan.target.y, high);
            for (int i = 0; i < AROUND; i += 4) {
                int j = (i + 4) % AROUND;
                lid(b, v, plan, cx, cz, r0, i, low[i]);
                lid(b, v, plan, cx, cz, r0, i + 4, low[j]);
                lid(b, v, plan, cx, cz, r1, i + 4, high[j]);
                lid(b, v, plan, cx, cz, r1, i, high[i]);
            }
            double[] swap = low;
            low = high;
            high = swap;
        }
        blended();
        set(program, SMOKE, IDENTITY, v.far() * 0.95, (float) (0.97 * thick), (float) (cleared / 60.0), (float) (plan.params.bowlRadius() / 60.0), 0.0F);
        ProximaCosmos.draw(program, pass(v, Vec3.ZERO), b);
    }

    private static void lid(BufferBuilder b, View v, ProximaCmePlan plan, double cx, double cz, double r, int i, double land) {
        double x = COS[i] * r;
        double z = SIN[i] * r;
        put(b, cx + x, Math.max(land, plan.target.y) + 8.0 - v.eye().y, cz + z, (float) (x / 60.0), (float) (z / 60.0));
    }

    /** The land under the wall's foot and the band's edges, all round (the mark's height where the land isn't loaded), smoothed. */
    private static void feet(ClientLevel level, ProximaCmePlan plan, double wr) {
        sample(level, plan.target.x, plan.target.z, Math.max(1.0, wr - BAND_HALF), plan.target.y, FOOT_IN);
        sample(level, plan.target.x, plan.target.z, wr, plan.target.y, FOOT);
        sample(level, plan.target.x, plan.target.z, wr + BAND_HALF, plan.target.y, FOOT_OUT);
    }

    /** The land's height all round a circle of {@code radius} about (cx, cz), {@code fallback} where it isn't loaded, smoothed. */
    private static void sample(ClientLevel level, double cx, double cz, double radius, double fallback, double[] out) {
        for (int i = 0; i < AROUND; i++) {
            int x = Mth.floor(cx + COS[i] * radius);
            int z = Mth.floor(cz + SIN[i] * radius);
            double y = fallback;
            if (level.hasChunk(x >> 4, z >> 4)) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                if (top > level.getMinBuildHeight()) {
                    y = top;
                }
            }
            RAW[i] = y;
        }
        for (int i = 0; i < AROUND; i++) {
            out[i] = (RAW[(i + AROUND - 1) % AROUND] + 2.0 * RAW[i] + RAW[(i + 1) % AROUND]) * 0.25;
        }
    }

    private static void put(BufferBuilder b, double x, double y, double z, float u, float v) {
        put(b, x, y, z, u, v, 0xFFFFFF);
    }

    private static void put(BufferBuilder b, double x, double y, double z, float u, float v, int rgb) {
        b.addVertex((float) x, (float) y, (float) z).setUv(u, v).setColor((rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, 1.0F)
            .setNormal(0.0F, 1.0F, 0.0F);
    }

    // ---- With a shader pack: the glow shapes in the world pass. ------------------------------------------------------------

    /**
     * The beam, the shock wave and its ring, the pillar and the wall of fire from the comet's painted glow shapes, which a pack
     * draws with the world's depth: plain bands of light whose brightness runs across them, the wall as a ring of fire walls. {@code gate}:
     * whether this strike shows its gate ({@link ProximaCmeAfter#gate}).
     */
    private static void packed(ProximaCmeAfter.Sight sight, @Nullable ProximaCmeAfter.Sight star, boolean carded, boolean gate, Look look, View v, Camera camera,
                               ClientLevel level) {
        BufferBuilder out = new BufferBuilder(GLOW_BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        GlowBatch batch = new GlowBatch(GlowAtlas.sink(out), v.eye(), camera.getLeftVector(), camera.getUpVector(), v.far());
        // what has no card this frame (above the clouds, or a second strike's) is light in the world, so that land and walls still hide it
        if (star != null && look.sky() && (!carded || starCard == null)) {
            packedStar(batch, star, look, v);
        }
        if (look.open()) {
            if (gate) {
                if (!carded || gateCard == null) {
                    packedPlates(batch, sight);
                }
                packedGate(batch, sight, look, v);
            }
            packedShock(batch, sight, look, level);
        }
        packedPillar(batch, sight, v);
        packedWave(batch, sight, level);
        MeshData mesh = out.build();
        if (mesh != null) {
            HalleyRenderTypes.PACK_GLOW.draw(mesh);
        }
    }

    private static void packedStar(GlowBatch batch, ProximaCmeAfter.Sight sight, Look look, View v) {
        double pb = sight.plan().at.starBright(sight.t()) * sight.left() * look.fade();
        if (pb < 0.002) {
            return;
        }
        double d = v.far() * 0.85;
        Vec3 at = v.eye().add(sight.plan().starDirection().scale(d));
        batch.billboard(at, d * (0.04 + 0.52 * pb) * 0.5, Shapes.GLOW, 0, 0xFF8A66, (float) Math.min(1.0, pb * 1.6), 0.0);
        batch.rect(at, d * 0.85 * pb, d * 0.017, Shapes.FLARE, 0, 0xFF8A70, (float) Math.min(1.0, 0.9 * pb));
    }

    /**
     * 2026-12-17 (Fable, C3, round 3): SA-04A's gate in light alone, where it has no card: its 16 plates in the colour of their heat (a cold gate is
     * dark, and not seen so), their seams, its ring brightening as it holds, a glow for its disc. The plates are worked out by SA-04A's own
     * {@link ProximaCosmos#gatePlates} (into a batch thrown away), so they are where its drawn ones are.
     */
    private static void packedPlates(GlowBatch batch, ProximaCmeAfter.Sight sight) {
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        ProximaCmeClock at = plan.at;
        double size = plan.gateRadius() / RING_OF;
        ProximaCosmos.Gate g = ProximaCmeShapes.gateAt(at, t, plan.gatePosition(), plan.pillarDirection(), size);
        double kept = g.keep() * sight.left();
        if (kept < 0.002) {
            return;
        }
        g = new ProximaCosmos.Gate(g.centre(), g.x(), g.y(), g.z(), g.size(), g.spin(), g.since(), g.open(), kept);
        BufferBuilder scratch = new BufferBuilder(SCRATCH_BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
        Vec3[][] seams = ProximaCosmos.gatePlates(scratch, g, ProximaCosmos.GATE_PLATE);
        MeshData thrown = scratch.build();
        if (thrown != null) {
            thrown.close();
        }
        double heat = at.gateHeat(t);
        int colour = heatRgb(heat);
        float hot = (float) Math.min(1.0, 1.2 * heat);
        for (int i = 0; i < seams.length; i++) {
            Vec3[] seam = seams[i];
            if (seam == null) {
                continue;
            }
            if (colour != 0 && hot > 0.003F) {
                // the plate's far edge: SA-04A's plates are 0.025 / 0.065 as deep as they are long, square to the seam in the gate's plane
                double a = i / 16.0 * Math.PI * 2.0 + g.spin();
                Vec3 along = g.y().scale(Math.cos(a)).subtract(g.x().scale(Math.sin(a)));
                Vec3 deep = along.scale(seam[0].distanceTo(seam[1]) * 0.025 / 0.065);
                batch.corner(seam[0], colour, hot);
                batch.corner(seam[1], colour, hot);
                batch.corner(seam[1].add(deep), colour, hot);
                batch.corner(seam[0].add(deep), colour, hot);
            }
            double w = 0.006 * size * 0.5;
            strip(batch, seam[0], seam[1], w, w, TRIANGLE_AT, TRIANGLE, 0xFF6090, 1.0F);
        }
        double hold = at.gateHold(t);
        float ring = (float) (g.open() * g.keep() * (0.55 + 0.45 * hold) * Math.min(1.0, (1.3 + 1.7 * hold) / 2.2));
        Vec3[] circle = ProximaCosmos.circle(g.centre(), g.x(), g.y(), RING_OF * size, 64);
        for (int i = 1; i < circle.length; i++) {
            strip(batch, circle[i - 1], circle[i], 0.012 * size, 0.012 * size, TRIANGLE_AT, TRIANGLE, 0xFF4D80, ring);
        }
        double disc = ProximaCmePlan.smooth((t - at.CATCH) / 5.0) * g.open() * g.keep();
        if (disc > 0.002) {
            batch.billboard(g.centre(), 0.33 * size, Shapes.GLOW, 0, 0xFF5A80, (float) (0.6 * disc), 0.0);
        }
    }

    /** The beam from the star into the gate as {@link #gateLights} draws it, and the ring of light off the gate as it vents, in glow shapes. */
    private static void packedGate(GlowBatch batch, ProximaCmeAfter.Sight sight, Look look, View v) {
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        ProximaCmeClock at = plan.at;
        Vec3 gate = plan.gatePosition();
        Vec3 rel = gate.subtract(v.eye());
        double d = Math.max(1.0, rel.length());
        double size = plan.gateRadius() / RING_OF;
        float fade = (float) (streak(at, t) * sight.left());
        if (fade > 0.002F) {
            Vec3 way = plan.starDirection();
            Vec3 from = way.scale(STREAK * size);
            Vec3 head = from.scale(1.0 - arrive(at, t));
            int pieces = 24;
            double total = Math.pow(1.25, pieces) - 1.0;
            Vec3 last = gate.add(head);
            for (int i = 1; i <= pieces; i++) {
                Vec3 next = gate.add(head.add(from.subtract(head).scale((Math.pow(1.25, i) - 1.0) / total)));
                strip(batch, last, next, STREAK_SHEATH * size * 0.5, STREAK_SHEATH * size * 0.5, TRIANGLE_AT, TRIANGLE, SHEATH_RGB, fade);
                strip(batch, last, next, STREAK_CORE * size * 0.5, STREAK_CORE * size * 0.5, TRIANGLE_AT, TRIANGLE, 0xFFD5E6, fade);
                last = next;
            }
            if (t < at.CATCH + 1.0) {
                // its head: SA-04A's white core in its pink corona
                batch.billboard(gate.add(head), STREAK_HEAD * size * 0.3, Shapes.GLOW, 0, 0xFFFFFF, fade, 0.0);
                batch.billboard(gate.add(head), STREAK_HEAD * size * 0.9, Shapes.GLOW, 0, 0xFF5A8C, 0.35F * fade, 0.0);
            }
        }
        double gq = ProximaCmePlan.ramp(t, at.SHOCK, at.SHOCK + 30);
        if (gq > 0.0 && gq < 1.0) {
            double half = ventRing(plan, gq) * 0.92 / 0.86;
            double k = Math.min(1.0, v.far() * 0.9 / (d + half));
            batch.billboard(v.eye().add(rel.scale(k)), half * k, Shapes.RING, 0, 0xFFD0C8, (float) (0.55 * (1.0 - gq * gq) * look.flash() * sight.left()), 0.0);
        }
    }

    /**
     * The gate's shock wave with a shader pack (see {@link #shockWave}), in glow shapes with the world's depth: the shell's rim where it is
     * seen edge on (round its outline while it is still out there, round the eye's horizon once it has gone by), its ring on the clouds
     * and its wall of white air over the land.
     */
    private static void packedShock(GlowBatch batch, ProximaCmeAfter.Sight sight, Look look, ClientLevel level) {
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        double shown = plan.shockShown(t) * sight.left();
        if (shown < 0.004) {
            return;
        }
        // (reduced flashes: a third, as in shockWave)
        double dim = look.flash();
        Vec3 gate = plan.gatePosition();
        Vec3 eye = batch.camera();
        Vec3 out = eye.subtract(gate);
        double d = Math.max(1.0E-3, out.length());
        double radius = plan.shockRadius(t);
        double close = passing(radius, d);
        Vec3 axis = out.scale(1.0 / d);
        Vec3 side = across(axis);
        Vec3 other = axis.cross(side);
        // where the shell is seen edge on: its outline (outside it), or round the plane square to the gate through the eye (inside it, as
        // the shader's rim makes it: brightest just after it went by)
        Vec3 middle;
        double round;
        double edge;
        if (d > radius) {
            middle = gate.add(axis.scale(radius * radius / d));
            round = radius * Math.sqrt(1.0 - radius * radius / (d * d));
            edge = 1.0;
        } else {
            middle = eye;
            round = Math.sqrt(radius * radius - d * d);
            double facing = round / radius;
            edge = (1.0 - facing) * (1.0 - facing) * (1.0 - facing);
        }
        // (a small one would be drawn round the eye itself)
        float rim = (float) (0.9 * shown * edge * (1.0 - 0.9 * close) * dim * ProximaCmePlan.smooth((round - 30.0) / 60.0));
        if (rim > 0.003F) {
            Vec3[] circle = ProximaCosmos.circle(middle, side, other, round, 96);
            double thin = CLOUD_RING * round + 2.0;
            for (int i = 1; i < circle.length; i++) {
                strip(batch, circle[i - 1], circle[i], thin * 4.0, thin * 4.0, TRIANGLE_AT, TRIANGLE, 0xFFA8BC, 0.35F * rim);
                strip(batch, circle[i - 1], circle[i], thin, thin, TRIANGLE_AT, TRIANGLE, 0xFFE0EA, rim);
            }
        }
        double clouds = level.effects().getCloudHeight();
        double rc = Double.isNaN(clouds) ? 0.0 : plan.shockRing(t, clouds);
        float ring = (float) (Math.min(1.0, 1.6 * shown) * (1.0 - 0.6 * close) * dim);
        if (rc > 1.0 && ring > 0.004F) {
            double y = clouds + 3.0;
            double inner = rc * (1.0 - CLOUD_RING);
            double outer = rc * (1.0 + CLOUD_RING);
            for (int i = 0; i < AROUND; i++) {
                Vec3 in0 = new Vec3(gate.x + COS[i] * inner, y, gate.z + SIN[i] * inner);
                Vec3 in1 = new Vec3(gate.x + COS[i + 1] * inner, y, gate.z + SIN[i + 1] * inner);
                Vec3 mid0 = new Vec3(gate.x + COS[i] * rc, y, gate.z + SIN[i] * rc);
                Vec3 mid1 = new Vec3(gate.x + COS[i + 1] * rc, y, gate.z + SIN[i + 1] * rc);
                Vec3 out0 = new Vec3(gate.x + COS[i] * outer, y, gate.z + SIN[i] * outer);
                Vec3 out1 = new Vec3(gate.x + COS[i + 1] * outer, y, gate.z + SIN[i + 1] * outer);
                batch.corner(in0, 0xFFC8C8, 0.0F);
                batch.corner(in1, 0xFFC8C8, 0.0F);
                batch.corner(mid1, 0xFFC8C8, ring);
                batch.corner(mid0, 0xFFC8C8, ring);
                batch.corner(mid0, 0xFFC8C8, ring);
                batch.corner(mid1, 0xFFC8C8, ring);
                batch.corner(out1, 0xFFC8C8, 0.0F);
                batch.corner(out0, 0xFFC8C8, 0.0F);
            }
        }
        float air = (float) (0.6 * airShown(plan, t, sight.left()) * (1.0 - 0.5 * close) * dim);
        double rg = plan.shockRing(t, plan.target.y);
        if (rg <= 1.0 || air < 0.004F) {
            return;
        }
        double high = airHeight(plan, t);
        sample(level, gate.x, gate.z, rg, plan.target.y, AIR_FOOT);
        for (int i = 0; i < AROUND; i++) {
            int j = (i + 1) % AROUND;
            batch.corner(new Vec3(gate.x + COS[i] * rg, AIR_FOOT[i] - 14.0, gate.z + SIN[i] * rg), 0xFFF2EC, air);
            batch.corner(new Vec3(gate.x + COS[i + 1] * rg, AIR_FOOT[j] - 14.0, gate.z + SIN[i + 1] * rg), 0xFFF2EC, air);
            batch.corner(new Vec3(gate.x + COS[i + 1] * rg * 1.02, AIR_FOOT[j] - 14.0 + high, gate.z + SIN[i + 1] * rg * 1.02), 0xFFF2EC, 0.0F);
            batch.corner(new Vec3(gate.x + COS[i] * rg * 1.02, AIR_FOOT[i] - 14.0 + high, gate.z + SIN[i] * rg * 1.02), 0xFFF2EC, 0.0F);
        }
    }

    /** 2026-12-17 (Fable, C3, round 3): the pillar as {@link #pillar} draws it (SA-04A's look, its widths), in glow shapes. */
    private static void packedPillar(GlowBatch batch, ProximaCmeAfter.Sight sight, View v) {
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        double alive = plan.pillarShown(t) * sight.left();
        double fill = plan.pillarFill(t);
        if (alive <= 0.004 || fill <= 1.0E-4) {
            return;
        }
        Vec3 gate = plan.gatePosition();
        Vec3 down = plan.pillarDirection();
        double length = plan.pillarLength();
        double hit = coreSwell(plan.at, t);
        // from inside it a band facing the camera would fill the view: it fades as the camera nears its axis
        double along = Mth.clamp(v.eye().subtract(gate).dot(down), 0.0, length * fill);
        double axis = v.eye().distanceTo(gate.add(down.scale(along)));
        double wide = sheathWidth(plan, along / length) * 0.5;
        float outer = (float) (alive * ProximaCmePlan.smooth((axis - wide * 0.9) / (wide * 0.3)));
        float inner = (float) (alive * ProximaCmePlan.smooth((axis - wide * CORE_SHARE * hit) / 12.0));
        int pieces = 12;
        for (int i = 0; i < pieces; i++) {
            double a0 = fill * i / pieces;
            double a1 = fill * (i + 1) / pieces;
            Vec3 p0 = gate.add(down.scale(length * a0));
            Vec3 p1 = gate.add(down.scale(length * a1));
            double s0 = sheathWidth(plan, a0) * 0.5;
            double s1 = sheathWidth(plan, a1) * 0.5;
            strip(batch, p0, p1, s0, s1, RIM_AT, RIM, SHEATH_RGB, outer);
            strip(batch, p0, p1, s0 * CORE_SHARE * hit, s1 * CORE_SHARE * hit, TRIANGLE_AT, TRIANGLE, CORE_RGB, inner);
        }
        if (fill < 0.999) {
            // its head: SA-04A's white core in its pink corona
            double head = headSize(plan, fill);
            Vec3 front = gate.add(down.scale(length * fill));
            batch.billboard(front, head * 0.3, Shapes.GLOW, 0, 0xFFFFFF, outer, 0.0);
            batch.billboard(front, head * 0.9, Shapes.GLOW, 0, 0xFF5A8C, 0.35F * outer, 0.0);
        }
    }

    private static void packedWave(GlowBatch batch, ProximaCmeAfter.Sight sight, ClientLevel level) {
        ProximaCmePlan plan = sight.plan();
        double t = sight.t();
        double wr = plan.waveRadius(t);
        double shown = waveShown(sight, wr);
        if (shown < 0.004) {
            return;
        }
        double wh = plan.waveHeight(wr);
        feet(level, plan, wr);
        Vec3 mark = plan.target;
        double inner = Math.max(1.0, wr - BAND_HALF);
        double outer = wr + BAND_HALF;
        boolean band = t - plan.at.IMPACT > ProximaCmePlan.WAVE_DELAY;
        float burn = (float) (0.9 * shown);
        for (int i = 0; i < AROUND; i++) {
            int j = (i + 1) % AROUND;
            Vec3 a = new Vec3(mark.x + COS[i] * wr, FOOT[i] - 8.0, mark.z + SIN[i] * wr);
            Vec3 b = new Vec3(mark.x + COS[i + 1] * wr, FOOT[j] - 8.0, mark.z + SIN[i + 1] * wr);
            batch.wall(a, b, wh, Shapes.WALL, i % 4, 0xFF8030, (float) (0.9 * shown));
            if (band) {
                Vec3 in0 = new Vec3(mark.x + COS[i] * inner, FOOT_IN[i] + 0.4, mark.z + SIN[i] * inner);
                Vec3 in1 = new Vec3(mark.x + COS[i + 1] * inner, FOOT_IN[j] + 0.4, mark.z + SIN[i + 1] * inner);
                Vec3 mid0 = a.add(0.0, 8.4, 0.0);
                Vec3 mid1 = b.add(0.0, 8.4, 0.0);
                Vec3 out0 = new Vec3(mark.x + COS[i] * outer, FOOT_OUT[i] + 0.4, mark.z + SIN[i] * outer);
                Vec3 out1 = new Vec3(mark.x + COS[i + 1] * outer, FOOT_OUT[j] + 0.4, mark.z + SIN[i + 1] * outer);
                batch.corner(in0, 0xFF5A1A, 0.0F);
                batch.corner(in1, 0xFF5A1A, 0.0F);
                batch.corner(mid1, 0xFF5A1A, burn);
                batch.corner(mid0, 0xFF5A1A, burn);
                batch.corner(mid0, 0xFF5A1A, burn);
                batch.corner(mid1, 0xFF5A1A, burn);
                batch.corner(out1, 0xFF5A1A, 0.0F);
                batch.corner(out0, 0xFF5A1A, 0.0F);
            }
        }
    }

    /**
     * A band of light from {@code a} to {@code b}, turned to face the camera, {@code halfA} and {@code halfB} blocks to each side
     * at its ends, its brightness across it given by {@code glow} at the places {@code at} (-1 to 1).
     */
    private static void strip(GlowBatch batch, Vec3 a, Vec3 b, double halfA, double halfB, float[] at, float[] glow, int rgb, float strength) {
        if (strength <= 0.003F) {
            return;
        }
        Vec3 way = b.subtract(a);
        Vec3 sideA = facing(way, batch.camera().subtract(a)).scale(halfA);
        Vec3 sideB = facing(way, batch.camera().subtract(b)).scale(halfB);
        for (int k = 1; k < at.length; k++) {
            batch.corner(a.add(sideA.scale(at[k - 1])), rgb, strength * glow[k - 1]);
            batch.corner(b.add(sideB.scale(at[k - 1])), rgb, strength * glow[k - 1]);
            batch.corner(b.add(sideB.scale(at[k])), rgb, strength * glow[k]);
            batch.corner(a.add(sideA.scale(at[k])), rgb, strength * glow[k]);
        }
    }

    private static Vec3 facing(Vec3 way, Vec3 toCamera) {
        Vec3 side = way.cross(toCamera);
        double l = side.length();
        return l < 1.0E-9 ? across(way.lengthSqr() < 1.0E-12 ? UP : way.normalize()) : side.scale(1.0 / l);
    }

    // ---- With a shader pack: the cards. ----------------------------------------------------------------------------------------

    /** At a frame's start, with a shader pack on: the sky's things painted onto cards while our own shader can still run. */
    public static void paint(float partial) {
        starCard = null;
        gateCard = null;
        ShaderInstance program = shader;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (broken || program == null || level == null || !ShaderPacks.active() || SkyPass.broken()) {
            return;
        }
        List<ProximaCmeAfter.Sight> sights = ProximaCmeAfter.sights(partial);
        ProximaCmeAfter.Sight sight = sights.isEmpty() ? null : sights.getFirst();
        if (sight == null || filmInSpace(sight, partial)) {
            return;
        }
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 eye = FilmEye.or(camera.getPosition());
        // only under the clouds: above them the sky pass is not where the pack keeps its sky (they are light in the world then)
        if (Double.isNaN(SkyPass.clouds(eye))) {
            return;
        }
        Look look = look(level, camera, partial);
        seconds = (float) (sight.t() / 20.0);
        try {
            painting = true;
            if (look.sky() && starShown(sight, look)) {
                starCard = paintStar(program, sight, look);
            }
            if (look.open() && ProximaCmeAfter.gate(sights, 0)) {
                gateCard = paintGate(program, sight, look, eye);
            }
        } catch (RuntimeException | LinkageError failed) {
            starCard = null;
            gateCard = null;
            fail(failed);
        } finally {
            painting = false;
            blackSolids = false;
            restore();
            minecraft.getMainRenderTarget().bindWrite(true);
        }
    }

    @Nullable
    private static Card paintStar(ShaderInstance program, ProximaCmeAfter.Sight sight, Look look) {
        Vec3 forward = sight.plan().starDirection();
        Vec3[] sides = sides(forward);
        ProximaCmeClock at = sight.plan().at;
        double pb = at.starBright(sight.t()) * sight.left() * look.fade();
        double rq = ProximaCmePlan.ramp(sight.t(), at.BOUNCE, at.BOUNCE + 32);
        double ring = rq > 0.0 && rq < 1.0 ? 0.01 + 0.75 * out3(rq) : 0.0;
        // room for the halo, the long ray and the ring, so that the card's fading edge only takes their faint ends
        double reach = Mth.clamp(Math.max(Math.max(0.02 + 0.26 * pb, 0.85 * pb), ring) * 1.2, 0.12, 1.6);
        View card = cardView(forward, sides, PAINT_DISTANCE, reach * PAINT_DISTANCE, PAINT_DISTANCE * 4.0, Vec3.ZERO);
        STAR_COVER.begin();
        star(program, card, sight, look, PAINT_DISTANCE, COVER_ONLY);
        RenderTarget light = STAR_LIGHT.begin();
        star(program, card, sight, look, PAINT_DISTANCE, LIGHT_ONLY);
        solid(light);
        return new Card(null, forward, sides[0], sides[1], reach, STAR_LIGHT, STAR_COVER);
    }

    @Nullable
    private static Card paintGate(ShaderInstance program, ProximaCmeAfter.Sight sight, Look look, Vec3 eye) {
        ProximaCmePlan plan = sight.plan();
        Vec3 gate = plan.gatePosition();
        double radius = plan.gateRadius();
        Vec3 toGate = gate.subtract(eye);
        double distance = toGate.length();
        // the gate and its glow wholly above the clouds, and far enough off to be a picture
        if (!SkyPass.above(eye, gate.y - radius * 2.2) || distance < radius * 3.0) {
            return null;
        }
        Vec3 forward = toGate.scale(1.0 / distance);
        Vec3[] sides = sides(forward);
        double half = radius * 2.4;
        View card = cardView(forward, sides, distance, half, distance + radius * 4.0, eye);
        GATE_COVER.begin();
        gate(program, card, sight, look, COVER_ONLY);
        blackSolids = true;
        RenderTarget light = GATE_LIGHT.begin();
        gate(program, card, sight, look, LIGHT_ONLY);
        blackSolids = false;
        solid(light);
        return new Card(gate, forward, sides[0], sides[1], half, GATE_LIGHT, GATE_COVER);
    }

    /** A card's right and up, square to the way it faces. */
    private static Vec3[] sides(Vec3 forward) {
        Vec3 right = forward.cross(UP);
        right = right.lengthSqr() < 1.0E-8 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
        return new Vec3[] {right, right.cross(forward).normalize()};
    }

    /** The camera a card is painted with: from {@code eye} toward what is {@code distance} off, just wide enough for {@code half}. */
    private static View cardView(Vec3 forward, Vec3[] sides, double distance, double half, double depth, Vec3 eye) {
        Vec3 up = sides[1];
        Matrix4f view = new Matrix4f().lookAt(0.0F, 0.0F, 0.0F, (float) forward.x, (float) forward.y, (float) forward.z,
            (float) up.x, (float) up.y, (float) up.z);
        Matrix4f proj = new Matrix4f().perspective((float) (2.0 * Math.atan(half / distance)), 1.0F, (float) (distance * 0.05), (float) depth);
        return new View(view, proj, eye, sides[0], up, Double.MAX_VALUE);
    }

    /** A card's light is added to the sky whatever its alpha: made solid everywhere, so that the pack keeps every bit of it. */
    private static void solid(RenderTarget target) {
        RenderSystem.colorMask(false, false, false, true);
        target.setClearColor(0.0F, 0.0F, 0.0F, 1.0F);
        target.clear(Minecraft.ON_OSX);
        target.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        RenderSystem.colorMask(true, true, true, true);
    }

    /** Whether something of it is drawn in the sky pass this frame. */
    public static boolean inSky() {
        return starCard != null || gateCard != null;
    }

    /**
     * From client/render/SkyPass, with a shader pack on: the painted cards, behind the pack's clouds. The star's in its fixed way
     * whatever the camera, the gate's where it hangs, facing the camera it was painted from; both pulled in toward the camera
     * within the far plane (the same on screen); each its cover first, then its light (twice: the pack's sky program squares the
     * colour it is given, which dims it).
     */
    public static void renderSkyPass(Matrix4f pose, Vec3 eye, double far) {
        Card[] cards = {starCard, gateCard};
        try {
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.enableBlend();
            for (Card card : cards) {
                if (card == null) {
                    continue;
                }
                Vec3 rel;
                double half;
                if (card.at() == null) {
                    rel = card.forward().scale(far * 0.5);
                    half = card.half() * far * 0.5;
                } else {
                    rel = card.at().subtract(eye);
                    double pull = Math.min(1.0, far * 0.5 / Math.max(1.0, rel.length()));
                    rel = rel.scale(pull);
                    half = card.half() * pull;
                }
                RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                drawCard(pose, card, rel, half, card.cover().id());
                RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
                drawCard(pose, card, rel, half, card.light().id());
                drawCard(pose, card, rel, half, card.light().id());
            }
        } catch (RuntimeException | LinkageError failed) {
            fail(failed);
        } finally {
            RenderSystem.defaultBlendFunc();
        }
    }

    private static void drawCard(Matrix4f pose, Card card, Vec3 rel, double half, int texture) {
        if (texture == 0) {
            return;
        }
        BufferBuilder builder = new BufferBuilder(CARD_BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        SkyPass.Sky out = new SkyPass.Sky(builder, pose);
        int cells = 8;
        for (int i = 0; i < cells; i++) {
            for (int j = 0; j < cells; j++) {
                cardVertex(out, card, rel, half, i, j, cells);
                cardVertex(out, card, rel, half, i + 1, j, cells);
                cardVertex(out, card, rel, half, i + 1, j + 1, cells);
                cardVertex(out, card, rel, half, i, j + 1, cells);
            }
        }
        MeshData mesh = builder.build();
        if (mesh == null) {
            return;
        }
        RenderSystem.setShaderTexture(0, texture);
        BufferUploader.drawWithShader(mesh);
    }

    private static void cardVertex(SkyPass.Sky out, Card card, Vec3 rel, double half, int i, int j, int cells) {
        float u = (float) i / cells;
        float v = (float) j / cells;
        double sx = u * 2.0 - 1.0;
        double sy = v * 2.0 - 1.0;
        Vec3 at = rel.add(card.right().scale(sx * half)).add(card.up().scale(sy * half));
        float fade = (float) (1.0 - ProximaCmePlan.smooth((Math.max(Math.abs(sx), Math.abs(sy)) - 0.7) / 0.3));
        out.addVertex((float) at.x, (float) at.y, (float) at.z);
        out.setUv(u, v);
        int c = Math.round(fade * 255.0F);
        out.setColor(c, c, c, c);
    }

    /** An offscreen picture of our own (with a depth buffer where the gate's plates must hide each other), made the first time. */
    private static final class CardTarget {
        private final int size;
        private final boolean depth;
        @Nullable
        private TextureTarget target;

        CardTarget(int size, boolean depth) {
            this.size = size;
            this.depth = depth;
        }

        /** Cleared and bound for drawing into (its whole size as the viewport). */
        RenderTarget begin() {
            RenderSystem.assertOnRenderThread();
            TextureTarget t = this.target;
            if (t == null) {
                t = new TextureTarget(this.size, this.size, this.depth, Minecraft.ON_OSX);
                t.setFilterMode(GlConst.GL_LINEAR);
                t.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
                this.target = t;
            }
            t.clear(Minecraft.ON_OSX);
            t.bindWrite(true);
            return t;
        }

        int id() {
            return this.target == null ? 0 : this.target.getColorTextureId();
        }
    }

    // ---- Drawing. ----------------------------------------------------------------------------------------------------------------

    private static ProximaCosmos.Pass pass(View v, Vec3 eye) {
        return new ProximaCosmos.Pass(v.view(), v.proj(), eye, v.right(), v.up(), seconds);
    }

    /** A material for the next draw: its mode, the shape's place, how far off things may be (0: no pulling in), its four numbers. */
    private static void set(ShaderInstance program, int mode, Matrix4f model, double far, float a, float b, float c, float d) {
        program.safeGetUniform("Mode").set((float) mode);
        program.safeGetUniform("Time").set(seconds);
        program.safeGetUniform("ModelMat").set(model);
        program.safeGetUniform("Far").set((float) far);
        program.safeGetUniform("Param").set(a, b, c, d);
    }

    /** A flat quad round {@code centre} along the screen's right and up, uv 0 to 1 across it. */
    private static void sprite(BufferBuilder b, Vec3 centre, Vec3 right, Vec3 up, double halfWidth, double halfHeight, int rgb, float alpha) {
        if (alpha <= 0.002F) {
            return;
        }
        Vec3 r = right.scale(halfWidth);
        Vec3 u = up.scale(halfHeight);
        ProximaCosmos.vertex(b, centre.subtract(r).subtract(u), 0.0F, 0.0F, rgb, alpha, UP);
        ProximaCosmos.vertex(b, centre.add(r).subtract(u), 1.0F, 0.0F, rgb, alpha, UP);
        ProximaCosmos.vertex(b, centre.add(r).add(u), 1.0F, 1.0F, rgb, alpha, UP);
        ProximaCosmos.vertex(b, centre.subtract(r).add(u), 0.0F, 1.0F, rgb, alpha, UP);
    }

    private static void opaque() {
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
    }

    /** Light added; onto a card it leaves the alpha alone (the alpha is what covers the sky). */
    private static void additive() {
        RenderSystem.enableBlend();
        if (painting) {
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        }
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
    }

    /**
     * 2026-12-17 (Fable, C3, round 3): light added by SA-04A's shader (proxima_space), whose light comes with a full alpha: the alpha is left alone,
     * on a card (where it is what covers the sky) and in the world (with Fabulous graphics this is drawn into a layer laid over the world by its
     * alpha: a full one would make black squares of every glow).
     */
    private static void spaceAdditive() {
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE,
            GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
    }

    /** Laid over what is there; onto a card its colour comes out multiplied by its alpha, as the sky pass draws covers. */
    private static void blended() {
        RenderSystem.enableBlend();
        // (the alpha apart, as the game does: with Fabulous graphics this is drawn into a layer that is laid over the world by it)
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
    }

    private static void restore() {
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void fail(Throwable failed) {
        if (!broken) {
            broken = true;
            HalleyAddon.LOG.error("The Proxima CME over the land stopped drawing (its star, gate, pillar and wave are left out from now on)", failed);
        }
    }

    // ---- The fixed shapes (built once). ----------------------------------------------------------------------------------------

    private static VertexBuffer shellMesh() {
        if (shellMesh == null) {
            shellMesh = ProximaCosmos.upload(ProximaCosmos.sphere(1.0, 32, 64, 0.0));
        }
        return shellMesh;
    }

    // ---- Small sums. -------------------------------------------------------------------------------------------------------------

    /** The previz's ease out: fast, then settling. */
    private static double out3(double x) {
        double k = 1.0 - Mth.clamp(x, 0.0, 1.0);
        return 1.0 - k * k * k;
    }

    /** The previz's heat colour (as the shader's heatCol) as a colour of full brightness, for the glow round the gate; 0 when dark. */
    private static int heatRgb(double heat) {
        double h = Mth.clamp(heat, 0.0, 1.0);
        double r;
        double g;
        double b;
        if (h < 0.33) {
            double k = h / 0.33;
            r = 0.5 * k;
            g = 0.035 * k;
            b = 0.015 * k;
        } else if (h < 0.66) {
            double k = (h - 0.33) / 0.33;
            r = Mth.lerp(k, 0.5, 1.7);
            g = Mth.lerp(k, 0.035, 0.5);
            b = Mth.lerp(k, 0.015, 0.07);
        } else {
            double k = (h - 0.66) / 0.34;
            r = Mth.lerp(k, 1.7, 3.0);
            g = Mth.lerp(k, 0.5, 2.6);
            b = Mth.lerp(k, 0.07, 2.1);
        }
        double top = Math.max(r, Math.max(g, b));
        if (top < 1.0E-4) {
            return 0;
        }
        return (int) Math.round(r / top * 255.0) << 16 | (int) Math.round(g / top * 255.0) << 8 | (int) Math.round(b / top * 255.0);
    }
}
