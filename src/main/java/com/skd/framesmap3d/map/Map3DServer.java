package com.skd.framesmap3d.map;

import com.skd.framesmap3d.FramesMap3D;
import com.skd.framesmap3d.network.Map3DDataPayload;
import com.skd.framesmap3d.network.Map3DPayloads;
import com.skd.framesmap3d.network.RequestMap3DPayload;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.network.CustomPayloadEvent.Context;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FramesMap3D.MODID)
public final class Map3DServer {
   private static final double REQUEST_RANGE = 128.0;
   private static final long CAPTURE_BUDGET_NANOS = 4000000L;
   private static final int REFRESH_INTERVAL_TICKS = 1200;
   private static final int INCOMPLETE_RETRY_INTERVAL_TICKS = 20;
   private static final int READY_MISSING_RETRY_INTERVAL_TICKS = 100;
   private static final int MAX_QUEUED_MAPS = 8;
   private static final Map<MinecraftServer, LinkedHashMap<Integer, CaptureTask>> CAPTURE_TASKS = new WeakHashMap<>();
   private static final Map<MinecraftServer, Map<Integer, Integer>> NEXT_REFRESH_TICKS = new WeakHashMap<>();
   private static final Map<MinecraftServer, Map<Integer, Integer>> NEXT_RETRY_TICKS = new WeakHashMap<>();

   private Map3DServer() {
   }

   public static void capture(ServerLevel level, MapId mapId, MapItemSavedData vanillaData) {
      if (!vanillaData.locked && level.dimension().equals(vanillaData.dimension)) {
         Map3DVolume volume = getOrCreateVolume(level.getServer(), mapId.id(), vanillaData);
         if (volume != null) {
            scheduleCapture(level.getServer(), mapId.id(), level, volume, vanillaData.colors, true);
         }
      }
   }

   public static void handleRequest(RequestMap3DPayload payload, Context context) {
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player == null || !Map3DPayloads.CHANNEL.isRemotePresent(player.connection.getConnection())) {
            return;
         }

