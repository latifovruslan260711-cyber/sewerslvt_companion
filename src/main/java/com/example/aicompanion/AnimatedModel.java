package com.example.aicompanion;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

// плавные анимации добычи, боя, крафта и покоя
class AnimatedModel extends PlayerModel<Companion> {
    AnimatedModel(ModelPart root) {
        super(root, true);
    }

    @Override
    public void setupAnim(Companion e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        super.setupAnim(e, limbSwing, limbAmount, age, yaw, pitch);
        switch (e.action()) {
            case 1 -> {
                float s = Mth.sin(age * 0.9f);
                rightArm.xRot = -1.2f + s * 0.8f;
                rightArm.yRot = -0.15f;
                leftArm.xRot = -0.3f - s * 0.15f;
                body.yRot = s * 0.08f;
            }
            case 2 -> {
                // замах медленно, удар быстро
                float t = (age % 13) / 13f;
                float swing = t < 0.65f ? t / 0.65f : 1 - (t - 0.65f) / 0.35f;
                rightArm.xRot = -0.4f - swing * 2.1f;
                rightArm.yRot = -0.5f + swing * 0.3f;
                rightArm.zRot = swing * 0.3f;
                leftArm.xRot = -0.7f;
                body.yRot = (swing - 0.5f) * 0.45f;
            }
            case 3 -> {
                float s = Mth.sin(age * 0.6f);
                rightArm.xRot = -1.0f + s * 0.4f;
                leftArm.xRot = -1.0f - s * 0.4f;
                rightArm.yRot = -0.25f;
                leftArm.yRot = 0.25f;
                head.xRot += 0.25f;
            }
            case 4 -> {
                rightArm.xRot = head.xRot - 1.57f;
                leftArm.xRot = head.xRot - 1.57f;
                rightArm.yRot = head.yRot - 0.1f;
                leftArm.yRot = head.yRot + 0.5f;
            }
            case 5 -> {
                float s = Mth.sin(age * 0.5f);
                rightArm.xRot = -2.6f + s * 0.5f;
                leftArm.xRot = -2.6f - s * 0.5f;
                rightArm.zRot = s * 0.4f;
                leftArm.zRot = s * 0.4f;
                head.zRot = s * 0.25f;
                body.yRot = s * 0.2f;
            }
            default -> head.zRot = Mth.sin(age * 0.05f) * 0.07f;
        }
        hat.copyFrom(head);
        jacket.copyFrom(body);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
    }
}
