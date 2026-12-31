package com.example.gz;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ItemsPayload(List<Integer> counts) implements CustomPacketPayload {
    public static final Type<ItemsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("gz", "items"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ItemsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), ItemsPayload::counts, ItemsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
