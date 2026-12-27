package com.skd.framesmap3d.client.map;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * Retained-vertex-buffer mesh.
 *
 * <p>The 26.2 rendering stack submits custom geometry through SubmitNodeCollector instead of
 * drawing cached VertexBuffers with RenderSystem shaders, so the per-map GPU cache was folded into
 * {@link Map3DClientCache}'s per-frame geometry submission. This helper remains as the one-shot
 * bridge for callers that already have a {@link MeshData} and want it drawn with a {@link RenderType};
 * since RenderType#draw no longer exists, the mesh is uploaded to a GpuBuffer and issued through
 * {@link PreparedRenderType#drawFromBuffer} as vanilla's immediate draws do.</p>
 */
public final class Map3DGpuMesh implements AutoCloseable {
   private MeshData meshData;
   private final RenderType renderType;

   private Map3DGpuMesh(MeshData meshData, RenderType renderType) {
      this.meshData = meshData;
      this.renderType = renderType;
   }

   public static Map3DGpuMesh upload(MeshData meshData, RenderType renderType) {
      return meshData == null ? null : new Map3DGpuMesh(meshData, renderType);
   }

   public void draw() {
      if (this.meshData != null) {
         PreparedRenderType prepared = this.renderType.prepare();
         GpuBuffer vertexBuffer = RenderSystem.getDevice()
            .createBuffer(() -> "3D map mesh vertex buffer", GpuBuffer.USAGE_VERTEX, this.meshData.vertexBuffer());
         RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(this.meshData.drawState().primitiveTopology());
         int indexCount = this.meshData.drawState().indexCount();
         GpuBuffer indexBuffer = indices.getBuffer(indexCount);
         prepared.drawFromBuffer(vertexBuffer, indexBuffer, indices.type(), 0, 0, indexCount);
         vertexBuffer.close();
         this.meshData = null;
      }
   }

   @Override
   public void close() {
      if (this.meshData != null) {
         this.meshData.close();
         this.meshData = null;
      }
   }
}
