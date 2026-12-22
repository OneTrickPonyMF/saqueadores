package com.saqueadores.client;

import com.saqueadores.entity.SaqueadorEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

/** Modelo de jugador que además se sienta en el piso (piernas hacia adelante) cuando el saqueador descansa. */
public class SaqueadorModel extends PlayerModel<SaqueadorEntity> {
    public SaqueadorModel(ModelPart root) {
        super(root, false);
    }

    @Override
    public void setupAnim(SaqueadorEntity e, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                          float headPitch) {
        super.setupAnim(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        if (!e.isSitting()) {
            return;
        }
        rightLeg.xRot = -1.4137167F;
        rightLeg.yRot = 0.31415927F;
        rightLeg.zRot = 0.07853982F;
        leftLeg.xRot = -1.4137167F;
        leftLeg.yRot = -0.31415927F;
        leftLeg.zRot = -0.07853982F;
        rightArm.xRot += -0.62831855F;
        leftArm.xRot += -0.62831855F;
        rightPants.copyFrom(rightLeg);
        leftPants.copyFrom(leftLeg);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
    }
}
