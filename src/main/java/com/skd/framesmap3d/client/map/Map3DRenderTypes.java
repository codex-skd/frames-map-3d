package com.skd.framesmap3d.client.map;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

public final class Map3DRenderTypes {
    private static final RenderType MAP = RenderType.create(
        "frames_map_3d_map",
        DefaultVertexFormat.POSITION_COLOR_LIGHTMAP,
        VertexFormat.Mode.QUADS,
        1536,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.RENDERTYPE_TEXT_BACKGROUND_SHADER)
            .setTextureState(RenderStateShard.NO_TEXTURE)
            // Opaque mesh quads are always alpha 255 by construction (Map3DMesh.LayeredBuilder#layer),
            // so blending here is pure wasted fill-rate; water keeps TRANSLUCENT_TRANSPARENCY below.
            .setTransparencyState(RenderStateShard.NO_TRANSPARENCY)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .setCullState(RenderStateShard.NO_CULL)
            .createCompositeState(false)
    );
    private static final RenderType WATER = RenderType.create(
        "frames_map_3d_map_water",
        DefaultVertexFormat.POSITION_COLOR_LIGHTMAP,
        VertexFormat.Mode.QUADS,
        1536,
        false,
        true,
        RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.RENDERTYPE_TEXT_BACKGROUND_SHADER)
            .setTextureState(RenderStateShard.NO_TEXTURE)
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .setCullState(RenderStateShard.NO_CULL)
            .createCompositeState(false)
    );

    private Map3DRenderTypes() {
    }

    public static RenderType map() {
        return MAP;
    }

    public static RenderType water() {
        return WATER;
    }
}
