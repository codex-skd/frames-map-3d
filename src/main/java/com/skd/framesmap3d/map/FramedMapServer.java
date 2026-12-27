package com.skd.framesmap3d.map;

import com.skd.framesmap3d.network.Map3DPayloads;
import com.skd.framesmap3d.network.OpenFramedMapSettingsPayload;
import com.skd.framesmap3d.network.RequestOpenFramedMapSettingsPayload;
import com.skd.framesmap3d.network.UpdateFramedMapSettingsPayload;
import com.skd.framesmap3d.network.RotateFramedMapPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class FramedMapServer {
   private FramedMapServer() {
   }

   // The vanilla client sends ServerboundInteractPacket with the precise hit location for a normal
   // right-click on an entity's hitbox (item frames included), which NeoForge fires FIRST as
   // EntityInteractSpecific (see its own javadoc: "This event is fired only if the result of the
   // above EntityInteractSpecific is not SUCCESS" on EntityInteract) -- the plain EntityInteract we
   // originally listened to alone is only the fallback used when EntityInteractSpecific does not
   // report SUCCESS. ItemFrame's own rotate-on-right-click logic lives in Entity#interact (not
   // #interactAt), so without handling EntityInteractSpecific too, our cancellation never actually
   // stopped the real first-fired event and vanilla still rotated the map instead of opening the
   // settings screen. Both events are handled here to intercept the interaction reliably.
   @SubscribeEvent
   public static void onRightClickEntitySpecific(PlayerInteractEvent.EntityInteractSpecific event) {
      if (openSettingsIfApplicable(event.getEntity(), event.getLevel(), event.getTarget())) {
         event.setCancellationResult(InteractionResult.SUCCESS);
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onRightClickEntity(PlayerInteractEvent.EntityInteract event) {
      if (openSettingsIfApplicable(event.getEntity(), event.getLevel(), event.getTarget())) {
         event.setCancellationResult(InteractionResult.SUCCESS);
         event.setCanceled(true);
      }
   }

   private static boolean openSettingsIfApplicable(Player player, Level level, Entity entity) {
      if (!(
         entity instanceof ItemFrame frame
            && frame instanceof FramedMapSettings settings
            && frame.hasFramedMap()
            && !player.isSpectator()
            && settings.maps3d$isConfigurable()
      )) {
         return false;
      } else if (level.isClientSide()) {
         return true;
      } else if (player instanceof ServerPlayer serverPlayer) {
         if (!Map3DPayloads.isPresent(serverPlayer.connection.getConnection())) {
            return false;
         }

         Map3DPayloads.CHANNEL.send(
            new OpenFramedMapSettingsPayload(frame.getId(), settings.maps3d$getPlacementNonce(), settings.maps3d$isRendering3D(), settings.maps3d$getStartY()),
            serverPlayer.connection.getConnection()
         );
         return true;
      } else {
         return false;
      }
   }

   // Triggered by the client-side keybind (see com.skd.framesmap3d.client.OpenSettingsKeybind) as an
   // alternative to right-clicking the frame -- the client already knows the placementNonce from the
   // entity's synced data (same as Rotate/Update), so the server only needs to re-validate it here.
   public static void handleRequestOpenSettings(RequestOpenFramedMapSettingsPayload payload, CustomPayloadEvent.Context context) {
      context.enqueueWork(() -> {
          ServerPlayer player = context.getSender();
          if (player == null || !Map3DPayloads.isPresent(player.connection.getConnection())) {
             return;
          }

          ItemFrame frame = validatedFrame(player, payload.entityId(), payload.placementNonce());
          if (frame != null) {
             FramedMapSettings settings = (FramedMapSettings) frame;
             Map3DPayloads.CHANNEL.send(
                new OpenFramedMapSettingsPayload(frame.getId(), settings.maps3d$getPlacementNonce(), settings.maps3d$isRendering3D(), settings.maps3d$getStartY()),
                player.connection.getConnection()
             );
          }
      });
   }

   public static void handleUpdate(UpdateFramedMapSettingsPayload payload, CustomPayloadEvent.Context context) {
      context.enqueueWork(() -> {
         if (payload.startY() >= -64 && payload.startY() <= 256) {
            ServerPlayer player = context.getSender();
            if (player != null) {
               ItemFrame frame = validatedFrame(player, payload.entityId(), payload.placementNonce());
               if (frame != null) {
                  FramedMapSettings settings = (FramedMapSettings) frame;
                  settings.maps3d$setRendering3D(payload.rendering3D());
                  settings.maps3d$setStartY(payload.startY());
               }
            }
         }
      });
   }

   public static void handleRotate(RotateFramedMapPayload payload, CustomPayloadEvent.Context context) {
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null) {
            ItemFrame frame = validatedFrame(player, payload.entityId(), payload.placementNonce());
            if (frame != null) {
               frame.playSound(frame.getRotateItemSound(), 1.0F, 1.0F);
               frame.setRotation(frame.getRotation() + 1);
               frame.gameEvent(GameEvent.BLOCK_CHANGE, player);
            }
         }
      });
   }

   private static ItemFrame validatedFrame(ServerPlayer player, int entityId, long placementNonce) {
      if (!player.isSpectator() && placementNonce != 0L) {
         return player.level().getEntity(entityId) instanceof ItemFrame frame
               && frame instanceof FramedMapSettings settings
               && settings.maps3d$isConfigurable()
               && settings.maps3d$getPlacementNonce() == placementNonce
               && player.distanceToSqr(frame) <= 36.0
            ? frame
            : null;
      } else {
         return null;
      }
   }
}
