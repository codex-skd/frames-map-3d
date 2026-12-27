package com.skd.framesmap3d.map;

public interface FramedMapSettings {
   boolean DEFAULT_RENDERING_3D = true;
   int DEFAULT_START_Y = 48;
   int MIN_START_Y = -64;
   int MAX_START_Y = 256;

   boolean maps3d$isRendering3D();

   int maps3d$getStartY();

   long maps3d$getPlacementNonce();

   boolean maps3d$isConfigurable();

   void maps3d$setRendering3D(boolean rendering3D);

   void maps3d$setStartY(int startY);
}
