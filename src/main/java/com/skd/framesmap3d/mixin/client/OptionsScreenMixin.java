package com.skd.framesmap3d.mixin.client;

import com.skd.framesmap3d.client.gui.Map3DSettingsScreen;
import com.skd.framesmap3d.client.gui.MapItemIconButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.layouts.GridLayout.RowHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(OptionsScreen.class)
public abstract class OptionsScreenMixin {
    @Redirect(
        method = "init()V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;",
            ordinal = 2
        )
    )
    private LayoutElement frames_map_3d$placeSettingsButtonBeforeVideo(RowHelper rows, LayoutElement videoButton) {
        // Verified against the real 1.21.1 OptionsScreen#init(): RowHelper#addChild is called in order
        // Skin Customization(0), Sounds(1), Video Settings(2), Controls(3)... so ordinal 2 is correct.
        MapItemIconButton settingsButton = new MapItemIconButton(Component.translatable("frames_map_3d.options.button"), button -> {
            Screen optionsScreen = (Screen) (Object) this;
            Minecraft.getInstance().gui.setScreen(new Map3DSettingsScreen(optionsScreen));
        });
        LinearLayout videoControls = LinearLayout.horizontal().spacing(4);
        videoControls.addChild(settingsButton);
        if (videoButton instanceof AbstractWidget widget) {
            widget.setWidth(widget.getWidth() - settingsButton.getWidth() - 4);
        }

        videoControls.addChild(videoButton);
        return rows.addChild(videoControls);
    }
}
