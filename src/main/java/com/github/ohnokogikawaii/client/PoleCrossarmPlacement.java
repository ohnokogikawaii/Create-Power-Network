package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.network.PoleNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.glfw.GLFW;

import net.minecraft.world.phys.Vec3;

@EventBusSubscriber(
        modid = PowerNetwork.MODID,
        bus = EventBusSubscriber.Bus.GAME,
        value = Dist.CLIENT
)
public final class PoleCrossarmPlacement {

    private static boolean active = false;

    private static BlockPos polePos;
    private static int relativeY;

    private static float mountAngle;
    private static float rotationAngle;

    private static final float MOUSE_SENSITIVITY = 0.5F;

    private static final BlockState IRON_STATE =
            Blocks.IRON_BLOCK.defaultBlockState();

    private PoleCrossarmPlacement() {
    }

    /**
     * 設置プレビューを開始する。
     */
    public static boolean start(
            BlockPos pos,
            int y
    ) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null
                || minecraft.level == null
                || active) {
            return false;
        }

        polePos = pos.immutable();
        relativeY = y;

        mountAngle = 0.0F;
        rotationAngle = 0.0F;

        active = true;

        return true;
    }

    public static boolean isActive() {
        return active;
    }

    /**
     * マウス移動による角度変更。
     *
     * 左右：電柱周囲の取り付け位置
     * 上下：腕金の水平回転
     */
    public static void applyMouseDelta(
            double deltaX,
            double deltaY
    ) {
        if (!active) {
            return;
        }

        mountAngle +=
                (float) deltaX * MOUSE_SENSITIVITY;

        rotationAngle +=
                (float) deltaY * MOUSE_SENSITIVITY;

        mountAngle = normalizeAngle(mountAngle);
        rotationAngle = normalizeAngle(rotationAngle);
    }

    private static float normalizeAngle(float angle) {
        return ((angle % 360.0F) + 360.0F) % 360.0F;
    }

    /**
     * マウス入力。
     *
     * 左クリック：確定
     * 右クリック：キャンセル
     */
    @SubscribeEvent
    public static void onMouseButton(
            InputEvent.MouseButton.Pre event
    ) {
        if (!active
                || event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            event.setCanceled(true);
            confirmPlacement();
            return;
        }

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            event.setCanceled(true);
            stop();
        }
    }

    /**
     * Escでキャンセル。
     */
    @SubscribeEvent
    public static void onKeyInput(
            InputEvent.Key event
    ) {
        if (!active) {
            return;
        }

        if (event.getKey() == GLFW.GLFW_KEY_ESCAPE
                && event.getAction() == GLFW.GLFW_PRESS) {
            stop();
        }
    }

    /**
     * 設置確定。
     */
    private static void confirmPlacement() {
        if (!active || polePos == null) {
            return;
        }

        PoleNetwork.requestAddCrossarm(
                polePos,
                relativeY,
                mountAngle,
                rotationAngle
        );

        stop();
    }

    /**
     * プレビュー終了。
     */
    public static void stop() {
        active = false;
        polePos = null;
        relativeY = 0;
        mountAngle = 0.0F;
        rotationAngle = 0.0F;
    }

    /**
     * 腕金のプレビュー描画。
     */
    @SubscribeEvent
    public static void onRenderLevel(
            RenderLevelStageEvent event
    ) {
        if (!active
                || event.getStage()
                != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.level == null
                || minecraft.player == null
                || polePos == null) {
            stop();
            return;
        }

        PoseStack poseStack = event.getPoseStack();

        if (poseStack == null) {
            return;
        }

        Vec3 cameraPosition =
                event.getCamera().getPosition();

        BlockRenderDispatcher blockRenderer =
                minecraft.getBlockRenderer();

        var bufferSource =
                minecraft.renderBuffers().bufferSource();

        poseStack.pushPose();

        try {
            // カメラ基準のワールド座標へ変換
            poseStack.translate(
                    polePos.getX() + 0.5 - cameraPosition.x,
                    polePos.getY() + relativeY + 0.5
                            - cameraPosition.y,
                    polePos.getZ() + 0.5 - cameraPosition.z
            );

            // 取り付け位置
            poseStack.mulPose(
                    com.mojang.math.Axis.YP.rotationDegrees(
                            mountAngle
                    )
            );

            poseStack.translate(0.0, 0.0, -0.5);

            // 腕金の水平回転
            poseStack.mulPose(
                    com.mojang.math.Axis.YP.rotationDegrees(
                            rotationAngle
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
                    0xF000F0,
                    OverlayTexture.NO_OVERLAY
            );

        } finally {
            poseStack.popPose();
        }

        bufferSource.endBatch();
    }
}