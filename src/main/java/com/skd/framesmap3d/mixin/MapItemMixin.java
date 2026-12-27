package com.skd.framesmap3d.mixin;

import com.skd.framesmap3d.map.Map3DServer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({MapItem.class})
public abstract class MapItemMixin {
   // 26.1.2 changed inventoryTick's signature to (ItemStack, ServerLevel, Entity, EquipmentSlot);
   // the old (ItemStack, Level, Entity, int, boolean) no longer exists.
   @Inject(
      method = {"inventoryTick"},
      at = {@At("TAIL")}
   )
   private void maps3d$captureVolume(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot, CallbackInfo callbackInfo) {
      if (entity instanceof Player && slot != null && slot.getType() == EquipmentSlot.Type.HAND) {
         MapId mapId = stack.get(DataComponents.MAP_ID);
         MapItemSavedData vanillaData = MapItem.getSavedData(mapId, level);
         if (mapId != null && vanillaData != null) {
            Map3DServer.capture(level, mapId, vanillaData);
         }
      }
   }
}
