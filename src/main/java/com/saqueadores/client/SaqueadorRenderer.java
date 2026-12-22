package com.saqueadores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.saqueadores.SaqueadoresMod;
import com.saqueadores.entity.SaqueadorEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

/** Dibuja al saqueador con el modelo de jugador y una de sus apariencias. */
public class SaqueadorRenderer extends HumanoidMobRenderer<SaqueadorEntity, SaqueadorModel> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[SaqueadorEntity.VARIANTS];

    static {
        for (int i = 0; i < TEXTURES.length; i++) {
            TEXTURES[i] = new ResourceLocation(SaqueadoresMod.MOD_ID, "textures/entity/saqueador_" + (i + 1) + ".png");
        }
    }

    public SaqueadorRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SaqueadorModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                ctx.getModelManager()));
    }

    @Override
    public void render(SaqueadorEntity entity, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers,
                       int light) {
        SaqueadorModel model = getModel();
        boolean armed = !entity.getMainHandItem().isEmpty();
        boolean gun = com.tacz.guns.api.item.IGun.getIGunOrNull(entity.getMainHandItem()) != null;
        model.rightArmPose = entity.isAggressive() && gun
                ? HumanoidModel.ArmPose.BOW_AND_ARROW
                : (armed ? HumanoidModel.ArmPose.ITEM : HumanoidModel.ArmPose.EMPTY);
        model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        pose.pushPose();
        if (entity.isSitting()) {
            // Sentado en el piso: el cuerpo baja hasta que la cadera toca el suelo.
            pose.translate(0.0, -0.6, 0.0);
        }
        super.render(entity, yaw, partialTicks, pose, buffers, light);
        IndicatorRenderer.render(entity, partialTicks, pose, buffers, this.entityRenderDispatcher);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(SaqueadorEntity entity) {
        return TEXTURES[Math.floorMod(entity.variant(), TEXTURES.length)];
    }
}
