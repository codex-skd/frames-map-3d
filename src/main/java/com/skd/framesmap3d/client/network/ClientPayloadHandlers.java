package com.skd.framesmap3d.client.network;

import com.skd.framesmap3d.client.gui.FramedMapSettingsScreen;
import com.skd.framesmap3d.client.map.Map3DClientCache;
import com.skd.framesmap3d.network.Map3DDataPayload;
import com.skd.framesmap3d.network.OpenFramedMapSettingsPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Client-only handlers for the server-to-client payloads.
 *
 * <p>This class must stay separate from {@code Map3DPayloads} (the common registration class,
 * loaded on both sides). Its handlers and {@link #register()} reference client-only classes such as
 * {@link FramedMapSettingsScreen} and {@link ClientPlayNetworking}, so they are only invoked from
 * the client entry point -- a dedicated server never loads this class.</p>
 */
public final class ClientPayloadHandlers {

    private ClientPayloadHandlers() {
    }

    public static void register() {
       ClientPlayNetworking.registerGlobalReceiver(OpenFramedMapSettingsPayload.TYPE, ClientPayloadHandlers::handleOpenFramedMapSettings);
       ClientPlayNetworking.registerGlobalReceiver(Map3DDataPayload.TYPE, ClientPayloadHandlers::handleMap3DData);
    }

    // Fabric's payload handlers run on the client (render) thread already, so no enqueueWork is
    // needed -- the screen/cache can be touched directly.
    public static void handleOpenFramedMapSettings(OpenFramedMapSettingsPayload payload, ClientPlayNetworking.Context context) {
        context.client().setScreen(
            new FramedMapSettingsScreen(payload.entityId(), payload.placementNonce(), payload.rendering3D(), payload.startY())
        );
    }

    public static void handleMap3DData(Map3DDataPayload payload, ClientPlayNetworking.Context context) {
        Map3DClientCache.accept(payload, context.client());
    }
}
