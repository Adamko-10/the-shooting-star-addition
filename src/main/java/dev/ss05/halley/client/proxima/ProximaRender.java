package dev.ss05.halley.client.proxima;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.blaze3d.platform.Transparency;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.client.render.DynamicMesh;
import dev.ss05.halley.client.render.HalleyPipelines;
import java.util.OptionalDouble;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

/** 26.3's render passes for Proxima, Roche, JuMBO and Proxima CME space scenes, including deferred GUI images. */
public final class ProximaRender implements AutoCloseable {
    public static final int KIND_PROXIMA = 0;
    public static final int KIND_CME_DEEP = 1;
    public static final int KIND_CME_ORBIT = 2;
    /** SA-03A Roche's own materials (roche_space): the ice, the plates, the ring's disc. */
    public static final int KIND_ROCHE = 3;
    private static final Identifier IMAGE = HalleyAddon.id("proxima_film_frame");
    private static final Identifier[] EARTH = {
        HalleyAddon.id("textures/proxima/earth_day.png"), HalleyAddon.id("textures/proxima/earth_detail.png")
    };
    // Model-view, camera/time, sun/mode, parameters: the ProximaScene shader block.
    private static final int UNIFORM_SIZE = 64 + 3 * 16;
    /** The RocheScene block: the same, then the light inside and a size, the way to Earth, the ring's plane. */
    private static final int ROCHE_SIZE = UNIFORM_SIZE + 4 * 16;
    public int kind;
    public int mode;
    public int blend;
    public Vec3 sun = Vec3.ZERO;
    public final Vector4f params = new Vector4f();
    public Identifier tex0 = EARTH[0];
    public Identifier tex1 = EARTH[1];
    /** Only for {@link #KIND_ROCHE}: a third picture, and the values of its block ({@code core}'s w is its Size). */
    public Identifier tex2 = EARTH[1];
    public final Vector4f core = new Vector4f();
    public Vec3 axis = Vec3.ZERO;
    public Vec3 ringU = Vec3.ZERO;
    public Vec3 ringV = Vec3.ZERO;
    /** The first two pictures read smoothly whatever their own filter (for one draw: the Moon in Roche's film; Luna keeps its own look). */
    public boolean linear;
    private GpuBuffer uniforms;
    private GpuBuffer rocheUniforms;
    private ProjectionMatrixBuffer projection;
    private Scene scene;
    private boolean world;

    public void beginWorld() {
        this.world = true;
        this.kind = KIND_PROXIMA;
        this.tex0 = EARTH[0];
        this.tex1 = EARTH[1];
        preload();
    }

    public void beginFilm(int width, int height) {
        this.world = false;
        this.kind = KIND_PROXIMA;
        this.tex0 = EARTH[0];
        this.tex1 = EARTH[1];
        preload();
        if (this.scene == null || !this.scene.ready() || this.scene.width != width || this.scene.height != height) {
            this.scene = new Scene(width, height);
            Minecraft.getInstance().getTextureManager().register(IMAGE, this.scene);
        }
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(this.scene.getTexture(), new Vector4f(0.0F, 0.0F, 0.0F, 1.0F),
            this.scene.depth, RenderSystem.DEFAULT_DEPTH_CLEAR_VALUE);
    }

    public void textures(Identifier t0, Identifier t1) {
        this.tex0 = t0;
        this.tex1 = t1;
    }

    public GpuBufferSlice projection(Matrix4f matrix) {
        if (this.projection == null) {
            this.projection = new ProjectionMatrixBuffer("SA-04 Proxima film projection");
        }
        return this.projection.getBuffer(matrix);
    }

