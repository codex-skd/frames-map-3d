package com.skd.framesmap3d.map;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.BitSet;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.MapColor.Brightness;

public final class Map3DVolume {
   public static final int WIDTH = 128;
   public static final int MAX_SUPPORTED_HEIGHT = 1024;
   private static final int MAGIC = 860114256;
   private static final int FORMAT_VERSION = 4;
   private static final int COLUMN_COUNT = 16384;
   private static final int MIN_COLUMNS_PER_BATCH = 16;
   private static final int[] NORMAL_MAP_COLORS = createNormalMapColors();
   private final int centerX;
   private final int centerZ;
   private final byte scale;
   private final int minY;
   private final int height;
   private final byte[] colors;
   private final BitSet occluders;
   private final BitSet fluids;
   private final BitSet scannedColumns;
   private long revision;
   private boolean initialScanComplete;
   private int scanCursor;
   private boolean captureInProgress;
   private boolean captureMissingOnly;
   private boolean captureStaged;
   private boolean passChanged;
   private final BitSet captureTargets = new BitSet(16384);
   private byte[] captureVanillaColors;
   private byte[] captureColors;
   private BitSet captureOccluders;
   private BitSet captureFluids;
   private BitSet captureScannedColumns;
   private long cachedRevision = Long.MIN_VALUE;
   private byte[] cachedCompressed;

   private Map3DVolume(int centerX, int centerZ, byte scale, int minY, int height) {
      if (height > 0 && height <= 1024) {
         this.centerX = centerX;
         this.centerZ = centerZ;
         this.scale = scale;
         this.minY = minY;
         this.height = height;
         this.colors = new byte[Math.multiplyExact(16384, height)];
         this.occluders = new BitSet(this.colors.length);
         this.fluids = new BitSet(this.colors.length);
         this.scannedColumns = new BitSet(16384);
      } else {
         throw new IllegalArgumentException("Unsupported map height: " + height);
      }
   }

   private Map3DVolume(
      int centerX,
      int centerZ,
      byte scale,
      int minY,
      int height,
      long revision,
      byte[] colors,
      BitSet occluders,
      BitSet fluids,
      BitSet scannedColumns,
      boolean initialScanComplete
   ) {
      this.centerX = centerX;
      this.centerZ = centerZ;
      this.scale = scale;
      this.minY = minY;
      this.height = height;
      this.revision = revision;
      this.colors = colors;
      this.occluders = occluders;
      this.fluids = fluids;
      this.scannedColumns = scannedColumns;
      this.initialScanComplete = initialScanComplete;
   }

   public static Map3DVolume create(int centerX, int centerZ, byte scale, int minY, int height) {
      return new Map3DVolume(centerX, centerZ, scale, minY, height);
   }

   public boolean matches(int centerX, int centerZ, byte scale, int minY, int height) {
      return this.centerX == centerX && this.centerZ == centerZ && this.scale == scale && this.minY == minY && this.height == height;
   }

   public boolean beginCapturePass(byte[] vanillaColors, boolean missingOnly) {
      if (this.captureInProgress) {
         return false;
      } else {
         this.scanCursor = 0;
         this.captureMissingOnly = missingOnly || !this.initialScanComplete;
         this.passChanged = false;
         this.captureTargets.clear();
         this.captureVanillaColors = vanillaColors;
         this.includeNewCaptureTargets();
         if (this.captureTargets.isEmpty()) {
            this.clearCaptureState();
            return false;
         } else {
            this.captureStaged = this.initialScanComplete;
            if (this.captureStaged) {
               this.captureColors = this.colors.clone();
               this.captureOccluders = (BitSet) this.occluders.clone();
               this.captureFluids = (BitSet) this.fluids.clone();
               this.captureScannedColumns = (BitSet) this.scannedColumns.clone();
            } else {
               this.captureColors = this.colors;
               this.captureOccluders = this.occluders;
               this.captureFluids = this.fluids;
               this.captureScannedColumns = this.scannedColumns;
            }

            this.captureInProgress = true;
            return true;
         }
      }
   }

