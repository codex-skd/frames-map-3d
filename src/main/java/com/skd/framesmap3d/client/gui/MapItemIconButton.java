package com.skd.framesmap3d.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

public final class MapItemIconButton extends Button {
    private static final int SIZE = 20;
    private static final Identifier ICON = Identifier.withDefaultNamespace("textures/item/map.png");

    public MapItemIconButton(Component message, OnPress onPress) {
        super(0, 0, SIZE, SIZE, message, onPress, DEFAULT_NARRATION);
        this.setTooltip(Tooltip.create(message));
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Intentionally does NOT draw a label: only the button background sprite + the map icon are
        // drawn, matching the original mod's button. The new GUI stack records draw commands through
        // GuiGraphicsExtractor instead of rendering immediately with GuiGraphics.
        this.extractDefaultSprite(graphics);
        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            ICON,
            this.getX() + 2,
            this.getY() + 2,
            0.0F,
            0.0F,
            16,
            16,
            16,
            16,
            16,
            16,
            ARGB.white(this.alpha)
        );
    }
}
