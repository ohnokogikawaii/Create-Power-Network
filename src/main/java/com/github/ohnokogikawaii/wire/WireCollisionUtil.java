
package com.github.ohnokogikawaii.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class WireCollisionUtil {

    private static final double MAX_SAMPLE_STEP = 0.025;
    private static final double DEFAULT_RADIUS = 0.0125;

    private WireCollisionUtil() {
    }

    public static boolean canPlaceWire(Level level, WireEntity wire) {
        if (level == null || wire == null) {
            return false;
        }

        List<Vec3> path = WireCutterItem.getAimPath(wire);

        if (path.size() < 2) {
            return false;
        }

        return canPlacePath(
                level,
                path,
                getWireRadius(wire),
                getIgnoredPositions(wire)
        );
    }

    /**
     * ジャンパ線の仮経路が障害物と衝突しないか確認する。
     *
     * 制御点の追加・移動・並べ替え前の検証に使用する。
     */
    public static boolean canPlaceJumperPath(
            Level level,
            WireEntity wire,
            List<Vec3> path
    ) {
        if (level == null
                || wire == null
                || !wire.isJumperWire()
                || path == null
                || path.size() < 2) {
            return false;
        }

        return canPlacePath(
                level,
                path,
                getWireRadius(wire),
                getIgnoredPositions(wire)
        );
    }

    public static boolean canPlacePath(
            Level level,
            List<Vec3> path,
            double radius,
            Set<BlockPos> ignoredPositions
    ) {
        if (level == null || path == null || path.size() < 2) {
            return false;
        }

        double safeRadius = Double.isFinite(radius)
                ? Math.max(0.001, radius)
                : DEFAULT_RADIUS;

        double step = Math.min(MAX_SAMPLE_STEP, safeRadius);

        for (int i = 0; i < path.size() - 1; i++) {
            Vec3 start = path.get(i);
            Vec3 end = path.get(i + 1);

            double length = start.distanceTo(end);
            int samples = Math.max(
                    1,
                    (int) Math.ceil(length / step)
            );

            for (int sample = 0; sample <= samples; sample++) {
                Vec3 point = start.lerp(
                        end,
                        (double) sample / samples
                );

                AABB cableBounds = around(point, safeRadius);

                int minX = Mth.floor(cableBounds.minX);
                int minY = Mth.floor(cableBounds.minY);
                int minZ = Mth.floor(cableBounds.minZ);
                int maxX = Mth.floor(cableBounds.maxX);
                int maxY = Mth.floor(cableBounds.maxY);
                int maxZ = Mth.floor(cableBounds.maxZ);

                for (BlockPos pos : BlockPos.betweenClosed(
                        minX, minY, minZ,
                        maxX, maxY, maxZ
                )) {
                    if (ignoredPositions != null
                            && ignoredPositions.contains(pos)) {
                        continue;
                    }

                    if (!level.hasChunkAt(pos)) {
                        return false;
                    }

                    BlockState state = level.getBlockState(pos);

                    VoxelShape collision = state.getCollisionShape(
                            level,
                            pos,
                            CollisionContext.empty()
                    );

                    if (intersectsShape(
                            cableBounds,
                            collision,
                            pos
                    )) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    public static boolean intersectsBlock(
            Level level,
            BlockPos pos,
            BlockState state,
            WireEntity wire
    ) {
        if (level == null || pos == null
                || state == null || wire == null) {
            return false;
        }

        if (getIgnoredPositions(wire).contains(pos)) {
            return false;
        }

        VoxelShape collision = state.getCollisionShape(
                level,
                pos,
                CollisionContext.empty()
        );

        if (collision.isEmpty()) {
            return false;
        }

        List<Vec3> path = WireCutterItem.getAimPath(wire);

        if (path.size() < 2) {
            return false;
        }

        double radius = getWireRadius(wire);
        double step = Math.min(MAX_SAMPLE_STEP, radius);

        for (int i = 0; i < path.size() - 1; i++) {
            Vec3 start = path.get(i);
            Vec3 end = path.get(i + 1);

            int samples = Math.max(
                    1,
                    (int) Math.ceil(
                            start.distanceTo(end) / step
                    )
            );

            for (int sample = 0; sample <= samples; sample++) {
                Vec3 point = start.lerp(
                        end,
                        (double) sample / samples
                );

                if (intersectsShape(
                        around(point, radius),
                        collision,
                        pos
                )) {
                    return true;
                }
            }
        }

        return false;
    }

    public static Set<BlockPos> getIgnoredPositions(
            WireEntity wire
    ) {
        Set<BlockPos> ignored = new HashSet<>();

        ignored.add(wire.getEndpointA().immutable());
        ignored.add(wire.getEndpointB().immutable());

        for (WireEntity.SupportPoint support
                : wire.getSupportPoints()) {
            ignored.add(support.insulatorPos().immutable());
        }

        return ignored;
    }

    private static double getWireRadius(WireEntity wire) {
        WireType type = wire.getWireType();

        if (type == null) {
            return DEFAULT_RADIUS;
        }

        double thickness = type.getRenderThickness();

        if (!Double.isFinite(thickness) || thickness <= 0.0) {
            return DEFAULT_RADIUS;
        }

        return Math.max(0.001, thickness * 0.5);
    }

    private static AABB around(
            Vec3 point,
            double radius
    ) {
        return new AABB(
                point.x - radius,
                point.y - radius,
                point.z - radius,
                point.x + radius,
                point.y + radius,
                point.z + radius
        );
    }

    private static boolean intersectsShape(
            AABB cableBounds,
            VoxelShape shape,
            BlockPos pos
    ) {
        if (shape.isEmpty()) {
            return false;
        }

        for (AABB localBox : shape.toAabbs()) {
            AABB worldBox = localBox.move(
                    pos.getX(),
                    pos.getY(),
                    pos.getZ()
            );

            if (cableBounds.intersects(worldBox)) {
                return true;
            }
        }

        return false;
    }
}
