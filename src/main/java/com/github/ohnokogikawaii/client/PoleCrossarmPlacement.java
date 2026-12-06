
package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.network.PoleNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(
        modid = PowerNetwork.MODID,
        bus = EventBusSubscriber.Bus.GAME,
        value = Dist.CLIENT
)
public final class PoleCrossarmPlacement {

    private static boolean active = false;
    private static boolean pending = false;

    private static BlockPos polePos;
    private static int relativeY;

    private static float slideOffset;
    private static float rotationAngle;

    private static boolean rotationMode = false;

    private static final float SLIDE_SENSITIVITY = 0.01F;
    private static final float ROTATION_SENSITIVITY = 0.5F;
    private static final float MAX_SLIDE_OFFSET = 1.5F;

    private static final long DOUBLE_CLICK_INTERVAL = 350L;
    private static long firstClickTime = 0L;

    private static final BlockState IRON_STATE =
            Blocks.IRON_BLOCK.defaultBlockState();

    private static final float CROSSARM_BASE_OFFSET = 0.09F;

    private PoleCrossarmPlacement() {
    }

    public static boolean start(BlockPos pos, int y) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null
                || minecraft.level == null
                || active) {
            return false;
        }

        polePos = pos.immutable();
        relativeY = y;

        slideOffset = 0.0F;
        rotationAngle = 0.0F;

        rotationMode = false;
        pending = false;
        firstClickTime = 0L;

        active = true;

        return true;
    }

    public static boolean isActive() {
        return active;
    }

    public static void applyMouseDelta(
            double deltaX,
            double deltaY
    ) {
        if (!active || pending) {
            return;
        }

        if (rotationMode) {
            rotationAngle +=
                    (float) deltaX * ROTATION_SENSITIVITY;

            rotationAngle = normalizeAngle(rotationAngle);
        } else {
            slideOffset +=
                    (float) deltaX * SLIDE_SENSITIVITY;

            slideOffset = Math.max(
                    -MAX_SLIDE_OFFSET,
                    Math.min(MAX_SLIDE_OFFSET, slideOffset)
            );
        }
    }

    private static float normalizeAngle(float angle) {
        return ((angle % 360.0F) + 360.0F) % 360.0F;
    }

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

            if (pending) {
                return;
            }

            long now = System.currentTimeMillis();

            if (firstClickTime != 0L
                    && now - firstClickTime <= DOUBLE_CLICK_INTERVAL) {
                confirmPlacement();
            } else {
                firstClickTime = now;
            }

            return;
        }

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            event.setCanceled(true);

            if (pending) {
                return;
            }

            rotationMode = !rotationMode;
            firstClickTime = 0L;

            Minecraft minecraft = Minecraft.getInstance();

            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(
                        Component.literal(
                                rotationMode
                                        ? "腕金：回転モード"
                                        : "腕金：平行移動モード"
                        ),
                        true
                );
            }
        }
    }

    @SubscribeEvent
    public static void onKeyInput(
            InputEvent.Key event
    ) {
        if (!active) {
            return;
        }

        if (event.getKey() == GLFW.GLFW_KEY_ESCAPE
                && event.getAction() == GLFW.GLFW_PRESS) {

            if (pending) {
                return;
            }

            stop();
        }
    }

    private static void confirmPlacement() {
        if (!active
                || pending
                || polePos == null) {
            return;
        }

        pending = true;
        firstClickTime = 0L;

        PoleNetwork.requestAddCrossarm(
                polePos,
                relativeY,
                slideOffset,
                rotationAngle
        );
    }

    /**
     * サーバーから設置結果を受け取る。
     */
    public static void handlePlacementResult(
            boolean success,
            String message
    ) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player != null) {
            minecraft.player.displayClientMessage(
                    Component.literal(message),
                    true
            );
        }

        if (success) {
            stop();
        } else {
            // 失敗時はプレビューを残して再操作可能にする
            pending = false;
            firstClickTime = 0L;
        }
    }

    public static void stop() {
        active = false;
        pending = false;

        polePos = null;
        relativeY = 0;

        slideOffset = 0.0F;
        rotationAngle = 0.0F;

        rotationMode = false;
        firstClickTime = 0L;
    }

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
            poseStack.translate(
                    polePos.getX() + 0.5 - cameraPosition.x,
                    polePos.getY() + relativeY + 0.5
                            - cameraPosition.y,
                    polePos.getZ() + 0.5 - cameraPosition.z
            );

            // 電柱中心を軸に回転
            poseStack.mulPose(
                    com.mojang.math.Axis.YP.rotationDegrees(
                            rotationAngle
                    )
            );

            // 腕金の平行移動
            poseStack.translate(
                    slideOffset,
                    0.0,
                    -0.5 - CROSSARM_BASE_OFFSET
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
                    0xF000F0,
                    OverlayTexture.NO_OVERLAY
            );

        } finally {
            poseStack.popPose();
        }

        bufferSource.endBatch();
    }
}
