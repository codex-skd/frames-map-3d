package com.skd.framesmap3d.mixin;

import com.skd.framesmap3d.map.FramedMapSettings;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Stores the 3D-map display settings in the framed map's own {@code minecraft:custom_data}
 * component instead of {@link net.minecraft.network.syncher.SynchedEntityData}.
 *
 * <p>Synchronized entity data is broadcast by vanilla to every client that tracks the frame,
 * whether or not that client has this mod. A client without the mod only knows the vanilla
 * ItemFrame data slots, so as soon as a frame held a map the extra slot was sent and the client
 * disconnected with an {@code ArrayIndexOutOfBoundsException}. Storing the values on the item
 * stack reuses the item synchronization vanilla already performs (and which mod-less clients
 * handle fine by ignoring the unknown custom_data keys), keeping the mod fully optional.
 */
@Mixin({ItemFrame.class})
public abstract class ItemFrameMixin implements FramedMapSettings {
   @Unique
   private static final String MAPS3D_RENDERING_3D_KEY = "maps3d:Rendering3D";
   @Unique
   private static final String MAPS3D_START_Y_KEY = "maps3d:StartY";
   @Unique
   private static final String MAPS3D_PLACEMENT_NONCE_KEY = "maps3d:PlacementNonce";
   @Shadow
   private boolean fixed;

   /**
    * Seeds fresh settings (starting with a new placement nonce) the moment a framed map is placed
    * or loaded. Because {@code setItem(ItemStack)} delegates to {@code setItem(ItemStack, boolean)}
    * this single hook covers both entry points. Already-configured maps are left untouched.
    */
   @ModifyVariable(
      method = {"setItem(Lnet/minecraft/world/item/ItemStack;Z)V"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private ItemStack maps3d$initializeSettings(ItemStack stack) {
      if (stack.isEmpty() || !stack.has(DataComponents.MAP_ID) || maps3d$hasSettings(stack)) {
         return stack;
      }

      ItemStack copy = stack.copy();
      CustomData.update(DataComponents.CUSTOM_DATA, copy, tag -> {
         tag.putBoolean(MAPS3D_RENDERING_3D_KEY, DEFAULT_RENDERING_3D);
         tag.putInt(MAPS3D_START_Y_KEY, DEFAULT_START_Y);
         tag.putLong(MAPS3D_PLACEMENT_NONCE_KEY, maps3d$newPlacementNonce());
      });
      return copy;
   }

   @Override
   public boolean maps3d$isRendering3D() {
      CompoundTag tag = this.maps3d$settingsTag();
      return tag.contains(MAPS3D_RENDERING_3D_KEY) ? tag.getBoolean(MAPS3D_RENDERING_3D_KEY) : DEFAULT_RENDERING_3D;
   }

   @Override
   public int maps3d$getStartY() {
      CompoundTag tag = this.maps3d$settingsTag();
      return tag.contains(MAPS3D_START_Y_KEY) ? tag.getInt(MAPS3D_START_Y_KEY) : DEFAULT_START_Y;
   }

   @Override
   public long maps3d$getPlacementNonce() {
      return this.maps3d$settingsTag().getLong(MAPS3D_PLACEMENT_NONCE_KEY);
   }

   @Override
   public boolean maps3d$isConfigurable() {
      ItemFrame frame = (ItemFrame) (Object) this;
      return !this.fixed && !frame.isRemoved() && frame.hasFramedMap() && this.maps3d$getPlacementNonce() != 0L;
   }

   @Override
   public void maps3d$setRendering3D(boolean rendering3D) {
      this.maps3d$updateSettings(tag -> tag.putBoolean(MAPS3D_RENDERING_3D_KEY, rendering3D));
   }

   @Override
   public void maps3d$setStartY(int startY) {
      int clamped = Mth.clamp(startY, MIN_START_Y, MAX_START_Y);
      this.maps3d$updateSettings(tag -> tag.putInt(MAPS3D_START_Y_KEY, clamped));
   }

   @Unique
   private CompoundTag maps3d$settingsTag() {
      ItemFrame frame = (ItemFrame) (Object) this;
      CustomData data = frame.getItem().get(DataComponents.CUSTOM_DATA);
      return data != null ? data.copyTag() : new CompoundTag();
   }

   @Unique
   private void maps3d$updateSettings(Consumer<CompoundTag> consumer) {
      ItemFrame frame = (ItemFrame) (Object) this;
      ItemStack stack = frame.getItem();
      if (stack.isEmpty() || !stack.has(DataComponents.MAP_ID)) {
         return;
      }

      ItemStack copy = stack.copy();
      CustomData.update(DataComponents.CUSTOM_DATA, copy, consumer);
      frame.setItem(copy, false);
   }

   @Unique
   private static boolean maps3d$hasSettings(ItemStack stack) {
      CustomData data = stack.get(DataComponents.CUSTOM_DATA);
      return data != null && data.contains(MAPS3D_PLACEMENT_NONCE_KEY);
   }

   @Unique
   private static long maps3d$newPlacementNonce() {
      long nonce;
      do {
         nonce = ThreadLocalRandom.current().nextLong();
      } while (nonce == 0L);

      return nonce;
   }
}
