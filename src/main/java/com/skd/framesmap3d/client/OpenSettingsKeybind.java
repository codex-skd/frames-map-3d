package com.skd.framesmap3d.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.skd.framesmap3d.FramesMap3D;
import com.skd.framesmap3d.map.FramedMapSettings;
import com.skd.framesmap3d.network.Map3DPayloads;
import com.skd.framesmap3d.network.RequestOpenFramedMapSettingsPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Dedicated, rebindable key (Options → Controls → Frames Map 3D) to open a framed map's settings
 * screen while looking at it -- an alternative to right-clicking the frame, whose default rotate
 * behavior otherwise takes priority (see FramedMapServer's EntityInteract/EntityInteractSpecific
 * handling). Unbound by default so it never collides with an existing key.
 */
@Mod.EventBusSubscriber(modid = FramesMap3D.MODID, value = Dist.CLIENT)
public final class OpenSettingsKeybind {
    private static final KeyMapping OPEN_SETTINGS = new KeyMapping(
        "key.frames_map_3d.open_settings", InputConstants.UNKNOWN.getValue(), "key.categories.frames_map_3d"
    );

    private OpenSettingsKeybind() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        while (OPEN_SETTINGS.consumeClick()) {
            tryOpenSettings();
        }
    }

    @Mod.EventBusSubscriber(modid = FramesMap3D.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModRegistration {
        @SubscribeEvent
        public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(OPEN_SETTINGS);
        }
    }

    private static void tryOpenSettings() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getConnection() != null
            && Map3DPayloads.isPresent(minecraft.getConnection().getConnection())
            && minecraft.hitResult instanceof EntityHitResult entityHit
            && minecraft.hitResult.getType() == HitResult.Type.ENTITY
            && entityHit.getEntity() instanceof ItemFrame frame
            && frame instanceof FramedMapSettings settings
            && frame.hasFramedMap()
            && settings.maps3d$isConfigurable()) {
            Map3DPayloads.CHANNEL.send(new RequestOpenFramedMapSettingsPayload(frame.getId(), settings.maps3d$getPlacementNonce()), minecraft.getConnection().getConnection());
        }
    }
}
