package com.skd.framesmap3d;

import com.skd.framesmap3d.client.OpenSettingsKeybind;
import com.skd.framesmap3d.client.network.ClientPayloadHandlers;
import com.skd.framesmap3d.network.Map3DDataPayload;
import com.skd.framesmap3d.mixin.client.RenderPipelinesInvoker;
import com.skd.framesmap3d.network.OpenFramedMapSettingsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class FramesMap3DClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        com.skd.framesmap3d.client.config.Map3DClientConfig.load();
        com.skd.framesmap3d.client.map.Map3DShaderCompat.initialize();

        // 26.1.2 requires custom RenderPipelines to be registered so they are discovered/compiled
        // with the rest of the pipelines during client setup. RenderPipelines.register is private
        // in vanilla, so a mixin @Invoker exposes it here.
        RenderPipelinesInvoker.invokeRegister(com.skd.framesmap3d.client.map.Map3DRenderTypes.mapPipeline());
        RenderPipelinesInvoker.invokeRegister(com.skd.framesmap3d.client.map.Map3DRenderTypes.waterPipeline());

        // Client-bound payload handlers (server → client). Registered only on the client so the
        // dedicated server never has to resolve these client-only handler methods.
        ClientPlayNetworking.registerGlobalReceiver(
            OpenFramedMapSettingsPayload.TYPE, ClientPayloadHandlers::handleOpenFramedMapSettings
        );
        ClientPlayNetworking.registerGlobalReceiver(
            Map3DDataPayload.TYPE, ClientPayloadHandlers::handleMap3DData
        );

        OpenSettingsKeybind.register();
    }
}
