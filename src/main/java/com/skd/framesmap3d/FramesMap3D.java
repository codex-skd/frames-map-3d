package com.skd.framesmap3d;

import com.skd.framesmap3d.map.FramedMapServer;
import com.skd.framesmap3d.map.Map3DServer;
import com.skd.framesmap3d.network.Map3DPayloads;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

public class FramesMap3D implements ModInitializer {
    public static final String MODID = "frames_map_3d";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        Map3DPayloads.register();
        Map3DServer.register();
        FramedMapServer.register();
        LOGGER.info("Initializing Frames Map 3D");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
