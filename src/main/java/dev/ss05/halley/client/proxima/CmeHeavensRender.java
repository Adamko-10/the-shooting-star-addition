package dev.ss05.halley.client.proxima;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.ss05.halley.client.render.DynamicMesh;
import dev.ss05.halley.client.render.HalleyPipelines;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

/** 1.21.11's render pass helper for Proxima CME's world sky/land shader ({@code cme_heavens}). */
final class CmeHeavensRender implements AutoCloseable {
    // ModelViewMat (64) + ModelMat (64) + ModeTimeFar (16) + Param (16)
    private static final int UNIFORM_SIZE = 160;
    int mode;
    int blend;
    float time;
    float far;
    final Matrix4f model = new Matrix4f();
    final Vector4f params = new Vector4f();
    private GpuBuffer uniforms;
    private final DynamicMesh dynamic = new DynamicMesh("SA-04B Proxima CME heavens");

    void draw(BufferBuilder b, Matrix4f view, GpuBufferSlice proj) {
        MeshData mesh = b.build();
        if (mesh != null) {
            PrimitiveTopology topology = mesh.drawState().primitiveTopology();
            if (this.dynamic.upload(mesh)) {
                this.draw(this.dynamic, topology, view, proj);
            }
        }
    }

    void draw(ProximaCosmos.Mesh mesh, Matrix4f view, GpuBufferSlice proj) {
        this.draw(mesh.geometry(), mesh.topology(), view, proj);
    }

    private void draw(DynamicMesh mesh, PrimitiveTopology topology, Matrix4f view, GpuBufferSlice proj) {
        var device = RenderSystem.getDevice();
        if (this.uniforms == null || this.uniforms.isClosed()) {
            this.uniforms = device.createBuffer(() -> "SA-04B Proxima CME heavens scene",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UNIFORM_SIZE);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var data = Std140Builder.onStack(stack, UNIFORM_SIZE)
                .putMat4f(view)
                .putMat4f(this.model)
                .putVec4(this.mode, this.time, this.far, 0.0F)
                .putVec4(this.params).get();
            device.createCommandEncoder().writeToBuffer(this.uniforms.slice(), data);
        }
        RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        try (RenderPass pass = device.createCommandEncoder().createRenderPass(() -> "SA-04B Proxima CME",
                main.getColorTextureView(), Optional.empty(), main.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(HalleyPipelines.cmeHeavens(this.blend, topology)));
            pass.setUniform("Projection", proj);
            pass.setUniform("CmeHeavensScene", this.uniforms);
            mesh.draw(pass);
        }
    }

    @Override
    public void close() {
        this.dynamic.close();
        if (this.uniforms != null) {
            this.uniforms.close();
            this.uniforms = null;
        }
    }
}
