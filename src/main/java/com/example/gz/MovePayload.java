package com.example.gz;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record MovePayload(int state) implements CustomPacketPayload {
    public static final Type<MovePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("gz", "move"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MovePayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, MovePayload::state, MovePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
