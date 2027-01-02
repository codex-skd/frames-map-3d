package com.skd.framesmap3d;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = FramesMap3D.MODID, value = Dist.CLIENT)
public class FramesMap3DClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        com.skd.framesmap3d.client.config.Map3DClientConfig.load();
        com.skd.framesmap3d.client.map.Map3DShaderCompat.initialize();
        // 26.1.2 custom RenderPipelines are immutable descriptors built as static fields in
        // Map3DRenderTypes and compiled on first use. Forge has no RegisterRenderPipelinesEvent,
        // so no explicit pipeline registration is needed (pipelines are still used by the custom
        // RenderTypes submitted through SubmitNodeCollector.submitCustomGeometry).
    }
}
