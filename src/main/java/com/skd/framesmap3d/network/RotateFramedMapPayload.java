package com.skd.framesmap3d.network;

import com.skd.framesmap3d.FramesMap3D;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

public record RotateFramedMapPayload(int entityId, long placementNonce) implements CustomPacketPayload {
   public static final Type<RotateFramedMapPayload> TYPE = new Type<>(FramesMap3D.id("rotate_framed_map"));
   public static final StreamCodec<RegistryFriendlyByteBuf, RotateFramedMapPayload> CODEC = StreamCodec.composite(
      ByteBufCodecs.VAR_INT, RotateFramedMapPayload::entityId, ByteBufCodecs.VAR_LONG, RotateFramedMapPayload::placementNonce, RotateFramedMapPayload::new
   );

   @Override
   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
