package com.skd.framesmap3d.client.map;

import com.skd.framesmap3d.FramesMap3D;
import com.skd.framesmap3d.client.config.Map3DClientConfig;
import com.skd.framesmap3d.map.Map3DVolume;
import com.skd.framesmap3d.network.Map3DDataPayload;
import com.skd.framesmap3d.network.Map3DPayloads;
import com.skd.framesmap3d.network.RequestMap3DPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.level.saveddata.maps.MapId;

public final class Map3DClientCache {
    private static final long LOADING_REQUEST_INTERVAL_MILLIS = 500L;
    private static final long READY_REQUEST_INTERVAL_MILLIS = 5000L;
    private static final ExecutorService MESH_EXECUTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "3d-maps-mesh-builder");
        thread.setDaemon(true);
        return thread;
    });
    private static final Map<Integer, Entry> ENTRIES = new HashMap<>();
    private static long generation;

    private Map3DClientCache() {
    }

    public static void render(
        MapId mapId, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int packedLight, int hiddenWaterEdges, double distanceToCameraSq, int startY
    ) {
        if (mapId != null && !Map3DShaderCompat.isRenderingShadowPass()) {
            Entry entry = ENTRIES.computeIfAbsent(mapId.id(), ignored -> new Entry());
            requestIfNeeded(mapId.id(), entry);
            if (Map3DClientConfig.isRenderingEnabled() && entry.mesh != null) {
                Map3DMesh mesh = entry.mesh;
                int detailLevel = mesh.detailLevelForStartY(
                    Map3DMesh.detailLevel(distanceToCameraSq, Map3DClientConfig.lodAggressiveness().distanceOffset()), startY
                );
                // 26.1.2 routes all entity geometry through SubmitNodeCollector: the captured pose carries the
                // frame's camera-relative transform and the render pipeline supplies the camera view matrix,
                // replacing the old cached VertexBuffer + manual model-view matrix draw.
                if (mesh.opaqueQuadCount(detailLevel) > 0) {
                    submitNodeCollector.submitCustomGeometry(
                        poseStack, Map3DRenderTypes.map(), (pose, consumer) -> mesh.emitOpaque(pose, consumer, packedLight, detailLevel, startY)
                    );
                }

                if (mesh.waterQuadCount(detailLevel) > 0) {
                    submitNodeCollector.submitCustomGeometry(
                        poseStack,
                        Map3DRenderTypes.water(),
                        (pose, consumer) -> mesh.emitWater(pose, consumer, packedLight, hiddenWaterEdges, detailLevel, startY)
                    );
                }
            }
        }
    }

    public static boolean hasMesh(MapId mapId) {
        if (mapId == null) {
            return false;
        } else {
            Entry entry = ENTRIES.get(mapId.id());
            return entry != null && entry.mesh != null;
        }
    }

    private static void requestIfNeeded(int mapId, Entry entry) {
        long now = System.currentTimeMillis();
        long interval = entry.mesh == null ? LOADING_REQUEST_INTERVAL_MILLIS : READY_REQUEST_INTERVAL_MILLIS;
        if (now - entry.lastRequest >= interval) {
            Minecraft client = Minecraft.getInstance();
            if (client.getConnection() != null && Map3DPayloads.CHANNEL.isRemotePresent(client.getConnection().getConnection())) {
                entry.lastRequest = now;
                Map3DPayloads.CHANNEL.send(new RequestMap3DPayload(mapId, entry.latestKnownRevision()), client.getConnection().getConnection());
            }
        }
    }

    public static void accept(Map3DDataPayload payload, Minecraft client) {
        Entry entry = ENTRIES.computeIfAbsent(payload.mapId(), ignored -> new Entry());
        if (payload.compressedData().length != 0 && payload.revision() > entry.latestKnownRevision()) {
            byte[] compressed = payload.compressedData().clone();
            if (entry.building) {
                entry.pendingRevision = payload.revision();
                entry.pendingCompressed = compressed;
            } else {
                startBuild(payload.mapId(), payload.revision(), compressed, client, entry, generation);
            }
        }
    }

    private static void startBuild(int mapId, long revision, byte[] compressed, Minecraft client, Entry entry, long acceptedGeneration) {
        entry.building = true;
        entry.buildingRevision = revision;
        long startedNanos = System.nanoTime();
        MESH_EXECUTOR.execute(
            () -> {
                try {
                    Map3DVolume volume = Map3DVolume.fromCompressed(compressed);
                    if (!volume.isReady()) {
                        throw new IOException("Server sent an incomplete 3D map capture");
                    }

                    Map3DMesh mesh = Map3DMesh.build(volume);
                    client.execute(
                        () -> {
                            if (generation == acceptedGeneration) {
                                Entry current = ENTRIES.computeIfAbsent(mapId, ignored -> new Entry());
                                if (revision > current.revision) {
                                    current.mesh = mesh;
                                    current.revision = revision;
                                }

                                current.building = false;
                                current.buildingRevision = -1L;
                                FramesMap3D.LOGGER
                                    .debug(
                                        "Built 3D mesh for map {} with {} full, {} half-volume, {} third-volume, and {} surface quads in {} ms",
                                        mapId,
                                        mesh.fullQuadCount(),
                                        mesh.halfVolumeQuadCount(),
                                        mesh.thirdVolumeQuadCount(),
                                        mesh.surfaceQuadCount(),
                                        (System.nanoTime() - startedNanos) / 1000000L
                                    );
                                buildPending(mapId, client, current, acceptedGeneration);
                            }
                        }
                    );
                } catch (RuntimeException | IOException var11) {
                    client.execute(() -> {
                        if (generation == acceptedGeneration) {
                            Entry current = ENTRIES.get(mapId);
                            if (current != null) {
                                current.building = false;
                                current.buildingRevision = -1L;
                                buildPending(mapId, client, current, acceptedGeneration);
                            }

                            FramesMap3D.LOGGER.warn("Could not build 3D mesh for map {}", mapId, var11);
                        }
                    });
                }
            }
        );
    }

    private static void buildPending(int mapId, Minecraft client, Entry entry, long acceptedGeneration) {
        if (entry.pendingCompressed != null && entry.pendingRevision > entry.revision) {
            byte[] compressed = entry.pendingCompressed;
            long revision = entry.pendingRevision;
            entry.pendingCompressed = null;
            entry.pendingRevision = -1L;
            startBuild(mapId, revision, compressed, client, entry, acceptedGeneration);
        } else {
            entry.pendingCompressed = null;
            entry.pendingRevision = -1L;
        }
    }

    public static void clear() {
        generation++;
        ENTRIES.clear();
    }

    private static final class Entry {
        private long revision = -1L;
        private long buildingRevision = -1L;
        private long pendingRevision = -1L;
        private long lastRequest;
        private boolean building;
        private byte[] pendingCompressed;
        private Map3DMesh mesh;

        private long latestKnownRevision() {
            return Math.max(this.revision, Math.max(this.buildingRevision, this.pendingRevision));
        }
    }
}
