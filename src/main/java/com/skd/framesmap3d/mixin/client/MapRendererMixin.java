package com.skd.framesmap3d.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.skd.framesmap3d.client.config.Map3DClientConfig;
import com.skd.framesmap3d.client.map.Map3DClientCache;
import com.skd.framesmap3d.client.map.Map3DHiddenEdgesCache;
import com.skd.framesmap3d.client.map.Map3DRenderContext;
import com.skd.framesmap3d.map.FramedMapSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.MapRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MapRenderer.class)
public abstract class MapRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void frames_map_3d$renderFramedMap(PoseStack poseStack, MultiBufferSource buffer, MapId mapId, MapItemSavedData mapData, boolean active, int packedLight, CallbackInfo ci) {
        ItemFrame frame = Map3DRenderContext.get();
        if (frame instanceof FramedMapSettings settings && settings.maps3d$isRendering3D() && Map3DClientConfig.isRenderingEnabled()) {
            // Always call render() so it can request/refresh the mesh (Map3DClientCache.render() triggers the
            // capture request internally) -- only skip the vanilla flat draw once a mesh is actually ready to
            // replace it, otherwise the map would render as nothing at all while the first capture is in flight.
            boolean hadMesh = Map3DClientCache.hasMesh(mapId);
            int hiddenWaterEdges = Map3DHiddenEdgesCache.hiddenWaterEdges(frame, settings.maps3d$getStartY());
            double distanceToCameraSq = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(frame.position());
            Map3DClientCache.render(mapId, poseStack, buffer, packedLight, hiddenWaterEdges, distanceToCameraSq, settings.maps3d$getStartY());
            if (hadMesh) {
                ci.cancel();
            }
        }
    }
}
