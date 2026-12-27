package com.skd.framesmap3d.client.map;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.skd.framesmap3d.FramesMap3D;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

public final class Map3DRenderTypes {
    // 26.1.2 replaced RenderType.CompositeState/RenderStateShard with immutable RenderPipeline
    // descriptors (blend/depth/cull/vertex format are baked into the pipeline). The old mod used the
    // "text background" shader with no texture, lightmap enabled and culling disabled; 26.3's RenderPearl
    // stack has no such shader, so the POSITION_COLOR_LIGHTMAP + lightmap leash shader is the equivalent.
    private static final RenderPipeline MAP_PIPELINE = RenderPipeline.builder(
        RenderPipelines.MATRICES_FOG_SNIPPET
    )
        .withLocation(FramesMap3D.id("pipeline/map_3d"))
        .withVertexShader("core/rendertype_leash")
        .withFragmentShader("core/rendertype_leash")
        .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
        // Opaque mesh quads are always alpha 255 by construction, so blending is pure wasted fill-rate.
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withDepthStencilState(DepthStencilState.DEFAULT)
        .withCull(false)
        .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_LIGHTMAP)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .build();
    private static final RenderPipeline WATER_PIPELINE = RenderPipeline.builder(
        RenderPipelines.MATRICES_FOG_SNIPPET
    )
        .withLocation(FramesMap3D.id("pipeline/map_3d_water"))
        .withVertexShader("core/rendertype_leash")
        .withFragmentShader("core/rendertype_leash")
        .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withDepthStencilState(DepthStencilState.DEFAULT)
        .withCull(false)
        .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_LIGHTMAP)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .build();
    private static final RenderType MAP = RenderType.create(
        "frames_map_3d_map", RenderSetup.builder(MAP_PIPELINE).useLightmap().createRenderSetup()
    );
    private static final RenderType WATER = RenderType.create(
        "frames_map_3d_map_water", RenderSetup.builder(WATER_PIPELINE).useLightmap().createRenderSetup()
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
