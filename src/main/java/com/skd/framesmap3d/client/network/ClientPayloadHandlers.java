package com.skd.framesmap3d.client.network;

import com.skd.framesmap3d.client.gui.FramedMapSettingsScreen;
import com.skd.framesmap3d.client.map.Map3DClientCache;
import com.skd.framesmap3d.network.Map3DDataPayload;
import com.skd.framesmap3d.network.OpenFramedMapSettingsPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * Client-only handlers for the server-to-client payloads.
 *
 * <p>This class must stay separate from {@code Map3DPayloads} (the common registration class,
 * loaded on both sides). If these method bodies lived in that common class, simply loading it on a
 * dedicated server would force the JVM to verify every method in that class file -- including these,
 * which reference client-only classes like {@link Minecraft}
 * and {@link FramedMapSettingsScreen} -- crashing the server at startup. Kept in their own class,
 * the method references in the client entrypoint are only resolved when a payload is received, which
 * only ever happens on the client.</p>
 *
 * <p>Fabric invokes play-payload receivers on the client game thread already, so the work is done
 * inline instead of being wrapped in a {@code context.enqueueWork(...)} call.</p>
 */
public final class ClientPayloadHandlers {

    private ClientPayloadHandlers() {
    }

    public static void handleOpenFramedMapSettings(OpenFramedMapSettingsPayload payload, ClientPlayNetworking.Context context) {
        Minecraft.getInstance().gui.setScreen(
            new FramedMapSettingsScreen(payload.entityId(), payload.placementNonce(), payload.rendering3D(), payload.startY())
        );
    }

    public static void handleMap3DData(Map3DDataPayload payload, ClientPlayNetworking.Context context) {
        Map3DClientCache.accept(payload, Minecraft.getInstance());
    }
}
