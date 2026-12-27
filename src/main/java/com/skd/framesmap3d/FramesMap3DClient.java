package com.skd.framesmap3d;

import com.skd.framesmap3d.client.map.Map3DRenderTypes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

@Mod(value = FramesMap3D.MODID, dist = Dist.CLIENT)
public class FramesMap3DClient {
    public FramesMap3DClient(IEventBus modEventBus) {
        com.skd.framesmap3d.client.config.Map3DClientConfig.load();
        com.skd.framesmap3d.client.map.Map3DShaderCompat.initialize();
        // 26.1.2 requires custom RenderPipelines to be registered on the mod bus so they are
        // discovered/compiled with the rest of the pipelines during client setup.
        modEventBus.addListener(FramesMap3DClient::registerRenderPipelines);
    }

    private static void registerRenderPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(Map3DRenderTypes.mapPipeline());
        event.registerPipeline(Map3DRenderTypes.waterPipeline());
    }
}
