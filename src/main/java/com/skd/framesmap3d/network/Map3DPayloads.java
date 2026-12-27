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
      // without it) can still join. Fabric registers payload TYPES for protocol negotiation, and
      // every send is guarded with canSend(...) so we never attempt to send a payload the other
      // side cannot receive. Client-bound RECEIVERS are registered only in FramesMap3DClient (the
      // client entrypoint) because their handlers reference client-only classes.
      PayloadTypeRegistry.serverboundPlay().register(
         RequestMap3DPayload.TYPE, RequestMap3DPayload.CODEC
      );
      PayloadTypeRegistry.serverboundPlay().register(
         UpdateFramedMapSettingsPayload.TYPE, UpdateFramedMapSettingsPayload.CODEC
      );
      PayloadTypeRegistry.serverboundPlay().register(
         RotateFramedMapPayload.TYPE, RotateFramedMapPayload.CODEC
      );
      PayloadTypeRegistry.serverboundPlay().register(
         RequestOpenFramedMapSettingsPayload.TYPE, RequestOpenFramedMapSettingsPayload.CODEC
      );

      // Map voxel snapshots can grow up to 32 MB, well beyond the default payload limit, so this
      // client-bound type must be registered as a large payload.
      PayloadTypeRegistry.clientboundPlay().registerLarge(
         Map3DDataPayload.TYPE, Map3DDataPayload.CODEC, Map3DDataPayload.MAX_COMPRESSED_BYTES
      );
      PayloadTypeRegistry.clientboundPlay().register(
         OpenFramedMapSettingsPayload.TYPE, OpenFramedMapSettingsPayload.CODEC
      );

      // Server-bound payload handlers (client → server).
      ServerPlayNetworking.registerGlobalReceiver(RequestMap3DPayload.TYPE, Map3DServer::handleRequest);
      ServerPlayNetworking.registerGlobalReceiver(UpdateFramedMapSettingsPayload.TYPE, FramedMapServer::handleUpdate);
      ServerPlayNetworking.registerGlobalReceiver(RotateFramedMapPayload.TYPE, FramedMapServer::handleRotate);
      ServerPlayNetworking.registerGlobalReceiver(
         RequestOpenFramedMapSettingsPayload.TYPE, FramedMapServer::handleRequestOpenSettings
      );
   }
}
