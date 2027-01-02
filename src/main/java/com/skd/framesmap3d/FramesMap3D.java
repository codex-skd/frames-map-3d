package com.skd.framesmap3d;

import com.skd.framesmap3d.network.Map3DPayloads;
import net.minecraft.resources.Identifier;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

@Mod(FramesMap3D.MODID)
public class FramesMap3D {
    public static final String MODID = "frames_map_3d";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FramesMap3D() {
        // Forge has no RegisterPayloadHandlersEvent: build the (optional) channel directly on the
        // mod bus during construction. Server-side event subscribers register themselves via
        // @EventBusSubscriber (Map3DServer / FramedMapServer).
        Map3DPayloads.register();
        LOGGER.info("Initializing Frames Map 3D");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
