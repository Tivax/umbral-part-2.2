package com.umbral.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.umbral.UmbralEntity;
import com.umbral.UmbralMod;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** A flat, camera-facing shadow made of drifting translucent layers, with no blocky model. */
public class UmbralRenderer extends EntityRenderer<UmbralEntity> {
    private static final ResourceLocation[] FRAMES = new ResourceLocation[8];

    static {
        for (int i = 0; i < 8; i++) FRAMES[i] = id("shadow" + i);
    }

    private static ResourceLocation id(String name) {
        return new ResourceLocation(UmbralMod.ID, "textures/entity/" + name + ".png");
    }

    public UmbralRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(UmbralEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (e.isInvisible()) return;
        float age = e.tickCount + partial;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-entityRenderDispatcher.camera.getYRot()));
        for (int layer = 0; layer < 3; layer++) {
            ResourceLocation frame = FRAMES[((int) (age / 2) + layer * 3) % 8];
            float sway = (float) Math.sin(age * 0.15f + layer * 2) * 0.07f * layer;
            float grow = 1f + layer * 0.12f;
            quad(pose, buffers.getBuffer(RenderType.entityTranslucent(frame)),
                    sway, 0.9f * grow, 3.2f * grow, layer * 0.01f, layer == 0 ? 255 : 130, light);
        }
        pose.popPose();
        super.render(e, yaw, partial, pose, buffers, light);
    }

    private static void quad(PoseStack pose, VertexConsumer v, float x, float half, float height, float z,
                             int alpha, int light) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        vertex(v, m, n, x + half, 0, z, 0, 1, alpha, light);
        vertex(v, m, n, x - half, 0, z, 1, 1, alpha, light);
        vertex(v, m, n, x - half, height, z, 1, 0, alpha, light);
        vertex(v, m, n, x + half, height, z, 0, 0, alpha, light);
    }

    private static void vertex(VertexConsumer v, Matrix4f m, Matrix3f n, float x, float y, float z,
                               float u, float w, int alpha, int light) {
        v.vertex(m, x, y, z).color(255, 255, 255, alpha).uv(u, w)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(UmbralEntity e) {
        return FRAMES[0];
    }
}
