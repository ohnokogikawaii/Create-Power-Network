package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.utility_pole.PoleBlockEntity;
import net.minecraft.client.Minecraft;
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
        if (blockEntity.getMountingBandOffsets().isEmpty()) {
            return;
        }

        BlockRenderDispatcher blockRenderer =
                Minecraft.getInstance().getBlockRenderer();

        for (int offset : blockEntity.getMountingBandOffsets()) {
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
                        packedLight,
                        packedOverlay,
                        0.0,
                        0.0,
                        -BAND_THICKNESS,
                        1.0,
                        BAND_HEIGHT,
                        BAND_THICKNESS
                );

                // 右面
                renderStrip(
                        blockRenderer,
                        poseStack,
                        bufferSource,
                        packedLight,
                        packedOverlay,
                        1.0,
                        0.0,
                        0.0,
                        BAND_THICKNESS,
                        BAND_HEIGHT,
                        1.0
                );

                // 背面
                renderStrip(
                        blockRenderer,
                        poseStack,
                        bufferSource,
                        packedLight,
                        packedOverlay,
                        0.0,
                        0.0,
                        1.0,
                        1.0,
                        BAND_HEIGHT,
                        BAND_THICKNESS
                );

                // 左面
                renderStrip(
                        blockRenderer,
                        poseStack,
                        bufferSource,
                        packedLight,
                        packedOverlay,
                        -BAND_THICKNESS,
                        0.0,
                        0.0,
                        BAND_THICKNESS,
                        BAND_HEIGHT,
                        1.0
                );

            } finally {
                poseStack.popPose();
            }
        }

        for (PoleBlockEntity.PoleCrossarm crossarm
                : blockEntity.getCrossarms()) {

            poseStack.pushPose();

            try {
                poseStack.translate(
                        0.5,
                        crossarm.relativeY() + 0.5,
                        0.5
                );

                // 取り付け位置を電柱の周囲で移動
                poseStack.mulPose(
                        com.mojang.math.Axis.YP.rotationDegrees(
                                crossarm.mountAngle()
                        )
                );

                poseStack.translate(0.0, 0.0, -0.5);

                // 腕金の向きを回転
                poseStack.mulPose(
                        com.mojang.math.Axis.YP.rotationDegrees(
                                crossarm.rotationAngle()
                        )
                );

                // 長さ3ブロック、断面0.12ブロック
                poseStack.translate(-1.5, -0.06, -0.06);

                poseStack.scale(
                        3.0F,
                        0.12F,
                        0.12F
                );

                blockRenderer.renderSingleBlock(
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
    public AABB getRenderBoundingBox(PoleBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();

        return new AABB(pos)
                .expandTowards(
                        2.0,
                        PoleBlockEntity.MAX_ABOVE_GROUND_HEIGHT,
                        2.0
                )
                .inflate(0.2);
    }
}