package dev.ss05.halley.client.proxima;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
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
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * <b>FABLE'S FILE.</b> The Proxima CME over the land, for everyone (2026-12-17, task C3): the red star, the gate and its shock wave, the
 * coronal mass and the blast (since round 4; the bolt, the pillar and the wall of fire before). The previz Adam approved as shown ({@code RETURN/previz/C2b}: {@code cmeLand} in
 * story.js, "the land" in cme.js, the reel {@code cme_ground}) rebuilt in the world on the clock of its plan ({@link ProximaCmePlan#at}:
 * the 59 s film's or the extended one's, whichever the caster had), with its own shader ({@code cme_heavens}, a material per mode). What is drawn comes from {@link ProximaCmeAfter#sight}, so whoever joins after
 * the strike still sees the star.
 *
 * <p>2026-12-17 (Fable, C3, round 3; Adam: "use the same model for everything ... especially the gate", "it should come from the gate just like
 * the original but obv a bigger beam"): the gate, the beam it catches and the pillar it fires are SA-04A's, drawn with its own shader
 * ({@code proxima_space}, {@link ProximaCosmos#shader}) as its skyGate draws them: the gate in its own units, its plates, seams, ring and disc
 * ({@link ProximaCmeShapes#gateSolid}, {@link ProximaCmeShapes#gateLight}), then also the crimson and white bands with SA-04A's bolt head (gone in round 4).
 * Our own on top: the plates' heat, the ring brightening as it holds, a rattle, the heat's glow. The gate is only ever a running strike's
 * ({@link ProximaCmeAfter#gate}).
 *
 * <p>2026-12-18 (Fable, C3, round 4; Adam picked "A piece of the star" for "the whole shot" and "Clean blast like SA-04A"): no beam and no
 * pillar any more. What Proxima throws (since round 5 the helix, {@link ProximaCmeShapes#helix}, three ribbons of light wound like a drill,
 * the one model of every scene: Adam picked "Helix" on CME 7; round 4's ball of the star's surface is gone) comes in from the star, is wound
 * into the gate's ring and held there, then unwinds out of its far face and falls through the clouds onto the mark
 * ({@link #massCentre}, {@link #massRadius}). The explosion is SA-04A's clean blast, bigger: a white-hot dome swells at the mark and bursts
 * into a thin bright shock wall running out over the land, the ground glowing behind it, aurora curtains rising where it has passed. No
 * smoke anywhere: the smoke over the bowl, the dark smoke in the wall of fire and their materials are gone.
 *
 * <p>Drawn after the particles with the world's depth, in blocks round the camera. The star stands infinitely far off: it is drawn
 * just inside the far plane, in its fixed way. The gate is shrunk toward the camera when the far plane is nearer than it (the same
 * on screen); the mass is pulled in as a whole the same way; the shock wave, the blast's wall and curtains are pulled in vertex by vertex instead.
 *
 * <p>With a shader pack on our shader can't draw in the world pass: the star and the gate are painted onto cards at the frame's
 * start and drawn in the sky pass behind the pack's clouds (or, above the clouds, drawn before the GUI), and the shock
 * wave, the mass (where it has no card) and the blast are drawn from the comet's glow shapes ({@link GlowAtlas}), simpler but with the world's depth.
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
    // 2026-12-18 (Fable, C3, round 4): the clean blast's (42, the smoke over the bowl, is gone)
    private static final int DOME = 43;
    private static final int HOT_LAND = 44;
    private static final int AURORA = 45;
    /** What of a sky thing is drawn: all of it, only what covers the sky (a card's cover), only its light (a card's light). */
    private static final int ALL = 0;
    private static final int COVER_ONLY = 1;
    private static final int LIGHT_ONLY = 2;
    /**
     * 2026-12-17 (Fable, C3, round 3): SA-04A's numbers for the gate (ProximaCosmos.skyGate). Its ring is {@link #RING_OF} of the gate's size.
     * 2026-12-18 (Fable, C3, round 4): the mass comes in from {@link #STREAK} of those units off toward the star (where SA-04A's beam streaked in
     * from), over the last {@link #MASS_ARRIVES} ticks before the gate catches it (the contract's 1.5 s).
     */
    private static final double RING_OF = 0.34;
    private static final double STREAK = 30.0;
    private static final int MASS_ARRIVES = 30;
    /**
     * 2026-12-18 (Fable, C3, round 5): the helix against the gate's ring radius is ProximaCmeShapes' (HELIX_IN coming in, wound in the ring at
     * HELIX_WOUND to HELIX_TIGHT, unwinding to HELIX_LEAVES at PILLAR, opening to HELIX_LANDS by the impact: never wider than the gate; round
     * 4's "wider than the gate's ring" is withdrawn). The same numbers as the gate in orbit. It runs into the blast over {@link #MASS_GONE} ticks.
     */
    private static final double MASS_GONE = 10.0;
    /** How much of its length shows coming in from the star (the land sees it from far below, so more than the film's 0.5 in orbit). */
    private static final double TAIL_IN = 0.8;
    /**
     * ...drawn in to this over the last 10 ticks before the catch, so that from the catch on all of it lies within 1.8 ring radii of the gate's
     * middle (a shader pack's gate card is 2.4 ring radii: nothing of it is cut off by the card's edge).
     */
    private static final double TAIL_CAUGHT = 0.4;

    /** Coming in: how much of its length shows at {@code t} (TAIL_IN, drawn in to TAIL_CAUGHT just before the catch). */
    private static double inTail(ProximaCmeClock at, double t) {
        return Mth.lerp(ProximaCmePlan.smooth((t - at.CATCH + 10.0) / 10.0), TAIL_IN, TAIL_CAUGHT);
    }
    /** The shock wall and the glowing band at its foot: columns round it, the band's half-width. */
    private static final int AROUND = 160;
    private static final double BAND_HALF = 20.0;
    /**
     * 2026-12-18 (Fable, C3, round 4): the dome swells to the bowl's radius in {@link #DOME_SWELLS} ticks (the contract's half second), then bursts into
     * the wall; aurora curtains: how many, and how they come in and go after the wall has passed them.
     */
    private static final double DOME_SWELLS = 10.0;
    private static final int CURTAINS = 30;
    private static final int CURTAIN_POINTS = 16;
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
    private static final double[] COS = new double[AROUND + 1];
    private static final double[] SIN = new double[AROUND + 1];
    private static final double[] RAW = new double[AROUND];
    private static final double[] FOOT = new double[AROUND];
    private static final double[] FOOT_IN = new double[AROUND];
    private static final double[] FOOT_OUT = new double[AROUND];
    private static final double[] AIR_FOOT = new double[AROUND];
    private static final BufferBuilder GLOW_BUILDER = new BufferBuilder(1 << 16);
    private static final BufferBuilder CARD_BUILDER = new BufferBuilder(1 << 14);
    /** Where SA-04A's plates are worked out for the glow shapes of a shader pack, and thrown away. */
    private static final BufferBuilder SCRATCH_BUILDER = new BufferBuilder(1 << 12);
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
        float partial = event.getPartialTick();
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
        View view = new View(new Matrix4f(event.getPoseStack().last().pose()), new Matrix4f(event.getProjectionMatrix()), camera.getPosition(),
            new Vec3(-left.x, -left.y, -left.z), new Vec3(up.x, up.y, up.z), minecraft.gameRenderer.getDepthFar() * 0.9);
        try {
            if (ShaderPacks.active()) {
                for (int i = 0; i < sights.size() && GlowAtlas.ready(); i++) {
                    packed(sights.get(i), starOf(sights, i), i == 0, ProximaCmeAfter.gate(sights, i), look, view, camera, level);
                }
                return;
            }
            ProximaCosmos.settleBlend();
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
                    // 2026-12-18 (Fable, C3, round 4): the mass coming in and falling (held in the gate it is the gate's: gate()), the clean blast
                    mass(view, sight, ProximaCmeAfter.gate(sights, i));
                    blast(program, view, sight, level);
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
        float left = 1.0F - (float) ProximaCmePlan.smooth(sights.get(0).t() / 140.0);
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
        // (its folded plates reach out to half its size, the heat's glow to three quarters; round 4 review: while it holds the mass, as far as the
        // mass's corona haze (4.5 of its radii) or its tail reaches, so that the far plane cuts neither)
        double reach = 0.8;
        if (t >= at.CATCH && t < at.PILLAR) {
            double r = heldRadius(at, t) * RING_OF;
            reach = Math.max(reach, ProximaCmeShapes.helixReach(heldTail(at, t)) * r);
        }
        double k = Math.min(1.0, v.far() * 0.9 / Math.max(1.0, centre.length() + size * reach));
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
        // 2026-12-18 (Fable, C3, round 5): the helix it holds is all light now (no solid ball to draw black on a card's light), wound in its ring
        boolean held = t >= at.CATCH && t < at.PILLAR;
        if (part == COVER_ONLY) {
            return;
        }
        spaceAdditive();
        // the disc as SA-04A's (in over its 0.25 s once the mass is caught), going as the gate folds up
        double disc = ProximaCmePlan.smooth((t - at.CATCH) / 5.0) * g.open() * g.keep();
        ProximaCmeShapes.gateLight(space, f.pass(), g, seams, heat, at.gateHold(t), disc);
        if (held) {
            // (in the gate's own units, so on its card too: there it stays inside the card's 2.4 ring radii, its haze 1.7 at most)
            double r = heldRadius(at, t) * RING_OF;
            double coil = ProximaCmeShapes.woundCoil(t - at.CATCH);
            ProximaCmeShapes.helix(space, f.pass(), plan.starDirection().scale(r * (1.0 - coil)), woundWay(plan, t, coil), r, phase(at, t), heldBright(at, t),
                heldTail(at, t), coil, sight.left());
        }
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
     * The ring of light off the gate as it vents (its shock wave is {@link #shockWave}'s). 2026-12-18 (Fable, C3, round 4): the beam from the star
     * that it drew too is gone: the mass comes in instead ({@link #mass}, then {@link #gate} holds it).
     */
    private static void gateLights(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, Look look) {
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        ProximaCmeClock at = plan.at;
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

    // ---- The mass. -------------------------------------------------------------------------------------------------------------

    /** A unit vector square to {@code way}. */
    private static Vec3 across(Vec3 way) {
        return way.cross(Math.abs(way.y) < 0.9 ? UP : new Vec3(1.0, 0.0, 0.0)).normalize();
    }

    /**
     * 2026-12-18 (Fable, C3, round 4): where the mass is at the plan's tick {@code t}, in the world: over the last {@link #MASS_ARRIVES} ticks before
     * the gate catches it coming in from the star ({@link ProximaCmePlan#starDirection}, from far past the far plane: a point of light that grows),
     * in the gate's ring from CATCH to PILLAR, then falling from it toward the mark on the plan's {@link ProximaCmePlan#pillarFill} (slow, then
     * faster), its front reaching the ground at the impact. Public for the film's cameras and the HUD.
     */
    public static Vec3 massCentre(ProximaCmePlan plan, double t) {
        ProximaCmeClock at = plan.at;
        Vec3 gate = plan.gatePosition();
        if (t < at.CATCH) {
            double away = STREAK * plan.gateRadius() / RING_OF * (1.0 - ProximaCmePlan.ramp(t, at.CATCH - MASS_ARRIVES, at.CATCH));
            return gate.add(plan.starDirection().scale(away));
        }
        if (t < at.PILLAR) {
            return gate;
        }
        return gate.add(plan.pillarDirection().scale(fallLength(plan) * plan.pillarFill(t)));
    }

    /**
     * The helix's radius in blocks at {@code t} (2026-12-18, round 5): coming in HELIX_IN of the gate's ring, wound in it as {@link #heldRadius},
     * then from PILLAR opening from HELIX_LEAVES to HELIX_LANDS of it as it falls (ProximaCmeShapes). Its front is a radius ahead of the middle.
     */
    public static double massRadius(ProximaCmePlan plan, double t) {
        ProximaCmeClock at = plan.at;
        if (t < at.CATCH) {
            return plan.gateRadius() * ProximaCmeShapes.HELIX_IN;
        }
        if (t < at.PILLAR) {
            return plan.gateRadius() * heldRadius(at, t);
        }
        return plan.gateRadius() * Mth.lerp(plan.pillarFill(t), ProximaCmeShapes.HELIX_LEAVES, ProximaCmeShapes.HELIX_LANDS);
    }

    /** How far the helix's middle falls: to half its landing radius over the mark, so that its front is in the ground at the impact. */
    private static double fallLength(ProximaCmePlan plan) {
        return Math.max(0.0, plan.pillarLength() - 0.5 * ProximaCmeShapes.HELIX_LANDS * plan.gateRadius());
    }

    /**
     * The clock its surface and its field loops turn by: the plan's seconds, and while the gate holds it more (its loops straining faster as the
     * load rises), counted up smoothly so that nothing jumps.
     */
    private static double phase(ProximaCmeClock at, double t) {
        double held = Math.min(t, at.PILLAR) - at.CATCH;
        if (held <= 0.0) {
            return t / 20.0;
        }
        double rise = Math.max(1.0, at.SHOCK - at.CATCH);
        double load = held <= rise ? held * held / (2.0 * rise) : rise * 0.5 + held - rise;
        return (t + 0.8 * load) / 20.0;
    }

    /**
     * Held in the ring (2026-12-18, round 5): its radius in ring radii, winding in from HELIX_IN over WIND_IN ticks, then tightening as the load
     * rises (ProximaCmeShapes.woundRadius, as in orbit) and throbbing a little (3 %); always inside the plates' inner edge.
     */
    private static double heldRadius(ProximaCmeClock at, double t) {
        double hold = at.gateHold(t);
        return ProximaCmeShapes.woundRadius(hold, t - at.CATCH) * (1.0 - 0.03 * hold * (0.5 + 0.5 * Math.sin(t / 20.0 * 11.0)));
    }

    /** Held: boiling brighter as the load rises (1.8 when it leaves, where the fall goes on). */
    private static double heldBright(ProximaCmeClock at, double t) {
        return 1.1 + 0.7 * at.gateHold(t);
    }

    /** Held: its length drawn in as it winds into the ring (what is left only matters while it is not yet wound). */
    private static double heldTail(ProximaCmeClock at, double t) {
        return Mth.lerp(ProximaCmeShapes.woundCoil(t - at.CATCH), TAIL_CAUGHT, 0.2);
    }

    /** Held: the way it flies, turned from the way it came in to the way it will fall, between the shock wave and the gate letting it go. */
    private static Vec3 heldWay(ProximaCmePlan plan, double t) {
        double k = ProximaCmePlan.smooth((t - plan.at.SHOCK) / Math.max(1.0, plan.at.PILLAR - plan.at.SHOCK));
        Vec3 way = plan.starDirection().scale(-(1.0 - k)).add(plan.pillarDirection().scale(k));
        return way.lengthSqr() < 1.0E-6 ? plan.pillarDirection() : way.normalize();
    }

    /**
     * 2026-12-18 (Fable, round 5 review P-R5): how much of its full length (ProximaCmeShapes.HELIX_LEN radii) it has falling: half, 2.5 radii.
     * At full length its back stayed one radius under the gate for most of the fall, one long tapering column from the gate to its head.
     */
    // (2026-12-19, Fable, after the first run: 0.5 left about one turn in the air, a knot; 0.7 is three turns of the drill, still a body
    // that tapers to nothing and not a column)
    private static final double TAIL_FALLING = 0.7;

    /** From PILLAR: how far it is still wound (1 at PILLAR, 0 once it has unwound out of the far face, UNWIND ticks later). */
    private static double unwound(ProximaCmeClock at, double t) {
        return 1.0 - ProximaCmePlan.smooth((t - at.PILLAR) / ProximaCmeShapes.UNWIND);
    }

    /**
     * 2026-12-18 (Fable, round 5 review P-R4): its white head as it is drawn (ProximaCmeShapes.helix: 0.95 of its radius ahead of the middle,
     * times how far unwound): in the gate's middle while held and as it starts to unwind at PILLAR, then ahead of the middle along the fall.
     * For the film's turn and hush, which aim at it (they jumped half a ring radius at PILLAR when they took a whole radius ahead at once).
     */
    public static Vec3 massHead(ProximaCmePlan plan, double t) {
        ProximaCmeClock at = plan.at;
        Vec3 centre = massCentre(plan, t);
        if (t < at.PILLAR) {
            return centre;
        }
        double size = massRadius(plan, t);
        double coil = t < at.IMPACT ? unwound(at, t) : 0.0;
        double r = Mth.lerp(coil, size, plan.gateRadius() * heldRadius(at, at.PILLAR - 0.001));
        return centre.add(plan.pillarDirection().scale(0.95 * r * (1.0 - coil)));
    }

    /**
     * 2026-12-18 (Fable, round 5 review P-R2): the axis it is drawn round while held. Wound ({@code coil} 1) it lies in the ring's own plane,
     * square to the gate's facing (pillarDirection), as the orbit gate winds it square to GATE_FACING: on {@link #heldWay} alone it stood 29
     * degrees out of the ring from the catch to the shock wave, its sparks onto the plates' inner edge. Only what is not yet wound keeps the
     * way it came in (continuous at CATCH, coil 0, and at PILLAR, where heldWay is the facing already).
     */
    private static Vec3 woundWay(ProximaCmePlan plan, double t, double coil) {
        Vec3 way = heldWay(plan, t).lerp(plan.pillarDirection(), Math.max(0.0, Math.min(1.0, coil)));
        return way.lengthSqr() < 1.0E-6 ? plan.pillarDirection() : way.normalize();
    }

    /**
     * The helix as it is drawn this frame, in the world: its middle and radius, the way it flies, how much of its length, how bright, how strongly,
     * how far wound into a ring (2026-12-18, round 5: ProximaCmeShapes.helix), whether its head glows (not any more after the impact, while the
     * rest of it runs into the blast) and its white-hot bow (the fall's last third).
     */
    private record MassLook(Vec3 centre, double size, Vec3 way, double tail, double bright, float alpha, double coil, boolean solid, double bow) {
    }

    /**
     * The mass this frame, or null: coming in and falling; held in the ring too if {@code held} (else that is the gate's: {@link #gate}).
     * {@code gate}: whether this strike shows its gate ({@link ProximaCmeAfter#gate}); if not (a newer strike of the same caster hides it), the
     * mass does not come in at an empty spot in the sky either, and is seen only as it falls (round 4 review).
     */
    @Nullable
    private static MassLook massLook(ProximaCmeAfter.Sight sight, boolean held, boolean gate) {
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        ProximaCmeClock at = plan.at;
        Vec3 centre = massCentre(plan, t);
        double size = massRadius(plan, t);
        if (t < at.PILLAR && !gate) {
            return null;
        }
        if (t >= at.CATCH - MASS_ARRIVES && t < at.CATCH) {
            // (round 5: its middle a radius further out, so that its head, a radius ahead of it, reaches the ring's plane at CATCH)
            float in = (float) ProximaCmePlan.smooth((t - at.CATCH + MASS_ARRIVES) / 6.0);
            return new MassLook(centre.add(plan.starDirection().scale(size)), size, plan.starDirection().scale(-1.0), inTail(at, t), 1.6, in * sight.left(), 0.0,
                true, 0.0);
        }
        if (t >= at.CATCH && t < at.PILLAR) {
            // wound into the ring: pulled in from a radius before its plane as it winds (as gate() draws it in the gate's units)
            double coil = ProximaCmeShapes.woundCoil(t - at.CATCH);
            return held ? new MassLook(centre.add(plan.starDirection().scale(size * (1.0 - coil))), size, woundWay(plan, t, coil), heldTail(at, t),
                heldBright(at, t), sight.left(), coil, true, 0.0) : null;
        }
        Vec3 down = plan.pillarDirection();
        if (t >= at.PILLAR && t < at.IMPACT) {
            // round 5: it unwinds out of the far face over UNWIND ticks, from the radius it was wound at to HELIX_LEAVES, then opens as it falls;
            // never longer than the way it has come, so that nothing of it sticks out of the back of the ring
            double coil = unwound(at, t);
            double r = Mth.lerp(coil, size, plan.gateRadius() * heldRadius(at, at.PILLAR - 0.001));
            double gone = fallLength(plan) * plan.pillarFill(t);
            // (review P-R5: no longer than TAIL_FALLING of its full length once out of the gate: a short body of energy, not a column from the gate)
            double tail = Math.max(0.1, Math.min(TAIL_FALLING, gone / (ProximaCmeShapes.HELIX_LEN * r)));
            double k = ProximaCmePlan.ramp(t, at.PILLAR, at.IMPACT);
            return new MassLook(centre, r, down, tail, 1.8 + 0.3 * k, sight.left(), coil, true, ProximaCmePlan.smooth((k - 0.6) / 0.25));
        }
        if (t >= at.IMPACT && t < at.IMPACT + MASS_GONE) {
            double k = ProximaCmePlan.smooth((t - at.IMPACT) / MASS_GONE);
            // (from the length it had at the impact, so that nothing jumps)
            double tail = Math.min(TAIL_FALLING, fallLength(plan) / (ProximaCmeShapes.HELIX_LEN * size));
            return new MassLook(centre, size, down, tail * (1.0 - k), 2.1, (float) (1.0 - k) * sight.left(), 0.0, false, 0.0);
        }
        return null;
    }

    /**
     * 2026-12-18 (Fable, C3, round 4; round 5: the helix): coming in from the star and falling from the gate onto the mark, drawn with
     * proxima_space in blocks round the camera: {@link ProximaCmeShapes#helix} (the one model), pulled in toward the camera as a whole when the far
     * plane is nearer than it (the same on screen), and in the fall's last third a white-hot bow at its front.
     */
    private static void mass(View v, ProximaCmeAfter.Sight sight, boolean gate) {
        ShaderInstance space = ProximaCosmos.shader();
        MassLook m = space == null ? null : massLook(sight, false, gate);
        if (m == null || m.alpha() <= 0.002F) {
            return;
        }
        Vec3 rel = m.centre().subtract(v.eye());
        // (round 4 review: pulled in by its whole reach, ahead of it and back along its way, so that the far plane cuts nothing of it off)
        double back = (0.2 + ProximaCmeShapes.HELIX_LEN * m.tail()) * m.size();
        double reach = Math.max(rel.length() + 1.5 * m.size(), rel.subtract(m.way().scale(back)).length());
        double k = Math.min(1.0, v.far() * 0.9 / Math.max(1.0, reach));
        Vec3 c = rel.scale(k);
        double s = m.size() * k;
        ProximaCosmos.Pass p = pass(v, Vec3.ZERO);
        double phase = phase(sight.plan().at, sight.t());
        spaceAdditive();
        // (after the impact its head is gone into the blast: dimmer while the rest of it runs in)
        ProximaCmeShapes.helix(space, p, c, m.way(), s, phase, m.solid() ? m.bright() : 0.6 * m.bright(), m.tail(), m.coil(), m.alpha());
        if (m.bow() > 0.01) {
            bow(space, p, c, m.way(), s, m.bow() * m.alpha());
        }
    }

    /** Ours on the model: the air it rams white-hot at its front, three arcs of light hugging it and a glow ahead of it. */
    private static void bow(ShaderInstance space, ProximaCosmos.Pass p, Vec3 c, Vec3 way, double size, double strength) {
        Vec3 u = across(way);
        Vec3 w = way.cross(u).normalize();
        double[] ahead = {0.97, 0.8, 0.5};
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int i = 0; i < ahead.length; i++) {
            double r = Math.sqrt(1.0 - ahead[i] * ahead[i]) * 1.14 * size;
            ProximaCosmos.band(b, p, ProximaCosmos.circle(c.add(way.scale(ahead[i] * 1.14 * size)), u, w, r, 64), size * (0.09 + 0.05 * i), 0xFFF2E6,
                (float) (strength * (0.9 - 0.2 * i)), 1.0 / size);
        }
        ProximaCosmos.set(space, p, ProximaCosmos.BAND, 2.2F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
        b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        ProximaCosmos.glow(b, p, c.add(way.scale(size * 1.15)), size * 2.4, 0xFFFFFF, (float) (0.6 * strength));
        ProximaCosmos.set(space, p, ProximaCosmos.GLOW, 1.6F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(space, p, b);
    }

    // ---- The clean blast. ------------------------------------------------------------------------------------------------------

    /** How long after the impact anything of the blast is drawn here (the ground's glow is the last to go). */
    private static final double BLAST_LASTS = 420.0;

    /** How strong the shock wall is at radius {@code wr}: weaker as it runs out (SA-04A's), gone by the scorch's edge. */
    private static double waveShown(ProximaCmeAfter.Sight sight, double wr) {
        ProximaCmePlan plan = sight.plan();
        double bowl = plan.params.bowlRadius();
        double scorch = plan.params.scorchRadius();
        double out = Mth.clamp((wr - bowl) / Math.max(1.0, scorch - bowl), 0.0, 1.0);
        return wr <= 0.0 ? 0.0 : (1.0 - 0.55 * out) * (1.0 - ProximaCmePlan.smooth((wr - scorch + 30.0) / 30.0)) * sight.left();
    }

    /**
     * 2026-12-18 (Fable, C3, round 4; Adam: "i dont like the explosion vfx, too much smoke", his pick "Clean blast like SA-04A"): the dome, the
     * ground glowing behind the wall, the wall itself and the aurora curtains. SA-04A's blast (ProximaFx: the white point at ground zero, its shock
     * wall white-hot at the foot and crimson up its lower half, a burning band behind it) is drawn with the comet's glow shapes; this one is
     * bigger and drawn with our own shader, the same parts in the same colours.
     */
    private static void blast(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, ClientLevel level) {
        double since = sight.since();
        if (since < 0.0 || since > BLAST_LASTS) {
            return;
        }
        dome(program, v, sight, since);
        hotLand(program, v, sight, level, since);
        wall(program, v, sight, level);
        curtains(program, v, sight, level, since);
    }

    /** The dome's radius {@code since} the impact: to the bowl's in {@link #DOME_SWELLS} ticks, a little more as it bursts. */
    private static double domeRadius(ProximaCmePlan plan, double since) {
        return plan.params.bowlRadius() * (0.12 + 0.88 * out3(since / DOME_SWELLS) + 0.2 * ProximaCmePlan.smooth((since - DOME_SWELLS) / 8.0));
    }

    /** Whole while it swells, bursting (thinning to its rim and gone) over the next eight ticks, as the wall leaves it. */
    private static double domeShown(double since) {
        return since < 0.0 ? 0.0 : 1.0 - ProximaCmePlan.smooth((since - DOME_SWELLS + 1.0) / 7.0);
    }

    /** The white-hot dome swelling at the mark, a little flattened, until it bursts into the wall. */
    private static void dome(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, double since) {
        float shown = (float) (domeShown(since) * sight.left());
        if (shown < 0.004F) {
            return;
        }
        ProximaCmePlan plan = sight.plan();
        double r = domeRadius(plan, since);
        Vec3 rel = plan.target.subtract(v.eye());
        Matrix4f model = new Matrix4f().translate((float) rel.x, (float) rel.y, (float) rel.z).scale((float) r, (float) (r * 0.8), (float) r);
        additive();
        set(program, DOME, model, v.far() * 0.95, shown, (float) (since / DOME_SWELLS), 0.0F, 0.0F);
        ProximaCosmos.draw(program, pass(v, Vec3.ZERO), shellMesh());
    }

    /** How far out the ground glows: under the dome, then behind the wall as it runs out, to a little past the char. */
    private static double hotReach(ProximaCmePlan plan, double since) {
        return Math.min(plan.params.charRadius() * 1.1, Math.max(domeRadius(plan, since), plan.waveRadius(plan.at.IMPACT + since)));
    }

    /**
     * The ground glowing behind the wall: the bowl white-hot cooling to orange and fading over some ten seconds, the char round it dull red,
     * fading sooner. Rings on the land as this client has it, half a block over it. Light only: where the game has not rebuilt the carved land
     * yet it lies on the old ground.
     */
    private static void hotLand(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, ClientLevel level, double since) {
        ProximaCmePlan plan = sight.plan();
        float strength = (float) (ProximaCmePlan.smooth(since / 3.0) * (1.0 - ProximaCmePlan.smooth((since - BLAST_LASTS + 80.0) / 80.0)) * sight.left());
        double reach = hotReach(plan, since);
        if (strength < 0.004F || reach < 2.0) {
            return;
        }
        double bowl = plan.params.bowlRadius();
        double cx = plan.target.x - v.eye().x;
        double cz = plan.target.z - v.eye().z;
        double ey = v.eye().y;
        int rings = 10;
        double[] low = FOOT_IN;
        double[] high = FOOT_OUT;
        sample(level, plan.target.x, plan.target.z, 1.0, plan.target.y, low);
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        for (int ring = 0; ring < rings; ring++) {
            double r0 = reach * ring / rings;
            double r1 = reach * (ring + 1) / rings;
            sample(level, plan.target.x, plan.target.z, r1, plan.target.y, high);
            for (int i = 0; i < AROUND; i += 4) {
                int j = (i + 4) % AROUND;
                ground(b, cx, cz, ey, r0, i, low[i], bowl);
                ground(b, cx, cz, ey, r0, i + 4, low[j], bowl);
                ground(b, cx, cz, ey, r1, i + 4, high[j], bowl);
                ground(b, cx, cz, ey, r1, i, high[i], bowl);
            }
            double[] swap = low;
            low = high;
            high = swap;
        }
        additive();
        set(program, HOT_LAND, IDENTITY, v.far() * 0.95, strength, (float) (since / 20.0), (float) (plan.params.charRadius() / bowl),
            (float) (reach / bowl));
        ProximaCosmos.draw(program, pass(v, Vec3.ZERO), b);
    }

    /** A corner of the ground's glow: uv is the place from the mark in bowl radii (so its pattern stays on the land as the camera moves). */
    private static void ground(BufferBuilder b, double cx, double cz, double ey, double r, int i, double land, double bowl) {
        double x = COS[i] * r;
        double z = SIN[i] * r;
        put(b, cx + x, land + 0.5 - ey, cz + z, (float) (x / bowl), (float) (z / bowl));
    }

    /**
     * The shock wall, SA-04A's look, bigger: a thin sheet standing round the mark on {@link ProximaCmePlan#waveRadius} (the radius the server burns
     * the land on), {@link ProximaCmePlan#waveHeight} tall, leaning a little outward, white-hot at its foot with a bright line along the land,
     * crimson-pink up its lower half, fading out at its ragged crest; light only, no smoke. Behind it the glowing band on the ground, 40 blocks wide.
     */
    private static void wall(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, ClientLevel level) {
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
        additive();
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
        set(program, BURN, IDENTITY, far, (float) (1.2 * shown), 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, pass, b);
        // the wall: its foot 8 blocks under the land all round, its top 1.06 times as far out
        b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        double top = wr * 1.06;
        float under = (float) (8.0 / (wh + 8.0));
        for (int i = 0; i < AROUND; i++) {
            int j = (i + 1) % AROUND;
            float u0 = (float) i / AROUND;
            float u1 = (i + 1.0F) / AROUND;
            put(b, cx + COS[i] * wr, FOOT[i] - 8.0 - ey, cz + SIN[i] * wr, u0, 0.0F);
            put(b, cx + COS[i + 1] * wr, FOOT[j] - 8.0 - ey, cz + SIN[i + 1] * wr, u1, 0.0F);
            put(b, cx + COS[i + 1] * top, FOOT[j] + wh - ey, cz + SIN[i + 1] * top, u1, 1.0F);
            put(b, cx + COS[i] * top, FOOT[i] + wh - ey, cz + SIN[i] * top, u0, 1.0F);
        }
        set(program, WALL, IDENTITY, far, (float) shown, under, 0.0F, 0.0F);
        ProximaCosmos.draw(program, pass, b);
    }

    /** When the wall passes {@code r} blocks from the mark ({@link ProximaCmePlan#waveRadius} turned round); the impact's tick inside the bowl. */
    private static double passes(ProximaCmePlan plan, double r) {
        double bowl = plan.params.bowlRadius();
        double f = Mth.clamp((r - bowl) / Math.max(1.0, plan.params.scorchRadius() - bowl), 0.0, 1.0);
        return plan.at.IMPACT + ProximaCmePlan.WAVE_DELAY + (1.0 - Math.pow(1.0 - f, 2.0 / 3.0)) * ProximaCmePlan.WAVE_TICKS;
    }

    /** One aurora curtain, the same every frame for one strike: how far out, which way, how long, how tall, its own sway. */
    private record Curtain(double r, double angle, double length, double height, double phase) {
    }

    private static Curtain curtain(ProximaCmePlan plan, int i) {
        java.util.SplittableRandom random = new java.util.SplittableRandom(plan.seed * 31L + i * 0x9E3779B97F4A7C15L);
        double bowl = plan.params.bowlRadius();
        double scorch = plan.params.scorchRadius();
        double tall = 260.0 * Mth.clamp(Math.sqrt(plan.params.power()), 0.7, 1.6);
        double r = bowl * 1.1 + (scorch * 0.95 - bowl * 1.1) * Math.sqrt(random.nextDouble());
        return new Curtain(r, random.nextDouble() * Math.PI * 2.0, 70.0 + 110.0 * random.nextDouble(), tall * (0.6 + 0.6 * random.nextDouble()),
            random.nextDouble() * 10.0);
    }

    /** How strongly curtain {@code c} shows at {@code t}: rising as the wall passes it, strongest a second or two after, gone over some ten seconds. */
    private static double curtainShown(ProximaCmePlan plan, Curtain c, double t) {
        double age = t - passes(plan, c.r());
        return age <= 0.0 ? 0.0 : ProximaCmePlan.smooth(age / 30.0) * (1.0 - ProximaCmePlan.smooth((age - 30.0) / 170.0));
    }

    /** Curtain {@code c}'s foot at {@code q} (0 to 1 along it) at {@code seconds}: it sways in and out along its arc. */
    private static Vec3 curtainFoot(ProximaCmePlan plan, Curtain c, double q, double seconds, ClientLevel level) {
        double along = (q - 0.5) * c.length();
        double angle = c.angle() + along / c.r();
        double r = c.r() + 6.0 * Math.sin(seconds * 0.8 + q * 5.0 + c.phase()) + 4.0 * Math.sin(seconds * 1.7 + q * 11.0) + 10.0 * Math.sin(q * 3.0 + c.phase());
        double x = plan.target.x + Math.cos(angle) * r;
        double z = plan.target.z + Math.sin(angle) * r;
        return new Vec3(x, landAt(level, x, z, plan.target.y), z);
    }

    /** Curtain {@code c}'s height at {@code q}: rippling along it, and rising as it comes. */
    private static double curtainHeight(Curtain c, double q, double seconds, double shown) {
        return c.height() * (0.75 + 0.25 * Math.sin(q * 4.0 + c.phase() + seconds * 0.5)) * (0.4 + 0.6 * shown);
    }

    /**
     * The CME's own (SA-04A has none): green and pink aurora curtains rising where the wall has passed, thin sheets standing on the land and
     * swaying, a few hundred blocks tall: the plasma's magnetic storm lighting the air, not fire.
     */
    private static void curtains(ShaderInstance program, View v, ProximaCmeAfter.Sight sight, ClientLevel level, double since) {
        ProximaCmePlan plan = sight.plan();
        double t = sight.t();
        if (since < ProximaCmePlan.WAVE_DELAY) {
            return;
        }
        BufferBuilder b = ProximaCosmos.begin(VertexFormat.Mode.QUADS);
        Vec3 eye = v.eye();
        for (int i = 0; i < CURTAINS; i++) {
            Curtain c = curtain(plan, i);
            double shown = curtainShown(plan, c, t) * sight.left();
            // (2026-12-18, round 4, first run: gone near the camera; one it stood beside or flew through was a flat slab of light across the picture)
            Vec3 middle = curtainFoot(plan, c, 0.5, seconds, level).subtract(eye);
            shown *= ProximaCmePlan.smooth((Math.hypot(middle.x, middle.z) - c.length() * 0.6 - 40.0) / 160.0);
            if (shown < 0.01) {
                continue;
            }
            int grey = Mth.clamp((int) Math.round(shown * 255.0), 0, 255);
            int rgb = grey << 16 | grey << 8 | grey;
            Vec3 last = null;
            double lastHigh = 0.0;
            for (int k = 0; k <= CURTAIN_POINTS; k++) {
                double q = (double) k / CURTAIN_POINTS;
                Vec3 foot = curtainFoot(plan, c, q, seconds, level).subtract(eye);
                double high = curtainHeight(c, q, seconds, shown);
                if (last != null) {
                    float u0 = (float) (i + (k - 1.0) / CURTAIN_POINTS);
                    float u1 = (float) (i + q);
                    put(b, last.x, last.y + 4.0, last.z, u0, 0.0F, rgb);
                    put(b, foot.x, foot.y + 4.0, foot.z, u1, 0.0F, rgb);
                    put(b, foot.x, foot.y + 4.0 + high, foot.z, u1, 1.0F, rgb);
                    put(b, last.x, last.y + 4.0 + lastHigh, last.z, u0, 1.0F, rgb);
                }
                last = foot;
                lastHigh = high;
            }
        }
        // (always built and handed on: with no curtain up the batch is empty and draw() draws nothing)
        additive();
        set(program, AURORA, IDENTITY, v.far() * 0.95, 1.0F, 0.0F, 0.0F, 0.0F);
        ProximaCosmos.draw(program, pass(v, Vec3.ZERO), b);
    }

    /** The land's height at (x, z) as this client has it, {@code fallback} where it isn't loaded. */
    private static double landAt(ClientLevel level, double x, double z, double fallback) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        if (!level.hasChunk(bx >> 4, bz >> 4)) {
            return fallback;
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
        return top > level.getMinBuildHeight() ? top : fallback;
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
        b.vertex((float) x, (float) y, (float) z).uv(u, v).color((rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, 1.0F)
            .normal(0.0F, 1.0F, 0.0F).endVertex();
    }

    // ---- With a shader pack: the glow shapes in the world pass. ------------------------------------------------------------

    /**
     * The shock wave and its ring, the mass and the blast from the comet's painted glow shapes, which a pack draws with the world's depth: plain
     * bands of light whose brightness runs across them. {@code gate}: whether this strike shows its gate ({@link ProximaCmeAfter#gate}).
     */
    private static void packed(ProximaCmeAfter.Sight sight, @Nullable ProximaCmeAfter.Sight star, boolean carded, boolean gate, Look look, View v, Camera camera,
                               ClientLevel level) {
        BufferBuilder out = GLOW_BUILDER;
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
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
        // 2026-12-18 (Fable, C3, round 4): the mass held in the ring is on the gate's card when there is one (gate() draws it there)
        packedMass(batch, sight, gate && look.open() && (!carded || gateCard == null), gate);
        packedBlast(batch, sight, level);
        // the quads are camera-relative; in 1.20.1 the camera's turn is only in the event's PoseStack (the shared model-view is back to
        // identity after the particles), so it is put on the model-view for this draw, as CometRenderer and MoonRenderer do for theirs
        com.mojang.blaze3d.vertex.PoseStack turn = RenderSystem.getModelViewStack();
        turn.pushPose();
        turn.mulPoseMatrix(v.view());
        RenderSystem.applyModelViewMatrix();
        try {
            HalleyRenderTypes.PACK_GLOW.end(out, RenderSystem.getVertexSorting());
        } finally {
            turn.popPose();
            RenderSystem.applyModelViewMatrix();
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
        BufferBuilder scratch = SCRATCH_BUILDER;
        scratch.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
        Vec3[][] seams = ProximaCosmos.gatePlates(scratch, g, ProximaCosmos.GATE_PLATE);
        BufferBuilder.RenderedBuffer thrown = scratch.endOrDiscardIfEmpty();
        if (thrown != null) {
            thrown.release();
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

    /** The ring of light off the gate as it vents, as {@link #gateLights} draws it, in glow shapes (2026-12-18, C3, round 4: no beam into it any more). */
    private static void packedGate(GlowBatch batch, ProximaCmeAfter.Sight sight, Look look, View v) {
        double t = sight.t();
        ProximaCmePlan plan = sight.plan();
        ProximaCmeClock at = plan.at;
        Vec3 rel = plan.gatePosition().subtract(v.eye());
        double d = Math.max(1.0, rel.length());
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

    /**
     * 2026-12-18 (Fable, C3, round 4): the mass as {@link #mass} draws it (and held in the ring, if {@code held}: where the gate has no card), in glow
     * shapes (round 5: the helix's three ribbons as strips, its white head and pink haze as glows, wound in the ring while held), its bow in the
     * fall's last third.
     */
    private static void packedMass(GlowBatch batch, ProximaCmeAfter.Sight sight, boolean held, boolean gate) {
        MassLook m = massLook(sight, held, gate);
        if (m == null || m.alpha() <= 0.003F) {
            return;
        }
        // 2026-12-18 (Fable, C3, round 5): the same helix as ProximaCmeShapes.helix draws (its three ribbons from the same points), as strips,
        // its head as glows, the haze no wider than 2.4 of its radii (a billboard's size is half its width)
        Vec3 c = m.centre();
        double size = m.size();
        float a = m.alpha();
        float hot = (float) Math.min(1.0, 0.5 * m.bright());
        double phase = phase(sight.plan().at, sight.t());
        Vec3[] points = ProximaCmeShapes.helixPoints();
        double[] half = new double[points.length];
        float[] lit = new float[points.length];
        for (int i = 0; i < 3; i++) {
            ProximaCmeShapes.helixRibbon(c, m.way(), size, phase, m.tail(), m.coil(), i, points, half, lit);
            int rgb = ProximaCmeShapes.helixRgb(i);
            for (int s = 0; s + 1 < points.length; s++) {
                strip(batch, points[s], points[s + 1], half[s], half[s + 1], TRIANGLE_AT, TRIANGLE, rgb, 0.9F * a * 0.5F * (lit[s] + lit[s + 1]));
            }
        }
        Vec3 head = c.add(m.way().scale(0.95 * size * (1.0 - m.coil())));
        batch.billboard(head, size * 0.35, Shapes.GLOW, 0, 0xFFFFFF, a * (m.solid() ? hot : 0.5F * hot), 0.0);
        batch.billboard(head, size * 0.7, Shapes.GLOW, 0, 0xFFD8EA, 0.5F * a, 0.0);
        batch.billboard(c.lerp(head, 0.5), size * 1.2, Shapes.GLOW, Shapes.HAZE, ProximaCmeShapes.HELIX_PINK, 0.2F * a, 0.0);
        if (m.bow() > 0.01) {
            batch.billboard(c.add(m.way().scale(size * 1.1)), size * 1.6, Shapes.GLOW, 0, 0xFFFFFF, (float) (0.8 * m.bow()) * a, 0.0);
        }
    }

    /**
     * 2026-12-18 (Fable, C3, round 4): the clean blast as {@link #blast} draws it, in glow shapes: the dome, the ground glowing behind the wall,
     * the wall (white-hot foot, crimson-pink up its lower half, nothing at its crest) with its band, and the aurora curtains.
     */
    private static void packedBlast(GlowBatch batch, ProximaCmeAfter.Sight sight, ClientLevel level) {
        ProximaCmePlan plan = sight.plan();
        double t = sight.t();
        double since = sight.since();
        if (since < 0.0 || since > BLAST_LASTS) {
            return;
        }
        Vec3 mark = plan.target;
        double bowl = plan.params.bowlRadius();
        float dome = (float) (domeShown(since) * sight.left());
        if (dome > 0.004F) {
            double r = domeRadius(plan, since);
            batch.billboard(mark.add(0.0, r * 0.3, 0.0), r * 1.1, Shapes.GLOW, 0, 0xFFF4EA, dome, 0.0);
            batch.billboard(mark.add(0.0, r * 0.3, 0.0), r * 1.3, Shapes.RING, 0, 0xFF8A70, 0.7F * dome, 0.0);
        }
        // the ground: the bowl white-hot to orange, the char dull red, fading
        double reach = hotReach(plan, since);
        float glow = (float) (ProximaCmePlan.smooth(since / 3.0) * (1.0 - ProximaCmePlan.smooth((since - BLAST_LASTS + 80.0) / 80.0)) * sight.left());
        if (glow > 0.004F && reach > 2.0) {
            double cool = Math.exp(-since / 60.0);
            int molten = cool > 0.5 ? 0xFFE8C8 : 0xFF8A30;
            float inBowl = (float) (glow * Math.exp(-since / 180.0));
            float inChar = (float) (0.6 * glow * Math.exp(-since / 100.0));
            double charR = Math.min(reach, plan.params.charRadius());
            double bowlR = Math.min(reach, bowl);
            sample(level, mark.x, mark.z, bowlR, mark.y, FOOT_IN);
            sample(level, mark.x, mark.z, charR, mark.y, FOOT_OUT);
            for (int i = 0; i < AROUND; i += 4) {
                int j = (i + 4) % AROUND;
                Vec3 b0 = new Vec3(mark.x + COS[i] * bowlR, FOOT_IN[i] + 0.5, mark.z + SIN[i] * bowlR);
                Vec3 b1 = new Vec3(mark.x + COS[i + 4] * bowlR, FOOT_IN[j] + 0.5, mark.z + SIN[i + 4] * bowlR);
                Vec3 middle = new Vec3(mark.x, landAt(level, mark.x, mark.z, mark.y) + 0.5, mark.z);
                batch.corner(middle, molten, inBowl);
                batch.corner(middle, molten, inBowl);
                batch.corner(b1, molten, 0.6F * inBowl);
                batch.corner(b0, molten, 0.6F * inBowl);
                if (charR > bowlR + 1.0) {
                    Vec3 c0 = new Vec3(mark.x + COS[i] * charR, FOOT_OUT[i] + 0.5, mark.z + SIN[i] * charR);
                    Vec3 c1 = new Vec3(mark.x + COS[i + 4] * charR, FOOT_OUT[j] + 0.5, mark.z + SIN[i + 4] * charR);
                    batch.corner(b0, 0xB01A08, inChar);
                    batch.corner(b1, 0xB01A08, inChar);
                    batch.corner(c1, 0xB01A08, 0.0F);
                    batch.corner(c0, 0xB01A08, 0.0F);
                }
            }
        }
        // the wall and its band
        double wr = plan.waveRadius(t);
        double shown = waveShown(sight, wr);
        if (shown >= 0.004) {
            double wh = plan.waveHeight(wr);
            feet(level, plan, wr);
            double inner = Math.max(1.0, wr - BAND_HALF);
            // (round 4 review: the band lies behind the wall, as SA-04A's; ahead of it only 2 blocks, so the land it has not reached stays dark)
            double outer = wr + 2.0;
            float s = (float) shown;
            for (int i = 0; i < AROUND; i++) {
                int j = (i + 1) % AROUND;
                Vec3 a = new Vec3(mark.x + COS[i] * wr, FOOT[i] - 2.0, mark.z + SIN[i] * wr);
                Vec3 b = new Vec3(mark.x + COS[i + 1] * wr, FOOT[j] - 2.0, mark.z + SIN[i + 1] * wr);
                Vec3 a1 = a.add(COS[i] * wr * 0.02, wh * 0.35, SIN[i] * wr * 0.02);
                Vec3 b1 = b.add(COS[i + 1] * wr * 0.02, wh * 0.35, SIN[i + 1] * wr * 0.02);
                Vec3 a2 = a.add(COS[i] * wr * 0.06, wh, SIN[i] * wr * 0.06);
                Vec3 b2 = b.add(COS[i + 1] * wr * 0.06, wh, SIN[i + 1] * wr * 0.06);
                batch.corner(a, 0xFFF0E0, s);
                batch.corner(b, 0xFFF0E0, s);
                batch.corner(b1, 0xFF4A6A, 0.6F * s);
                batch.corner(a1, 0xFF4A6A, 0.6F * s);
                batch.corner(a1, 0xFF4A6A, 0.6F * s);
                batch.corner(b1, 0xFF4A6A, 0.6F * s);
                batch.corner(b2, 0xFF4A6A, 0.0F);
                batch.corner(a2, 0xFF4A6A, 0.0F);
                Vec3 in0 = new Vec3(mark.x + COS[i] * inner, FOOT_IN[i] + 0.4, mark.z + SIN[i] * inner);
                Vec3 in1 = new Vec3(mark.x + COS[i + 1] * inner, FOOT_IN[j] + 0.4, mark.z + SIN[i + 1] * inner);
                Vec3 mid0 = new Vec3(a.x, FOOT[i] + 0.4, a.z);
                Vec3 mid1 = new Vec3(b.x, FOOT[j] + 0.4, b.z);
                Vec3 out0 = new Vec3(mark.x + COS[i] * outer, FOOT[i] + 0.4, mark.z + SIN[i] * outer);
                Vec3 out1 = new Vec3(mark.x + COS[i + 1] * outer, FOOT[j] + 0.4, mark.z + SIN[i + 1] * outer);
                float burn = 0.8F * s;
                batch.corner(in0, 0xFF8A4C, 0.0F);
                batch.corner(in1, 0xFF8A4C, 0.0F);
                batch.corner(mid1, 0xFF8A4C, burn);
                batch.corner(mid0, 0xFF8A4C, burn);
                batch.corner(mid0, 0xFF8A4C, burn);
                batch.corner(mid1, 0xFF8A4C, burn);
                batch.corner(out1, 0xFF8A4C, 0.0F);
                batch.corner(out0, 0xFF8A4C, 0.0F);
            }
        }
        // the aurora curtains: green at their foot, pink higher, gone at their tops
        if (since >= ProximaCmePlan.WAVE_DELAY) {
            for (int i = 0; i < CURTAINS; i++) {
                Curtain c = curtain(plan, i);
                double show = curtainShown(plan, c, t) * sight.left();
                if (show < 0.01) {
                    continue;
                }
                float k = (float) (0.7 * show);
                Vec3 last = null;
                double lastHigh = 0.0;
                for (int n = 0; n <= CURTAIN_POINTS; n++) {
                    double q = (double) n / CURTAIN_POINTS;
                    Vec3 foot = curtainFoot(plan, c, q, seconds, level).add(0.0, 4.0, 0.0);
                    double high = curtainHeight(c, q, seconds, show);
                    if (last != null) {
                        double q0 = (n - 1.0) / CURTAIN_POINTS;
                        float e0 = k * (float) (ProximaCmePlan.smooth(q0 / 0.15) * ProximaCmePlan.smooth((1.0 - q0) / 0.15));
                        float e1 = k * (float) (ProximaCmePlan.smooth(q / 0.15) * ProximaCmePlan.smooth((1.0 - q) / 0.15));
                        batch.corner(last, 0x40FF90, e0);
                        batch.corner(foot, 0x40FF90, e1);
                        batch.corner(foot.add(0.0, high * 0.45, 0.0), 0xFF50C0, 0.6F * e1);
                        batch.corner(last.add(0.0, lastHigh * 0.45, 0.0), 0xFF50C0, 0.6F * e0);
                        batch.corner(last.add(0.0, lastHigh * 0.45, 0.0), 0xFF50C0, 0.6F * e0);
                        batch.corner(foot.add(0.0, high * 0.45, 0.0), 0xFF50C0, 0.6F * e1);
                        batch.corner(foot.add(0.0, high, 0.0), 0xFF50C0, 0.0F);
                        batch.corner(last.add(0.0, lastHigh, 0.0), 0xFF50C0, 0.0F);
                    }
                    last = foot;
                    lastHigh = high;
                }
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
        ProximaCmeAfter.Sight sight = sights.isEmpty() ? null : sights.get(0);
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
        BufferBuilder builder = CARD_BUILDER;
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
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
        BufferBuilder.RenderedBuffer mesh = builder.endOrDiscardIfEmpty();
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
        int c = Math.round(fade * 255.0F);
        out.vertex(at.x, at.y, at.z).uv(u, v).color(c, c, c, c).endVertex();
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
            HalleyAddon.LOG.error("The Proxima CME over the land stopped drawing (its star, gate, mass and blast are left out from now on)", failed);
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
