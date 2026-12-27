package com.skd.framesmap3d.network;

import com.skd.framesmap3d.FramesMap3D;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

public record Map3DDataPayload(int mapId, long revision, byte[] compressedData) implements CustomPacketPayload {
   public static final int MAX_COMPRESSED_BYTES = 33554432;
   public static final Type<Map3DDataPayload> TYPE = new Type<>(FramesMap3D.id("map_3d_data"));
   public static final StreamCodec<RegistryFriendlyByteBuf, Map3DDataPayload> CODEC = StreamCodec.composite(
      ByteBufCodecs.VAR_INT,
      Map3DDataPayload::mapId,
      ByteBufCodecs.VAR_LONG,
      Map3DDataPayload::revision,
      ByteBufCodecs.byteArray(33554432),
      Map3DDataPayload::compressedData,
      Map3DDataPayload::new
   );

   @Override
   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
