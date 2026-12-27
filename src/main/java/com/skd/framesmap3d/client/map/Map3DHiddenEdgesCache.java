package com.skd.framesmap3d.client.map;

import com.skd.framesmap3d.map.FramedMapSettings;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.decoration.ItemFrame;

public final class Map3DHiddenEdgesCache {
    private static final long CACHE_INTERVAL_MILLIS = 250L;
    private static final WeakHashMap<ItemFrame, Entry> ENTRIES = new WeakHashMap<>();

    private Map3DHiddenEdgesCache() {
    }

    public static int hiddenWaterEdges(ItemFrame frame, int startY) {
        long now = System.currentTimeMillis();
        Direction facing = frame.getDirection();
        int rotation = frame.getRotation();
        Entry entry = ENTRIES.get(frame);
        if (entry != null
            && entry.facing == facing
            && entry.rotation == rotation
            && entry.startY == startY
            && now - entry.timestamp < CACHE_INTERVAL_MILLIS) {
            return entry.edges;
        }

        int edges = computeHiddenWaterEdges(frame, startY, facing);
        if (entry == null) {
            // Identity-keyed WeakHashMap so cached results are dropped once the frame entity unloads.
            ENTRIES.put(frame, new Entry(facing, rotation, startY, now, edges));
        } else {
            entry.facing = facing;
            entry.rotation = rotation;
            entry.startY = startY;
            entry.timestamp = now;
            entry.edges = edges;
        }

        return edges;
    }

    private static int computeHiddenWaterEdges(ItemFrame frame, int startY, Direction facing) {
        float xRotation;
        float yRotation;
        if (facing.getAxis().isHorizontal()) {
            xRotation = 0.0F;
            yRotation = 180.0F - facing.toYRot();
        } else {
            xRotation = -90.0F * facing.getAxisDirection().getStep();
            yRotation = 180.0F;
        }

        org.joml.Matrix4f transform = new org.joml.Matrix4f()
            .rotate(com.mojang.math.Axis.XP.rotationDegrees(xRotation))
            .rotate(com.mojang.math.Axis.YP.rotationDegrees(yRotation))
            .rotate(com.mojang.math.Axis.ZP.rotationDegrees(frame.getRotation() % 4 * 90.0F))
            .rotate(com.mojang.math.Axis.ZP.rotationDegrees(180.0F));
        Direction positiveX = Direction.rotate(transform, Direction.EAST);
        Direction positiveY = Direction.rotate(transform, Direction.UP);
        BlockPos framePosition = frame.getPos();
        BlockPos xMinPosition = framePosition.relative(positiveX.getOpposite());
        BlockPos xMaxPosition = framePosition.relative(positiveX);
        BlockPos zMinPosition = framePosition.relative(positiveY.getOpposite());
        BlockPos zMaxPosition = framePosition.relative(positiveY);
        int edges = 0;
        if (frame.level().getBlockState(xMinPosition).isSolidRender(frame.level(), xMinPosition)) {
            edges |= 1;
        }

        if (frame.level().getBlockState(xMaxPosition).isSolidRender(frame.level(), xMaxPosition)) {
            edges |= 2;
        }

        if (frame.level().getBlockState(zMinPosition).isSolidRender(frame.level(), zMinPosition)) {
            edges |= 4;
        }

        if (frame.level().getBlockState(zMaxPosition).isSolidRender(frame.level(), zMaxPosition)) {
            edges |= 8;
        }

        for (ItemFrame candidate : frame.level()
            .getEntitiesOfClass(
                ItemFrame.class,
                frame.getBoundingBox().inflate(1.1),
                candidate -> candidate != frame
                    && candidate.getDirection() == frame.getDirection()
                    && candidate.hasFramedMap()
                    && candidate instanceof FramedMapSettings candidateSettings
                    && candidateSettings.maps3d$isRendering3D()
                    && candidateSettings.maps3d$getStartY() == startY
            )) {
            BlockPos candidatePosition = candidate.getPos();
            if (candidatePosition.equals(xMinPosition)) {
                edges |= 1;
            } else if (candidatePosition.equals(xMaxPosition)) {
                edges |= 2;
            } else if (candidatePosition.equals(zMinPosition)) {
                edges |= 4;
            } else if (candidatePosition.equals(zMaxPosition)) {
                edges |= 8;
            }
        }

        return edges;
    }

    private static final class Entry {
        private Direction facing;
        private int rotation;
        private int startY;
        private long timestamp;
        private int edges;

        private Entry(Direction facing, int rotation, int startY, long timestamp, int edges) {
            this.facing = facing;
            this.rotation = rotation;
            this.startY = startY;
            this.timestamp = timestamp;
            this.edges = edges;
        }
    }
}
