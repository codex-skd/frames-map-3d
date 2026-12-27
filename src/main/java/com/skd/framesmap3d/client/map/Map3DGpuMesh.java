package com.skd.framesmap3d.client.map;

import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * Retained-vertex-buffer mesh.
 *
 * <p>The 26.1.2 rendering stack submits custom geometry through SubmitNodeCollector instead of
 * drawing cached VertexBuffers with RenderSystem shaders, so the per-map GPU cache was folded into
 * {@link Map3DClientCache}'s per-frame geometry submission. This helper remains as the one-shot
 * bridge for callers that already have a {@link MeshData} and want it drawn with a {@link RenderType}.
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
         this.renderType.draw(this.meshData);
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
