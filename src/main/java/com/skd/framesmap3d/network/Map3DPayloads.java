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
      // without it) can still join. Fabric announces every registered payload type during its
      // handshake, and mod-less peers simply do not advertise our channels. Every send is guarded
      // with canSend(...) so we never attempt to send a payload the other side cannot receive.
      // Payload types must be registered on BOTH sides (common initialization) and before any
      // receiver is registered. Registering a codec never touches client-only classes, so this is
      // safe on a dedicated server as well as on the client.
      PayloadTypeRegistry.playC2S().register(RequestMap3DPayload.TYPE, RequestMap3DPayload.CODEC);
      PayloadTypeRegistry.playC2S().register(UpdateFramedMapSettingsPayload.TYPE, UpdateFramedMapSettingsPayload.CODEC);
      PayloadTypeRegistry.playC2S().register(RotateFramedMapPayload.TYPE, RotateFramedMapPayload.CODEC);
      PayloadTypeRegistry.playC2S().register(RequestOpenFramedMapSettingsPayload.TYPE, RequestOpenFramedMapSettingsPayload.CODEC);

      PayloadTypeRegistry.playS2C().register(OpenFramedMapSettingsPayload.TYPE, OpenFramedMapSettingsPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(Map3DDataPayload.TYPE, Map3DDataPayload.CODEC);

      // Server-bound payloads (client -> server). ServerPlayNetworking has no client-only
      // dependencies, so these global receivers can be registered during common initialization;
      // on the client the registry is simply never used.
      ServerPlayNetworking.registerGlobalReceiver(RequestMap3DPayload.TYPE, Map3DServer::handleRequest);
      ServerPlayNetworking.registerGlobalReceiver(UpdateFramedMapSettingsPayload.TYPE, FramedMapServer::handleUpdate);
      ServerPlayNetworking.registerGlobalReceiver(RotateFramedMapPayload.TYPE, FramedMapServer::handleRotate);
      ServerPlayNetworking.registerGlobalReceiver(RequestOpenFramedMapSettingsPayload.TYPE, FramedMapServer::handleRequestOpenSettings);

      // Client-bound receivers live in com.skd.framesmap3d.client.network.ClientPayloadHandlers and
      // are registered from the client entry point only, since they reference client-only classes.
   }
}
