package com.skd.framesmap3d;

import com.skd.framesmap3d.client.config.Map3DClientConfig;
import com.skd.framesmap3d.client.map.Map3DShaderCompat;
import com.skd.framesmap3d.client.network.ClientPayloadHandlers;
import com.skd.framesmap3d.client.OpenSettingsKeybind;
import net.fabricmc.api.ClientModInitializer;

public class FramesMap3DClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Map3DClientConfig.load();
        Map3DShaderCompat.initialize();
        ClientPayloadHandlers.register();
        OpenSettingsKeybind.register();
    }
}
