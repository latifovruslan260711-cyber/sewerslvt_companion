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

    record Say(String voice, String text) implements CustomPacketPayload {
        static final Type<Say> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AiCompanion.ID, "say"));
        static final StreamCodec<ByteBuf, Say> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Say::voice, ByteBufCodecs.STRING_UTF8, Say::text, Say::new);

        public Type<Say> type() { return TYPE; }
    }

    record Do(int task, int amount) implements CustomPacketPayload {
        static final Type<Do> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AiCompanion.ID, "do"));
        static final StreamCodec<ByteBuf, Do> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Do::task, ByteBufCodecs.VAR_INT, Do::amount, Do::new);

        public Type<Do> type() { return TYPE; }
    }

    // фраза из чата и подходящие по названию предметы
    record Talk(String text, String ids) implements CustomPacketPayload {
        static final Type<Talk> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AiCompanion.ID, "talk"));
        static final StreamCodec<ByteBuf, Talk> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Talk::text, ByteBufCodecs.STRING_UTF8, Talk::ids, Talk::new);

        public Type<Talk> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("2");
        r.playToServer(Open.TYPE, Open.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer p) AiCompanion.open(p);
        });
        r.playToClient(Say.TYPE, Say.CODEC, (payload, ctx) -> Voice.speak(payload.voice(), payload.text()));
        r.playToServer(Talk.TYPE, Talk.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer p) AiCompanion.heard(p, payload);
        });
        r.playToServer(Do.TYPE, Do.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer p && payload.task() >= 0 && payload.task() < Task.ALL.size()) {
                Companion c = AiCompanion.find(p);
                if (c == null) return;
                c.amount = Math.max(1, Math.min(64, payload.amount()));
                c.assign(p, Task.ALL.get(payload.task()));
            }
        });
    }
}
