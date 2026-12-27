package com.skd.framesmap3d.client.map;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

public final class Map3DRenderTypes extends RenderStateShard {
    private static final RenderType MAP = RenderType.create(
        "frames_map_3d_map",
        DefaultVertexFormat.POSITION_COLOR_LIGHTMAP,
        VertexFormat.Mode.QUADS,
        1536,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(RENDERTYPE_TEXT_BACKGROUND_SHADER)
            .setTextureState(NO_TEXTURE)
            // Opaque mesh quads are always alpha 255 by construction (Map3DMesh.LayeredBuilder#layer),
            // so blending here is pure wasted fill-rate; water keeps TRANSLUCENT_TRANSPARENCY below.
            .setTransparencyState(NO_TRANSPARENCY)
            .setLightmapState(LIGHTMAP)
            .setCullState(NO_CULL)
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
            .setShaderState(RENDERTYPE_TEXT_BACKGROUND_SHADER)
            .setTextureState(NO_TEXTURE)
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setLightmapState(LIGHTMAP)
            .setCullState(NO_CULL)
            .createCompositeState(false)
    );

    private Map3DRenderTypes() {
        super("frames_map_3d_render_states", () -> {
        }, () -> {
        });
    }

    public static RenderType map() {
        return MAP;
    }

    public static RenderType water() {
        return WATER;
    }
}
