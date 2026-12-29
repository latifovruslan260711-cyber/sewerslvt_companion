package com.example.aicompanion;

import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientChatEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

class ClientSetup {
    static void init(IEventBus bus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        Music.scan();
        bus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(AiCompanion.ID, "island"), Island::render));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> Music.tick());
        NeoForge.EVENT_BUS.addListener((ClientChatEvent e) -> ItemSearch.chat(e.getMessage()));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> Music.stop());
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(AiCompanion.COMPANION.get(), Renderer::new));
        KeyMapping key = new KeyMapping("Меню sewerslvt", GLFW.GLFW_KEY_C, "sewerslvt");
        bus.addListener((RegisterKeyMappingsEvent e) -> e.register(key));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            while (key.consumeClick()) PacketDistributor.sendToServer(new Net.Open());
        });
        bus.addListener((RegisterMenuScreensEvent e) -> e.register(AiCompanion.MENU.get(), CompanionScreen::new));
    }

    static class Renderer extends HumanoidMobRenderer<Companion, PlayerModel<Companion>> {
        private static final ResourceLocation SKIN =
                ResourceLocation.fromNamespaceAndPath(AiCompanion.ID, "textures/entity/sewerslvt.png");

        Renderer(EntityRendererProvider.Context ctx) {
            super(ctx, new AnimatedModel(ctx.bakeLayer(ModelLayers.PLAYER_SLIM)), 0.5f);
            addLayer(new HumanoidArmorLayer<>(this,
                    new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM_INNER_ARMOR)),
                    new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM_OUTER_ARMOR)),
                    ctx.getModelManager()));
            addLayer(new Halo(this));
        }

        @Override
        public ResourceLocation getTextureLocation(Companion entity) {
            return SKIN;
        }
    }
}
