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

        // Client-optional: payload TYPES are registered on both sides so negotiation knows about
        // them, but every send is guarded with ServerPlayNetworking.canSend(...) so we never send a
        // payload to a client that cannot receive it. Client-bound RECEIVERS are registered only in
        // FramesMap3DClient (client entrypoint); server-bound receivers are harmless on a client.
        ServerTickEvents.END_SERVER_TICK.register(Map3DServer::tickCaptureTasks);
        ServerLifecycleEvents.SERVER_STOPPED.register(Map3DServer::onServerStopped);
        UseEntityCallback.EVENT.register(FramedMapServer::onUseEntity);
        LOGGER.info("Initializing Frames Map 3D");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
