package com.skd.framesmap3d.network;

import com.skd.framesmap3d.client.network.ClientPayloadHandlers;
import com.skd.framesmap3d.map.FramedMapServer;
import com.skd.framesmap3d.map.Map3DServer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Map3DPayloads {
   private Map3DPayloads() {
   }

   public static void register(RegisterPayloadHandlersEvent event) {
      // Optional channels: a client without this mod (or a modded client connecting to a server
      // without it) can still join. Negotiation simply skips our payloads instead of rejecting the
      // connection. Every send must be guarded with hasChannel(...) so we never attempt to send a
      // payload the other side cannot receive (NeoForge throws otherwise).
      PayloadRegistrar registrar = event.registrar("frames_map_3d").optional();

      // Server-bound payloads (client → server)
      registrar.playToServer(
         RequestMap3DPayload.TYPE,
         RequestMap3DPayload.CODEC,
         Map3DServer::handleRequest
      );
      registrar.playToServer(
         UpdateFramedMapSettingsPayload.TYPE,
         UpdateFramedMapSettingsPayload.CODEC,
         FramedMapServer::handleUpdate
      );
      registrar.playToServer(
         RotateFramedMapPayload.TYPE,
         RotateFramedMapPayload.CODEC,
         FramedMapServer::handleRotate
      );
      registrar.playToServer(
         RequestOpenFramedMapSettingsPayload.TYPE,
         RequestOpenFramedMapSettingsPayload.CODEC,
         FramedMapServer::handleRequestOpenSettings
      );

      // Client-bound payloads (server → client). The real handlers live in
      // com.skd.framesmap3d.client.network.ClientPayloadHandlers and reference client-only
      // classes (Minecraft, FramedMapSettingsScreen). register() runs on BOTH sides -- if we
      // unconditionally created a method reference to those handlers here, the dedicated server
      // would resolve that lambda's target class right here and crash trying to verify code that
      // touches client-only classes. On the dedicated server we register a no-op handler instead
      // (it is registered for protocol negotiation only and is never actually invoked there,
      // since a server never receives its own server-to-client payloads).
      if (FMLEnvironment.getDist().isClient()) {
         registrar.playToClient(
            OpenFramedMapSettingsPayload.TYPE,
            OpenFramedMapSettingsPayload.CODEC,
            ClientPayloadHandlers::handleOpenFramedMapSettings
         );
         registrar.playToClient(
            Map3DDataPayload.TYPE,
            Map3DDataPayload.CODEC,
            ClientPayloadHandlers::handleMap3DData
         );
      } else {
         registrar.playToClient(
            OpenFramedMapSettingsPayload.TYPE,
            OpenFramedMapSettingsPayload.CODEC,
            (payload, context) -> {
            }
         );
         registrar.playToClient(
            Map3DDataPayload.TYPE,
            Map3DDataPayload.CODEC,
            (payload, context) -> {
            }
         );
      }
   }
}
