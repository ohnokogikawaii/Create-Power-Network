package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.network.JumperControlPointNetwork;
import com.github.ohnokogikawaii.wire.JumperWireGeometry;
import com.github.ohnokogikawaii.wire.WireEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.glfw.GLFW;

import java.util.List;

@EventBusSubscriber(
        modid = PowerNetwork.MODID,
        bus = EventBusSubscriber.Bus.GAME,
        value = Dist.CLIENT
)
public final class JumperControlPointPlacement {

    private static WireEntity targetWire;

    private static Vec3 previewPosition = Vec3.ZERO;

    private static boolean active = false;
    private static boolean moving = false;

    // 新規ジャンパ線の敷設中かどうか
    private static boolean creatingNewWire = false;

    // 新規ジャンパ線の両端の碍子
    private static BlockPos newWireStartPos;
    private static BlockPos newWireEndPos;

    // 新規ジャンパ線の種類
    private static ResourceLocation newWireTypeId;

    private static Vec3 previousPlayerPosition;

    private static long firstClickTime = -1L;

    private static int editingIndex = -1;

    private static boolean ignoreNextRightPress = false;

    private static final long DOUBLE_CLICK_INTERVAL = 350L;

    /*
     * マウス移動1ピクセルあたりの高さ変化量。
     * 100ピクセルの移動で約1ブロック。
     */
    private static final double HEIGHT_SENSITIVITY = 0.007;

    public record ControlPointAimTarget(
            WireEntity wire,
            int index,
            Vec3 position,
            double distance
    ) {
    }

    private JumperControlPointPlacement() {
    }

    /**
     * 新しいジャンパ線の敷設プレビューを開始する。
     *
     * まだワールドにはEntityを登録しない。
     * 2つの碍子の中点に最初の制御点を配置する。
     */
    public static void startNewPlacement(
            Level level,
            Vec3 startConnection,
            Vec3 endConnection,
            BlockPos startPos,
            BlockPos endPos,
            ResourceLocation wireTypeId
    ) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null

