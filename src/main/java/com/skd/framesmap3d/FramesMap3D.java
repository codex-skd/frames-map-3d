package com.skd.framesmap3d;

import com.skd.framesmap3d.map.FramedMapServer;
import com.skd.framesmap3d.map.Map3DServer;
import com.skd.framesmap3d.network.Map3DPayloads;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

@Mod(FramesMap3D.MODID)
public class FramesMap3D {
    public static final String MODID = "frames_map_3d";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FramesMap3D() {
        Map3DPayloads.register();
        MinecraftForge.EVENT_BUS.register(Map3DServer.class);
        MinecraftForge.EVENT_BUS.register(FramedMapServer.class);
        LOGGER.info("Initializing Frames Map 3D");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
