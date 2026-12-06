
package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.network.PoleNetwork;
import com.github.ohnokogikawaii.utility_pole.PoleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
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

    private static float longitudinalOffset;
    private static Direction mountingFace = Direction.UP;

    private static long firstClickTime;

    private static final float MOVE_SENSITIVITY = 0.01F;
    private static final float MAX_OFFSET = 1.4F;
    private static final long DOUBLE_CLICK_INTERVAL = 350L;

    private PoleInsulatorPlacement() {
    }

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

    public static void applyMouseDelta(double deltaX) {
        if (!active || pending) {
            return;
        }

        longitudinalOffset += (float) deltaX * MOVE_SENSITIVITY;

        longitudinalOffset = Math.max(
                -MAX_OFFSET,
                Math.min(MAX_OFFSET, longitudinalOffset)
        );
    }

    /**
     * 視線と腕金の交差を調べる。
     * 腕金は電柱のブロックではなく描画上の構造物なので、
     * 通常のブロックレイ判定は使用しない。
     */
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

            nearestDistance = distance;
            nearestIndex = i;

            nearestOffset = (float) Math.max(
                    -MAX_OFFSET,
                    Math.min(MAX_OFFSET, localX)
            );

            double localZ =
                    localStart.z + direction.z * t;

            nearestFace = localZ < -0.59
                    ? Direction.NORTH
                    : Direction.SOUTH;
        }

        if (nearestIndex < 0) {
            crossarmIndex = -1;
            return false;
        }

        if (!strain) {
            mountingFace = Direction.UP;
        } else {
            mountingFace = nearestFace;
        }

        crossarmIndex = nearestIndex;
        longitudinalOffset = nearestOffset;

        return true;
    }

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
                        + 0.59;

        return new Vec3(
                x,
                worldRelative.y,
                z
        );
    }

    /**
     * 腕金のローカルAABBとの線分交差。
     */
    private static double[] intersectArm(
            Vec3 origin,
            Vec3 direction
    ) {
        double tMin = 0.0;
        double tMax = 1.0;

        double[] min = {
                -1.5,
                -0.06,
                -0.65 + 0.59
        };

        double[] max = {
                1.5,
                0.06,
                -0.53 + 0.59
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

    public static void stop() {
        active = false;
        pending = false;
        strain = false;

        polePos = null;
        crossarmIndex = -1;

        longitudinalOffset = 0.0F;
        mountingFace = Direction.UP;

        firstClickTime = 0L;
    }
}
