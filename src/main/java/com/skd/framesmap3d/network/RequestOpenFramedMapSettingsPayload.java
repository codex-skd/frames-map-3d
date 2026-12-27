package com.skd.framesmap3d.network;

import com.skd.framesmap3d.FramesMap3D;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record RequestOpenFramedMapSettingsPayload(int entityId, long placementNonce) implements CustomPacketPayload {
    public static final Type<RequestOpenFramedMapSettingsPayload> TYPE = new Type<>(FramesMap3D.id("request_open_framed_map_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RequestOpenFramedMapSettingsPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        RequestOpenFramedMapSettingsPayload::entityId,
        ByteBufCodecs.VAR_LONG,
        RequestOpenFramedMapSettingsPayload::placementNonce,
        RequestOpenFramedMapSettingsPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
