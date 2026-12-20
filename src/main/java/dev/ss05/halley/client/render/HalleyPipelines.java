package dev.ss05.halley.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import dev.ss05.halley.HalleyAddon;
import java.util.Optional;
import net.minecraft.client.renderer.BindGroupLayouts;

/**
 * How SS-05's light and sky are drawn: its own shaders ({@code shaders/core/halley_glow} and {@code halley_sky}), in
 * render passes of its own ({@link CometRenderer}, {@code HalleySky}). The light is added onto the scene (light only
 * ever adds), tested against the world's depth but never writing to it, and leaves the target's alpha alone.
 */
public final class HalleyPipelines {
    /** Adds colour, leaves alpha. */
    private static final ColorTargetState ADD = new ColorTargetState(Optional.of(BlendFunction.ADDITIVE), GpuFormat.RGBA8_UNORM,
        ColorTargetState.WRITE_COLOR);
    /** Premultiplied "over": the new sky's colour plus the old one times what it leaves showing. Leaves alpha. */
    private static final ColorTargetState OVER = new ColorTargetState(
        Optional.of(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA)), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR);
    /** Writes straight onto a texture (painting the shapes for shader packs). */
    private static final ColorTargetState REPLACE = new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL);
    /** Minecraft draws with reversed depth (near = 1): in front of what's there means greater or equal. */
    private static final DepthStencilState TEST_ONLY = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);

    /** The light, hidden behind terrain like anything else in the world. */
    public static final RenderPipeline GLOW = glow("glow", ADD, Optional.of(TEST_ONLY), false);
    /** The light seen through everything: only for the short, blinding flashes. */
    public static final RenderPipeline GLARE = glow("glare", ADD, Optional.empty(), false);
    /** The shapes alone, painted onto {@link GlowAtlas} for shader packs. */
    public static final RenderPipeline BAKE = glow("bake", REPLACE, Optional.empty(), true);

    /** Minecraft draws with reversed depth (near = 1): writes depth the same way, so the sphere occludes and is
     * occluded like any solid block of the world. */
    private static final DepthStencilState TEST_AND_WRITE = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true);
    /** Straight alpha: the base layer is opaque, so blending is off (it still has an alpha channel to leave alone). */
    private static final ColorTargetState OPAQUE = new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR);
    /** Reads a texture, no lightmap, no fog: {@link SkyLook} and the moon's own baked-in shading are all it needs. */
    public static final BindGroupLayout MOON_SAMPLER = BindGroupLayouts.SAMPLER0;
    /** SS-06's moon sphere: {@code surface.png}, opaque, depth-tested and written. */
    public static final RenderPipeline MOON = moon("moon", OPAQUE, true);
    /** Straight alpha blending, for the sphere while it crumbles away (or must stay behind the clouds). */
    private static final ColorTargetState BLEND = new ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT), GpuFormat.RGBA8_UNORM,
        ColorTargetState.WRITE_COLOR);
    /** SS-06's moon sphere and emissive seam mask, blending and writing no depth: also used while crumbling away
     * over the block moon, or kept behind the clouds where it can't be drawn far enough out (see {@code MoonSphere}). */
    public static final RenderPipeline MOON_BLEND = moon("moon_blend", BLEND, false);
    /** The seams' extra glow and heat shell, additive, depth-tested but not written (they ride on the base). */
    public static final RenderPipeline MOON_EMISSIVE = moon("moon_emissive", ADD, false);

    /** The sky's values for the frame (HalleySky in halley_sky.fsh). */
    public static final BindGroupLayout SKY_UNIFORMS = BindGroupLayout.builder().withUniform("HalleySky", UniformType.UNIFORM_BUFFER).build();
    /** The dome over the vanilla sky. */
    public static final RenderPipeline SKY = sky("sky", OVER);
    /** The dome painted onto textures for shader packs. */
    public static final RenderPipeline SKY_PAINT = sky("sky_paint", REPLACE);

    private static final BindGroupLayout PROXIMA_UNIFORMS = BindGroupLayout.builder()
        .withUniform("ProximaScene", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout CME_HEAVENS_UNIFORMS = BindGroupLayout.builder()
        .withUniform("CmeHeavensScene", UniformType.UNIFORM_BUFFER).build();
    private static final ColorTargetState PROXIMA_ADD = new ColorTargetState(
        Optional.of(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE)), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR);
    private static final ColorTargetState PROXIMA_SCREEN = new ColorTargetState(
        Optional.of(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_COLOR)), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR);
    private static final ColorTargetState PROXIMA_DARKEN = new ColorTargetState(
        Optional.of(new BlendFunction(BlendFactor.ZERO, BlendFactor.SRC_COLOR)), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR);

    /** Proxima / CME space scene pipelines: [kind: 0=proxima_space, 1=cme_deep, 2=cme_orbit][blend: 0..7][topology: 0=QUADS, 1=TRIANGLES]. */
    private static final RenderPipeline[][][] PROXIMA = new RenderPipeline[3][8][2];
    private static final String[] PROXIMA_SHADER = {"core/proxima_space", "core/cme_deep", "core/cme_orbit"};
    private static final String[] PROXIMA_NAME = {"proxima", "cme_deep", "cme_orbit"};

    public static RenderPipeline proxima(int blend, PrimitiveTopology topology) {
        return proxima(0, blend, topology);
    }

    public static RenderPipeline proxima(int kind, int blend, PrimitiveTopology topology) {
        int shape = topology == PrimitiveTopology.TRIANGLES ? 1 : 0;
        if (PROXIMA[kind][blend][shape] == null) {
            boolean noDepth = blend == 3 || blend == 5 || blend == 6 || blend == 7;
            ColorTargetState color = (blend == 1 || blend == 7) ? PROXIMA_ADD
                : blend == 2 ? BLEND
                : (blend == 4 || blend == 6) ? PROXIMA_SCREEN
                : blend == 5 ? PROXIMA_DARKEN
                : OPAQUE;
            RenderPipeline.Builder b = RenderPipeline.builder()
                .withLocation(HalleyAddon.id("pipeline/" + PROXIMA_NAME[kind] + "_" + blend + "_" + shape))
                .withVertexShader(HalleyAddon.id(PROXIMA_SHADER[kind]))
                .withFragmentShader(HalleyAddon.id(PROXIMA_SHADER[kind]))
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(PROXIMA_UNIFORMS);
            if (kind == 0) {
                b.withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1);
            }
            PROXIMA[kind][blend][shape] = b
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL)
                .withPrimitiveTopology(topology)
                .withColorTargetState(color)
                .withDepthStencilState(noDepth ? Optional.empty() : Optional.of(blend == 0 ? TEST_AND_WRITE : TEST_ONLY))
                .withCull(false)
                .build();
        }
        return PROXIMA[kind][blend][shape];
    }

    /** Proxima CME heavens pipelines: [blend: 0=opaque, 1=add, 2=translucent, 3=add no depth, 4=translucent no depth][topology]. */
    private static final RenderPipeline[][] CME_HEAVENS = new RenderPipeline[5][2];

    public static RenderPipeline cmeHeavens(int blend, PrimitiveTopology topology) {
        int shape = topology == PrimitiveTopology.TRIANGLES ? 1 : 0;
        if (CME_HEAVENS[blend][shape] == null) {
            boolean noDepth = blend == 3 || blend == 4;
            ColorTargetState color = (blend == 1 || blend == 3) ? PROXIMA_ADD
                : (blend == 2 || blend == 4) ? BLEND
                : OPAQUE;
            CME_HEAVENS[blend][shape] = RenderPipeline.builder()
                .withLocation(HalleyAddon.id("pipeline/cme_heavens_" + blend + "_" + shape))
                .withVertexShader(HalleyAddon.id("core/cme_heavens"))
                .withFragmentShader(HalleyAddon.id("core/cme_heavens"))
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(CME_HEAVENS_UNIFORMS)
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL)
                .withPrimitiveTopology(topology)
                .withColorTargetState(color)
                .withDepthStencilState(noDepth ? Optional.empty() : Optional.of(blend == 0 ? TEST_AND_WRITE : TEST_ONLY))
                .withCull(false)
                .build();
        }
        return CME_HEAVENS[blend][shape];
    }

    private HalleyPipelines() {
    }

    private static RenderPipeline glow(String name, ColorTargetState target, Optional<DepthStencilState> depth, boolean bake) {
        RenderPipeline.Builder b = RenderPipeline.builder()
            .withLocation(HalleyAddon.id("pipeline/halley_" + name))
            .withVertexShader(HalleyAddon.id("core/halley_glow"))
            .withFragmentShader(HalleyAddon.id("core/halley_glow"))
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(target)
            .withDepthStencilState(depth)
            .withCull(false);
        if (bake) {
            b.withShaderDefine("BAKE");
        }
        return b.build();
    }

    private static RenderPipeline moon(String name, ColorTargetState target, boolean write) {
        return RenderPipeline.builder()
            .withLocation(HalleyAddon.id("pipeline/halley_" + name))
            .withVertexShader(HalleyAddon.id("core/halley_moon"))
            .withFragmentShader(HalleyAddon.id("core/halley_moon"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(MOON_SAMPLER)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(target)
            .withDepthStencilState(Optional.of(write ? TEST_AND_WRITE : TEST_ONLY))
            .withCull(false)
            .build();
    }

    private static RenderPipeline sky(String name, ColorTargetState target) {
        return RenderPipeline.builder()
            .withLocation(HalleyAddon.id("pipeline/halley_" + name))
            .withVertexShader(HalleyAddon.id("core/halley_sky"))
            .withFragmentShader(HalleyAddon.id("core/halley_sky"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(SKY_UNIFORMS)
            .withVertexBinding(0, DefaultVertexFormat.POSITION)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(target)
            .withDepthStencilState(Optional.empty())
            .withCull(false)
            .build();
    }
}