   public CaptureBatchResult captureBatch(ServerLevel level, long deadlineNanos) {
      if (!this.captureInProgress) {
         throw new IllegalStateException("No 3D map capture pass is active");
      } else {
         int scaleFactor = 1 << this.scale;
         int attempted = 0;
         int captured = 0;
         boolean batchChanged = false;

         while (attempted < 16 || System.nanoTime() < deadlineNanos) {
            int column;
            if (this.initialScanComplete && !this.captureMissingOnly) {
               column = this.captureTargets.nextSetBit(this.scanCursor);
               if (column < 0) {
                  this.scanCursor = 16384;
                  break;
               }

               this.scanCursor = column + 1;
            } else {
               column = this.nextMissingTarget(this.scanCursor);
               if (column < 0) {
                  this.scanCursor = 16384;
                  break;
               }

               this.scanCursor = column + 1;
            }

            attempted++;
            int mapX = column % 128;
            int mapZ = column / 128;
            ColumnSample sample = this.sampleColumn(level, mapX, mapZ, scaleFactor);
            if (sample != null) {
               captured++;
               batchChanged |= this.applyColumn(mapX, mapZ, sample);
            }
         }

         this.passChanged |= batchChanged;
         if (this.scanCursor >= 16384) {
            int firstNewTarget = this.includeNewCaptureTargets();
            if (firstNewTarget >= 0) {
               this.scanCursor = firstNewTarget;
            }
         }

         boolean complete = this.scanCursor >= 16384;
         boolean publishedRevision = false;
         int totalCapturedColumns = this.captureScannedColumns.cardinality();
         boolean targetsCaptured = this.targetsAreCaptured();
         if (complete) {
            boolean refreshPass = this.initialScanComplete;
            boolean becameReady = !refreshPass && !this.captureTargets.isEmpty() && targetsCaptured;
            if (this.passChanged) {
               if (this.captureStaged) {
                  System.arraycopy(this.captureColors, 0, this.colors, 0, this.colors.length);
                  this.occluders.clear();
                  this.occluders.or(this.captureOccluders);
                  this.fluids.clear();
                  this.fluids.or(this.captureFluids);
                  this.scannedColumns.clear();
                  this.scannedColumns.or(this.captureScannedColumns);
               }

               this.invalidateCompressedSnapshot();
            }

            this.initialScanComplete |= becameReady;
            if (refreshPass && this.passChanged || becameReady) {
               this.revision++;
               publishedRevision = true;
               this.invalidateCompressedSnapshot();
            }

            this.clearCaptureState();
         }

         return new CaptureBatchResult(
            complete && (this.passChanged || publishedRevision), complete, attempted, captured, totalCapturedColumns, targetsCaptured
         );
      }
   }

   private int includeNewCaptureTargets() {
      int firstNewTarget = -1;
      int targetCount = Math.min(16384, this.captureVanillaColors.length);

      for (int column = 0; column < targetCount; column++) {
         if (this.captureVanillaColors[column] != 0 && !this.captureTargets.get(column)) {
            this.captureTargets.set(column);
            if (firstNewTarget < 0) {
               firstNewTarget = column;
            }
         }
      }

      return firstNewTarget;
   }

   private void clearCaptureState() {
      this.captureInProgress = false;
      this.captureMissingOnly = false;
      this.captureStaged = false;
      this.captureVanillaColors = null;
      this.captureColors = null;
      this.captureOccluders = null;
      this.captureFluids = null;
      this.captureScannedColumns = null;
   }

   private int nextMissingTarget(int fromColumn) {
      int column = this.captureTargets.nextSetBit(fromColumn);

      while (column >= 0 && this.captureScannedColumns.get(column)) {
         column = this.captureTargets.nextSetBit(column + 1);
      }

      return column;
   }

   private boolean targetsAreCaptured() {
      for (int column = this.captureTargets.nextSetBit(0); column >= 0; column = this.captureTargets.nextSetBit(column + 1)) {
         if (!this.captureScannedColumns.get(column)) {
            return false;
         }
      }

      return true;
   }

