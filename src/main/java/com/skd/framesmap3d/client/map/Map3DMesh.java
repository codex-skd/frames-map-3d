package com.skd.framesmap3d.client.map;

import com.skd.framesmap3d.map.Map3DVolume;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import net.minecraft.world.level.material.MapColor;

public final class Map3DMesh {
   public static final int EDGE_X_MIN = 1;
   public static final int EDGE_X_MAX = 2;
   public static final int EDGE_Z_MIN = 4;
   public static final int EDGE_Z_MAX = 8;
   private static final int FULL_DETAIL = 0;
   private static final int HALF_VOLUME_DETAIL = 1;
   private static final int THIRD_VOLUME_DETAIL = 2;
   private static final int SURFACE_DETAIL = 3;
   private static final int PLANE_SIZE = 16384;
   private static final int WATER_ALPHA = 168;
   private static final float BASE_DEPTH = -0.05F;
   private static final int[] TOP_COLORS = createColorLut(1.0F);
   private static final int[] BOTTOM_COLORS = createColorLut(0.55F);
   private static final int[] X_SIDE_COLORS = createColorLut(0.78F);
   private static final int[] Z_SIDE_COLORS = createColorLut(0.68F);
   private final Map3DMesh.MeshLevel[] levels;
   private final int volumeMinY;
   private final int volumeHeight;
   private final int mapScale;

   private Map3DMesh(
      int volumeMinY,
      int volumeHeight,
      int mapScale,
      Map3DMesh.MeshLevel full,
      Map3DMesh.MeshLevel halfVolume,
      Map3DMesh.MeshLevel thirdVolume,
      Map3DMesh.MeshLevel surface
   ) {
      this.volumeMinY = volumeMinY;
      this.volumeHeight = volumeHeight;
      this.mapScale = mapScale;
      this.levels = new Map3DMesh.MeshLevel[]{full, halfVolume, thirdVolume, surface};
   }

   public static Map3DMesh build(Map3DVolume volume) {
      Map3DMesh.VoxelData voxels = Map3DMesh.VoxelData.from(volume);
      int mapScale = 1 << volume.scale();
      CompletableFuture<Map3DMesh.LayeredBuilder> horizontal = CompletableFuture.supplyAsync(() -> {
         Map3DMesh.LayeredBuilder builder = new Map3DMesh.LayeredBuilder(mapScale);
         meshTopAndBottom(voxels, builder);
         return builder;
      });
      CompletableFuture<Map3DMesh.LayeredBuilder> xSides = CompletableFuture.supplyAsync(() -> {
         Map3DMesh.LayeredBuilder builder = new Map3DMesh.LayeredBuilder(mapScale);
         meshWestAndEast(voxels, builder);
         return builder;
      });
      CompletableFuture<Map3DMesh.LayeredBuilder> zSides = CompletableFuture.supplyAsync(() -> {
         Map3DMesh.LayeredBuilder builder = new Map3DMesh.LayeredBuilder(mapScale);
         meshNorthAndSouth(voxels, builder);
         return builder;
      });
      CompletableFuture<Map3DMesh.MeshLevel> halfVolume = CompletableFuture.supplyAsync(() -> buildVoxelLevel(voxels, mapScale, 2));
      CompletableFuture<Map3DMesh.MeshLevel> thirdVolume = CompletableFuture.supplyAsync(() -> buildVoxelLevel(voxels, mapScale, 3));
      CompletableFuture<Map3DMesh.MeshLevel> surface = CompletableFuture.supplyAsync(
         () -> buildSurfaceLevel(Map3DMesh.SurfaceColumns.from(voxels), mapScale, 3)
      );
      Map3DMesh.MeshLevel full = combine(horizontal.join(), xSides.join(), zSides.join());
      return new Map3DMesh(volume.minY(), volume.height(), mapScale, full, halfVolume.join(), thirdVolume.join(), surface.join());
   }

   public static int detailLevel(double distanceToCameraSq, int distanceOffset) {
      double halfVolumeDistance = Math.max(0.0, 10.0 + distanceOffset);
      double thirdVolumeDistance = Math.max(0.0, 16.0 + distanceOffset);
      double surfaceDistance = Math.max(0.0, 20.0 + distanceOffset);
      if (distanceToCameraSq >= surfaceDistance * surfaceDistance) {
         return 3;
      } else if (distanceToCameraSq >= thirdVolumeDistance * thirdVolumeDistance) {
         return 2;
      } else {
         return distanceToCameraSq >= halfVolumeDistance * halfVolumeDistance ? 1 : 0;
      }
   }

   public int detailLevelForStartY(int requestedDetailLevel, int startY) {
      long localStartY = (long)startY - this.volumeMinY;
      if (localStartY > 0L && localStartY < this.volumeHeight) {
         return switch (requestedDetailLevel) {
            case 1 -> localStartY % 2L == 0L ? 1 : 0;
            case 2 -> localStartY % 3L == 0L ? 2 : (localStartY % 2L == 0L ? 1 : 0);
            case 3 -> 3;
            default -> 0;
         };
      } else {
         return requestedDetailLevel;
      }
   }

   private static Map3DMesh.MeshLevel buildVoxelLevel(Map3DMesh.VoxelData voxels, int mapScale, int stride) {
      Map3DMesh.VoxelGrid grid = Map3DMesh.VoxelGrid.from(voxels, stride);
      Map3DMesh.LayeredBuilder builder = new Map3DMesh.LayeredBuilder(mapScale);
      meshVoxelTopAndBottom(grid, builder);
      meshVoxelWestAndEast(grid, builder);
      meshVoxelNorthAndSouth(grid, builder);
      return combine(builder);
   }

