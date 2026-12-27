package com.skd.framesmap3d.network;

import com.skd.framesmap3d.map.FramedMapServer;
import com.skd.framesmap3d.map.Map3DServer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class Map3DPayloads {
   private Map3DPayloads() {
   }

   public static void register() {
      // Optional channels: a client without this mod (or a modded client connecting to a server
      // without it) can still join. Payload types are registered on both sides for negotiation;
      // every send must be guarded with canSend(...) so we never attempt to send a payload the
      // other side cannot receive.
      PayloadTypeRegistry.serverboundPlay().register(RequestMap3DPayload.TYPE, RequestMap3DPayload.CODEC);
      PayloadTypeRegistry.serverboundPlay().register(UpdateFramedMapSettingsPayload.TYPE, UpdateFramedMapSettingsPayload.CODEC);
      PayloadTypeRegistry.serverboundPlay().register(RotateFramedMapPayload.TYPE, RotateFramedMapPayload.CODEC);
      PayloadTypeRegistry.serverboundPlay().register(RequestOpenFramedMapSettingsPayload.TYPE, RequestOpenFramedMapSettingsPayload.CODEC);

      // The 3D data payload can carry up to 32 MiB of compressed voxels, so it must be registered
      // as a "large" payload (the default Fabric limit is 1 MiB).
      PayloadTypeRegistry.clientboundPlay().register(OpenFramedMapSettingsPayload.TYPE, OpenFramedMapSettingsPayload.CODEC);
      PayloadTypeRegistry.clientboundPlay().registerLarge(Map3DDataPayload.TYPE, Map3DDataPayload.CODEC, Map3DDataPayload.MAX_COMPRESSED_BYTES);

      // Server-bound receivers (client → server), registered globally so every connected client
      // is handled. Client-bound receivers are registered from FramesMap3DClient instead, because
      // their handlers reference client-only classes.
      ServerPlayNetworking.registerGlobalReceiver(RequestMap3DPayload.TYPE, Map3DServer::handleRequest);
      ServerPlayNetworking.registerGlobalReceiver(UpdateFramedMapSettingsPayload.TYPE, FramedMapServer::handleUpdate);
      ServerPlayNetworking.registerGlobalReceiver(RotateFramedMapPayload.TYPE, FramedMapServer::handleRotate);
      ServerPlayNetworking.registerGlobalReceiver(RequestOpenFramedMapSettingsPayload.TYPE, FramedMapServer::handleRequestOpenSettings);
   }
}