   private ColumnSample sampleColumn(ServerLevel level, int mapX, int mapZ, int scaleFactor) {
      int cellX = (Math.floorDiv(this.centerX, scaleFactor) + mapX - 64) * scaleFactor;
      int cellZ = (Math.floorDiv(this.centerZ, scaleFactor) + mapZ - 64) * scaleFactor;
      if (scaleFactor == 1) {
         LevelChunk chunk = level.getChunk(cellX >> 4, cellZ >> 4);
         return chunk == null ? null : this.sampleSingleColumn(level, cellX, cellZ, chunk);
      } else {
         int[] offsets = new int[]{scaleFactor / 4, scaleFactor * 3 / 4};
         SamplePoint[] points = new SamplePoint[offsets.length * offsets.length];
         int pointCount = 0;

         for (int xOffset : offsets) {
            for (int zOffset : offsets) {
               int x = cellX + xOffset;
               int z = cellZ + zOffset;
               LevelChunk chunk = level.getChunk(x >> 4, z >> 4);
               if (chunk != null) {
                  points[pointCount++] = new SamplePoint(x, z, x & 15, z & 15, chunk.getSections(), new MutableBlockPos());
               }
            }
         }

         if (pointCount == 0) {
            return null;
         } else {
            byte[] sampledColors = new byte[this.height];
            BitSet sampledOccluders = new BitSet(this.height);
            BitSet sampledFluids = new BitSet(this.height);
            int[] samples = new int[points.length];

            for (int yIndex = 0; yIndex < this.height; yIndex++) {
               int y = this.minY + yIndex;
               int sampleCount = 0;
               int dominantColor = -1;
               int dominantCount = 0;
               int dominantOccluders = 0;
               int dominantFluids = 0;

               for (int pointIndex = 0; pointIndex < pointCount; pointIndex++) {
                  SamplePoint point = points[pointIndex];
                  BlockState state = point.stateAt(yIndex);
                  if (state != null) {
                     int sample = sampleState(level, point.pos.set(point.x, y, point.z), state);
                     if (sample >= 0) {
                        samples[sampleCount++] = sample;
                     }
                  }
               }

               for (int sampleIndex = 0; sampleIndex < sampleCount; sampleIndex++) {
                  int color = samples[sampleIndex] & 0xFF;
                  int count = 0;
                  int occluderCount = 0;
                  int fluidCount = 0;

                  for (int compareIndex = 0; compareIndex < sampleCount; compareIndex++) {
                     if ((samples[compareIndex] & 0xFF) == color) {
                        count++;
                        if ((samples[compareIndex] & 256) != 0) {
                           occluderCount++;
                        }

                        if ((samples[compareIndex] & 512) != 0) {
                           fluidCount++;
                        }
                     }
                  }

                  if (count > dominantCount) {
                     dominantColor = color;
                     dominantCount = count;
                     dominantOccluders = occluderCount;
                     dominantFluids = fluidCount;
                  }
               }

               if (dominantColor >= 0) {
                  sampledColors[yIndex] = (byte) NORMAL_MAP_COLORS[dominantColor];
                  if (dominantOccluders * 2 >= dominantCount) {
                     sampledOccluders.set(yIndex);
                  }

                  if (dominantFluids * 2 >= dominantCount) {
                     sampledFluids.set(yIndex);
                  }
               }
            }

            return new ColumnSample(sampledColors, sampledOccluders, sampledFluids);
         }
      }
   }

   private ColumnSample sampleSingleColumn(ServerLevel level, int x, int z, LevelChunk chunk) {
      byte[] sampledColors = new byte[this.height];
      BitSet sampledOccluders = new BitSet(this.height);
      BitSet sampledFluids = new BitSet(this.height);
      LevelChunkSection[] sections = chunk.getSections();
      MutableBlockPos pos = new MutableBlockPos();
      int localX = x & 15;
      int localZ = z & 15;

      for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
         int firstYIndex = sectionIndex << 4;
         if (firstYIndex >= this.height) {
            break;
         }

         LevelChunkSection section = sections[sectionIndex];
         if (!section.hasOnlyAir()) {
            int sectionHeight = Math.min(16, this.height - firstYIndex);

            for (int localY = 0; localY < sectionHeight; localY++) {
               int yIndex = firstYIndex + localY;
               BlockState state = section.getBlockState(localX, localY, localZ);
               int sample = sampleState(level, pos.set(x, this.minY + yIndex, z), state);
               if (sample >= 0) {
                  sampledColors[yIndex] = (byte) NORMAL_MAP_COLORS[sample & 0xFF];
                  if ((sample & 256) != 0) {
                     sampledOccluders.set(yIndex);
                  }

                  if ((sample & 512) != 0) {
                     sampledFluids.set(yIndex);
                  }
               }
            }
         }
      }