   private static void meshVoxelTopAndBottom(Map3DMesh.VoxelGrid grid, Map3DMesh.LayeredBuilder builder) {
      int planeSize = grid.width * grid.width;
      int[] mask = new int[planeSize];

      for (int y = 0; y < grid.height; y++) {
         int plane = y * planeSize;
         Arrays.fill(mask, 0);

         for (int cell = 0; cell < planeSize; cell++) {
            int index = plane + cell;
            int color = grid.colors[index] & 255;
            boolean fluid = isSet(grid.fluids, index);
            if (color != 0 && (y + 1 >= grid.height || !neighborOccludes(grid.colors, grid.occluders, grid.fluids, index + planeSize, fluid))) {
               mask[cell] = faceColor(TOP_COLORS[color], fluid);
            }
         }

         int upperBoundary = grid.verticalBoundary(y + 1);
         greedy(
            mask,
            grid.width,
            grid.width,
            (x, z, width, length, colorx) -> builder.addHorizontal(
               (float)grid.horizontalBoundary(x),
               (float)grid.horizontalBoundary(z),
               (float)grid.horizontalBoundary(x + width),
               (float)grid.horizontalBoundary(z + length),
               upperBoundary,
               colorx
            )
         );
         Arrays.fill(mask, 0);

         for (int cellx = 0; cellx < planeSize; cellx++) {
            int index = plane + cellx;
            int color = grid.colors[index] & 255;
            boolean fluid = isSet(grid.fluids, index);
            if (color != 0 && (y == 0 || !neighborOccludes(grid.colors, grid.occluders, grid.fluids, index - planeSize, fluid))) {
               mask[cellx] = faceColor(BOTTOM_COLORS[color], fluid);
            }
         }

         int lowerBoundary = grid.verticalBoundary(y);
         greedy(
            mask,
            grid.width,
            grid.width,
            (x, z, width, length, colorx) -> builder.addHorizontal(
               (float)grid.horizontalBoundary(x),
               (float)grid.horizontalBoundary(z),
               (float)grid.horizontalBoundary(x + width),
               (float)grid.horizontalBoundary(z + length),
               lowerBoundary,
               colorx
            )
         );
      }
   }

   private static void meshVoxelWestAndEast(Map3DMesh.VoxelGrid grid, Map3DMesh.LayeredBuilder builder) {
      int planeSize = grid.width * grid.width;
      int[] mask = new int[grid.width * grid.height];

      for (int x = 0; x < grid.width; x++) {
         Arrays.fill(mask, 0);

         for (int y = 0; y < grid.height; y++) {
            int row = y * planeSize;

            for (int z = 0; z < grid.width; z++) {
               int index = row + z * grid.width + x;
               int color = grid.colors[index] & 255;
               boolean fluid = isSet(grid.fluids, index);
               if (color != 0 && (x == 0 || !neighborOccludes(grid.colors, grid.occluders, grid.fluids, index - 1, fluid))) {
                  mask[y * grid.width + z] = faceColor(X_SIDE_COLORS[color], fluid);
               }
            }
         }

         int westBoundary = grid.horizontalBoundary(x);
         greedy(
            mask,
            grid.width,
            grid.height,
            (zx, y, length, height, colorx) -> builder.addXSide(
               (float)westBoundary,
               (float)grid.horizontalBoundary(zx),
               (float)grid.horizontalBoundary(zx + length),
               grid.verticalBoundary(y),
               grid.verticalBoundary(y + height),
               colorx
            )
         );
         Arrays.fill(mask, 0);

         for (int y = 0; y < grid.height; y++) {
            int row = y * planeSize;

            for (int zx = 0; zx < grid.width; zx++) {
               int index = row + zx * grid.width + x;
               int color = grid.colors[index] & 255;
               boolean fluid = isSet(grid.fluids, index);
               if (color != 0 && (x + 1 >= grid.width || !neighborOccludes(grid.colors, grid.occluders, grid.fluids, index + 1, fluid))) {
                  mask[y * grid.width + zx] = faceColor(X_SIDE_COLORS[color], fluid);
               }
            }
         }

         int eastBoundary = grid.horizontalBoundary(x + 1);
         greedy(
            mask,
            grid.width,
            grid.height,
            (zxx, y, length, height, colorx) -> builder.addXSide(
               (float)eastBoundary,
               (float)grid.horizontalBoundary(zxx),
               (float)grid.horizontalBoundary(zxx + length),
               grid.verticalBoundary(y),
               grid.verticalBoundary(y + height),
               colorx
            )
         );
      }
   }

   private static void meshVoxelNorthAndSouth(Map3DMesh.VoxelGrid grid, Map3DMesh.LayeredBuilder builder) {
      int planeSize = grid.width * grid.width;
      int[] mask = new int[grid.width * grid.height];

      for (int z = 0; z < grid.width; z++) {
         Arrays.fill(mask, 0);

         for (int y = 0; y < grid.height; y++) {
            int row = y * planeSize + z * grid.width;

            for (int x = 0; x < grid.width; x++) {
               int index = row + x;
               int color = grid.colors[index] & 255;
               boolean fluid = isSet(grid.fluids, index);
               if (color != 0 && (z == 0 || !neighborOccludes(grid.colors, grid.occluders, grid.fluids, index - grid.width, fluid))) {
                  mask[y * grid.width + x] = faceColor(Z_SIDE_COLORS[color], fluid);
               }
            }
         }

         int northBoundary = grid.horizontalBoundary(z);
         greedy(
            mask,
            grid.width,
            grid.height,
            (xx, y, width, height, colorx) -> builder.addZSide(
               (float)grid.horizontalBoundary(xx),
               (float)grid.horizontalBoundary(xx + width),
               (float)northBoundary,
               grid.verticalBoundary(y),
               grid.verticalBoundary(y + height),
               colorx
            )
         );
         Arrays.fill(mask, 0);

         for (int y = 0; y < grid.height; y++) {
            int row = y * planeSize + z * grid.width;

            for (int xx = 0; xx < grid.width; xx++) {
               int index = row + xx;
               int color = grid.colors[index] & 255;
               boolean fluid = isSet(grid.fluids, index);
               if (color != 0 && (z + 1 >= grid.width || !neighborOccludes(grid.colors, grid.occluders, grid.fluids, index + grid.width, fluid))) {
                  mask[y * grid.width + xx] = faceColor(Z_SIDE_COLORS[color], fluid);
               }
            }
         }

         int southBoundary = grid.horizontalBoundary(z + 1);
         greedy(
            mask,
            grid.width,
            grid.height,
            (xxx, y, width, height, colorx) -> builder.addZSide(
               (float)grid.horizontalBoundary(xxx),
               (float)grid.horizontalBoundary(xxx + width),
               (float)southBoundary,
               grid.verticalBoundary(y),
               grid.verticalBoundary(y + height),
               colorx
            )
         );
      }
   }

