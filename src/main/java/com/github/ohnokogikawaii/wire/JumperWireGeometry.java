
package com.github.ohnokogikawaii.wire;

import com.github.ohnokogikawaii.insulator.StrainInsulatorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * ジャンパ線の描画・当たり判定で共通使用する曲線生成クラス。
 *
 * 始点・制御点・終点を通るCatmull-Romスプラインを生成する。
 * 座標はワールド座標で扱う。
 */
public final class JumperWireGeometry {

    private static final int SAMPLES_PER_BLOCK = 16;
    private static final int MIN_SAMPLES = 8;
    private static final int MAX_SAMPLES = 128;

    private JumperWireGeometry() {
    }

    /**
     * 登録済みの制御点を使用してジャンパ線の曲線を生成する。
     */
    public static List<Vec3> getPath(WireEntity wire) {
        return getPath(wire, null);
    }

    /**
     * 登録済みの制御点に仮の制御点を追加して曲線を生成する。
     */
    public static List<Vec3> getPath(
            WireEntity wire,
            Vec3 additionalControlPoint
    ) {
        return getPath(wire, additionalControlPoint, -1);
    }

    /**
     * 制御点の移動プレビュー用。
     *
     * replaceIndexが0以上の場合、その番号の制御点を
     * additionalControlPointに置き換えて曲線を生成する。
     *
     * replaceIndexが-1の場合は末尾に追加する。
     */
    public static List<Vec3> getPath(
            WireEntity wire,
            Vec3 additionalControlPoint,
            int replaceIndex
    ) {
        if (wire == null || !wire.isJumperWire()) {
            return List.of();
        }

        Vec3 endpointA = wire.getEndpointAWorldPosition();
        Vec3 endpointB = wire.getEndpointBWorldPosition();

        Vec3 leadA = endpointA.add(
                getLeadOffset(wire, true)
        );

        Vec3 leadB = endpointB.add(
                getLeadOffset(wire, false)
        );

        List<Vec3> result = new ArrayList<>();
        appendStraightSegment(result, endpointA, leadA);

        List<Vec3> anchors = new ArrayList<>();
        anchors.add(leadA);

        List<Vec3> controlPoints = wire.getJumperControlPoints();

        for (int i = 0; i < controlPoints.size(); i++) {
            Vec3 point;

            if (i == replaceIndex && additionalControlPoint != null) {
                point = additionalControlPoint;
            } else {
                point = controlPoints.get(i);
            }

            anchors.add(point.add(0.0, 0.5, 0.0));
        }

        // 追加モードの場合だけ末尾に仮の制御点を追加する。
        if (replaceIndex < 0 && additionalControlPoint != null) {
            anchors.add(additionalControlPoint.add(0.0, 0.5, 0.0));
        }

        anchors.add(leadB);

        for (int i = 0; i < anchors.size() - 1; i++) {
            Vec3 p0 = anchors.get(Math.max(0, i - 1));
            Vec3 p1 = anchors.get(i);
            Vec3 p2 = anchors.get(i + 1);
            Vec3 p3 = anchors.get(
                    Math.min(anchors.size() - 1, i + 2)
            );

            double distance = p1.distanceTo(p2);

            int samples = Math.max(
                    MIN_SAMPLES,
                    Math.min(
                            MAX_SAMPLES,
                            (int) Math.ceil(
                                    distance * SAMPLES_PER_BLOCK
                            )
                    )
            );

            for (int j = 1; j <= samples; j++) {
                double t = (double) j / samples;
                result.add(catmullRom(p0, p1, p2, p3, t));
            }
        }

        appendStraightSegment(result, leadB, endpointB);

        return List.copyOf(result);
    }

    private static Vec3 getLeadOffset(
            WireEntity wire,
            boolean endpointA
    ) {
        BlockPos pos = endpointA
                ? wire.getEndpointA()
                : wire.getEndpointB();

        BlockState state = wire.level().getBlockState(pos);

        if (!(state.getBlock() instanceof StrainInsulatorBlock)
                || !state.hasProperty(StrainInsulatorBlock.FACING)) {
            return new Vec3(0.0, 0.0, 0.1);
        }

        Direction facing = state.getValue(
                StrainInsulatorBlock.FACING
        );

        return switch (facing) {
            case NORTH -> new Vec3(0.0, 0.0, 0.1);
            case SOUTH -> new Vec3(0.0, 0.0, -0.1);
            case EAST -> new Vec3(-0.1, 0.0, 0.0);
            case WEST -> new Vec3(0.1, 0.0, 0.0);
            default -> new Vec3(0.0, 0.0, 0.1);
        };
    }

    private static void appendStraightSegment(
            List<Vec3> result,
            Vec3 start,
            Vec3 end
    ) {
        int samples = Math.max(
                2,
                (int) Math.ceil(
                        start.distanceTo(end) * SAMPLES_PER_BLOCK
                )
        );

        if (result.isEmpty()) {
            result.add(start);
        }

        for (int i = 1; i <= samples; i++) {
            double t = (double) i / samples;

            result.add(
                    start.add(
                            end.subtract(start).scale(t)
                    )
            );
        }
    }


    /**
     * Catmull-Romスプライン上の座標を計算する。
     */
    private static Vec3 catmullRom(
            Vec3 p0,
            Vec3 p1,
            Vec3 p2,
            Vec3 p3,
            double t
    ) {
        double t2 = t * t;
        double t3 = t2 * t;

        double x = calculateCoordinate(
                p0.x, p1.x, p2.x, p3.x, t, t2, t3
        );

        double y = calculateCoordinate(
                p0.y, p1.y, p2.y, p3.y, t, t2, t3
        );

        double z = calculateCoordinate(
                p0.z, p1.z, p2.z, p3.z, t, t2, t3
        );

        return new Vec3(x, y, z);
    }

    private static double calculateCoordinate(
            double p0,
            double p1,
            double p2,
            double p3,
            double t,
            double t2,
            double t3
    ) {
        return 0.5 * (
                2.0 * p1
                        + (-p0 + p2) * t
                        + (2.0 * p0 - 5.0 * p1
                        + 4.0 * p2 - p3) * t2
                        + (-p0 + 3.0 * p1
                        - 3.0 * p2 + p3) * t3
        );
    }
}
