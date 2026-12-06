
package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.network.PoleNetwork;
import com.github.ohnokogikawaii.registry.ModBlocks;
import com.github.ohnokogikawaii.utility_pole.PoleBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(
        modid = PowerNetwork.MODID,
        bus = EventBusSubscriber.Bus.GAME,
        value = Dist.CLIENT
)
public final class PoleInsulatorPlacement {

    private static boolean active;
    private static boolean pending;
    private static boolean strain;

    private static BlockPos polePos;
    private static int crossarmIndex = -1;
    private static int previousCrossarmIndex = -1;

    // 照準位置
    private static float targetOffset;

    // マウスによる追加移動量
    private static float manualOffset;

    // 最終的な設置位置
    private static float longitudinalOffset;

    private static Direction mountingFace = Direction.UP;

    private static long firstClickTime;

    private static final float MOVE_SENSITIVITY = 0.01F;
    private static final float MAX_OFFSET = 1.4F;
    private static final long DOUBLE_CLICK_INTERVAL = 500L;

    private static final float CROSSARM_BASE_OFFSET = 0.09F;

    private PoleInsulatorPlacement() {
    }

    // =====================================================
    // 設置開始
    // =====================================================

    public static boolean start(
            BlockPos pos,
            boolean isStrain
    ) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null
                || minecraft.level == null
                || active
                || PoleCrossarmPlacement.isActive()) {
            return false;
        }

        polePos = pos.immutable();
        strain = isStrain;

        crossarmIndex = -1;
        previousCrossarmIndex = -1;

        targetOffset = 0.0F;
        manualOffset = 0.0F;
        longitudinalOffset = 0.0F;

        mountingFace = isStrain
                ? Direction.NORTH
                : Direction.UP;

        pending = false;
        firstClickTime = 0L;

        active = true;

        minecraft.player.displayClientMessage(
                Component.literal(
                        strain
                                ? "耐張碍子：設置する腕金を狙ってください"
                                : "低圧碍子：設置する腕金を狙ってください"
                ),
                true
        );

        return true;
    }

    public static boolean isActive() {
        return active;
    }

    public static boolean isPending() {
        return pending;
    }

    public static BlockPos getPolePos() {
        return polePos;
    }

    public static int getCrossarmIndex() {
        return crossarmIndex;
    }

    public static float getLongitudinalOffset() {
        return longitudinalOffset;
    }

    public static Direction getMountingFace() {
        return mountingFace;
    }

    public static boolean isStrain() {
        return strain;
    }

    // =====================================================
    // マウス操作
    // =====================================================

    public static void applyMouseDelta(double deltaX) {
        if (!active || pending || crossarmIndex < 0) {
            return;
        }

        manualOffset += (float) deltaX * MOVE_SENSITIVITY;

        manualOffset = Math.max(
                -MAX_OFFSET,
                Math.min(MAX_OFFSET, manualOffset)
        );

        updateFinalOffset();
    }

    private static void updateFinalOffset() {
        longitudinalOffset = Math.max(
                -MAX_OFFSET,
                Math.min(
                        MAX_OFFSET,
                        targetOffset + manualOffset
                )
        );
    }

    // =====================================================
    // 腕金の照準判定
    // =====================================================

    public static boolean updateTarget() {
        Minecraft minecraft = Minecraft.getInstance();

        if (!active
                || pending
                || minecraft.player == null
                || minecraft.level == null
                || polePos == null) {
            return false;
        }

        if (!(minecraft.level.getBlockEntity(polePos)
                instanceof PoleBlockEntity pole)) {
            crossarmIndex = -1;
            return false;
        }

        Vec3 start = minecraft.player.getEyePosition();

        Vec3 end = start.add(
                minecraft.player.getLookAngle().scale(8.0)
        );

        double nearestDistance = Double.MAX_VALUE;

        int nearestIndex = -1;

        float nearestOffset = 0.0F;

        Direction nearestFace = strain
                ? Direction.NORTH
                : Direction.UP;

        for (int i = 0; i < pole.getCrossarms().size(); i++) {

            PoleBlockEntity.PoleCrossarm arm =
                    pole.getCrossarms().get(i);

            Vec3 origin = new Vec3(
                    polePos.getX() + 0.5,
                    polePos.getY() + arm.relativeY() + 0.5,
                    polePos.getZ() + 0.5
            );

            Vec3 localStart = toLocal(
                    start.subtract(origin),
                    arm
            );

            Vec3 localEnd = toLocal(
                    end.subtract(origin),
                    arm
            );

            Vec3 direction = localEnd.subtract(localStart);

            double[] hit = intersectArm(
                    localStart,
                    direction
            );

            if (hit == null) {
                continue;
            }

            double t = hit[0];

            Vec3 worldHit = start.add(
                    end.subtract(start).scale(t)
            );

            double distance = start.distanceToSqr(worldHit);

            if (distance >= nearestDistance) {
                continue;
            }

            double localX =
                    localStart.x + direction.x * t;

            double localZ =
                    localStart.z + direction.z * t;

            nearestDistance = distance;
            nearestIndex = i;

            /*
             * 低圧碍子の描画位置は
             * longitudinalOffset - 0.5
             * なので、保存値に0.5を加算する。
             *
             * 耐張碍子はそのままの座標を使用する。
             */
            nearestOffset = (float) (
                    strain
                            ? localX
                            : localX + 0.5
            );

            nearestOffset = Math.max(
                    -MAX_OFFSET,
                    Math.min(MAX_OFFSET, nearestOffset)
            );

            nearestFace = localZ < 0.0
                    ? Direction.NORTH
                    : Direction.SOUTH;
        }

        if (nearestIndex < 0) {
            crossarmIndex = -1;
            previousCrossarmIndex = -1;
            return false;
        }

        // 別の腕金に照準が移った場合は調整量をリセット
        if (previousCrossarmIndex != nearestIndex) {
            manualOffset = 0.0F;
        }

        previousCrossarmIndex = nearestIndex;
        crossarmIndex = nearestIndex;

        targetOffset = nearestOffset;

        mountingFace = strain
                ? nearestFace
                : Direction.UP;

        updateFinalOffset();

        return true;
    }

    // =====================================================
    // ワールド座標から腕金ローカル座標へ変換
    // =====================================================

    private static Vec3 toLocal(
            Vec3 worldRelative,
            PoleBlockEntity.PoleCrossarm arm
    ) {
        double radians = Math.toRadians(
                arm.rotationAngle()
        );

        double cos = Math.cos(radians);
        double sin = Math.sin(radians);

        double x =
                cos * worldRelative.x
                        - sin * worldRelative.z
                        - arm.slideOffset();

        double z =
                sin * worldRelative.x
                        + cos * worldRelative.z
                        + 0.5
                        + CROSSARM_BASE_OFFSET;

        return new Vec3(
                x,
                worldRelative.y,
                z
        );
    }

    // =====================================================
    // 腕金AABBとの線分交差
    // =====================================================

    private static double[] intersectArm(
            Vec3 origin,
            Vec3 direction
    ) {
        double tMin = 0.0;
        double tMax = 1.0;

        double[] min = {
                -1.5,
                -0.06,
                -0.06
        };

        double[] max = {
                1.5,
                0.06,
                0.06
        };

        double[] o = {
                origin.x,
                origin.y,
                origin.z
        };

        double[] d = {
                direction.x,
                direction.y,
                direction.z
        };

        for (int axis = 0; axis < 3; axis++) {

            if (Math.abs(d[axis]) < 1.0E-8) {
                if (o[axis] < min[axis]
                        || o[axis] > max[axis]) {
                    return null;
                }

                continue;
            }

            double t1 =
                    (min[axis] - o[axis]) / d[axis];

            double t2 =
                    (max[axis] - o[axis]) / d[axis];

            if (t1 > t2) {
                double temp = t1;
                t1 = t2;
                t2 = temp;
            }

            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);

            if (tMin > tMax) {
                return null;
            }
        }

        return new double[]{tMin};
    }

    // =====================================================
    // マウスクリック
    // =====================================================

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

            updateTarget();

            if (crossarmIndex < 0) {
                Minecraft minecraft = Minecraft.getInstance();

                if (minecraft.player != null) {
                    minecraft.player.displayClientMessage(
                            Component.literal("腕金を選択してください。"),
                            true
                    );
                }

                firstClickTime = 0L;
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

            if (!pending) {
                stop();
            }
        }
    }


    /**
     * ESCキーで碍子設置モードをキャンセルする。
     */
    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (!active) {
            return;
        }

        if (event.getKey() == GLFW.GLFW_KEY_ESCAPE
                && event.getAction() == GLFW.GLFW_PRESS) {

            // サーバーへ設置要求を送信済みの場合は、
            // 結果を受け取るまで状態を維持する。
            if (pending) {
                return;
            }

            stop();

            Minecraft minecraft = Minecraft.getInstance();

            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(
                        Component.literal("碍子の設置をキャンセルしました。"),
                        true
                );
            }
        }
    }


    // =====================================================
    // 設置確定
    // =====================================================

    private static void confirmPlacement() {
        if (!active
                || pending
                || polePos == null
                || crossarmIndex < 0) {
            return;
        }

        pending = true;
        firstClickTime = 0L;

        PoleNetwork.requestAddCrossarmInsulator(
                polePos,
                crossarmIndex,
                longitudinalOffset,
                mountingFace,
                strain
        );
    }

    // =====================================================
    // サーバーから設置結果を受信
    // =====================================================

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
            pending = false;
            firstClickTime = 0L;
        }
    }

    // =====================================================
    // プレビュー描画
    // =====================================================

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

        // 毎フレーム照準先を更新
        updateTarget();

        if (crossarmIndex < 0) {
            return;
        }

        if (!(minecraft.level.getBlockEntity(polePos)
                instanceof PoleBlockEntity pole)) {
            return;
        }

        if (crossarmIndex >= pole.getCrossarms().size()) {
            return;
        }

        PoleBlockEntity.PoleCrossarm arm =
                pole.getCrossarms().get(crossarmIndex);

        BlockRenderDispatcher renderer =
                minecraft.getBlockRenderer();

        BlockState state;

        if (strain) {
            state = ModBlocks.STRAIN_INSULATOR.get()
                    .defaultBlockState()
                    .setValue(
                            com.github.ohnokogikawaii.insulator.StrainInsulatorBlock.FACING,
                            Direction.NORTH
                    );
        } else {
            state = ModBlocks.LOW_VOLTAGE_INSULATOR.get()
                    .defaultBlockState()
                    .setValue(
                            com.github.ohnokogikawaii.insulator.InsulatorBlock.FACING,
                            Direction.NORTH
                    );
        }

        PoseStack poseStack = event.getPoseStack();

        if (poseStack == null) {
            return;
        }

        Vec3 cameraPosition =
                event.getCamera().getPosition();

        var bufferSource =
                minecraft.renderBuffers().bufferSource();

        RenderType renderType = RenderType.translucent();

        poseStack.pushPose();

        try {
            // 電柱中心を基準にする
            poseStack.translate(
                    polePos.getX() + 0.5 - cameraPosition.x,
                    polePos.getY() + arm.relativeY() + 0.5
                            - cameraPosition.y,
                    polePos.getZ() + 0.5 - cameraPosition.z
            );

            // 腕金の回転
            poseStack.mulPose(
                    Axis.YP.rotationDegrees(
                            arm.rotationAngle()
                    )
            );

            // 腕金の平行移動
            poseStack.translate(
                    arm.slideOffset(),
                    0.0,
                    -0.5 - CROSSARM_BASE_OFFSET
            );

            if (strain) {
                renderStrainPreview(
                        poseStack,
                        mountingFace
                );
            } else {
                renderLowVoltagePreview(
                        poseStack
                );
            }

            BakedModel model =
                    renderer.getBlockModel(state);

            renderer.getModelRenderer().renderModel(
                    poseStack.last(),
                    bufferSource.getBuffer(renderType),
                    state,
                    model,
                    1.0F,
                    1.0F,
                    1.0F,
                    LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY,
                    renderType
            );

        } finally {
            poseStack.popPose();
        }

        bufferSource.endBatch();
    }

    // =====================================================
    // 低圧碍子プレビュー位置
    // =====================================================

    private static void renderLowVoltagePreview(
            PoseStack poseStack
    ) {
        poseStack.translate(
                longitudinalOffset - 0.5F,
                0.06F,
                -0.5F
        );

        poseStack.translate(
                0.5F,
                0.0F,
                0.5F
        );

        poseStack.mulPose(
                Axis.YP.rotationDegrees(90.0F)
        );

        poseStack.translate(
                -0.5F,
                0.0F,
                -0.5F
        );
    }

    // =====================================================
    // 耐張碍子プレビュー位置
    // =====================================================

    private static void renderStrainPreview(
            PoseStack poseStack,
            Direction face
    ) {
        float sideZ = face == Direction.NORTH
                ? -0.06F
                : 0.06F;

        poseStack.translate(
                longitudinalOffset - 0.5F,
                0.0F,
                sideZ - 0.4375F
        );

        // 本体を下向きにする
        poseStack.mulPose(
                Axis.XP.rotationDegrees(90.0F)
        );

// 取付位置を回転軸にして水平方向を反転
// 上下の向きは維持する
        poseStack.translate(
                0.5F,
                0.0F,
                0.4375F
        );

        poseStack.mulPose(
                Axis.YP.rotationDegrees(180.0F)
        );

        poseStack.translate(
                -0.5F,
                0.0F,
                -0.4375F
        );
    }

    // =====================================================
    // 設置モード終了
    // =====================================================

    public static void stop() {
        active = false;
        pending = false;
        strain = false;

        polePos = null;

        crossarmIndex = -1;
        previousCrossarmIndex = -1;

        targetOffset = 0.0F;
        manualOffset = 0.0F;
        longitudinalOffset = 0.0F;

        mountingFace = Direction.UP;

        firstClickTime = 0L;
    }
}
