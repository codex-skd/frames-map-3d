package com.skd.framesmap3d.client.map;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.skd.framesmap3d.FramesMap3D;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

public final class Map3DRenderTypes {
    // 26.1.2 replaced RenderType.CompositeState/RenderStateShard with immutable RenderPipeline
    // descriptors (blend/depth/cull/vertex format are baked into the pipeline). The old mod used the
    // "text background" shader with no texture, lightmap enabled and culling disabled; this is the
    // direct equivalent built from the same core shader as RenderPipelines.TEXT_BACKGROUND.
    private static final RenderPipeline MAP_PIPELINE = RenderPipeline.builder(
        RenderPipelines.MATRICES_PROJECTION_SNIPPET, RenderPipelines.FOG_SNIPPET
    )
        .withLocation(FramesMap3D.id("pipeline/map_3d"))
        .withVertexShader("core/rendertype_text_background")
        .withFragmentShader("core/rendertype_text_background")
        .withSampler("Sampler2")
        // Opaque mesh quads are always alpha 255 by construction, so blending is pure wasted fill-rate.
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withDepthStencilState(DepthStencilState.DEFAULT)
        .withCull(false)
        .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_LIGHTMAP, VertexFormat.Mode.QUADS)
        .build();
    private static final RenderPipeline WATER_PIPELINE = RenderPipeline.builder(
        RenderPipelines.MATRICES_PROJECTION_SNIPPET, RenderPipelines.FOG_SNIPPET
    )
        .withLocation(FramesMap3D.id("pipeline/map_3d_water"))
        .withVertexShader("core/rendertype_text_background")
        .withFragmentShader("core/rendertype_text_background")
        .withSampler("Sampler2")
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withDepthStencilState(DepthStencilState.DEFAULT)
        .withCull(false)
        .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_LIGHTMAP, VertexFormat.Mode.QUADS)
        .build();
    private static final RenderType MAP = RenderType.create(
        "frames_map_3d_map", RenderSetup.builder(MAP_PIPELINE).useLightmap().bufferSize(1 << 20).createRenderSetup()
    );
    private static final RenderType WATER = RenderType.create(
        "frames_map_3d_map_water", RenderSetup.builder(WATER_PIPELINE).useLightmap().bufferSize(1 << 20).createRenderSetup()
    );

    private Map3DRenderTypes() {
    }

    public static RenderPipeline mapPipeline() {
        return MAP_PIPELINE;
    }

    public static RenderPipeline waterPipeline() {
        return WATER_PIPELINE;
    }

    public static RenderType map() {
        return MAP;
    }

    public static RenderType water() {
        return WATER;
    }
}