   private static void meshTopAndBottom(Map3DMesh.VoxelData voxels, Map3DMesh.LayeredBuilder builder) {
      int[] mask = new int[16384];

      for (int y = 0; y < voxels.height; y++) {
         int plane = y * 16384;
         Arrays.fill(mask, 0);

         for (int column = 0; column < 16384; column++) {
            int index = plane + column;
            int color = voxels.layerColors[index] & 255;
            boolean fluid = isSet(voxels.layerFluids, index);
            if (color != 0
               && (y + 1 >= voxels.height || !neighborOccludes(voxels.layerColors, voxels.layerOccluders, voxels.layerFluids, index + 16384, fluid))) {
               mask[column] = faceColor(TOP_COLORS[color], fluid);
            }
         }

         int boundary = y + 1;
         greedy(
            mask,
            128,
            128,
            (x, z, width, length, colorx) -> builder.addHorizontal((float)x, (float)z, (float)(x + width), (float)(z + length), boundary, colorx)
         );
         Arrays.fill(mask, 0);

         for (int columnx = 0; columnx < 16384; columnx++) {
            int index = plane + columnx;
            int color = voxels.layerColors[index] & 255;
            boolean fluid = isSet(voxels.layerFluids, index);
            if (color != 0 && (y == 0 || !neighborOccludes(voxels.layerColors, voxels.layerOccluders, voxels.layerFluids, index - 16384, fluid))) {
               mask[columnx] = faceColor(BOTTOM_COLORS[color], fluid);
            }
         }

         int lowerBoundary = y;
         greedy(
            mask,
            128,
            128,
            (x, z, width, length, colorx) -> builder.addHorizontal((float)x, (float)z, (float)(x + width), (float)(z + length), lowerBoundary, colorx)
         );
      }
   }

   private static void meshWestAndEast(Map3DMesh.VoxelData voxels, Map3DMesh.LayeredBuilder builder) {
      int[] mask = new int[128 * voxels.height];

      for (int x = 0; x < 128; x++) {
         Arrays.fill(mask, 0);

         for (int z = 0; z < 128; z++) {
            int column = (z * 128 + x) * voxels.height;

            for (int y = 0; y < voxels.height; y++) {
               int index = column + y;
               int color = voxels.columnColors[index] & 255;
               boolean fluid = isSet(voxels.columnFluids, index);
               if (color != 0 && (x == 0 || !neighborOccludes(voxels.columnColors, voxels.columnOccluders, voxels.columnFluids, index - voxels.height, fluid))) {
                  mask[y * 128 + z] = faceColor(X_SIDE_COLORS[color], fluid);
               }
            }
         }

         int boundary = x;
         greedy(
            mask,
            128,
            voxels.height,
            (z, yx, length, height, colorx) -> builder.addXSide((float)boundary, (float)z, (float)(z + length), yx, yx + height, colorx)
         );
         Arrays.fill(mask, 0);

         for (int z = 0; z < 128; z++) {
            int column = (z * 128 + x) * voxels.height;

            for (int yx = 0; yx < voxels.height; yx++) {
               int index = column + yx;
               int color = voxels.columnColors[index] & 255;
               boolean fluid = isSet(voxels.columnFluids, index);
               if (color != 0
                  && (x + 1 >= 128 || !neighborOccludes(voxels.columnColors, voxels.columnOccluders, voxels.columnFluids, index + voxels.height, fluid))) {
                  mask[yx * 128 + z] = faceColor(X_SIDE_COLORS[color], fluid);
               }
            }
         }

         int upperBoundary = x + 1;
         greedy(
            mask,
            128,
            voxels.height,
            (z, yxx, length, height, colorx) -> builder.addXSide((float)upperBoundary, (float)z, (float)(z + length), yxx, yxx + height, colorx)
         );
      }
   }

