package com.example.gz;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ChoicePayload(List<Integer> counts) implements CustomPacketPayload {
    public static final Type<ChoicePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("gz", "choice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChoicePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), ChoicePayload::counts, ChoicePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
