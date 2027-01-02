package com.skd.framesmap3d.client.gui;

import com.skd.framesmap3d.map.FramedMapSettings;
import com.skd.framesmap3d.network.Map3DPayloads;
import com.skd.framesmap3d.network.RotateFramedMapPayload;
import com.skd.framesmap3d.network.UpdateFramedMapSettingsPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.OptionInstance.IntRange;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.decoration.ItemFrame;

public final class FramedMapSettingsScreen extends Screen {
    private static final int CONTROL_WIDTH = 310;
    private static final int SETTINGS_SEND_DELAY_TICKS = 2;
    private static final Component TITLE = Component.translatable("frames_map_3d.frame_settings.title");
    private static final Component MODE = Component.translatable("frames_map_3d.frame_settings.mode");
    private static final Component MODE_2D = Component.translatable("frames_map_3d.frame_settings.mode.2d");
    private static final Component MODE_3D = Component.translatable("frames_map_3d.frame_settings.mode.3d");
    private static final Component ROTATE = Component.translatable("frames_map_3d.frame_settings.rotate");
    private static final Component EXIT = Component.translatable("frames_map_3d.frame_settings.exit");
    private final int entityId;
    private final long placementNonce;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
    private boolean rendering3D;
    private int startY;
    private boolean settingsDirty;
    private int settingsSendDelay;

    public FramedMapSettingsScreen(int entityId, long placementNonce, boolean rendering3D, int startY) {
        super(TITLE);
        this.entityId = entityId;
        this.placementNonce = placementNonce;
        this.rendering3D = rendering3D;
        this.startY = Mth.clamp(startY, -64, 256);
    }

    @Override
    protected void init() {
        this.layout.addTitleHeader(TITLE, this.font);
        LinearLayout contents = LinearLayout.vertical().spacing(8);
        contents.addChild(CycleButton.booleanBuilder(MODE_3D, MODE_2D, this.rendering3D).create(0, 0, 310, 20, MODE, (button, value) -> {
            if (this.rendering3D != value) {
                this.rendering3D = value;
                this.markSettingsDirty();
            }
        }));
        OptionInstance<Integer> startYOption = new OptionInstance<>(
            "frames_map_3d.frame_settings.start_y",
            OptionInstance.noTooltip(),
            (caption, value) -> Options.genericValueLabel(caption, value),
            new IntRange(-64, 256),
            this.startY,
            value -> {
                if (this.startY != value) {
                    this.startY = value;
                    this.markSettingsDirty();
                }
            }
        );
        AbstractWidget startYSlider = startYOption.createButton(this.minecraft.options, 0, 0, 310);
        contents.addChild(startYSlider);
        this.layout.addToContents(contents);
        LinearLayout actions = LinearLayout.horizontal().spacing(10);
        actions.addChild(Button.builder(ROTATE, button -> this.rotate()).width(150).build());
        actions.addChild(Button.builder(EXIT, button -> this.onClose()).width(150).build());
        this.layout.addToFooter(actions);
        this.layout.visitWidgets(x$0 -> this.addRenderableWidget(x$0));
        this.repositionElements();
    }

    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (!this.stillTargetsPlacement()) {
            this.minecraft.gui.setScreen(null);
        } else {
            if (this.settingsDirty && this.settingsSendDelay-- <= 0) {
                this.sendSettingsIfChanged();
            }
        }
    }

    @Override
    public void onClose() {
        this.sendSettingsIfChanged();
        super.onClose();
    }

    @Override
    public void removed() {
        this.sendSettingsIfChanged();
        super.removed();
    }

    private void markSettingsDirty() {
        this.settingsDirty = true;
        this.settingsSendDelay = SETTINGS_SEND_DELAY_TICKS;
    }

    private boolean stillTargetsPlacement() {
        return this.minecraft.level == null
            ? false
            : this.minecraft.level.getEntity(this.entityId) instanceof ItemFrame frame
                && frame.hasFramedMap()
                && frame instanceof FramedMapSettings settings
                && settings.maps3d$getPlacementNonce() == this.placementNonce;
    }

    private void rotate() {
        this.sendSettingsIfChanged();
        if (this.minecraft.getConnection() != null && Map3DPayloads.CHANNEL.isRemotePresent(this.minecraft.getConnection().getConnection())) {
            Map3DPayloads.CHANNEL.send(new RotateFramedMapPayload(this.entityId, this.placementNonce), this.minecraft.getConnection().getConnection());
        }
    }

    private void sendSettingsIfChanged() {
        if (this.settingsDirty && this.minecraft.getConnection() != null
            && Map3DPayloads.CHANNEL.isRemotePresent(this.minecraft.getConnection().getConnection())) {
            Map3DPayloads.CHANNEL.send(new UpdateFramedMapSettingsPayload(this.entityId, this.placementNonce, this.rendering3D, this.startY), this.minecraft.getConnection().getConnection());
            this.settingsDirty = false;
        }
    }
}
