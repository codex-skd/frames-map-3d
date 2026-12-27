package com.skd.framesmap3d.network;

import com.skd.framesmap3d.FramesMap3D;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

public record RequestMap3DPayload(int mapId, long knownRevision) implements CustomPacketPayload {
   public static final Type<RequestMap3DPayload> TYPE = new Type<>(FramesMap3D.id("request_map_3d"));
   public static final StreamCodec<RegistryFriendlyByteBuf, RequestMap3DPayload> CODEC = StreamCodec.composite(
      ByteBufCodecs.VAR_INT, RequestMap3DPayload::mapId, ByteBufCodecs.VAR_LONG, RequestMap3DPayload::knownRevision, RequestMap3DPayload::new
   );

   @Override
   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
