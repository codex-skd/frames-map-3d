package com.skd.framesmap3d.client.gui;

import com.skd.framesmap3d.client.config.Map3DClientConfig;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class Map3DSettingsScreen extends Screen {
    private static final Component TITLE = Component.translatable("frames_map_3d.options.title");
    private static final Component RENDERING = Component.translatable("frames_map_3d.options.rendering");
    private static final Component LOD_AGGRESSIVENESS = Component.translatable("frames_map_3d.options.lod_aggressiveness");
    private final Screen lastScreen;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);

    public Map3DSettingsScreen(Screen lastScreen) {
        super(TITLE);
        this.lastScreen = lastScreen;
    }

    @Override
    protected void init() {
        this.layout.addTitleHeader(TITLE, this.font);
        LinearLayout contents = LinearLayout.vertical().spacing(8);
        contents.addChild(
            CycleButton.onOffBuilder(Map3DClientConfig.isRenderingEnabled())
                .withTooltip(value -> Tooltip.create(Component.translatable("frames_map_3d.options.rendering.tooltip")))
                .create(0, 0, 310, 20, RENDERING, (button, enabled) -> Map3DClientConfig.setRenderingEnabled(enabled))
        );
        contents.addChild(
            CycleButton.builder(Map3DClientConfig.LodAggressiveness::displayName)
                .withValues(Map3DClientConfig.LodAggressiveness.values())
                .withInitialValue(Map3DClientConfig.lodAggressiveness())
                .withTooltip(value -> Tooltip.create(value.tooltip()))
                .create(0, 0, 310, 20, LOD_AGGRESSIVENESS, (button, aggressiveness) -> Map3DClientConfig.setLodAggressiveness(aggressiveness))
        );
        this.layout.addToContents(contents);
        this.layout.addToFooter(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).width(200).build());
        this.layout.visitWidgets(x$0 -> this.addRenderableWidget(x$0));
        this.repositionElements();
    }

    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.lastScreen);
    }
}
