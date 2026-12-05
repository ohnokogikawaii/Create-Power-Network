
package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.utility_pole.PoleBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class PoleMountingBandRenderer
        implements BlockEntityRenderer<PoleBlockEntity> {

    private static final double BAND_HEIGHT = 0.25;
    private static final double BAND_THICKNESS = 0.04;

    private static final double BAND_Y_OFFSET =
            (1.0 - BAND_HEIGHT) / 2.0;

    private static final BlockState IRON_STATE =
            Blocks.IRON_BLOCK.defaultBlockState();

    // 腕金の溝の幅
    private static final float GROOVE_WIDTH = 0.22F;

    // 腕金表面から溝底までの深さ
    private static final float GROOVE_DEPTH = 0.1F;

    private static final float CROSSARM_BASE_OFFSET = 0.09F;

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

        // =================================================
        // 取付金具
        // =================================================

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

        // =================================================
        // 腕金
        // =================================================

        for (PoleBlockEntity.PoleCrossarm crossarm
                : blockEntity.getCrossarms()) {

            poseStack.pushPose();

            try {
                poseStack.translate(
                        0.5,
                        crossarm.relativeY() + 0.5,
                        0.5
                );

                // 電柱中心を軸に回転
                poseStack.mulPose(
                        com.mojang.math.Axis.YP.rotationDegrees(
                                crossarm.rotationAngle()
                        )
                );

                // 腕金の平行移動
                poseStack.translate(
                        crossarm.slideOffset(),
                        0.0,
                        -0.5 - CROSSARM_BASE_OFFSET
                );

                // 腕金の位置と寸法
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

                // 実際の溝形状を持つ腕金を描画
                renderGroovedCrossarm(
                        blockRenderer,
                        poseStack,
                        bufferSource,
                        packedOverlay
                );

            } finally {
                poseStack.popPose();
            }
        }
    }

    // =====================================================
    // 溝付き腕金
    // =====================================================

    private void renderGroovedCrossarm(
            BlockRenderDispatcher renderer,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedOverlay
    ) {
        float grooveStart = (1.0F - GROOVE_WIDTH) / 2.0F;
        float grooveEnd = grooveStart + GROOVE_WIDTH;

        float grooveBottom = GROOVE_DEPTH;
        float grooveTop = 1.0F - GROOVE_DEPTH;

        // -------------------------------------------------
        // 中央の鉄部分
        // 溝の底面になる
        // -------------------------------------------------

        renderIronPart(
                renderer,
                poseStack,
                bufferSource,
                packedOverlay,
                0.0F,
                grooveBottom,
                grooveBottom,
                1.0F,
                grooveTop - grooveBottom,
                grooveTop - grooveBottom
        );

        // -------------------------------------------------
        // 上面の両側
        // -------------------------------------------------

        renderIronPart(
                renderer,
                poseStack,
                bufferSource,
                packedOverlay,
                0.0F,
                grooveTop,
                0.0F,
                1.0F,
                GROOVE_DEPTH,
                grooveStart
        );

        renderIronPart(
                renderer,
                poseStack,
                bufferSource,
                packedOverlay,
                0.0F,
                grooveTop,
                grooveEnd,
                1.0F,
                GROOVE_DEPTH,
                1.0F - grooveEnd
        );

        // -------------------------------------------------
        // 下面の両側
        // -------------------------------------------------

        renderIronPart(
                renderer,
                poseStack,
                bufferSource,
                packedOverlay,
                0.0F,
                0.0F,
                0.0F,
                1.0F,
                GROOVE_DEPTH,
                grooveStart
        );

        renderIronPart(
                renderer,
                poseStack,
                bufferSource,
                packedOverlay,
                0.0F,
                0.0F,
                grooveEnd,
                1.0F,
                GROOVE_DEPTH,
                1.0F - grooveEnd
        );

        // -------------------------------------------------
        // 右側面の両側
        // -------------------------------------------------

        renderIronPart(
                renderer,
                poseStack,
                bufferSource,
                packedOverlay,
                0.0F,
                grooveBottom,
                grooveTop,
                1.0F,
                grooveStart - grooveBottom,
                GROOVE_DEPTH
        );

        renderIronPart(
                renderer,
                poseStack,
                bufferSource,
                packedOverlay,
                0.0F,
                grooveEnd,
                grooveTop,
                1.0F,
                grooveTop - grooveEnd,
                GROOVE_DEPTH
        );

        // -------------------------------------------------
        // 左側面の両側
        // -------------------------------------------------

        renderIronPart(
                renderer,
                poseStack,
                bufferSource,
                packedOverlay,
                0.0F,
                grooveBottom,
                0.0F,
                1.0F,
                grooveStart - grooveBottom,
                GROOVE_DEPTH
        );

        renderIronPart(
                renderer,
                poseStack,
                bufferSource,
                packedOverlay,
                0.0F,
                grooveEnd,
                0.0F,
                1.0F,
                grooveTop - grooveEnd,
                GROOVE_DEPTH
        );
    }

    // =====================================================
    // 腕金の鉄製パーツ描画
    // =====================================================

    private void renderIronPart(
            BlockRenderDispatcher renderer,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedOverlay,
            float x,
            float y,
            float z,
            float scaleX,
            float scaleY,
            float scaleZ
    ) {
        if (scaleX <= 0.0F
                || scaleY <= 0.0F
                || scaleZ <= 0.0F) {
            return;
        }

        poseStack.pushPose();

        try {
            poseStack.translate(x, y, z);

            poseStack.scale(
                    scaleX,
                    scaleY,
                    scaleZ
            );

            renderer.renderSingleBlock(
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

    // =====================================================
    // 取付金具描画
    // =====================================================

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

    // =====================================================
    // 描画範囲
    // =====================================================

    @Override
    public AABB getRenderBoundingBox(
            PoleBlockEntity blockEntity
    ) {
        BlockPos pos = blockEntity.getBlockPos();

        return new AABB(pos).inflate(
                3.5,
                PoleBlockEntity.MAX_ABOVE_GROUND_HEIGHT + 1.0,
                3.5
        );
    }
}
