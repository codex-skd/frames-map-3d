package com.skd.framesmap3d.network;

import com.skd.framesmap3d.FramesMap3D;
import com.skd.framesmap3d.client.network.ClientPayloadHandlers;
import com.skd.framesmap3d.map.FramedMapServer;
import com.skd.framesmap3d.map.Map3DServer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.payload.PayloadFlow;

public final class Map3DPayloads {
    public static Channel<CustomPacketPayload> CHANNEL;

    private Map3DPayloads() {
    }

    public static void register() {
        // Optional channels: a client without this mod (or a modded client connecting to a server
        // without it) can still join. Negotiation simply skips our payloads instead of rejecting the
        // connection. Every send must be guarded with CHANNEL.isRemotePresent(...) so we never send a
        // payload the other side cannot receive.
        PayloadFlow<net.minecraft.network.RegistryFriendlyByteBuf, CustomPacketPayload> flow =
            ChannelBuilder.named(FramesMap3D.id("frames_map_3d")).optional().payloadChannel().play().serverbound();

        // Server-bound payloads (client → server)
        flow.add(RequestMap3DPayload.TYPE, RequestMap3DPayload.CODEC, Map3DServer::handleRequest);
        flow.add(UpdateFramedMapSettingsPayload.TYPE, UpdateFramedMapSettingsPayload.CODEC, FramedMapServer::handleUpdate);
        flow.add(RotateFramedMapPayload.TYPE, RotateFramedMapPayload.CODEC, FramedMapServer::handleRotate);
        flow.add(RequestOpenFramedMapSettingsPayload.TYPE, RequestOpenFramedMapSettingsPayload.CODEC, FramedMapServer::handleRequestOpenSettings);

        // Client-bound payloads (server → client). The real handlers live in
        // com.skd.framesmap3d.client.network.ClientPayloadHandlers and reference client-only
        // classes (Minecraft, FramedMapSettingsScreen). register() runs on BOTH sides -- if we
        // unconditionally created a method reference to those handlers here, the dedicated server
        // would resolve that lambda's target class right here and crash trying to verify code that
        // touches client-only classes. On the dedicated server we register a no-op handler instead
        // (it is registered for protocol negotiation only and is never actually invoked there,
        // since a server never receives its own server-to-client payloads).
        if (FMLEnvironment.dist.isClient()) {
            flow.clientbound()
                .add(OpenFramedMapSettingsPayload.TYPE, OpenFramedMapSettingsPayload.CODEC, ClientPayloadHandlers::handleOpenFramedMapSettings)
                .add(Map3DDataPayload.TYPE, Map3DDataPayload.CODEC, ClientPayloadHandlers::handleMap3DData);
        } else {
            flow.clientbound()
                .add(OpenFramedMapSettingsPayload.TYPE, OpenFramedMapSettingsPayload.CODEC, (payload, context) -> {
                })
                .add(Map3DDataPayload.TYPE, Map3DDataPayload.CODEC, (payload, context) -> {
                });
        }

        CHANNEL = flow.build();
    }
}
