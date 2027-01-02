package com.skd.framesmap3d.mixin.client;

import com.skd.framesmap3d.client.map.Map3DRenderContext;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemFrameRenderer.class)
public abstract class ItemFrameRendererMixin {
    // Re-targeted for 26.1.2: the old render(ItemFrame, float, float, PoseStack, MultiBufferSource, int)
    // was replaced by a two-phase render-state system. extractRenderState receives the live entity,
    // so we associate it with the frame's MapRenderState here; MapRendererMixin looks it up by that
    // identity when the map is submitted later in the frame.
    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V",
        at = @At("TAIL")
    )
    private void frames_map_3d$captureFrame(ItemFrame entity, ItemFrameRenderState state, float partialTicks, CallbackInfo ci) {
        Map3DRenderContext.register(state.mapRenderState, entity);
    }
}
