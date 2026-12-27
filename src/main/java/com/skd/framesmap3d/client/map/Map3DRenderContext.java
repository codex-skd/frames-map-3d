package com.skd.framesmap3d.client.map;

import java.util.WeakHashMap;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.world.entity.decoration.ItemFrame;

public final class Map3DRenderContext {
    // 26.1.2's entity renderer extracts render states in one pass and submits them in another, so a
    // simple "current frame" static is no longer reliable. Each ItemFrameRenderState owns its own
    // MapRenderState; we key the frame by that identity (weakly, so removed frames are collected).
    private static final WeakHashMap<MapRenderState, ItemFrame> FRAMES = new WeakHashMap<>();

    private Map3DRenderContext() {
    }

    public static void register(MapRenderState renderState, ItemFrame frame) {
        FRAMES.put(renderState, frame);
    }

    public static ItemFrame frameFor(MapRenderState renderState) {
        return FRAMES.get(renderState);
    }

    public static void clear(MapRenderState renderState) {
        FRAMES.remove(renderState);
    }
}
