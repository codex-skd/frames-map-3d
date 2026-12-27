package com.skd.framesmap3d.client.map;

import com.skd.framesmap3d.FramesMap3D;
import com.skd.framesmap3d.client.config.Map3DClientConfig;
import com.skd.framesmap3d.map.Map3DVolume;
import com.skd.framesmap3d.network.Map3DDataPayload;
import com.skd.framesmap3d.network.Map3DPayloads;
import com.skd.framesmap3d.network.RequestMap3DPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.saveddata.maps.MapId;
import org.joml.Matrix4f;

public final class Map3DClientCache {
    private static final long LOADING_REQUEST_INTERVAL_MILLIS = 500L;
    private static final long READY_REQUEST_INTERVAL_MILLIS = 5000L;
    private static final int RENDER_TYPE_BUFFER_SIZE = 1536;
    private static final int MESH_BUFFER_INITIAL_BYTES = RENDER_TYPE_BUFFER_SIZE * DefaultVertexFormat.POSITION_COLOR_LIGHTMAP.getVertexSize();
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
        MapId mapId, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int hiddenWaterEdges, double distanceToCameraSq, int startY
    ) {
        if (mapId != null && !Map3DShaderCompat.isRenderingShadowPass()) {
            Entry entry = ENTRIES.computeIfAbsent(mapId.id(), ignored -> new Entry());
            requestIfNeeded(mapId.id(), entry);
            if (Map3DClientConfig.isRenderingEnabled() && entry.mesh != null) {
                Map3DMesh mesh = entry.mesh;
                int detailLevel = mesh.detailLevelForStartY(
                    Map3DMesh.detailLevel(distanceToCameraSq, Map3DClientConfig.lodAggressiveness().distanceOffset()), startY
                );
                long now = System.currentTimeMillis();
                Matrix4f modelViewMatrix = frameModelViewMatrix(poseStack);
                if (mesh.opaqueQuadCount(detailLevel) > 0) {
                    OpaqueGpuKey key = new OpaqueGpuKey(detailLevel, startY);
                    Map3DGpuMesh gpuMesh = entry.opaqueGpuMeshes.get(key);
                    if (gpuMesh == null) {
                        gpuMesh = Map3DGpuMesh.upload(opaqueMeshData(mesh, packedLight, detailLevel, startY), packedLight);
                        if (gpuMesh != null) {
                            entry.opaqueGpuMeshes.put(key, gpuMesh);
                        }
                    } else if (gpuMesh.needsLightRefresh(packedLight, now)) {
                        gpuMesh.reupload(opaqueMeshData(mesh, packedLight, detailLevel, startY), packedLight);
                    }

                    if (gpuMesh != null) {
                        gpuMesh.draw(Map3DRenderTypes.map(), modelViewMatrix);
                    }
                }

                if (mesh.waterQuadCount(detailLevel) > 0) {
                    WaterGpuKey key = new WaterGpuKey(detailLevel, startY, hiddenWaterEdges);
                    Map3DGpuMesh gpuMesh = entry.waterGpuMeshes.get(key);
                    if (gpuMesh == null) {
                        gpuMesh = Map3DGpuMesh.upload(waterMeshData(mesh, packedLight, hiddenWaterEdges, detailLevel, startY), packedLight);
                        if (gpuMesh != null) {
                            entry.waterGpuMeshes.put(key, gpuMesh);
                        }
                    } else if (gpuMesh.needsLightRefresh(packedLight, now)) {
                        gpuMesh.reupload(waterMeshData(mesh, packedLight, hiddenWaterEdges, detailLevel, startY), packedLight);
                    }

                    if (gpuMesh != null) {
                        gpuMesh.draw(Map3DRenderTypes.water(), modelViewMatrix);
                    }
                }
            }
        }
    }

    private static MeshData opaqueMeshData(Map3DMesh mesh, int packedLight, int detailLevel, int startY) {
        ByteBufferBuilder byteBufferBuilder = new ByteBufferBuilder(MESH_BUFFER_INITIAL_BYTES);
        BufferBuilder builder = new BufferBuilder(byteBufferBuilder, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_LIGHTMAP);
        mesh.emitOpaque(identityPose(), builder, packedLight, detailLevel, startY);
        return buildMesh(byteBufferBuilder, builder);
    }

    private static MeshData waterMeshData(Map3DMesh mesh, int packedLight, int hiddenWaterEdges, int detailLevel, int startY) {
        ByteBufferBuilder byteBufferBuilder = new ByteBufferBuilder(MESH_BUFFER_INITIAL_BYTES);
        BufferBuilder builder = new BufferBuilder(byteBufferBuilder, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_LIGHTMAP);
        mesh.emitWater(identityPose(), builder, packedLight, hiddenWaterEdges, detailLevel, startY);
        return buildMesh(byteBufferBuilder, builder);
    }

    private static MeshData buildMesh(ByteBufferBuilder byteBufferBuilder, BufferBuilder builder) {
        MeshData meshData = builder.build();
        if (meshData == null) {
            // Clipping or hidden-edge filtering can remove every quad; the builder owns the buffer until build() succeeds.
            byteBufferBuilder.close();
        }

        return meshData;
    }

    private static PoseStack.Pose identityPose() {
        // Cached buffers hold untransformed geometry; the frame's real pose is applied at draw time via the model-view matrix.
        return new PoseStack().last();
    }

    private static Matrix4f frameModelViewMatrix(PoseStack poseStack) {
        // Cached buffers hold geometry in map-local space, so the draw has to build the full model-view matrix itself:
        // RenderSystem's model-view stack holds the camera orientation (frustum matrix pushed by LevelRenderer), while the
        // entity pose stack only carries the frame's camera-relative position/rotation. Vanilla instead bakes the entity pose
        // into the vertices and reuses RenderSystem's matrix; using poseStack.last().pose() alone drops the camera rotation and
        // the map detaches from its frame, sliding around as the camera moves.
        return new Matrix4f(RenderSystem.getModelViewMatrix()).mul(poseStack.last().pose());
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
            if (client.getConnection() != null && Map3DPayloads.isPresent(client.getConnection().getConnection())) {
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
                                    current.closeGpuMeshes();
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
        for (Entry entry : ENTRIES.values()) {
            entry.closeGpuMeshes();
        }

        ENTRIES.clear();
    }

    private record OpaqueGpuKey(int detailLevel, int startY) {
    }

    private record WaterGpuKey(int detailLevel, int startY, int hiddenWaterEdges) {
    }

    private static final class Entry {
        private final Map<OpaqueGpuKey, Map3DGpuMesh> opaqueGpuMeshes = new HashMap<>();
        private final Map<WaterGpuKey, Map3DGpuMesh> waterGpuMeshes = new HashMap<>();
        private long revision = -1L;
        private long buildingRevision = -1L;
        private long pendingRevision = -1L;
        private long lastRequest;
        private boolean building;
        private byte[] pendingCompressed;
        private Map3DMesh mesh;

        private void closeGpuMeshes() {
            for (Map3DGpuMesh gpuMesh : this.opaqueGpuMeshes.values()) {
                gpuMesh.close();
            }

            for (Map3DGpuMesh gpuMesh : this.waterGpuMeshes.values()) {
                gpuMesh.close();
            }

            this.opaqueGpuMeshes.clear();
            this.waterGpuMeshes.clear();
        }

        private long latestKnownRevision() {
            return Math.max(this.revision, Math.max(this.buildingRevision, this.pendingRevision));
        }
    }
}
