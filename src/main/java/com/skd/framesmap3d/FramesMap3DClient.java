package com.skd.framesmap3d;

import com.skd.framesmap3d.client.OpenSettingsKeybind;
import com.skd.framesmap3d.client.network.ClientPayloadHandlers;
import com.skd.framesmap3d.network.Map3DDataPayload;
import com.skd.framesmap3d.network.OpenFramedMapSettingsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class FramesMap3DClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        com.skd.framesmap3d.client.config.Map3DClientConfig.load();
        com.skd.framesmap3d.client.map.Map3DShaderCompat.initialize();

        // Client-bound payload handlers live in a client-only class so the dedicated server never
        // has to resolve methods that touch client-only classes such as Minecraft and settings screens.
        ClientPlayNetworking.registerGlobalReceiver(
            OpenFramedMapSettingsPayload.TYPE,
            ClientPayloadHandlers::handleOpenFramedMapSettings
        );
        ClientPlayNetworking.registerGlobalReceiver(
            Map3DDataPayload.TYPE,
            ClientPayloadHandlers::handleMap3DData
        );

        OpenSettingsKeybind.register();
    }
}
