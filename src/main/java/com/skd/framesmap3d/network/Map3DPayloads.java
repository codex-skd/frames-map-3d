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
      // without it) can still join. Fabric's negotiation announces only the channels a side has a
      // receiver for, and payload types are optional by default. Every send is guarded with
      // canSend(...) so we never attempt to send a payload the other side cannot receive.
      PayloadTypeRegistry.serverboundPlay().register(RequestMap3DPayload.TYPE, RequestMap3DPayload.CODEC);
      PayloadTypeRegistry.serverboundPlay().register(UpdateFramedMapSettingsPayload.TYPE, UpdateFramedMapSettingsPayload.CODEC);
      PayloadTypeRegistry.serverboundPlay().register(RotateFramedMapPayload.TYPE, RotateFramedMapPayload.CODEC);
      PayloadTypeRegistry.serverboundPlay().register(RequestOpenFramedMapSettingsPayload.TYPE, RequestOpenFramedMapSettingsPayload.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(OpenFramedMapSettingsPayload.TYPE, OpenFramedMapSettingsPayload.CODEC);
      // Map snapshots can be up to MAX_COMPRESSED_BYTES (32 MiB), far above the ~1 MiB play
      // packet limit, so this payload must be registered as splittable or sending it will fail.
      PayloadTypeRegistry.clientboundPlay().registerLarge(Map3DDataPayload.TYPE, Map3DDataPayload.CODEC, Map3DDataPayload.MAX_COMPRESSED_BYTES + 1024);

      // Server-bound payloads (client → server). The client-bound receivers live in the client
      // entrypoint so this common class never references client-only classes on a dedicated server.
      ServerPlayNetworking.registerGlobalReceiver(RequestMap3DPayload.TYPE, Map3DServer::handleRequest);
      ServerPlayNetworking.registerGlobalReceiver(UpdateFramedMapSettingsPayload.TYPE, FramedMapServer::handleUpdate);
      ServerPlayNetworking.registerGlobalReceiver(RotateFramedMapPayload.TYPE, FramedMapServer::handleRotate);
      ServerPlayNetworking.registerGlobalReceiver(RequestOpenFramedMapSettingsPayload.TYPE, FramedMapServer::handleRequestOpenSettings);
   }
}
