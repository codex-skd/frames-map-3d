package com.skd.framesmap3d.client.config;

import com.skd.framesmap3d.FramesMap3D;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;

public final class Map3DClientConfig {
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("maps3d-client.properties");
    private static final String RENDERING_ENABLED_KEY = "renderingEnabled";
    private static final String LOD_AGGRESSIVENESS_KEY = "lodAggressiveness";
    private static boolean renderingEnabled = true;
    private static LodAggressiveness lodAggressiveness = LodAggressiveness.NORMAL;

    private Map3DClientConfig() {
    }

    public static void load() {
        if (Files.isRegularFile(CONFIG_PATH)) {
            Properties properties = new Properties();

            try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
                properties.load(reader);
            } catch (IOException var7) {
                FramesMap3D.LOGGER.warn("Could not load 3D Maps client settings.", var7);
                return;
            }

            String renderingValue = properties.getProperty(RENDERING_ENABLED_KEY);
            if (renderingValue != null) {
                renderingEnabled = Boolean.parseBoolean(renderingValue);
            }

            String lodValue = properties.getProperty(LOD_AGGRESSIVENESS_KEY);
            if (lodValue != null) {
                try {
                    lodAggressiveness = LodAggressiveness.valueOf(lodValue.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException var5) {
                    FramesMap3D.LOGGER.warn("Ignoring unknown 3D Maps LOD aggressiveness setting '{}'.", lodValue);
                }
            }
        }
    }

    public static boolean isRenderingEnabled() {
        return renderingEnabled;
    }

    public static void setRenderingEnabled(boolean enabled) {
        if (renderingEnabled != enabled) {
            renderingEnabled = enabled;
            save();
        }
    }

    public static LodAggressiveness lodAggressiveness() {
        return lodAggressiveness;
    }

    public static void setLodAggressiveness(LodAggressiveness aggressiveness) {
        if (lodAggressiveness != aggressiveness) {
            lodAggressiveness = aggressiveness;
            save();
        }
    }

    private static void save() {
        Properties properties = new Properties();
        properties.setProperty(RENDERING_ENABLED_KEY, Boolean.toString(renderingEnabled));
        properties.setProperty(LOD_AGGRESSIVENESS_KEY, lodAggressiveness.name());
        Path temporaryPath = CONFIG_PATH.resolveSibling(CONFIG_PATH.getFileName() + ".tmp");

        try {
            Files.createDirectories(CONFIG_PATH.getParent());

            try (Writer writer = Files.newBufferedWriter(temporaryPath, StandardCharsets.UTF_8)) {
                properties.store(writer, "3D Maps client settings");
            }

            try {
                Files.move(temporaryPath, CONFIG_PATH, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException var6) {
                Files.move(temporaryPath, CONFIG_PATH, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException var8) {
            FramesMap3D.LOGGER.warn("Could not save 3D Maps client settings.", var8);
        }
    }

    public enum LodAggressiveness {
        LOWEST(10, "lowest"),
        LOW(5, "low"),
        NORMAL(0, "normal"),
        HIGH(-5, "high"),
        HIGHEST(-10, "highest"),
        MAXIMUM(-16, "maximum");

        private final int distanceOffset;
        private final String translationSuffix;

        LodAggressiveness(int distanceOffset, String translationSuffix) {
            this.distanceOffset = distanceOffset;
            this.translationSuffix = translationSuffix;
        }

        public int distanceOffset() {
            return this.distanceOffset;
        }

        public Component displayName() {
            return Component.translatable("frames_map_3d.options.lod_aggressiveness." + this.translationSuffix);
        }

        public Component tooltip() {
            return Component.translatable("frames_map_3d.options.lod_aggressiveness." + this.translationSuffix + ".tooltip");
        }
    }
}