    public void draw(DynamicMesh mesh, PrimitiveTopology topology, Matrix4f view, GpuBufferSlice proj, Vec3 eye, float time) {
        var device = RenderSystem.getDevice();
        if (this.uniforms == null || this.uniforms.isClosed()) {
            this.uniforms = device.createBuffer(() -> "SA-04 Proxima scene", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                UNIFORM_SIZE);
        }
        boolean roche = this.kind == KIND_ROCHE;
        if (roche && (this.rocheUniforms == null || this.rocheUniforms.isClosed())) {
            this.rocheUniforms = device.createBuffer(() -> "SA-03A Roche scene", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, ROCHE_SIZE);
        }
        GpuBuffer block = roche ? this.rocheUniforms : this.uniforms;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var data = Std140Builder.onStack(stack, roche ? ROCHE_SIZE : UNIFORM_SIZE).putMat4f(view)
                .putVec4((float) eye.x, (float) eye.y, (float) eye.z, time)
                .putVec4((float) this.sun.x, (float) this.sun.y, (float) this.sun.z, this.mode)
                .putVec4(this.params);
            if (roche) {
                data.putVec4(this.core)
                    .putVec4((float) this.axis.x, (float) this.axis.y, (float) this.axis.z, 0.0F)
                    .putVec4((float) this.ringU.x, (float) this.ringU.y, (float) this.ringU.z, 0.0F)
                    .putVec4((float) this.ringV.x, (float) this.ringV.y, (float) this.ringV.z, 0.0F);
            }
            device.createCommandEncoder().writeToBuffer(block.slice(), data.get());
        }
        RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        GpuTextureView color = this.world ? main.getColorTextureView() : this.scene.getTextureView();
        GpuTextureView depth = this.world ? main.getDepthTextureView() : this.scene.depthView;
        // A texture asked for the first time is uploaded at once, and nothing may be uploaded while a pass is open: ask before it.
        var images = Minecraft.getInstance().getTextureManager();
        AbstractTexture t0 = this.kind == KIND_PROXIMA || roche ? images.getTexture(this.tex0) : null;
        AbstractTexture t1 = this.kind == KIND_PROXIMA || roche ? images.getTexture(this.tex1) : null;
        AbstractTexture t2 = roche ? images.getTexture(this.tex2) : null;
        try (RenderPass pass = device.createCommandEncoder().createRenderPass(() -> "SA-04 Proxima", color,
                Optional.empty(), depth, OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(HalleyPipelines.proxima(this.kind, this.blend, topology)));
            pass.setUniform("Projection", proj);
            pass.setUniform(roche ? "RocheScene" : "ProximaScene", block);
            if (this.kind == KIND_PROXIMA || roche) {
                GpuSampler smooth = this.linear ? RenderSystem.getSamplerCache().getSampler(AddressMode.REPEAT, AddressMode.REPEAT,
                    FilterMode.LINEAR, FilterMode.LINEAR, false) : null;
                pass.setUniform("Sampler0", t0.getTextureView(), smooth != null ? smooth : t0.getSampler());
                pass.setUniform("Sampler1", t1.getTextureView(), smooth != null ? smooth : t1.getSampler());
            }
            if (roche) {
                pass.setUniform("Sampler2", t2.getTextureView(), t2.getSampler());
            }
            mesh.draw(pass);
        }
    }

    public void present(GuiGraphicsExtractor graphics) {
        // The GUI is collected now and drawn later: put the scene between earlier overlays and its captions.
        graphics.nextStratum();
        graphics.blit(RenderPipelines.GUI_TEXTURED, IMAGE, 0, 0, 0.0F, -graphics.guiHeight(),
            graphics.guiWidth(), graphics.guiHeight(), graphics.guiWidth(), -graphics.guiHeight());
        graphics.nextStratum();
    }

    public static void mipmap(Identifier id) {
        var textures = Minecraft.getInstance().getTextureManager();
        if (!(textures.getTexture(id) instanceof EarthTexture)) {
            textures.registerAndLoad(id, new EarthTexture(id));
        }
    }

    public static void preload() {
        for (Identifier id : EARTH) {
            mipmap(id);
        }
    }

    @Override
    public void close() {
        if (this.uniforms != null) {
            this.uniforms.close();
            this.uniforms = null;
        }
        if (this.rocheUniforms != null) {
            this.rocheUniforms.close();
            this.rocheUniforms = null;
        }
        if (this.projection != null) {
            this.projection.close();
            this.projection = null;
        }
        if (this.scene != null) {
            Minecraft.getInstance().getTextureManager().release(IMAGE);
            this.scene = null;
        }
    }

    /** Registered with the texture manager so resource reloads regenerate the runtime mip chain too. */
    private static final class EarthTexture extends SimpleTexture {
        private GpuSampler ownedSampler;

        EarthTexture(Identifier id) {
            super(id);
        }

        @Override
        public void apply(TextureContents contents) {
            this.close();
            NativeImage base = contents.image();
            int levels = Integer.numberOfTrailingZeros(Integer.highestOneBit(Math.min(base.getWidth(), base.getHeight())));
            NativeImage[] images = MipmapGenerator.generateMipLevels(this.resourceId(), new NativeImage[]{base}, levels,
                MipmapStrategy.MEAN, 0.0F, Transparency.NONE);
            try {
                var device = RenderSystem.getDevice();
                this.texture = device.createTexture(this.resourceId()::toString,
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM,
                    base.getWidth(), base.getHeight(), 1, levels + 1);
                this.textureView = device.createTextureView(this.texture);
                this.sampler = this.ownedSampler = device.createSampler(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.LINEAR, FilterMode.LINEAR,
                    Math.min(8, device.getDeviceInfo().limits().maxAnisotropy()), OptionalDouble.of(levels));
                for (int level = 0; level < images.length; level++) {
                    NativeImage image = images[level];
                    device.createCommandEncoder().writeToTexture(this.texture, image, level, 0, 0, 0);
                }
            } finally {
                for (NativeImage image : images) {
                    image.close();
                }
            }
        }

        @Override
        public void close() {
            super.close();
            if (this.ownedSampler != null) {
                this.ownedSampler.close();
                this.ownedSampler = null;
                this.sampler = null;
            }
        }
    }

    private static final class Scene extends AbstractTexture {
        final int width;
        final int height;
        private GpuTexture depth;
        private GpuTextureView depthView;

        Scene(int width, int height) {
            this.width = width;
            this.height = height;
            var device = RenderSystem.getDevice();
            // 26.3's explicit clear requires COPY_DST on both attachments.
            this.texture = device.createTexture(IMAGE::toString,
                GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST,
                GpuFormat.RGBA8_UNORM, width, height, 1, 1);
            this.textureView = device.createTextureView(this.texture);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            this.depth = device.createTexture(() -> "SA-04 Proxima film depth", GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_DST,
                GpuFormat.D32_FLOAT, width, height, 1, 1);
            this.depthView = device.createTextureView(this.depth);
        }

        boolean ready() {
            return this.texture != null && !this.texture.isClosed();
        }

        @Override
        public void close() {
            super.close();
            if (this.depthView != null) {
                this.depthView.close();
                this.depthView = null;
            }
            if (this.depth != null) {
                this.depth.close();
                this.depth = null;
            }
        }
    }
}