   private static void meshNorthAndSouth(Map3DMesh.VoxelData voxels, Map3DMesh.LayeredBuilder builder) {
      int[] mask = new int[128 * voxels.height];

      for (int z = 0; z < 128; z++) {
         Arrays.fill(mask, 0);

         for (int y = 0; y < voxels.height; y++) {
            int row = y * 16384 + z * 128;

            for (int x = 0; x < 128; x++) {
               int index = row + x;
               int color = voxels.layerColors[index] & 255;
               boolean fluid = isSet(voxels.layerFluids, index);
               if (color != 0 && (z == 0 || !neighborOccludes(voxels.layerColors, voxels.layerOccluders, voxels.layerFluids, index - 128, fluid))) {
                  mask[y * 128 + x] = faceColor(Z_SIDE_COLORS[color], fluid);
               }
            }
         }

         int boundary = z;
         greedy(
            mask,
            128,
            voxels.height,
            (xx, y, width, height, colorx) -> builder.addZSide((float)xx, (float)(xx + width), (float)boundary, y, y + height, colorx)
         );
         Arrays.fill(mask, 0);

         for (int y = 0; y < voxels.height; y++) {
            int row = y * 16384 + z * 128;

            for (int xx = 0; xx < 128; xx++) {
               int index = row + xx;
               int color = voxels.layerColors[index] & 255;
               boolean fluid = isSet(voxels.layerFluids, index);
               if (color != 0 && (z + 1 >= 128 || !neighborOccludes(voxels.layerColors, voxels.layerOccluders, voxels.layerFluids, index + 128, fluid))) {
                  mask[y * 128 + xx] = faceColor(Z_SIDE_COLORS[color], fluid);
               }
            }
         }

         int upperBoundary = z + 1;
         greedy(
            mask,
            128,
            voxels.height,
            (xxx, y, width, height, colorx) -> builder.addZSide((float)xxx, (float)(xxx + width), (float)upperBoundary, y, y + height, colorx)
         );
      }
   }

   private static Map3DMesh.MeshLevel buildSurfaceLevel(Map3DMesh.SurfaceColumns columns, int mapScale, int stride) {
      Map3DMesh.SurfaceGrid surface = Map3DMesh.SurfaceGrid.from(columns, stride);
      Map3DMesh.LayeredBuilder builder = new Map3DMesh.LayeredBuilder(mapScale);
      meshSurfaceTops(surface, builder);
      meshSurfaceXSides(surface, builder);
      meshSurfaceZSides(surface, builder);
      return combine(builder);
   }

   private static void meshSurfaceTops(Map3DMesh.SurfaceGrid surface, Map3DMesh.LayeredBuilder builder) {
      int[] mask = new int[surface.width * surface.width];

      for (int index = 0; index < mask.length; index++) {
         int y = surface.terrainY[index];
         if (y >= 0) {
            mask[index] = surfaceKey(y + 1, surface.terrainColors[index] & 255);
         }
      }

      greedy(
         mask,
         surface.width,
         surface.width,
         (x, z, width, length, key) -> {
            int color = key & 0xFF;
            builder.addHorizontal(
               (float)surface.horizontalBoundary(x),
               (float)surface.horizontalBoundary(z),
               (float)surface.horizontalBoundary(x + width),
               (float)surface.horizontalBoundary(z + length),
               key >>> 8,
               TOP_COLORS[color]
            );
         }
      );
      Arrays.fill(mask, 0);

      for (int indexx = 0; indexx < mask.length; indexx++) {
         int y = surface.waterTop[indexx];
         if (y >= 0) {
            mask[indexx] = surfaceKey(y + 1, surface.waterColors[indexx] & 255);
         }
      }

      greedy(
         mask,
         surface.width,
         surface.width,
         (x, z, width, length, key) -> {
            int color = key & 0xFF;
            builder.addHorizontal(
               (float)surface.horizontalBoundary(x),
               (float)surface.horizontalBoundary(z),
               (float)surface.horizontalBoundary(x + width),
               (float)surface.horizontalBoundary(z + length),
               key >>> 8,
               faceColor(TOP_COLORS[color], true)
            );
         }
      );
   }

   private static void meshSurfaceXSides(Map3DMesh.SurfaceGrid surface, Map3DMesh.LayeredBuilder builder) {
      for (int z = 0; z < surface.width; z++) {
         for (int x = 0; x < surface.width; x++) {
            int index = z * surface.width + x;
            int z0 = surface.horizontalBoundary(z);
            int z1 = surface.horizontalBoundary(z + 1);
            int terrainY = surface.terrainY[index];
            if (terrainY >= 0) {
               int westY = x == 0 ? -1 : surface.terrainY[index - 1];
               if (terrainY > westY) {
                  builder.addXSide(
                     (float)surface.horizontalBoundary(x), (float)z0, (float)z1, westY + 1, terrainY + 1, X_SIDE_COLORS[surface.terrainColors[index] & 255]
                  );
               }

               int eastY = x + 1 == surface.width ? -1 : surface.terrainY[index + 1];
               if (terrainY > eastY) {
                  builder.addXSide(
                     (float)surface.horizontalBoundary(x + 1), (float)z0, (float)z1, eastY + 1, terrainY + 1, X_SIDE_COLORS[surface.terrainColors[index] & 255]
                  );
               }
            }

            int waterTop = surface.waterTop[index];
            if (waterTop >= 0) {
               addSurfaceWaterXSide(surface, builder, index, x - 1, z0, z1, x);
               addSurfaceWaterXSide(surface, builder, index, x + 1, z0, z1, x + 1);
            }
         }
      }
   }

   private static void addSurfaceWaterXSide(
      Map3DMesh.SurfaceGrid surface, Map3DMesh.LayeredBuilder builder, int index, int neighborX, int z0, int z1, int boundaryX
   ) {
      int neighborTop = -1;
      if (neighborX >= 0 && neighborX < surface.width) {
         int neighborIndex = index / surface.width * surface.width + neighborX;
         neighborTop = Math.max(surface.terrainY[neighborIndex], surface.waterTop[neighborIndex]);
      }

      int top = surface.waterTop[index];
      if (top > neighborTop) {
         int bottom = neighborTop < 0 ? surface.waterBottom[index] : Math.max(surface.waterBottom[index], neighborTop + 1);
         builder.addXSide(
            (float)surface.horizontalBoundary(boundaryX),
            (float)z0,
            (float)z1,
            bottom,
            top + 1,
            faceColor(X_SIDE_COLORS[surface.waterColors[index] & 255], true)
         );
      }
   }

