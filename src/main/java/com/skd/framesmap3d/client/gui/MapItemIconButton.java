package com.skd.framesmap3d.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class MapItemIconButton extends Button {
    private static final int SIZE = 20;
    private static final ResourceLocation ICON = ResourceLocation.withDefaultNamespace("textures/item/map.png");
    // Vanilla AbstractButton.SPRITES is private (NeoForge exposed it via an access transformer), so
    // replicate the exact same WidgetSprites here to keep the button background identical.
    private static final WidgetSprites SPRITES = new WidgetSprites(
        ResourceLocation.withDefaultNamespace("widget/button"),
        ResourceLocation.withDefaultNamespace("widget/button_disabled"),
        ResourceLocation.withDefaultNamespace("widget/button_highlighted")
    );

    public MapItemIconButton(Component message, OnPress onPress) {
        super(0, 0, SIZE, SIZE, message, onPress, DEFAULT_NARRATION);
        this.setTooltip(Tooltip.create(message));
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Intentionally does NOT call super.renderWidget()/renderString(): only the button background
        // sprite + the map icon are drawn, no text label, matching the original mod's button.
        graphics.setColor(1.0F, 1.0F, 1.0F, this.alpha);
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        graphics.blitSprite(SPRITES.get(this.active, this.isHoveredOrFocused()), this.getX(), this.getY(), this.getWidth(), this.getHeight());
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(ICON, this.getX() + 2, this.getY() + 2, 0.0F, 0.0F, 16, 16, 16, 16);
    }
}
