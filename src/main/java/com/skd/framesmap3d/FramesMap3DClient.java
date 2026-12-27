package com.skd.framesmap3d;

import com.skd.framesmap3d.client.OpenSettingsKeybind;
import com.skd.framesmap3d.client.network.ClientPayloadHandlers;
import com.skd.framesmap3d.client.map.Map3DRenderTypes;
import com.skd.framesmap3d.mixin.client.RenderPipelinesMixin;
import com.skd.framesmap3d.network.Map3DDataPayload;
import com.skd.framesmap3d.network.OpenFramedMapSettingsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.resources.Identifier;

import java.util.Map;

public class FramesMap3DClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        com.skd.framesmap3d.client.config.Map3DClientConfig.load();
        com.skd.framesmap3d.client.map.Map3DShaderCompat.initialize();

        // Optional channels: register the client-bound receivers only on the client. Fabric's
        // negotiation announces these to the server, which uses canSend(...) before sending, so a
        // client without the mod can still join and a client can join a server without the mod.
        ClientPlayNetworking.registerGlobalReceiver(OpenFramedMapSettingsPayload.TYPE, ClientPayloadHandlers::handleOpenFramedMapSettings);
        ClientPlayNetworking.registerGlobalReceiver(Map3DDataPayload.TYPE, ClientPayloadHandlers::handleMap3DData);

        OpenSettingsKeybind.register();

        // 26.1.2 requires custom RenderPipelines to be registered so they are discovered/compiled
        // with the rest of the pipelines during client setup. Fabric has no dedicated registration
        // event, so add them to vanilla's pipeline map directly (the same map ShaderManager uses).
        Map<Identifier, RenderPipeline> pipelines = RenderPipelinesMixin.getPipelinesByLocation();
        pipelines.put(Map3DRenderTypes.mapPipeline().getLocation(), Map3DRenderTypes.mapPipeline());
        pipelines.put(Map3DRenderTypes.waterPipeline().getLocation(), Map3DRenderTypes.waterPipeline());
    }
}