      return new ColumnSample(sampledColors, sampledOccluders, sampledFluids);
   }

   private static int sampleState(ServerLevel level, MutableBlockPos pos, BlockState state) {
      FluidState fluidState = state.getFluidState();
      boolean hasFluid = !fluidState.isEmpty();
      if (hasFluid || !state.isAir() && state.getRenderShape() != RenderShape.INVISIBLE) {
         BlockState colorState = hasFluid ? fluidState.createLegacyBlock() : state;
         MapColor mapColor = colorState.getMapColor(level, pos); // TODO(frames_map_3d): verify getMapColor signature in 1.21.1
         return mapColor != MapColor.NONE && mapColor.id >= 0 && mapColor.id < NORMAL_MAP_COLORS.length
            ? mapColor.id | (!hasFluid && !state.isSolidRender(level, pos) ? 0 : 256) | (hasFluid ? 512 : 0)
            : -1;
      } else {
         return -1;
      }
   }

   private boolean applyColumn(int mapX, int mapZ, ColumnSample sample) {
      int column = columnIndex(mapX, mapZ);
      int start = column * this.height;
      boolean changed = !this.captureScannedColumns.get(column);

      for (int y = 0; y < this.height; y++) {
         int index = start + y;
         byte newColor = sample.colors[y];
         boolean newOccluder = sample.occluders.get(y);
         boolean newFluid = sample.fluids.get(y);
         if (this.captureColors[index] != newColor || this.captureOccluders.get(index) != newOccluder || this.captureFluids.get(index) != newFluid) {
            this.captureColors[index] = newColor;
            this.captureOccluders.set(index, newOccluder);
            this.captureFluids.set(index, newFluid);
            changed = true;
         }
      }

      this.captureScannedColumns.set(column);
      return changed;
   }

   private void invalidateCompressedSnapshot() {
      this.cachedRevision = Long.MIN_VALUE;
      this.cachedCompressed = null;
   }

   private static int[] createNormalMapColors() {
      int[] result = new int[64];

      for (int color = 0; color < result.length; color++) {
         result[color] = (MapColor.byId(color).getPackedId(Brightness.NORMAL) & 255) + 1;
      }

      return result;
   }

   public synchronized byte[] compressedSnapshot() {
      if (this.cachedCompressed != null && this.cachedRevision == this.revision) {
         return this.cachedCompressed;
      } else {
         try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            Deflater deflater = new Deflater(1);

            try (DataOutputStream output = new DataOutputStream(new DeflaterOutputStream(bytes, deflater))) {
               output.writeInt(860114256);
               output.writeInt(4);
               output.writeInt(this.centerX);
               output.writeInt(this.centerZ);
               output.writeByte(this.scale);
               output.writeInt(this.minY);
               output.writeInt(this.height);
               output.writeLong(this.revision);
               output.writeInt(this.colors.length);
               output.write(this.colors);
               writeByteArray(output, this.occluders.toByteArray());
               writeByteArray(output, this.fluids.toByteArray());
               writeByteArray(output, this.scannedColumns.toByteArray());
               output.writeBoolean(this.initialScanComplete);
            }

            this.cachedCompressed = bytes.toByteArray();
            this.cachedRevision = this.revision;
            return this.cachedCompressed;
         } catch (IOException var8) {
            throw new IllegalStateException("Could not compress 3D map data", var8);
         }
      }
   }

   public static Map3DVolume fromCompressed(byte[] compressed) throws IOException {
      try {
         Map3DVolume var18;
         try (DataInputStream input = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(compressed)))) {
            if (input.readInt() != 860114256) {
               throw new IOException("Invalid 3D map data magic");
            }

            int formatVersion = input.readInt();
            if (formatVersion < 1 || formatVersion > 4) {
               throw new IOException("Unsupported 3D map data version");
            }

            int centerX = input.readInt();
            int centerZ = input.readInt();
            byte scale = input.readByte();
            int minY = input.readInt();
            int height = input.readInt();
            long revision = input.readLong();
            if (height <= 0 || height > 1024) {
               throw new IOException("Invalid 3D map height: " + height);
            }

            int expectedColors = Math.multiplyExact(16384, height);
            int colorLength = input.readInt();
            if (colorLength != expectedColors) {
               throw new IOException("Invalid 3D map color count: " + colorLength);
            }

            byte[] colors = input.readNBytes(colorLength);
            if (colors.length != colorLength) {
               throw new IOException("Truncated 3D map colors");
            }

            byte[] occluderBytes = readByteArray(input, (expectedColors + 7) / 8);
            byte[] fluidBytes = formatVersion >= 4 ? readByteArray(input, (expectedColors + 7) / 8) : new byte[0];
            byte[] scannedBytes = readByteArray(input, 2048);
            boolean initialScanComplete = formatVersion >= 2 && input.readBoolean();
            BitSet scannedColumns = BitSet.valueOf(scannedBytes);
            if (formatVersion < 4) {
               scannedColumns.clear();
               initialScanComplete = false;
            }

            var18 = new Map3DVolume(
               centerX,
               centerZ,
               scale,
               minY,
               height,
               revision,
               colors,
               BitSet.valueOf(occluderBytes),
               BitSet.valueOf(fluidBytes),
               scannedColumns,
               initialScanComplete
            );
         }

         return var18;
      } catch (ArithmeticException var21) {
         throw new IOException("3D map data is too large", var21);
      }
   }

   private static void writeByteArray(DataOutputStream output, byte[] bytes) throws IOException {
      output.writeInt(bytes.length);
      output.write(bytes);
   }

   private static byte[] readByteArray(DataInputStream input, int maximumLength) throws IOException {
      int length = input.readInt();
      if (length >= 0 && length <= maximumLength) {
         byte[] bytes = input.readNBytes(length);
         if (bytes.length != length) {
            throw new IOException("Truncated 3D map bitset");
         } else {
            return bytes;
         }
      } else {
         throw new IOException("Invalid 3D map bitset length: " + length);
      }
   }

   public byte color(int x, int z, int y) {
      return !this.contains(x, z, y) ? 0 : this.colors[this.index(x, z, y)];
   }

   public boolean isOccluder(int x, int z, int y) {
      return this.contains(x, z, y) && this.occluders.get(this.index(x, z, y));
   }

   public boolean isFluid(int x, int z, int y) {
      return this.contains(x, z, y) && this.fluids.get(this.index(x, z, y));
   }

   private boolean contains(int x, int z, int y) {
      return x >= 0 && x < 128 && z >= 0 && z < 128 && y >= 0 && y < this.height;
   }

   private int index(int x, int z, int y) {
      return columnIndex(x, z) * this.height + y;
   }

   private static int columnIndex(int x, int z) {
      return z * 128 + x;
   }

   public int centerX() {
      return this.centerX;
   }

   public int centerZ() {
      return this.centerZ;
   }

   public byte scale() {
      return this.scale;
   }

   public int minY() {
      return this.minY;
   }

   public int height() {
      return this.height;
   }

   public long revision() {
      return this.revision;
   }

   public boolean hasCapturedColumns() {
      return !this.scannedColumns.isEmpty();
   }

   public boolean isReady() {
      return this.initialScanComplete && this.hasCapturedColumns();
   }

   public boolean isCaptureInProgress() {
      return this.captureInProgress;
   }

   public int capturedColumnCount() {
      return this.scannedColumns.cardinality();
   }

   public boolean hasUncapturedColumns(byte[] vanillaColors) {
      int targetCount = Math.min(16384, vanillaColors.length);

      for (int column = 0; column < targetCount; column++) {
         if (vanillaColors[column] != 0 && !this.scannedColumns.get(column)) {
            return true;
         }
      }

      return false;
   }

   public byte[] copyColors() {
      return this.colors.clone();
   }

   public long[] copyOccluderWords() {
      return this.occluders.toLongArray();
   }

   public long[] copyFluidWords() {
      return this.fluids.toLongArray();
   }

   public record CaptureBatchResult(
      boolean changed, boolean complete, int attemptedColumns, int capturedColumns, int totalCapturedColumns, boolean targetsCaptured
   ) {
   }

   private record ColumnSample(byte[] colors, BitSet occluders, BitSet fluids) {
   }

   private record SamplePoint(int x, int z, int localX, int localZ, LevelChunkSection[] sections, MutableBlockPos pos) {
      private BlockState stateAt(int yIndex) {
         int sectionIndex = yIndex >> 4;
         return sectionIndex < this.sections.length && !this.sections[sectionIndex].hasOnlyAir()
            ? this.sections[sectionIndex].getBlockState(this.localX, yIndex & 15, this.localZ)
            : null;
      }
   }
}