         MapId mapId = new MapId(payload.mapId());
         if (mayView(player, mapId)) {
            MinecraftServer server = player.level().getServer();
            MapItemSavedData vanillaData = MapItem.getSavedData(mapId, player.level());
            if (vanillaData == null) {
               sendNotReady(player, payload.mapId());
            } else {
               ServerLevel mapLevel = server.getLevel(vanillaData.dimension);
               Map3DVolume volume = getOrCreateVolume(server, payload.mapId(), vanillaData);
               if (mapLevel == null || volume == null) {
                  sendNotReady(player, payload.mapId());
               } else if (!volume.isReady()) {
                  scheduleCapture(server, payload.mapId(), mapLevel, volume, vanillaData.colors, !vanillaData.locked);
                  sendNotReady(player, payload.mapId());
               } else {
                  scheduleCapture(server, payload.mapId(), mapLevel, volume, vanillaData.colors, false);
                  if (payload.knownRevision() == volume.revision()) {
                     Map3DPayloads.CHANNEL.send(new Map3DDataPayload(payload.mapId(), volume.revision(), new byte[0]), player.connection.getConnection());
                  } else {
                     byte[] compressed = volume.compressedSnapshot();
                     if (compressed.length > 33554432) {
                        FramesMap3D.LOGGER.warn("3D data for map {} is too large to send ({} bytes)", payload.mapId(), compressed.length);
                        return;
                     }

                     Map3DPayloads.CHANNEL.send(new Map3DDataPayload(payload.mapId(), volume.revision(), compressed), player.connection.getConnection());
                  }
               }
            }
         }
      });
   }

   public static void tickCaptureTasks(MinecraftServer server) {
      LinkedHashMap<Integer, CaptureTask> tasks = CAPTURE_TASKS.get(server);
      if (tasks != null && !tasks.isEmpty()) {
         Iterator<Entry<Integer, CaptureTask>> iterator = tasks.entrySet().iterator();
         Entry<Integer, CaptureTask> entry = iterator.next();
         int mapId = entry.getKey();
         CaptureTask task = entry.getValue();
         iterator.remove();
         long started = System.nanoTime();
         Map3DVolume.CaptureBatchResult result = task.volume.captureBatch(task.level, started + 4000000L);
         if (result.changed()) {
            getSavedData(server).setDirty();
         }

         if (result.complete()) {
            if (result.targetsCaptured()) {
               NEXT_RETRY_TICKS.computeIfAbsent(server, ignored -> new HashMap<>()).remove(mapId);
               NEXT_REFRESH_TICKS.computeIfAbsent(server, ignored -> new HashMap<>()).put(mapId, server.getTickCount() + 1200);
            } else {
               NEXT_RETRY_TICKS.computeIfAbsent(server, ignored -> new HashMap<>()).put(mapId, server.getTickCount() + (task.volume.isReady() ? 100 : 20));
            }

            FramesMap3D.LOGGER.debug("Completed 3D capture pass for map {}: {}/{} columns available", mapId, result.totalCapturedColumns(), 16384);
         } else {
            tasks.put(mapId, task);
         }
      }
   }

   public static void onServerStopped(MinecraftServer server) {
      CAPTURE_TASKS.remove(server);
      NEXT_REFRESH_TICKS.remove(server);
      NEXT_RETRY_TICKS.remove(server);
   }

   @SubscribeEvent
   public static void onServerTick(ServerTickEvent.Post event) {
      tickCaptureTasks(event.server());
   }

   @SubscribeEvent
   public static void onServerStoppedEvent(ServerStoppedEvent event) {
      onServerStopped(event.getServer());
   }

   private static void sendNotReady(ServerPlayer player, int mapId) {
      Map3DPayloads.CHANNEL.send(new Map3DDataPayload(mapId, -1L, new byte[0]), player.connection.getConnection());
   }

   private static Map3DVolume getOrCreateVolume(MinecraftServer server, int mapId, MapItemSavedData vanillaData) {
      ServerLevel level = server.getLevel(vanillaData.dimension);
      if (level != null && level.getHeight() > 0 && level.getHeight() <= 1024) {
         Map3DSavedData savedData = getSavedData(server);
         Map3DVolume previous = savedData.get(mapId);
         Map3DVolume volume = savedData.getOrCreate(mapId, vanillaData.centerX, vanillaData.centerZ, vanillaData.scale, level.getMinY(), level.getHeight());
         if (previous != null && previous != volume) {
            Map<Integer, CaptureTask> tasks = CAPTURE_TASKS.get(server);
            if (tasks != null) {
               tasks.remove(mapId);
            }

            Map<Integer, Integer> refreshTicks = NEXT_REFRESH_TICKS.get(server);
            if (refreshTicks != null) {
               refreshTicks.remove(mapId);
            }

            Map<Integer, Integer> retryTicks = NEXT_RETRY_TICKS.get(server);
            if (retryTicks != null) {
               retryTicks.remove(mapId);
            }
         }

         return volume;
      } else {
         return null;
      }
   }

   private static void scheduleCapture(MinecraftServer server, int mapId, ServerLevel level, Map3DVolume volume, byte[] vanillaColors, boolean allowRefresh) {
      LinkedHashMap<Integer, CaptureTask> tasks = CAPTURE_TASKS.computeIfAbsent(server, ignored -> new LinkedHashMap<>());
      if (!tasks.containsKey(mapId) && tasks.size() < 8) {
         int nextRetry = NEXT_RETRY_TICKS.computeIfAbsent(server, ignored -> new HashMap<>()).getOrDefault(mapId, Integer.MIN_VALUE);
         if (server.getTickCount() >= nextRetry) {
            boolean missingColumns = volume.hasUncapturedColumns(vanillaColors);
            if (!volume.isReady() || missingColumns || allowRefresh) {
               int nextRefresh = NEXT_REFRESH_TICKS.computeIfAbsent(server, ignored -> new HashMap<>()).getOrDefault(mapId, Integer.MIN_VALUE);
               if (!volume.isReady() || missingColumns || server.getTickCount() >= nextRefresh) {
                  if (volume.beginCapturePass(vanillaColors, !volume.isReady() || missingColumns)) {
                     tasks.put(mapId, new CaptureTask(level, volume));
                  } else {
                     NEXT_RETRY_TICKS.computeIfAbsent(server, ignored -> new HashMap<>()).put(mapId, server.getTickCount() + 20);
                  }
               }
            }
         }
      }
   }

   private static boolean mayView(ServerPlayer player, MapId mapId) {
      for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
         if (mapId.equals(stack.get(DataComponents.MAP_ID))) {
            return true;
         }
      }

      return !player.level()
         .getEntitiesOfClass(ItemFrame.class, player.getBoundingBox().inflate(128.0), frame -> {
            MapId frameMapId = frame.getItem().get(DataComponents.MAP_ID);
            return mapId.equals(frameMapId);
         })
         .isEmpty();
   }

   private static Map3DSavedData getSavedData(MinecraftServer server) {
      return server.overworld().getDataStorage().computeIfAbsent(Map3DSavedData.TYPE);
   }

   public record CaptureTask(ServerLevel level, Map3DVolume volume) {
   }
}
