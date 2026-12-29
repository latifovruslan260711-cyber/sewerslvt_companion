package com.example.aicompanion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// крутящийся венок над головой, пока играет музыка
class Halo extends RenderLayer<Companion, PlayerModel<Companion>> {
    Halo(RenderLayerParent<Companion, PlayerModel<Companion>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, Companion entity, float limbSwing,
                       float limbAmount, float partial, float age, float yaw, float pitch) {
        if (!Config.HALO.get() || !Music.on()) return;
        ItemStack[] flowers = {new ItemStack(Items.ALLIUM), new ItemStack(Items.PINK_PETALS)};
        var renderer = Minecraft.getInstance().getItemRenderer();
        for (int i = 0; i < 10; i++) {
            pose.pushPose();
            pose.translate(0, -0.72 + Math.sin(age / 8 + i) * 0.02, 0);
            pose.mulPose(Axis.YP.rotationDegrees(age * 4 + i * 36));
            pose.translate(0, 0, 0.38);
            pose.scale(0.55f, -0.55f, 0.55f);
            renderer.renderStatic(flowers[i % 2], ItemDisplayContext.GROUND, 0xF000F0, OverlayTexture.NO_OVERLAY,
                    pose, buffers, entity.level(), 0);
            pose.popPose();
        }
    }
}
