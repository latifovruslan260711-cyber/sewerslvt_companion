package com.example.aicompanion;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

class Net {
    record Open() implements CustomPacketPayload {
        static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AiCompanion.ID, "open"));
        static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.unit(new Open());

        public Type<Open> type() { return TYPE; }
    }

    record Say(String text) implements CustomPacketPayload {
        static final Type<Say> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AiCompanion.ID, "say"));
        static final StreamCodec<ByteBuf, Say> CODEC = ByteBufCodecs.STRING_UTF8.map(Say::new, Say::text);

        public Type<Say> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Open.TYPE, Open.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer p) AiCompanion.open(p);
        });
        r.playToClient(Say.TYPE, Say.CODEC, (payload, ctx) -> Voice.speak(payload.text()));
    }
}