   private static void meshSurfaceZSides(Map3DMesh.SurfaceGrid surface, Map3DMesh.LayeredBuilder builder) {
      for (int z = 0; z < surface.width; z++) {
         for (int x = 0; x < surface.width; x++) {
            int index = z * surface.width + x;
            int x0 = surface.horizontalBoundary(x);
            int x1 = surface.horizontalBoundary(x + 1);
            int terrainY = surface.terrainY[index];
            if (terrainY >= 0) {
               int northY = z == 0 ? -1 : surface.terrainY[index - surface.width];
               if (terrainY > northY) {
                  builder.addZSide(
                     (float)x0, (float)x1, (float)surface.horizontalBoundary(z), northY + 1, terrainY + 1, Z_SIDE_COLORS[surface.terrainColors[index] & 255]
                  );
               }

               int southY = z + 1 == surface.width ? -1 : surface.terrainY[index + surface.width];
               if (terrainY > southY) {
                  builder.addZSide(
                     (float)x0,
                     (float)x1,
                     (float)surface.horizontalBoundary(z + 1),
                     southY + 1,
                     terrainY + 1,
                     Z_SIDE_COLORS[surface.terrainColors[index] & 255]
                  );
               }
            }

            int waterTop = surface.waterTop[index];
            if (waterTop >= 0) {
               addSurfaceWaterZSide(surface, builder, index, z - 1, x0, x1, z);
               addSurfaceWaterZSide(surface, builder, index, z + 1, x0, x1, z + 1);
            }
         }
      }
   }

   private static void addSurfaceWaterZSide(
      Map3DMesh.SurfaceGrid surface, Map3DMesh.LayeredBuilder builder, int index, int neighborZ, int x0, int x1, int boundaryZ
   ) {
      int neighborTop = -1;
      if (neighborZ >= 0 && neighborZ < surface.width) {
         int neighborIndex = neighborZ * surface.width + index % surface.width;
         neighborTop = Math.max(surface.terrainY[neighborIndex], surface.waterTop[neighborIndex]);
      }

      int top = surface.waterTop[index];
      if (top > neighborTop) {
         int bottom = neighborTop < 0 ? surface.waterBottom[index] : Math.max(surface.waterBottom[index], neighborTop + 1);
         builder.addZSide(
            (float)x0,
            (float)x1,
            (float)surface.horizontalBoundary(boundaryZ),
            bottom,
            top + 1,
            faceColor(Z_SIDE_COLORS[surface.waterColors[index] & 255], true)
         );
      }
   }

   private static int surfaceKey(int boundaryY, int color) {
      return boundaryY << 8 | color;
   }

   private static int[] createColorLut(float factor) {
      int[] colors = new int[256];

      for (int encoded = 1; encoded < colors.length; encoded++) {
         colors[encoded] = shade(MapColor.getColorFromPackedId(encoded - 1), factor);
      }

      return colors;
   }

   private static int shade(int abgr, float factor) {
      int alpha = abgr >>> 24 & 0xFF;
      int red = Math.min(255, Math.round((abgr & 0xFF) * factor));
      int green = Math.min(255, Math.round((abgr >>> 8 & 0xFF) * factor));
      int blue = Math.min(255, Math.round((abgr >>> 16 & 0xFF) * factor));
      return alpha << 24 | red << 16 | green << 8 | blue;
   }

   private static int faceColor(int color, boolean fluid) {
      return fluid ? color & 16777215 | -1476395008 : color;
   }

   private static boolean neighborOccludes(byte[] colors, long[] occluders, long[] fluids, int neighborIndex, boolean fluidFace) {
      return fluidFace ? colors[neighborIndex] != 0 : isSet(occluders, neighborIndex) && !isSet(fluids, neighborIndex);
   }

