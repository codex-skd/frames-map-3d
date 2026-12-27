package com.skd.framesmap3d.network;

import com.skd.framesmap3d.FramesMap3D;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

public record UpdateFramedMapSettingsPayload(int entityId, long placementNonce, boolean rendering3D, int startY) implements CustomPacketPayload {
   public static final Type<UpdateFramedMapSettingsPayload> TYPE = new Type<>(FramesMap3D.id("update_framed_map_settings"));
   public static final StreamCodec<RegistryFriendlyByteBuf, UpdateFramedMapSettingsPayload> CODEC = StreamCodec.composite(
      ByteBufCodecs.VAR_INT,
      UpdateFramedMapSettingsPayload::entityId,
      ByteBufCodecs.VAR_LONG,
      UpdateFramedMapSettingsPayload::placementNonce,
      ByteBufCodecs.BOOL,
      UpdateFramedMapSettingsPayload::rendering3D,
      ByteBufCodecs.VAR_INT,
      UpdateFramedMapSettingsPayload::startY,
      UpdateFramedMapSettingsPayload::new
   );

   @Override
   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
