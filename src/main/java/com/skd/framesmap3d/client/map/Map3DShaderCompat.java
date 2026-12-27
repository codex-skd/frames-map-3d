package com.skd.framesmap3d.client.map;

import com.skd.framesmap3d.FramesMap3D;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public final class Map3DShaderCompat {
    private static Object irisApi;
    private static Method isRenderingShadowPass;

    private Map3DShaderCompat() {
    }

    public static void initialize() {
        try {
            Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object api = apiClass.getMethod("getInstance").invoke(null);
            irisApi = api;
            isRenderingShadowPass = apiClass.getMethod("isRenderingShadowPass");
            FramesMap3D.LOGGER.info("Enabled Iris shader compatibility for 3D map meshes.");
        } catch (LinkageError | ReflectiveOperationException var10) {
            FramesMap3D.LOGGER
                .warn(
                    "Iris is installed, but its shader compatibility API could not be initialized. 3D maps may not render correctly with shaders.",
                    var10
                );
        }
    }

    public static boolean isRenderingShadowPass() {
        if (irisApi != null && isRenderingShadowPass != null) {
            try {
                return (Boolean) isRenderingShadowPass.invoke(irisApi);
            } catch (InvocationTargetException | IllegalAccessException var1) {
                return false;
            }
        } else {
            return false;
        }
    }
}