   private static void greedy(int[] mask, int width, int height, Map3DMesh.RectangleConsumer consumer) {
      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            int color = mask[y * width + x];
            if (color != 0) {
               int rectangleWidth = 1;

               while (x + rectangleWidth < width && mask[y * width + x + rectangleWidth] == color) {
                  rectangleWidth++;
               }

               int rectangleHeight;
               label52:
               for (rectangleHeight = 1; y + rectangleHeight < height; rectangleHeight++) {
                  int rowStart = (y + rectangleHeight) * width + x;

                  for (int offset = 0; offset < rectangleWidth; offset++) {
                     if (mask[rowStart + offset] != color) {
                        break label52;
                     }
                  }
               }

               for (int clearY = 0; clearY < rectangleHeight; clearY++) {
                  Arrays.fill(mask, (y + clearY) * width + x, (y + clearY) * width + x + rectangleWidth, 0);
               }

               consumer.accept(x, y, rectangleWidth, rectangleHeight, color);
            }
         }
      }
   }

   private static Map3DMesh.MeshLevel combine(Map3DMesh.LayeredBuilder... builders) {
      Map3DMesh.Builder[] opaqueBuilders = new Map3DMesh.Builder[builders.length];
      Map3DMesh.Builder[] waterBuilders = new Map3DMesh.Builder[builders.length];

      for (int index = 0; index < builders.length; index++) {
         opaqueBuilders[index] = builders[index].opaque;
         waterBuilders[index] = builders[index].water;
      }

      return new Map3DMesh.MeshLevel(combineParts(opaqueBuilders), combineParts(waterBuilders));
   }

   private static Map3DMesh.MeshPart combineParts(Map3DMesh.Builder... builders) {
      int quadCount = 0;

      for (Map3DMesh.Builder builder : builders) {
         quadCount += builder.size;
      }

      float[] positions = new float[quadCount * 12];
      int[] colors = new int[quadCount];
      int quadOffset = 0;

      for (Map3DMesh.Builder builder : builders) {
         System.arraycopy(builder.positions, 0, positions, quadOffset * 12, builder.size * 12);
         System.arraycopy(builder.colors, 0, colors, quadOffset, builder.size);
         quadOffset += builder.size;
      }

      byte[] boundaryEdges = new byte[quadCount];

      for (int quad = 0; quad < quadCount; quad++) {
         boundaryEdges[quad] = boundaryEdge(positions, quad * 12);
      }

      return new Map3DMesh.MeshPart(positions, colors, boundaryEdges);
   }

   private static byte boundaryEdge(float[] positions, int start) {
      if (allVerticesEqual(positions, start, 0, 0.0F)) {
         return 1;
      } else if (allVerticesEqual(positions, start, 0, 128.0F)) {
         return 2;
      } else if (allVerticesEqual(positions, start, 1, 0.0F)) {
         return 4;
      } else {
         return (byte)(allVerticesEqual(positions, start, 1, 128.0F) ? 8 : 0);
      }
   }

   private static boolean allVerticesEqual(float[] positions, int start, int axis, float expected) {
      for (int vertex = 0; vertex < 4; vertex++) {
         if (positions[start + vertex * 3 + axis] != expected) {
            return false;
         }
      }

      return true;
   }

   private static boolean isSet(long[] words, int index) {
      int word = index >>> 6;
      return word < words.length && (words[word] & 1L << (index & 63)) != 0L;
   }

   private static void set(long[] words, int index) {
      words[index >>> 6] = words[index >>> 6] | 1L << (index & 63);
   }

   public void emitOpaque(Pose pose, VertexConsumer consumer, int packedLight, int detailLevel, int startY) {
      this.emit(this.levels[detailLevel].opaque, pose, consumer, packedLight, 0, startY);
   }

   public void emitWater(Pose pose, VertexConsumer consumer, int packedLight, int hiddenEdges, int detailLevel, int startY) {
      this.emit(this.levels[detailLevel].water, pose, consumer, packedLight, hiddenEdges, startY);
   }

   private void emit(Map3DMesh.MeshPart part, Pose pose, VertexConsumer consumer, int packedLight, int hiddenEdges, int startY) {
      if (startY < (long)this.volumeMinY + this.volumeHeight) {
         boolean clipping = startY > this.volumeMinY;
         float cutoffDepth = clipping ? this.depth(startY - this.volumeMinY) : Float.POSITIVE_INFINITY;
         float cutoffOffset = clipping ? -0.05F - cutoffDepth : 0.0F;

         for (int quad = 0; quad < part.colors.length; quad++) {
            if ((part.boundaryEdges[quad] & hiddenEdges) == 0) {
               int position = quad * 12;
               if (!clipping || !isBelowCutoff(part.positions, position, cutoffDepth)) {
                  for (int vertex = 0; vertex < 4; vertex++) {
                     int vertexPosition = position + vertex * 3;
                     float vertexDepth = part.positions[vertexPosition + 2];
                     float visibleDepth = clipping ? Math.min(vertexDepth, cutoffDepth) + cutoffOffset : vertexDepth;
                     consumer.addVertex(pose, part.positions[vertexPosition], part.positions[vertexPosition + 1], visibleDepth)
                        .setColor(part.colors[quad])
                        .setLight(packedLight);
                  }
               }
            }
         }
      }
   }

   private float depth(int localY) {
      return -0.05F - localY * (1.0F / this.mapScale);
   }

   private static boolean isBelowCutoff(float[] positions, int start, float cutoffDepth) {
      float firstDepth = positions[start + 2];
      boolean horizontal = positions[start + 5] == firstDepth && positions[start + 8] == firstDepth && positions[start + 11] == firstDepth;
      if (horizontal) {
         return firstDepth > cutoffDepth;
      } else {
         float furthestDepth = firstDepth;

         for (int vertex = 1; vertex < 4; vertex++) {
            furthestDepth = Math.min(furthestDepth, positions[start + vertex * 3 + 2]);
         }

         return furthestDepth >= cutoffDepth;
      }
   }

   public int quadCount(int detailLevel) {
      return this.opaqueQuadCount(detailLevel) + this.waterQuadCount(detailLevel);
   }

   public int opaqueQuadCount(int detailLevel) {
      return this.levels[detailLevel].opaque.colors.length;
   }

   public int waterQuadCount(int detailLevel) {
      return this.levels[detailLevel].water.colors.length;
   }

   public int fullQuadCount() {
      return this.quadCount(0);
   }

   public int halfVolumeQuadCount() {
      return this.quadCount(1);
   }

   public int thirdVolumeQuadCount() {
      return this.quadCount(2);
   }

   public int surfaceQuadCount() {
      return this.quadCount(3);
   }

   private static final class Builder {
      private final float depthPerBlock;
      private float[] positions = new float[49152];
      private int[] colors = new int[4096];
      private int size;

      private Builder(int mapScale) {
         this.depthPerBlock = 1.0F / mapScale;
      }

      private void addHorizontal(float x0, float z0, float x1, float z1, int y, int color) {
         float depth = this.depth(y);
         this.addQuad(x0, z0, depth, x0, z1, depth, x1, z1, depth, x1, z0, depth, color);
      }

      private void addXSide(float x, float z0, float z1, int y0, int y1, int color) {
         this.addQuad(x, z0, this.depth(y0), x, z1, this.depth(y0), x, z1, this.depth(y1), x, z0, this.depth(y1), color);
      }

      private void addZSide(float x0, float x1, float z, int y0, int y1, int color) {
         this.addQuad(x0, z, this.depth(y0), x1, z, this.depth(y0), x1, z, this.depth(y1), x0, z, this.depth(y1), color);
      }

      private float depth(int y) {
         return -0.05F - y * this.depthPerBlock;
      }

      private void addQuad(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, int color) {
         this.ensureCapacity(this.size + 1);
         int start = this.size * 12;
         this.positions[start] = x0;
         this.positions[start + 1] = y0;
         this.positions[start + 2] = z0;
         this.positions[start + 3] = x1;
         this.positions[start + 4] = y1;
         this.positions[start + 5] = z1;
         this.positions[start + 6] = x2;
         this.positions[start + 7] = y2;
         this.positions[start + 8] = z2;
         this.positions[start + 9] = x3;
         this.positions[start + 10] = y3;
         this.positions[start + 11] = z3;
         this.colors[this.size] = color;
         this.size++;
      }

      private void ensureCapacity(int wanted) {
         if (wanted > this.colors.length) {
            int newCapacity = Math.max(wanted, this.colors.length * 2);
            this.colors = Arrays.copyOf(this.colors, newCapacity);
            this.positions = Arrays.copyOf(this.positions, newCapacity * 12);
         }
      }
   }

   private static final class LayeredBuilder {
      private final Map3DMesh.Builder opaque;
      private final Map3DMesh.Builder water;

      private LayeredBuilder(int mapScale) {
         this.opaque = new Map3DMesh.Builder(mapScale);
         this.water = new Map3DMesh.Builder(mapScale);
      }

      private Map3DMesh.Builder layer(int color) {
         return color >>> 24 == 255 ? this.opaque : this.water;
      }

      private void addHorizontal(float x0, float z0, float x1, float z1, int y, int color) {
         this.layer(color).addHorizontal(x0, z0, x1, z1, y, color);
      }

      private void addXSide(float x, float z0, float z1, int y0, int y1, int color) {
         this.layer(color).addXSide(x, z0, z1, y0, y1, color);
      }

      private void addZSide(float x0, float x1, float z, int y0, int y1, int color) {
         this.layer(color).addZSide(x0, x1, z, y0, y1, color);
      }
   }

   private record MeshLevel(Map3DMesh.MeshPart opaque, Map3DMesh.MeshPart water) {
   }

   private record MeshPart(float[] positions, int[] colors, byte[] boundaryEdges) {
   }

   private interface RectangleConsumer {
      void accept(int var1, int var2, int var3, int var4, int var5);
   }

   private record SurfaceColumns(int[] terrainY, byte[] terrainColors, int[] waterBottom, int[] waterTop, byte[] waterColors) {
      private static Map3DMesh.SurfaceColumns from(Map3DMesh.VoxelData voxels) {
         int[] terrainY = new int[16384];
         byte[] terrainColors = new byte[16384];
         int[] waterBottom = new int[16384];
         int[] waterTop = new int[16384];
         byte[] waterColors = new byte[16384];
         Arrays.fill(terrainY, -1);
         Arrays.fill(waterBottom, -1);
         Arrays.fill(waterTop, -1);

         for (int column = 0; column < 16384; column++) {
            int columnStart = column * voxels.height;
            boolean trackingTopWater = false;
            boolean passedTopWater = false;

            for (int y = voxels.height - 1; y >= 0; y--) {
               int index = columnStart + y;
               int color = voxels.columnColors[index] & 255;
               boolean fluid = Map3DMesh.isSet(voxels.columnFluids, index);
               if (terrainY[column] < 0 && color != 0 && !fluid) {
                  terrainY[column] = y;
                  terrainColors[column] = (byte)color;
               }

               if (!passedTopWater && fluid) {
                  if (!trackingTopWater) {
                     waterTop[column] = y;
                     waterColors[column] = (byte)color;
                     trackingTopWater = true;
                  }

                  waterBottom[column] = y;
               } else if (trackingTopWater) {
                  trackingTopWater = false;
                  passedTopWater = true;
               }

               if (terrainY[column] >= 0 && passedTopWater) {
                  break;
               }
            }
         }

         return new Map3DMesh.SurfaceColumns(terrainY, terrainColors, waterBottom, waterTop, waterColors);
      }
   }

   private record SurfaceGrid(int width, int stride, int[] terrainY, byte[] terrainColors, int[] waterBottom, int[] waterTop, byte[] waterColors) {
      private static Map3DMesh.SurfaceGrid from(Map3DMesh.SurfaceColumns columns, int stride) {
         int width = (128 + stride - 1) / stride;
         int size = width * width;
         int[] terrainY = new int[size];
         byte[] terrainColors = new byte[size];
         int[] waterBottom = new int[size];
         int[] waterTop = new int[size];
         byte[] waterColors = new byte[size];
         Arrays.fill(terrainY, -1);
         Arrays.fill(waterBottom, -1);
         Arrays.fill(waterTop, -1);

         for (int gridZ = 0; gridZ < width; gridZ++) {
            for (int gridX = 0; gridX < width; gridX++) {
               int gridIndex = gridZ * width + gridX;
               int waterSamples = 0;
               int lowestWater = Integer.MAX_VALUE;
               int startZ = gridZ * stride;
               int endZ = Math.min(startZ + stride, 128);
               int startX = gridX * stride;
               int endX = Math.min(startX + stride, 128);
               int requiredWaterSamples = ((endZ - startZ) * (endX - startX) + 1) / 2;

               for (int z = startZ; z < endZ; z++) {
                  for (int x = startX; x < endX; x++) {
                     int column = z * 128 + x;
                     if (columns.terrainY[column] > terrainY[gridIndex]) {
                        terrainY[gridIndex] = columns.terrainY[column];
                        terrainColors[gridIndex] = columns.terrainColors[column];
                     }

                     if (columns.waterTop[column] >= 0) {
                        waterSamples++;
                        lowestWater = Math.min(lowestWater, columns.waterBottom[column]);
                        if (columns.waterTop[column] > waterTop[gridIndex]) {
                           waterTop[gridIndex] = columns.waterTop[column];
                           waterColors[gridIndex] = columns.waterColors[column];
                        }
                     }
                  }
               }

               if (waterSamples >= requiredWaterSamples && waterTop[gridIndex] > terrainY[gridIndex]) {
                  waterBottom[gridIndex] = lowestWater;
               } else {
                  waterTop[gridIndex] = -1;
                  waterColors[gridIndex] = 0;
               }
            }
         }

         return new Map3DMesh.SurfaceGrid(width, stride, terrainY, terrainColors, waterBottom, waterTop, waterColors);
      }

      private int horizontalBoundary(int cell) {
         return Math.min(cell * this.stride, 128);
      }
   }

   private record VoxelData(
      int height, byte[] columnColors, long[] columnOccluders, long[] columnFluids, byte[] layerColors, long[] layerOccluders, long[] layerFluids
   ) {
      private static Map3DMesh.VoxelData from(Map3DVolume volume) {
         int height = volume.height();
         byte[] columnColors = volume.copyColors();
         long[] columnOccluders = volume.copyOccluderWords();
         long[] columnFluids = volume.copyFluidWords();
         byte[] layerColors = new byte[columnColors.length];
         long[] layerOccluders = new long[columnColors.length + 63 >>> 6];
         long[] layerFluids = new long[columnColors.length + 63 >>> 6];

         for (int column = 0; column < 16384; column++) {
            int columnStart = column * height;

            for (int y = 0; y < height; y++) {
               int columnIndex = columnStart + y;
               int layerIndex = y * 16384 + column;
               layerColors[layerIndex] = columnColors[columnIndex];
               if (Map3DMesh.isSet(columnOccluders, columnIndex)) {
                  Map3DMesh.set(layerOccluders, layerIndex);
               }

               if (Map3DMesh.isSet(columnFluids, columnIndex)) {
                  Map3DMesh.set(layerFluids, layerIndex);
               }
            }
         }

         return new Map3DMesh.VoxelData(height, columnColors, columnOccluders, columnFluids, layerColors, layerOccluders, layerFluids);
      }
   }

   private record VoxelGrid(int width, int height, int sourceHeight, int stride, byte[] colors, long[] occluders, long[] fluids) {
      private static Map3DMesh.VoxelGrid from(Map3DMesh.VoxelData source, int stride) {
         int width = (128 + stride - 1) / stride;
         int height = (source.height + stride - 1) / stride;
         int size = width * width * height;
         byte[] colors = new byte[size];
         long[] occluders = new long[size + 63 >>> 6];
         long[] fluids = new long[size + 63 >>> 6];
         int[] materialCounts = new int[512];
         int[] touchedMaterials = new int[stride * stride * stride];

         for (int gridY = 0; gridY < height; gridY++) {
            int sourceY0 = gridY * stride;
            int sourceY1 = Math.min(sourceY0 + stride, source.height);

            for (int gridZ = 0; gridZ < width; gridZ++) {
               int sourceZ0 = gridZ * stride;
               int sourceZ1 = Math.min(sourceZ0 + stride, 128);

               for (int gridX = 0; gridX < width; gridX++) {
                  int sourceX0 = gridX * stride;
                  int sourceX1 = Math.min(sourceX0 + stride, 128);
                  int solidCount = 0;
                  int fluidCount = 0;
                  int solidBestCount = 0;
                  int fluidBestCount = 0;
                  int solidColor = 0;
                  int fluidColor = 0;
                  int touchedCount = 0;

                  for (int y = sourceY0; y < sourceY1; y++) {
                     int layer = y * 16384;

                     for (int z = sourceZ0; z < sourceZ1; z++) {
                        int row = layer + z * 128;

                        for (int x = sourceX0; x < sourceX1; x++) {
                           int sourceIndex = row + x;
                           int color = source.layerColors[sourceIndex] & 255;
                           if (color != 0) {
                              boolean fluid = Map3DMesh.isSet(source.layerFluids, sourceIndex);
                              int material = color + (fluid ? 256 : 0);
                              int materialCount = ++materialCounts[material];
                              if (materialCount == 1) {
                                 touchedMaterials[touchedCount++] = material;
                              }

                              if (fluid) {
                                 fluidCount++;
                                 if (materialCount >= fluidBestCount) {
                                    fluidBestCount = materialCount;
                                    fluidColor = color;
                                 }
                              } else {
                                 solidCount++;
                                 if (materialCount >= solidBestCount) {
                                    solidBestCount = materialCount;
                                    solidColor = color;
                                 }
                              }
                           }
                        }
                     }
                  }

                  int index = (gridY * width + gridZ) * width + gridX;
                  if (fluidCount > 0 && fluidCount >= solidCount) {
                     colors[index] = (byte)fluidColor;
                     Map3DMesh.set(fluids, index);
                     Map3DMesh.set(occluders, index);
                  } else if (solidCount > 0) {
                     colors[index] = (byte)solidColor;
                     Map3DMesh.set(occluders, index);
                  }

                  for (int touched = 0; touched < touchedCount; touched++) {
                     materialCounts[touchedMaterials[touched]] = 0;
                  }
               }
            }
         }

         return new Map3DMesh.VoxelGrid(width, height, source.height, stride, colors, occluders, fluids);
      }

      private int horizontalBoundary(int cell) {
         return Math.min(cell * this.stride, 128);
      }

      private int verticalBoundary(int cell) {
         return Math.min(cell * this.stride, this.sourceHeight);
      }
   }
}
