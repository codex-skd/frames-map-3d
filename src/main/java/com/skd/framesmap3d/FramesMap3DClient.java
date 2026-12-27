package com.skd.framesmap3d;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = FramesMap3D.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class FramesMap3DClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        com.skd.framesmap3d.client.config.Map3DClientConfig.load();
        com.skd.framesmap3d.client.map.Map3DShaderCompat.initialize();
    }
}
