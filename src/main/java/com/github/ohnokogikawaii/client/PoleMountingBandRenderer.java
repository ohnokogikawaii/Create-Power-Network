
package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.utility_pole.PoleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;

public class PoleMountingBandRenderer
        implements BlockEntityRenderer<PoleBlockEntity> {

    private static final double BAND_HEIGHT = 0.25;
    private static final double BAND_THICKNESS = 0.04;

    private static final double BAND_Y_OFFSET =
            (1.0 - BAND_HEIGHT) / 2.0;

    private static final BlockState IRON_STATE =
            Blocks.IRON_BLOCK.defaultBlockState();

    public PoleMountingBandRenderer(
            BlockEntityRendererProvider.Context context
    ) {
    }

    @Override
    public void render(
            PoleBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        if (blockEntity.getMountingBandOffsets().isEmpty()
                && blockEntity.getCrossarms().isEmpty()) {
            return;
        }

        var level = blockEntity.getLevel();

        if (level == null) {
            return;
        }

        BlockRenderDispatcher blockRenderer =
                Minecraft.getInstance().getBlockRenderer();

        // 取付金具
        for (int offset : blockEntity.getMountingBandOffsets()) {
            int bandLight = LevelRenderer.getLightColor(
                    level,
                    blockEntity.getBlockPos().above(offset)
            );
            poseStack.pushPose();

            try {
                poseStack.translate(
                        0.0,
                        offset + BAND_Y_OFFSET,
                        0.0
                );

                // 前面
                renderStrip(
                        blockRenderer,
                        poseStack,
                        bufferSource,
                        LightTexture.FULL_BRIGHT,
                        packedOverlay,
                        0.0, 0.0, -BAND_THICKNESS,
                        1.0, BAND_HEIGHT, BAND_THICKNESS
                );

                // 右面
                renderStrip(
                        blockRenderer,
                        poseStack,
                        bufferSource,
                        LightTexture.FULL_BRIGHT,
                        packedOverlay,
                        1.0, 0.0, 0.0,
                        BAND_THICKNESS, BAND_HEIGHT, 1.0
                );

                // 背面
                renderStrip(
                        blockRenderer,
                        poseStack,
                        bufferSource,
                        LightTexture.FULL_BRIGHT,
                        packedOverlay,
                        0.0, 0.0, 1.0,
                        1.0, BAND_HEIGHT, BAND_THICKNESS
                );

                // 左面
                renderStrip(
                        blockRenderer,
                        poseStack,
                        bufferSource,
                        LightTexture.FULL_BRIGHT,
                        packedOverlay,
                        -BAND_THICKNESS, 0.0, 0.0,
                        BAND_THICKNESS, BAND_HEIGHT, 1.0
                );

            } finally {
                poseStack.popPose();
            }
        }

        // 腕金
        for (PoleBlockEntity.PoleCrossarm crossarm
                : blockEntity.getCrossarms()) {

            int armLight = LevelRenderer.getLightColor(
                    level,
                    blockEntity.getBlockPos().above(crossarm.relativeY())
            );

            poseStack.pushPose();

            try {
                poseStack.translate(
                        0.5,
                        crossarm.relativeY() + 0.5,
                        0.5
                );

                // プレビューと同じ回転
                poseStack.mulPose(
                        com.mojang.math.Axis.YP.rotationDegrees(
                                crossarm.rotationAngle()
                        )
                );

                // プレビューと同じ平行移動
                poseStack.translate(
                        crossarm.slideOffset(),
                        0.0,
                        -0.5
                );

                poseStack.translate(
                        -1.5,
                        -0.06,
                        -0.06
                );

                poseStack.scale(
                        3.0F,
                        0.12F,
                        0.12F
                );

                blockRenderer.renderSingleBlock(
                        IRON_STATE,
                        poseStack,
                        bufferSource,
                        LightTexture.FULL_BRIGHT,
                        packedOverlay
                );

            } finally {
                poseStack.popPose();
            }
        }
    }

    private void renderStrip(
            BlockRenderDispatcher renderer,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay,
            double x,
            double y,
            double z,
            double scaleX,
            double scaleY,
            double scaleZ
    ) {
        poseStack.pushPose();

        try {
            poseStack.translate(x, y, z);

            poseStack.scale(
                    (float) scaleX,
                    (float) scaleY,
                    (float) scaleZ
            );

            renderer.renderSingleBlock(
                    IRON_STATE,
                    poseStack,
                    bufferSource,
                    packedLight,
                    packedOverlay
            );

        } finally {
            poseStack.popPose();
        }
    }

    @Override
    public AABB getRenderBoundingBox(
            PoleBlockEntity blockEntity
    ) {
        BlockPos pos = blockEntity.getBlockPos();

        /*
         * 腕金の回転・スライドを考慮して、
         * 電柱の周囲に十分な描画範囲を確保する。
         */
        return new AABB(pos).inflate(
                3.5,
                PoleBlockEntity.MAX_ABOVE_GROUND_HEIGHT + 1.0,
                3.5
        );
    }
}
