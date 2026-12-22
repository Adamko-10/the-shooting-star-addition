package dev.ss05.halley.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * How SS-05's light and sky (and SS-06's moon) are drawn: their own shaders ({@code shaders/core/halley_glow},
 * {@code halley_sky}, {@code halley_moon}), in render passes of their own ({@link CometRenderer}, {@code HalleySky},
 * {@code MoonSphere}). The light is added onto the scene (light only ever adds), tested against the world's depth but
 * never writing to it, and leaves the target's alpha alone.
 *
 * <p>Minecraft 1.21.11's pipelines (Fabric 1.21.11 branch): uniform blocks and samplers are named on the builder,
 * and depth is the classic "less or equal" (26.x moved to reversed depth).
 */
public final class HalleyPipelines {
    /** Premultiplied "over": the new sky's colour plus the old one times what it leaves showing. */
    private static final BlendFunction OVER = new BlendFunction(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA);

    /** A frozen film frame supplies RGB. Its opacity comes from the panel animation. */
    public static final RenderPipeline FILM_FRAME = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
        .withLocation(HalleyAddon.id("pipeline/film_frame"))
        .withVertexShader("core/position_tex_color")
        .withFragmentShader(HalleyAddon.id("core/film_frame"))
        .withSampler("Sampler0")
        .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withBlend(BlendFunction.TRANSLUCENT)
        .build();

    /** The light, hidden behind terrain like anything else in the world. */
    public static final RenderPipeline GLOW = glow("glow", true, false);
    /** The light seen through everything: only for the short, blinding flashes. */
    public static final RenderPipeline GLARE = glow("glare", false, false);
    /** The shapes alone, painted onto {@link GlowAtlas} for shader packs. */
    public static final RenderPipeline BAKE = glow("bake", false, true);

