package com.skd.framesmap3d.network;

import com.skd.framesmap3d.FramesMap3D;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

public record OpenFramedMapSettingsPayload(int entityId, long placementNonce, boolean rendering3D, int startY) implements CustomPacketPayload {
   public static final Type<OpenFramedMapSettingsPayload> TYPE = new Type<>(FramesMap3D.id("open_framed_map_settings"));
   public static final StreamCodec<RegistryFriendlyByteBuf, OpenFramedMapSettingsPayload> CODEC = StreamCodec.composite(
      ByteBufCodecs.VAR_INT,
      OpenFramedMapSettingsPayload::entityId,
      ByteBufCodecs.VAR_LONG,
      OpenFramedMapSettingsPayload::placementNonce,
      ByteBufCodecs.BOOL,
      OpenFramedMapSettingsPayload::rendering3D,
      ByteBufCodecs.VAR_INT,
      OpenFramedMapSettingsPayload::startY,
      OpenFramedMapSettingsPayload::new
   );

   @Override
   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
