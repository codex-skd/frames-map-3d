package com.skd.framesmap3d.client.map;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;

public final class Map3DGpuMesh implements AutoCloseable {
    private static final long LIGHT_REBUILD_INTERVAL_MILLIS = 250L;
    private final VertexBuffer vertexBuffer;
    private int packedLight;
    private long lastLightRebuildMillis;

    private Map3DGpuMesh(VertexBuffer vertexBuffer, int packedLight) {
        this.vertexBuffer = vertexBuffer;
        this.packedLight = packedLight;
        this.lastLightRebuildMillis = System.currentTimeMillis();
    }

    public static Map3DGpuMesh upload(MeshData meshData, int packedLight) {
        if (meshData == null) {
            return null;
        }

        VertexBuffer vertexBuffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vertexBuffer.bind();
        vertexBuffer.upload(meshData);
        VertexBuffer.unbind();
        return new Map3DGpuMesh(vertexBuffer, packedLight);
    }

    public void reupload(MeshData meshData, int packedLight) {
        if (meshData != null) {
            this.vertexBuffer.bind();
            this.vertexBuffer.upload(meshData);
            VertexBuffer.unbind();
        }

        this.packedLight = packedLight;
        this.lastLightRebuildMillis = System.currentTimeMillis();
    }

    public boolean needsLightRefresh(int currentPackedLight, long nowMillis) {
        return currentPackedLight != this.packedLight && nowMillis - this.lastLightRebuildMillis >= LIGHT_REBUILD_INTERVAL_MILLIS;
    }

    public void draw(RenderType renderType, Matrix4f modelViewMatrix) {
        renderType.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        this.vertexBuffer.bind();
        this.vertexBuffer.drawWithShader(modelViewMatrix, RenderSystem.getProjectionMatrix(), shader);
        VertexBuffer.unbind();
        renderType.clearRenderState();
    }

    @Override
    public void close() {
        this.vertexBuffer.close();
    }
}