                || level == null
                || startConnection == null
                || endConnection == null
                || startPos == null
                || endPos == null
                || wireTypeId == null) {
            return;
        }

        // 終点選択に使用した右クリックのアイテム使用状態を解除する。
        if (minecraft.player != null) {
            minecraft.player.stopUsingItem();
        }

        // 仮のWireEntity。ワールドには追加しない。
        WireEntity previewWire = new WireEntity(
                level,
                startConnection,
                endConnection,
                startPos,
                endPos,
                false,
                false,
                wireTypeId
        );

        previewWire.setJumperWire(true);

        targetWire = previewWire;

        editingIndex = -1;
        creatingNewWire = true;

        newWireStartPos = startPos.immutable();
        newWireEndPos = endPos.immutable();
        newWireTypeId = wireTypeId;

        // 2つの接続位置の中点を初期制御点にする。
        previewPosition = startConnection
                .add(endConnection)
                .scale(0.5);

        active = true;
        moving = false;

        previousPlayerPosition = minecraft.player.position();
        firstClickTime = -1L;
        ignoreNextRightPress = false;
    }

    /**
     * 制御点配置モードを開始する。
     */
    /**
     * 新しい制御点の追加モードを開始する。
     */
    public static void start(WireEntity wire) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;

        if (player == null
                || wire == null
                || wire.isRemoved()
                || !wire.isJumperWire()) {
            return;
        }

        if (wire.getJumperControlPoints().size() >= 16) {
            return;
        }

        targetWire = wire;
        editingIndex = -1;

        previewPosition = player.getEyePosition()
                .add(player.getLookAngle().scale(2.5));

        active = true;
        moving = false;

        previousPlayerPosition = player.position();
        firstClickTime = -1L;
    }

    /**
     * 既存の制御点を指定して移動モードを開始する。
     *
     * indexは0始まり。
     */
    /**
     * 既存の制御点を指定して移動モードを開始する。
     *
     * indexは0始まり。
     */
    public static boolean startEditing(
            WireEntity wire,
            int index
    ) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null
                || wire == null
                || wire.isRemoved()
                || !wire.isJumperWire()) {
            return false;
        }

        List<Vec3> points = wire.getJumperControlPoints();

        if (index < 0 || index >= points.size()) {
            return false;
        }

        targetWire = wire;
        editingIndex = index;

        // 保存座標を箱の描画座標へ変換する。
        previewPosition = points.get(index).add(
                0.0,
                0.5,
                0.0
        );

        active = true;
        moving = false;

        previousPlayerPosition = minecraft.player.position();
        firstClickTime = -1L;

        // 箱を選択した右クリックを移動開始に使わない。
        ignoreNextRightPress = true;

        return true;
    }

    /**
     * 配置モードを終了する。
     */
    private static void stop() {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player != null) {
            minecraft.player.stopUsingItem();
        }
        active = false;
        moving = false;
        editingIndex = -1;
        ignoreNextRightPress = false;

        targetWire = null;
        previousPlayerPosition = null;

        firstClickTime = -1L;
        creatingNewWire = false;

        newWireStartPos = null;
        newWireEndPos = null;
        newWireTypeId = null;
    }

    /**
     * Mixinから呼び出す。
     * マウスの上下移動量をプレビュー位置に反映する。
     */
    public static void applyMouseVerticalDelta(double deltaY) {
        if (!active || !moving || !Double.isFinite(deltaY)) {
            return;
        }

        previewPosition = previewPosition.add(
                0.0,
                -deltaY * HEIGHT_SENSITIVITY,
                0.0
        );
    }

    /**
     * 右クリック長押し・左クリックを処理する。
     */
    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (!active) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {

            if (event.getAction() == GLFW.GLFW_PRESS) {

                // 右クリック押下だけをキャンセルする。
                // 解放イベントはMinecraft側へ通す。
                event.setCanceled(true);

                // 箱を選択した直後の右クリックは無視する。
                if (ignoreNextRightPress) {
                    ignoreNextRightPress = false;
                    return;
                }

                Player player = minecraft.player;

                if (player == null) {
                    return;
                }

                moving = true;
                previousPlayerPosition = player.position();
                firstClickTime = -1L;
            }

            if (event.getAction() == GLFW.GLFW_RELEASE) {

                // 解放イベントはキャンセルしない。
                moving = false;

                if (minecraft.player != null) {
                    previousPlayerPosition =
                            minecraft.player.position();
                }
            }

            return;
        }

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && event.getAction() == GLFW.GLFW_PRESS) {

            event.setCanceled(true);

            if (moving || targetWire == null || targetWire.isRemoved()) {
                return;
            }

            long now = System.currentTimeMillis();

            if (firstClickTime >= 0
                    && now - firstClickTime <= DOUBLE_CLICK_INTERVAL) {

                confirmPlacement();

            } else {
                firstClickTime = now;
            }
        }
    }

    /**
     * Escで配置モードをキャンセルする。
     */
    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (!active) {
            return;
        }

        if (event.getKey() == GLFW.GLFW_KEY_ESCAPE
                && event.getAction() == GLFW.GLFW_PRESS) {

            stop();
        }
    }

    /**
     * プレイヤーの移動とプレビュー位置を同期する。
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!active) {
            return;
        }
        // 箱を選択した右クリックが配置側で処理されなかった場合、
// 次のTickでフラグを解除する。
        if (ignoreNextRightPress) {
            ignoreNextRightPress = false;
        }

        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;

        if (player == null
                || minecraft.level == null
                || targetWire == null
                || targetWire.isRemoved()) {

            stop();
            return;
        }

        if (!moving) {
            previousPlayerPosition = player.position();
            return;
        }

        /*
         * プレイヤーの実際の移動量を取得する。
         * 箱も同じ量だけ移動させる。
         */
        Vec3 currentPosition = player.position();

        if (previousPlayerPosition != null) {
            Vec3 movement = currentPosition.subtract(
                    previousPlayerPosition
            );

            previewPosition = previewPosition.add(movement);
        }

        previousPlayerPosition = currentPosition;
    }

    /**
     * 制御点または新規ジャンパ線を確定する。
     */
    private static void confirmPlacement() {
        if (!active
                || moving
                || targetWire == null
                || targetWire.isRemoved()) {
            return;
        }

        WireEntity wire = targetWire;

        // 新規ジャンパ線の敷設確定
        if (creatingNewWire) {

            if (newWireStartPos == null
                    || newWireEndPos == null
                    || newWireTypeId == null) {
                stop();
                return;
            }

            /*
             * previewPositionは箱の表示位置。
             * 保存時の座標に戻すためYを0.5引く。
             */
            Vec3 storedPosition = previewPosition.add(
                    0.0,
                    -0.5,
                    0.0
            );

            JumperControlPointNetwork.requestCreateJumperWire(
                    newWireStartPos,
                    newWireEndPos,
                    newWireTypeId,
                    storedPosition
            );

            stop();
            return;
        }

        // 既存ジャンパ線の制御点移動
        if (editingIndex >= 0) {

            JumperControlPointNetwork.requestMoveControlPoint(
                    wire.getId(),
                    editingIndex,
                    previewPosition
            );

        } else {

            // 既存ジャンパ線への制御点追加
            if (wire.getJumperControlPoints().size() >= 16) {
                stop();
                return;
            }

            JumperControlPointNetwork.requestAddControlPoint(
                    wire.getId(),
                    previewPosition
            );
        }

        stop();

        Minecraft.getInstance().setScreen(
                new JumperWireEditorScreen(wire)
        );
    }


    /**
     * ワールド上に制御点の箱とジャンパ線の仮プレビューを描画する。
     */
    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (!active
                || event.getStage()
                != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();

        if (poseStack == null) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();

        Vec3 cameraPosition = event.getCamera().getPosition();

        poseStack.pushPose();

        /*
         * ワールド座標をカメラ基準の描画座標に変換する。
         */
        poseStack.translate(
                -cameraPosition.x,
                -cameraPosition.y,
                -cameraPosition.z
        );

        var bufferSource =
                minecraft.renderBuffers().bufferSource();


        PoseStack.Pose pose = poseStack.last();

        /*
         * 右クリックを離している間は、
         * 仮の制御点を通るジャンパ線を描画する。
         */
        if (!moving
                && targetWire != null
                && !targetWire.isRemoved()) {

            /*
             * previewPositionは描画上の箱の中心位置。
             *
             * JumperWireGeometry側で+0.5Yするため、
             * ここでは0.5Y引いて保存時と同じ座標に戻す。
             */
            Vec3 storedPreviewPosition = previewPosition.add(
                    0.0,
                    -0.5,
                    0.0
            );

            /*
             * 既存の制御点と仮の制御点を使用して曲線を生成する。
             * この処理では実際のワイヤーデータは変更しない。
             */
            var previewPath = JumperWireGeometry.getPath(
                    targetWire,
                    storedPreviewPosition,
                    editingIndex
            );

            /*
             * カメラ方向に幅を持たせた四角形としてプレビュー線を描画する。
             */
            VertexConsumer previewConsumer =
                    bufferSource.getBuffer(RenderType.debugQuads());

            org.joml.Vector3f cameraLookVector =
                    event.getCamera().getLookVector();

            Vec3 cameraLook = new Vec3(
                    cameraLookVector.x(),
                    cameraLookVector.y(),
                    cameraLookVector.z()
            );

            double halfWidth = 0.015;

            for (int i = 0; i < previewPath.size() - 1; i++) {

                Vec3 start = previewPath.get(i);
                Vec3 end = previewPath.get(i + 1);

                Vec3 direction = end.subtract(start).normalize();

                Vec3 side = direction.cross(cameraLook);

                if (side.lengthSqr() < 1.0E-6) {
                    side = direction.cross(new Vec3(0, 1, 0));
                }

                if (side.lengthSqr() < 1.0E-6) {
                    continue;
                }

                side = side.normalize().scale(halfWidth);

                Vec3 v1 = start.add(side);
                Vec3 v2 = start.subtract(side);
                Vec3 v3 = end.subtract(side);
                Vec3 v4 = end.add(side);

                previewConsumer.addVertex(pose,
                                (float) v1.x, (float) v1.y, (float) v1.z)
                        .setColor(100, 200, 255, 180);

                previewConsumer.addVertex(pose,
                                (float) v2.x, (float) v2.y, (float) v2.z)
                        .setColor(100, 200, 255, 180);

                previewConsumer.addVertex(pose,
                                (float) v3.x, (float) v3.y, (float) v3.z)
                        .setColor(100, 200, 255, 180);

                previewConsumer.addVertex(pose,
                                (float) v4.x, (float) v4.y, (float) v4.z)
                        .setColor(100, 200, 255, 180);
            }
        }

        // ジャンパ線の四角形描画を先に確定する
        bufferSource.endBatch(RenderType.debugQuads());

        // 箱の描画用バッファを改めて取得する
        VertexConsumer consumer =
                bufferSource.getBuffer(RenderType.lines());

        /*
         * 制御点のプレビュー箱を描画する。
         */
        double halfSize = 0.10;

        AABB box = new AABB(
                previewPosition.x - halfSize,
                previewPosition.y - halfSize,
                previewPosition.z - halfSize,
                previewPosition.x + halfSize,
                previewPosition.y + halfSize,
                previewPosition.z + halfSize
        );

        float red = moving ? 1.0F : 0.2F;
        float green = moving ? 0.5F : 1.0F;
        float blue = 0.1F;

        LevelRenderer.renderLineBox(
                poseStack,
                consumer,
                box,
                red,
                green,
                blue,
                0.9F
        );

        poseStack.popPose();

        /*
         * 線と箱の描画をまとめて確定する。
         */
        bufferSource.endBatch(RenderType.lines());
    }

    /**
     * 視線上にある中継点の箱を検索する。
     * 箱に当たった場合は最も近い制御点を返す。
     */
    public static ControlPointAimTarget findAimTarget(
            Level level,
            Player player
    ) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F).normalize();

        double reach = 6.0;
        Vec3 rayEnd = eye.add(look.scale(reach));

        AABB searchArea = new AABB(eye, rayEnd).inflate(32.0);

        ControlPointAimTarget bestTarget = null;

        List<WireEntity> wires =
                level.getEntitiesOfClass(
                        WireEntity.class,
                        searchArea,
                        wire -> wire.isAlive() && wire.isJumperWire()
                );

        for (WireEntity wire : wires) {
            List<Vec3> points = wire.getJumperControlPoints();

            for (int i = 0; i < points.size(); i++) {

                // 描画位置に合わせる。
                Vec3 position = points.get(i).add(
                        0.0,
                        0.5,
                        0.0
                );

                double halfSize = 0.11;

                AABB box = new AABB(
                        position.x - halfSize,
                        position.y - halfSize,
                        position.z - halfSize,
                        position.x + halfSize,
                        position.y + halfSize,
                        position.z + halfSize
                );

                var hit = box.clip(eye, rayEnd);

                if (hit.isEmpty()) {
                    continue;
                }

                double distance = eye.distanceTo(hit.get());

                if (bestTarget == null
                        || distance < bestTarget.distance()) {

                    bestTarget = new ControlPointAimTarget(
                            wire,
                            i,
                            position,
                            distance
                    );
                }
            }
        }

        return bestTarget;
    }


    public static boolean isActive() {
        return active;
    }

    public static boolean isMoving() {
        return active && moving;
    }

    public static Vec3 getPreviewPosition() {
        return previewPosition;
    }

    public static boolean isEditing(
            WireEntity wire,
            int index
    ) {
        return active
                && editingIndex == index
                && targetWire == wire;
    }
}