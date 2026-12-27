package com.skd.framesmap3d.client.map;

import net.minecraft.world.entity.decoration.ItemFrame;

public final class Map3DRenderContext {
    private static ItemFrame currentFrame;

    private Map3DRenderContext() {
    }

    public static void set(ItemFrame frame) {
        currentFrame = frame;
    }

    public static ItemFrame get() {
        return currentFrame;
    }

    public static void clear() {
        currentFrame = null;
    }
}
