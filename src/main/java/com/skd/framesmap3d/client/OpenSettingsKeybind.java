package com.skd.framesmap3d.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.skd.framesmap3d.FramesMap3D;
import com.skd.framesmap3d.map.FramedMapSettings;
import com.skd.framesmap3d.network.RequestOpenFramedMapSettingsPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Dedicated, rebindable key (Options → Controls → Frames Map 3D) to open a framed map's settings
 * screen while looking at it -- an alternative to right-clicking the frame, whose default rotate
 * behavior otherwise takes priority (see FramedMapServer's UseEntityCallback handling). Unbound by
 * default so it never collides with an existing key.
 */
public final class OpenSettingsKeybind {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(FramesMap3D.id("frames_map_3d"));
    private static final KeyMapping OPEN_SETTINGS = new KeyMapping(
        "key.frames_map_3d.open_settings", InputConstants.UNKNOWN.getValue(), CATEGORY
    );

    private OpenSettingsKeybind() {
    }

    public static void register() {
        // Fabric registers the key mapping (and its category) through KeyMappingHelper.
        KeyMappingHelper.registerKeyMapping(OPEN_SETTINGS);
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> onClientTick());
    }

    private static void onClientTick() {
        while (OPEN_SETTINGS.consumeClick()) {
            tryOpenSettings();
        }
    }

    private static void tryOpenSettings() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getConnection() != null
            && ClientPlayNetworking.canSend(RequestOpenFramedMapSettingsPayload.TYPE)
            && minecraft.hitResult instanceof EntityHitResult entityHit
            && minecraft.hitResult.getType() == HitResult.Type.ENTITY
            && entityHit.getEntity() instanceof ItemFrame frame
            && frame instanceof FramedMapSettings settings
            && frame.hasFramedMap()
            && settings.maps3d$isConfigurable()) {
            ClientPlayNetworking.send(new RequestOpenFramedMapSettingsPayload(frame.getId(), settings.maps3d$getPlacementNonce()));
        }
    }
}
