package com.saqueadores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.SaqueadoresMod;
import com.saqueadores.awareness.Indicator;
import com.saqueadores.entity.SaqueadorEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Dibuja el "?" o el "!" arriba de la cabeza, siempre de frente a la cámara.
 * Usa la prueba de profundidad normal: una pared o un bloque lo tapan.
 */
public final class IndicatorRenderer {
    private static final ResourceLocation EMPTY = tex("sospecha_vacio");
    private static final ResourceLocation FULL = tex("sospecha");
    private static final ResourceLocation ALERT = tex("alerta");
    private static final float SIZE = 0.45F;

    private IndicatorRenderer() {}

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(SaqueadoresMod.MOD_ID, "textures/indicador/" + name + ".png");
    }

    public static void render(SaqueadorEntity e, float partialTicks, PoseStack pose, MultiBufferSource buffers,
                              EntityRenderDispatcher dispatcher) {
        if (!SaqueadoresConfig.CLIENT.showIndicators.get()) {
            return;
        }
        Indicator ind = e.clientIndicator();
        if (ind.kind() == Indicator.Kind.NONE || e.isInvisible() || !e.isAlive()) {
            return;
        }
        float age = e.clientIndicatorAge() + partialTicks;
        float pop = 1F + 0.35F * Math.max(0F, 1F - age / 4F);
        float size = SIZE * pop;

        pose.pushPose();
        pose.translate(0.0, e.getBbHeight() + 0.6, 0.0);
        pose.mulPose(dispatcher.cameraOrientation());
        pose.scale(-size, size, size);
        Matrix4f m = pose.last().pose();
        int light = LightTexture.FULL_BRIGHT;
        if (ind.kind() == Indicator.Kind.ALERTA) {
            strip(buffers.getBuffer(RenderType.text(ALERT)), m, 0F, 1F, light);
        } else {
            float f = Math.max(0F, Math.min(1F, ind.fill()));
            if (f < 1F) {
                strip(buffers.getBuffer(RenderType.text(EMPTY)), m, f, 1F, light);
            }
            if (f > 0F) {
                strip(buffers.getBuffer(RenderType.text(FULL)), m, 0F, f, light);
            }
        }
        pose.popPose();
    }

    /** Franja horizontal del dibujo, de {@code from} a {@code to} (0 = abajo, 1 = arriba), de las dos caras. */
    private static void strip(VertexConsumer vc, Matrix4f m, float from, float to, int light) {
        float y0 = from - 0.5F;
        float y1 = to - 0.5F;
        float vTop = 1F - to;
        float vBottom = 1F - from;
        vertex(vc, m, -0.5F, y0, 0F, vBottom, light);
        vertex(vc, m, 0.5F, y0, 1F, vBottom, light);
        vertex(vc, m, 0.5F, y1, 1F, vTop, light);
        vertex(vc, m, -0.5F, y1, 0F, vTop, light);
        vertex(vc, m, -0.5F, y1, 0F, vTop, light);
        vertex(vc, m, 0.5F, y1, 1F, vTop, light);
        vertex(vc, m, 0.5F, y0, 1F, vBottom, light);
        vertex(vc, m, -0.5F, y0, 0F, vBottom, light);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float u, float v, int light) {
        vc.vertex(m, x, y, 0F).color(255, 255, 255, 255).uv(u, v).uv2(light).endVertex();
    }
}
