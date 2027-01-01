package com.example.gz;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// номера существ, которые сейчас считаются врагами: для помощи в прицеливании
public record TargetsPayload(List<Integer> ids) implements CustomPacketPayload {
    public static final Type<TargetsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("gz", "targets"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TargetsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), TargetsPayload::ids, TargetsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
