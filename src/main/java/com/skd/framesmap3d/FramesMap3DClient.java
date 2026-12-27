package com.skd.framesmap3d;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

@Mod(value = FramesMap3D.MODID, dist = Dist.CLIENT)
public class FramesMap3DClient {
    public FramesMap3DClient() {
        com.skd.framesmap3d.client.config.Map3DClientConfig.load();
        com.skd.framesmap3d.client.map.Map3DShaderCompat.initialize();
    }
}
