package com.skd.framesmap3d.map;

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
import net.minecraft.world.phys.EntityHitResult;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class FramedMapServer {
   private FramedMapServer() {
   }

    public static void register() {
       UseEntityCallback.EVENT.register(FramedMapServer::onRightClickEntity);
    }

    // The vanilla client sends ServerboundInteractPacket with the precise hit location for a normal
    // right-click on an entity's hitbox (item frames included). Fabric fires UseEntityCallback from
    // BOTH ServerPlayNetworkHandler.interactAt (the specific, hit-location path -- the one fired
    // first) and from interact (the position-less fallback), so a single listener covers the two
    // paths NeoForge exposed as EntityInteractSpecific and EntityInteract. ItemFrame's own
    // rotate-on-right-click logic lives in Entity#interact (not #interactAt), so returning SUCCESS
    // from this first-fired callback is what actually stops vanilla rotating the map instead of
    // opening the settings screen.
    private static InteractionResult onRightClickEntity(Player player, Level level, InteractionHand hand, Entity entity, EntityHitResult hitResult) {
       if (openSettingsIfApplicable(player, level, entity)) {
          return InteractionResult.SUCCESS;
       }
       return InteractionResult.PASS;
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
          if (!ServerPlayNetworking.canSend(serverPlayer, OpenFramedMapSettingsPayload.TYPE)) {
             return false;
          }

          ServerPlayNetworking.send(
             serverPlayer,
             new OpenFramedMapSettingsPayload(frame.getId(), settings.maps3d$getPlacementNonce(), settings.maps3d$isRendering3D(), settings.maps3d$getStartY())
          );
          return true;
      } else {
         return false;
      }
   }

   // Triggered by the client-side keybind (see com.skd.framesmap3d.client.OpenSettingsKeybind) as an
   // alternative to right-clicking the frame -- the client already knows the placementNonce from the
   // entity's synced data (same as Rotate/Update), so the server only needs to re-validate it here.
    public static void handleRequestOpenSettings(RequestOpenFramedMapSettingsPayload payload, ServerPlayNetworking.Context context) {
       ServerPlayer player = context.player();
       if (!ServerPlayNetworking.canSend(player, OpenFramedMapSettingsPayload.TYPE)) {
          return;
       }

       ItemFrame frame = validatedFrame(player, payload.entityId(), payload.placementNonce());
       if (frame != null) {
          FramedMapSettings settings = (FramedMapSettings) frame;
          ServerPlayNetworking.send(
             player,
             new OpenFramedMapSettingsPayload(frame.getId(), settings.maps3d$getPlacementNonce(), settings.maps3d$isRendering3D(), settings.maps3d$getStartY())
          );
       }
    }

    public static void handleUpdate(UpdateFramedMapSettingsPayload payload, ServerPlayNetworking.Context context) {
       if (payload.startY() >= -64 && payload.startY() <= 256) {
          ServerPlayer player = context.player();
          ItemFrame frame = validatedFrame(player, payload.entityId(), payload.placementNonce());
          if (frame != null) {
             FramedMapSettings settings = (FramedMapSettings) frame;
             settings.maps3d$setRendering3D(payload.rendering3D());
             settings.maps3d$setStartY(payload.startY());
          }
       }
    }

    public static void handleRotate(RotateFramedMapPayload payload, ServerPlayNetworking.Context context) {
       ServerPlayer player = context.player();
       ItemFrame frame = validatedFrame(player, payload.entityId(), payload.placementNonce());
       if (frame != null) {
          frame.playSound(frame.getRotateItemSound(), 1.0F, 1.0F);
          frame.setRotation(frame.getRotation() + 1);
          frame.gameEvent(GameEvent.BLOCK_CHANGE, player);
       }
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