    /** SS-06's moon sphere: {@code surface.png}, opaque, depth-tested and written, so it occludes and is occluded
     * like any solid block of the world. */
    public static final RenderPipeline MOON = moon("moon", true, false);
    /** SS-06's moon sphere, blending and writing no depth: crumbling away over the block moon, or kept behind the
     * clouds where it can't be drawn far enough out (see {@code MoonSphere}). */
    public static final RenderPipeline MOON_BLEND = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
        .withLocation(HalleyAddon.id("pipeline/halley_moon_blend"))
        .withVertexShader(HalleyAddon.id("core/halley_moon"))
        .withFragmentShader(HalleyAddon.id("core/halley_moon"))
        .withSampler("Sampler0")
        .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
        .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
        .withDepthWrite(false)
        .withCull(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withColorWrite(true, false)
        .build();
    /** The molten seams on top: translucent, as main's entityTranslucentEmissive pass (the glow is separate). */
    public static final RenderPipeline MOON_EMISSIVE = moon("moon_emissive", false, true);
    /** The seams' own warm glow (a second, additive pass over the same crack mask, brighter as the moon nears). */
    public static final RenderPipeline MOON_SEAM_GLOW = moon("moon_seam_glow", false, false);
    /** The heat shell over its leading face and the glow round its rim: {@code glow.png}, additive. */
    public static final RenderPipeline MOON_HEAT = moon("moon_heat", false, false);

    /**
     * Light added in the sky by a picture whose shape is in its alpha (SA-03A Roche's flash, star, jets and pieces): weighted by that alpha,
     * as the main version's. {@link #MOON_HEAT} adds the plain colour, which drew each of 2.0.0's pieces as a little solid square.
     */
    public static final RenderPipeline SKY_LIGHT = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
        .withLocation(HalleyAddon.id("pipeline/roche_sky_light"))
        .withVertexShader(HalleyAddon.id("core/halley_moon"))
        .withFragmentShader(HalleyAddon.id("core/halley_moon"))
        .withSampler("Sampler0")
        .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
        .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
        .withDepthWrite(false)
        .withCull(false)
        .withBlend(BlendFunction.LIGHTNING)
        .withColorWrite(true, false)
        .build();
    /** Roche's boulders: solid, plain vertex colours, hiding and hidden like any block of the world. */
    public static final RenderPipeline STONES = stones("roche_stones", true);
    /** The fire painted round them, laid over what is behind it. */
    public static final RenderPipeline STONE_FIRE = stones("roche_stone_fire", false);

    /** The dome over the vanilla sky. */
    public static final RenderPipeline SKY = sky("sky", false);
    /** The dome painted onto textures for shader packs. */
    public static final RenderPipeline SKY_PAINT = sky("sky_paint", true);

    /** Proxima / CME space scene pipelines: [kind: 0=proxima_space, 1=cme_deep, 2=cme_orbit, 3=roche_space][blend: 0..7][topology: 0=QUADS, 1=TRIANGLES]. */
    private static final RenderPipeline[][][] PROXIMA = new RenderPipeline[4][8][2];
    private static final String[] PROXIMA_SHADER = {"core/proxima_space", "core/cme_deep", "core/cme_orbit", "core/roche_space"};
    private static final String[] PROXIMA_NAME = {"proxima", "cme_deep", "cme_orbit", "roche_space"};

    public static RenderPipeline proxima(int blend, VertexFormat.Mode topology) {
        return proxima(0, blend, topology);
    }

    public static RenderPipeline proxima(int kind, int blend, VertexFormat.Mode topology) {
        int shape = topology == VertexFormat.Mode.TRIANGLES ? 1 : 0;
        if (PROXIMA[kind][blend][shape] == null) {
            boolean noDepth = blend == 3 || blend == 5 || blend == 6 || blend == 7;
            RenderPipeline.Builder b = RenderPipeline.builder()
                .withLocation(HalleyAddon.id("pipeline/" + PROXIMA_NAME[kind] + "_" + blend + "_" + shape))
                .withVertexShader(HalleyAddon.id(PROXIMA_SHADER[kind]))
                .withFragmentShader(HalleyAddon.id(PROXIMA_SHADER[kind]))
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withUniform(kind == 3 ? "RocheScene" : "ProximaScene", UniformType.UNIFORM_BUFFER)
                .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, topology)
                .withDepthTestFunction(noDepth ? DepthTestFunction.NO_DEPTH_TEST : DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(blend == 0).withCull(false).withColorWrite(true, false);
            if (kind == 0 || kind == 3) {
                b.withSampler("Sampler0").withSampler("Sampler1");
            }
            if (kind == 3) {
                b.withSampler("Sampler2");
            }
            if (blend == 1 || blend == 7) {
                // Main's scene shader already weights its light by alpha.
                b.withBlend(new BlendFunction(SourceFactor.ONE, DestFactor.ONE));
            } else if (blend == 2) {
                b.withBlend(BlendFunction.TRANSLUCENT);
            } else if (blend == 4 || blend == 6) {
                b.withBlend(new BlendFunction(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_COLOR));
            } else if (blend == 5) {
                b.withBlend(new BlendFunction(SourceFactor.ZERO, DestFactor.SRC_COLOR));
            } else {
                b.withoutBlend();
            }
            PROXIMA[kind][blend][shape] = b.build();
        }
        return PROXIMA[kind][blend][shape];
    }

    /** Whether Roche's own space shader compiled (asked once a frame of its film; the game keeps the answer until the next reload). */
    public static boolean rocheCompiles() {
        return RenderSystem.getDevice().precompilePipeline(proxima(3, 0, VertexFormat.Mode.TRIANGLES)).isValid();
    }

    /** Proxima CME heavens pipelines: [blend: 0=opaque, 1=add, 2=translucent, 3=add no depth, 4=translucent no depth][topology]. */
    private static final RenderPipeline[][] CME_HEAVENS = new RenderPipeline[5][2];

    public static RenderPipeline cmeHeavens(int blend, VertexFormat.Mode topology) {
        int shape = topology == VertexFormat.Mode.TRIANGLES ? 1 : 0;
        if (CME_HEAVENS[blend][shape] == null) {
            boolean noDepth = blend == 3 || blend == 4;
            RenderPipeline.Builder b = RenderPipeline.builder()
                .withLocation(HalleyAddon.id("pipeline/cme_heavens_" + blend + "_" + shape))
                .withVertexShader(HalleyAddon.id("core/cme_heavens"))
                .withFragmentShader(HalleyAddon.id("core/cme_heavens"))
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withUniform("CmeHeavensScene", UniformType.UNIFORM_BUFFER)
                .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, topology)
                .withDepthTestFunction(noDepth ? DepthTestFunction.NO_DEPTH_TEST : DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(blend == 0).withCull(false).withColorWrite(true, false);
            if (blend == 1 || blend == 3) {
                b.withBlend(new BlendFunction(SourceFactor.ONE, DestFactor.ONE));
            } else if (blend == 2 || blend == 4) {
                b.withBlend(BlendFunction.TRANSLUCENT);
            } else {
                b.withoutBlend();
            }
            CME_HEAVENS[blend][shape] = b.build();
        }
        return CME_HEAVENS[blend][shape];
    }

    private HalleyPipelines() {
    }

    private static RenderPipeline glow(String name, boolean depthTest, boolean bake) {
        RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(HalleyAddon.id("pipeline/halley_" + name))
            .withVertexShader(HalleyAddon.id("core/halley_glow"))
            .withFragmentShader(HalleyAddon.id("core/halley_glow"))
            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
            .withDepthTestFunction(depthTest ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false);
        if (bake) {
            // writes straight onto a texture (painting the shapes for shader packs)
            b.withoutBlend().withColorWrite(true, true).withShaderDefine("BAKE");
        } else {
            // adds colour, leaves alpha
            b.withBlend(BlendFunction.ADDITIVE).withColorWrite(true, false);
        }
        return b.build();
    }

    private static RenderPipeline moon(String name, boolean base, boolean emissive) {
        RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
            .withLocation(HalleyAddon.id("pipeline/halley_" + name))
            .withVertexShader(HalleyAddon.id("core/halley_moon"))
            .withFragmentShader(HalleyAddon.id("core/halley_moon"))
            // The emissive seam uses the two world lights, as on main. All passes omit the lightmap and fog.
            .withSampler("Sampler0")
            .withVertexFormat(emissive ? DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL : DefaultVertexFormat.POSITION_TEX_COLOR,
                VertexFormat.Mode.QUADS)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(base)
            .withCull(false);
        if (base) {
            b.withoutBlend().withColorWrite(true, false);
        } else if (emissive) {
            b.withUniform("Lighting", UniformType.UNIFORM_BUFFER)
                .withBlend(BlendFunction.TRANSLUCENT).withColorWrite(true, false).withShaderDefine("EMISSIVE");
        } else {
            b.withBlend(BlendFunction.ADDITIVE).withColorWrite(true, false);
        }
        return b.build();
    }

    private static RenderPipeline stones(String name, boolean solid) {
        RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
            .withLocation(HalleyAddon.id("pipeline/" + name))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.TRIANGLES)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(solid)
            .withCull(false)
            .withColorWrite(true, false);
        return (solid ? b.withoutBlend() : b.withBlend(BlendFunction.TRANSLUCENT)).build();
    }

    private static RenderPipeline sky(String name, boolean paint) {
        RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
            .withLocation(HalleyAddon.id("pipeline/halley_" + name))
            .withVertexShader(HalleyAddon.id("core/halley_sky"))
            .withFragmentShader(HalleyAddon.id("core/halley_sky"))
            // the sky's values for the frame (HalleySky in halley_sky.fsh)
            .withUniform("HalleySky", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false);
        if (paint) {
            b.withoutBlend().withColorWrite(true, true);
        } else {
            b.withBlend(OVER).withColorWrite(true, false);
        }
        return b.build();
    }
}
