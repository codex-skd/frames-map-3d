package com.skd.framesmap3d.map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.skd.framesmap3d.FramesMap3D;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class Map3DSavedData extends SavedData {
   private static final int MAGIC = 860115780;
   private static final int FORMAT_VERSION = 1;
   private static final int MAX_MAPS = 65536;
   // 26.1.2 replaced SavedData.Factory with a SavedDataType that carries a Codec and an id. The
   // payload keeps the exact same custom binary format, only the NBT envelope/channel changed.
   public static final Codec<Map3DSavedData> CODEC = CompoundTag.CODEC.comapFlatMap(
      tag -> DataResult.success(load(tag)), Map3DSavedData::encodeTag
   );
   public static final SavedDataType<Map3DSavedData> TYPE = new SavedDataType<>(
      FramesMap3D.id("volumes"), Map3DSavedData::new, CODEC, DataFixTypes.SAVED_DATA_MAP_DATA
   );
   private final Map<Integer, Map3DVolume> volumes = new HashMap<>();

   public Map3DSavedData() {
   }

   private Map3DSavedData(ByteBuffer encoded) {
      ByteBuffer copy = encoded.duplicate();
      byte[] bytes = new byte[copy.remaining()];
      copy.get(bytes);

      try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes))) {
         if (input.readInt() == 860115780 && input.readInt() == 1) {
            int count = input.readInt();
            if (count >= 0 && count <= 65536) {
               for (int index = 0; index < count; index++) {
                  int mapId = input.readInt();
                  int length = input.readInt();
                  if (length < 0 || length > 33554432) {
                     throw new IOException("Invalid compressed 3D map length: " + length);
                  }

                  byte[] compressed = input.readNBytes(length);
                  if (compressed.length != length) {
                     throw new IOException("Truncated 3D map saved data");
                  }

                  try {
                     this.volumes.put(mapId, Map3DVolume.fromCompressed(compressed));
                  } catch (IOException var12) {
                     FramesMap3D.LOGGER.warn("Ignoring corrupt 3D data for map {}", mapId, var12);
                  }
               }
            } else {
               throw new IOException("Invalid 3D map count: " + count);
            }
         } else {
            throw new IOException("Unsupported 3D map saved-data format");
         }
      } catch (IOException var14) {
         FramesMap3D.LOGGER.error("Could not load 3D map saved data; starting with an empty cache", var14);
         this.volumes.clear();
      }
   }

   private ByteBuffer encode() {
      try {
         ByteArrayOutputStream bytes = new ByteArrayOutputStream();

         try (DataOutputStream output = new DataOutputStream(bytes)) {
            output.writeInt(860115780);
            output.writeInt(1);
            output.writeInt(this.volumes.size());

            for (Entry<Integer, Map3DVolume> entry : this.volumes.entrySet()) {
               byte[] compressed = entry.getValue().compressedSnapshot();
               output.writeInt(entry.getKey());
               output.writeInt(compressed.length);
               output.write(compressed);
            }
         }

         return ByteBuffer.wrap(bytes.toByteArray());
      } catch (IOException var8) {
         throw new IllegalStateException("Could not encode 3D map saved data", var8);
      }
   }

   private CompoundTag encodeTag() {
      ByteBuffer encoded = this.encode();
      byte[] bytes = new byte[encoded.remaining()];
      encoded.get(bytes);
      CompoundTag tag = new CompoundTag();
      tag.putByteArray("payload", bytes);
      return tag;
   }

   public static Map3DSavedData load(CompoundTag tag) {
      byte[] bytes = tag.getByteArray("payload").orElse(new byte[0]);
      if (bytes.length == 0) {
         return new Map3DSavedData();
      }
      return new Map3DSavedData(ByteBuffer.wrap(bytes));
   }

   public Map3DVolume get(int mapId) {
      return this.volumes.get(mapId);
   }

   public Map3DVolume getOrCreate(int mapId, int centerX, int centerZ, byte scale, int minY, int height) {
      Map3DVolume current = this.volumes.get(mapId);
      if (current != null && current.matches(centerX, centerZ, scale, minY, height)) {
         return current;
      } else {
         Map3DVolume replacement = Map3DVolume.create(centerX, centerZ, scale, minY, height);
         this.volumes.put(mapId, replacement);
         this.setDirty();
         return replacement;
      }
   }
}
