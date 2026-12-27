package com.skd.framesmap3d;

import com.skd.framesmap3d.map.FramedMapServer;
import com.skd.framesmap3d.map.Map3DServer;
import com.skd.framesmap3d.network.Map3DPayloads;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

public class FramesMap3D implements ModInitializer {
    public static final String MODID = "frames_map_3d";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        Map3DPayloads.register();
        ServerTickEvents.END_SERVER_TICK.register(server -> Map3DServer.tickCaptureTasks(server));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Map3DServer.onServerStopped(server));
        UseEntityCallback.EVENT.register(FramedMapServer::onRightClickEntity);
        LOGGER.info("Initializing Frames Map 3D");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
