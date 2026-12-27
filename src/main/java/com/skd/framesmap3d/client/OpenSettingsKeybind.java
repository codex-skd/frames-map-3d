package com.skd.framesmap3d.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.skd.framesmap3d.FramesMap3D;
import com.skd.framesmap3d.map.FramedMapSettings;
import com.skd.framesmap3d.network.RequestOpenFramedMapSettingsPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/**
 * Dedicated, rebindable key (Options → Controls → Frames Map 3D) to open a framed map's settings
 * screen while looking at it -- an alternative to right-clicking the frame, whose default rotate
 * behavior otherwise takes priority (see FramedMapServer's EntityInteract/EntityInteractSpecific
 * handling). Unbound by default so it never collides with an existing key.
 */
@EventBusSubscriber(modid = FramesMap3D.MODID, value = Dist.CLIENT)
public final class OpenSettingsKeybind {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(FramesMap3D.id("frames_map_3d"));
    private static final KeyMapping OPEN_SETTINGS = new KeyMapping(
        "key.frames_map_3d.open_settings", InputConstants.UNKNOWN.getValue(), CATEGORY
    );

    private OpenSettingsKeybind() {
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(OPEN_SETTINGS);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        while (OPEN_SETTINGS.consumeClick()) {
            tryOpenSettings();
        }
    }

    private static void tryOpenSettings() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getConnection() != null
            && minecraft.getConnection().hasChannel(RequestOpenFramedMapSettingsPayload.TYPE)
            && minecraft.hitResult instanceof EntityHitResult entityHit
            && minecraft.hitResult.getType() == HitResult.Type.ENTITY
            && entityHit.getEntity() instanceof ItemFrame frame
            && frame instanceof FramedMapSettings settings
            && frame.hasFramedMap()
            && settings.maps3d$isConfigurable()) {
            minecraft.getConnection().send(new RequestOpenFramedMapSettingsPayload(frame.getId(), settings.maps3d$getPlacementNonce()));
        }
    }
}
