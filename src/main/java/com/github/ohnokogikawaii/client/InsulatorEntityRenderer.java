
package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.insulator.InsulatorEntity;
import com.github.ohnokogikawaii.registry.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

public class InsulatorEntityRenderer
        extends EntityRenderer<InsulatorEntity> {

    public InsulatorEntityRenderer(
            EntityRendererProvider.Context context
    ) {
        super(context);
    }

    @Override
    public void render(
            InsulatorEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        BlockState state = getModelState(entity);

        var blockRenderer =
                Minecraft.getInstance().getBlockRenderer();

        BakedModel model =
                blockRenderer.getBlockModel(state);

        poseStack.pushPose();

        try {
            // エンティティの中心を回転軸にする
            poseStack.translate(0.5, 0.5, 0.5);

            poseStack.mulPose(
                    Axis.YP.rotationDegrees(
                            entity.getYRot()
                    )
            );

            poseStack.mulPose(
                    Axis.XP.rotationDegrees(
                            entity.getXRot()
                    )
            );

            poseStack.mulPose(
                    Axis.ZP.rotationDegrees(
                            entity.getRoll()
                    )
            );

            poseStack.translate(-0.5, -0.5, -0.5);

            // 既存の碍子BlockEntityRendererと同じ描画方式
            RenderType renderType = RenderType.solid();

            blockRenderer.getModelRenderer().renderModel(
                    poseStack.last(),
                    bufferSource.getBuffer(renderType),
                    state,
                    model,
                    1.0F,
                    1.0F,
                    1.0F,
                    packedLight,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY,
                    renderType
            );

        } finally {
            poseStack.popPose();
        }

        super.render(
                entity,
                entityYaw,
                partialTick,
                poseStack,
                bufferSource,
                packedLight
        );
    }

    private BlockState getModelState(InsulatorEntity entity) {
        return switch (entity.getInsulatorType()) {
            case LOW_VOLTAGE ->
                    ModBlocks.LOW_VOLTAGE_INSULATOR.get()
                            .defaultBlockState();

            case HIGH_VOLTAGE ->
                    ModBlocks.HIGH_VOLTAGE_INSULATOR.get()
                            .defaultBlockState();

            case EXTRA_HIGH_VOLTAGE ->
                    ModBlocks.EXTRA_HIGH_VOLTAGE_INSULATOR.get()
                            .defaultBlockState();

            case TRANSMISSION_LINE ->
                    ModBlocks.TRANSMISSION_LINE_INSULATOR.get()
                            .defaultBlockState();

            case STRAIN ->
                    ModBlocks.STRAIN_INSULATOR.get()
                            .defaultBlockState();
        };
    }

    @Override
    public ResourceLocation getTextureLocation(
            InsulatorEntity entity
    ) {
        return ResourceLocation.fromNamespaceAndPath(
                PowerNetwork.MODID,
                "textures/block/low_voltage_insulator.png"
        );
    }
}
