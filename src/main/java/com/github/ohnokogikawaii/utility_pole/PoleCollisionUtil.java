
package com.github.ohnokogikawaii.utility_pole;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class PoleCollisionUtil {

    private static final double BAND_HEIGHT = 0.25;
    private static final double BAND_THICKNESS = 0.04;
    private static final double BAND_Y_OFFSET = 0.375;

    private static final double ARM_LENGTH = 3.0;
    private static final double ARM_THICKNESS = 0.12;

    private static final int ARM_SEGMENTS = 30;

    private PoleCollisionUtil() {
    }

    /**
     * 指定範囲と重なる電柱設備の衝突形状を取得する。
     */
    public static List<VoxelShape> getCollisionShapes(
            Level level,
            AABB query
    ) {
        List<VoxelShape> result = new ArrayList<>();

        if (level == null || query == null) {
            return result;
        }

        /*
         * 電柱の高さは最大20ブロック。
         * 腕金の最大張り出しも考慮して検索範囲を拡張する。
         */
        AABB search = query.inflate(
                3.0,
                PoleBlockEntity.MAX_ABOVE_GROUND_HEIGHT + 1.0,
                3.0
        );

        int minChunkX = Math.floorDiv(
                (int) Math.floor(search.minX), 16
        );
        int maxChunkX = Math.floorDiv(
                (int) Math.floor(search.maxX), 16
        );
        int minChunkZ = Math.floorDiv(
                (int) Math.floor(search.minZ), 16
        );
        int maxChunkZ = Math.floorDiv(
                (int) Math.floor(search.maxZ), 16
        );

        /*
         * ロード済みチャンク内のBlockEntityだけを検索する。
         * 未ロードチャンクを新たにロードしない。
         */
        for (int chunkX = minChunkX;
             chunkX <= maxChunkX;
             chunkX++) {

            for (int chunkZ = minChunkZ;
                 chunkZ <= maxChunkZ;
                 chunkZ++) {

                BlockPos chunkPos = new BlockPos(
                        chunkX << 4,
                        (int) Math.floor(query.minY),
                        chunkZ << 4
                );

                if (!level.hasChunkAt(chunkPos)) {
                    continue;
                }

                var chunk = level.getChunkAt(chunkPos);

                for (var blockEntity :
                        chunk.getBlockEntities().values()) {

                    if (!(blockEntity instanceof PoleBlockEntity pole)) {
                        continue;
                    }

                    if (!pole.getBlockPos().closerToCenterThan(
                            query.getCenter(),
                            32.0
                    )) {
                        continue;
                    }

                    addPoleShapes(
                            pole,
                            query,
                            result
                    );
                }
            }
        }

        return result;
    }

    private static void addPoleShapes(
            PoleBlockEntity pole,
            AABB query,
            List<VoxelShape> result
    ) {
        BlockPos origin = pole.getBlockPos();

        // 取付金具
        for (int offset : pole.getMountingBandOffsets()) {

            double y = origin.getY()
                    + offset
                    + BAND_Y_OFFSET;

            // 前面
            addIfIntersects(
                    query,
                    result,
                    new AABB(
                            origin.getX(),
                            y,
                            origin.getZ() - BAND_THICKNESS,
                            origin.getX() + 1.0,
                            y + BAND_HEIGHT,
                            origin.getZ()
                    )
            );

            // 右面
            addIfIntersects(
                    query,
                    result,
                    new AABB(
                            origin.getX() + 1.0,
                            y,
                            origin.getZ(),
                            origin.getX() + 1.0 + BAND_THICKNESS,
                            y + BAND_HEIGHT,
                            origin.getZ() + 1.0
                    )
            );

            // 背面
            addIfIntersects(
                    query,
                    result,
                    new AABB(
                            origin.getX(),
                            y,
                            origin.getZ() + 1.0,
                            origin.getX() + 1.0,
                            y + BAND_HEIGHT,
                            origin.getZ() + 1.0 + BAND_THICKNESS
                    )
            );

            // 左面
            addIfIntersects(
                    query,
                    result,
                    new AABB(
                            origin.getX() - BAND_THICKNESS,
                            y,
                            origin.getZ(),
                            origin.getX(),
                            y + BAND_HEIGHT,
                            origin.getZ() + 1.0
                    )
            );
        }

        // 腕金
        for (PoleBlockEntity.PoleCrossarm arm :
                pole.getCrossarms()) {

            addCrossarmShapes(
                    origin,
                    arm,
                    query,
                    result
            );
        }
    }

    private static void addCrossarmShapes(
            BlockPos origin,
            PoleBlockEntity.PoleCrossarm arm,
            AABB query,
            List<VoxelShape> result
    ) {
        double radians = Math.toRadians(
                arm.rotationAngle()
        );

        double cos = Math.cos(radians);
        double sin = Math.sin(radians);

        double centerX = origin.getX() + 0.5;
        double centerY = origin.getY()
                + arm.relativeY()
                + 0.5;
        double centerZ = origin.getZ() + 0.5;

        /*
         * レンダラーと同じ変換:
         * 中心移動 → 回転 → スライド → 腕金位置
         */
        double localCenterX =
                arm.slideOffset();

        double localCenterZ = -0.5;

        double halfLength = ARM_LENGTH / 2.0;
        double halfThickness = ARM_THICKNESS / 2.0;

        for (int i = 0; i < ARM_SEGMENTS; i++) {

            double startX =
                    -halfLength
                            + ARM_LENGTH * i / ARM_SEGMENTS;

            double endX =
                    -halfLength
                            + ARM_LENGTH * (i + 1) / ARM_SEGMENTS;

            double x1 = localCenterX + startX;
            double x2 = localCenterX + endX;

            double z = localCenterZ;

            Vec3 p1 = rotatePoint(
                    centerX,
                    centerZ,
                    x1,
                    z,
                    cos,
                    sin
            );

            Vec3 p2 = rotatePoint(
                    centerX,
                    centerZ,
                    x2,
                    z,
                    cos,
                    sin
            );

            /*
             * 回転後の各区間を軸平行の箱に変換する。
             * 分割数を増やして曲がり角の誤差を小さくする。
             */
            double expansion =
                    halfThickness * (
                            Math.abs(cos) + Math.abs(sin)
                    );

            AABB box = new AABB(
                    Math.min(p1.x, p2.x) - expansion,
                    centerY - halfThickness,
                    Math.min(p1.z, p2.z) - expansion,
                    Math.max(p1.x, p2.x) + expansion,
                    centerY + halfThickness,
                    Math.max(p1.z, p2.z) + expansion
            );

            addIfIntersects(query, result, box);
        }
    }

    private static Vec3 rotatePoint(
            double centerX,
            double centerZ,
            double localX,
            double localZ,
            double cos,
            double sin
    ) {
        double rotatedX =
                localX * cos + localZ * sin;

        double rotatedZ =
                -localX * sin + localZ * cos;

        return new Vec3(
                centerX + rotatedX,
                0.0,
                centerZ + rotatedZ
        );
    }

    private static void addIfIntersects(
            AABB query,
            List<VoxelShape> result,
            AABB box
    ) {
        if (!query.intersects(box)) {
            return;
        }

        result.add(Shapes.create(box));
    }

    /**
     * 設置予定ブロックと電柱設備の衝突を確認する。
     */
    public static boolean intersectsPlacedBlock(
            Level level,
            BlockPos pos,
            BlockState state
    ) {
        if (level == null || pos == null || state == null) {
            return false;
        }

        VoxelShape placedShape = state.getCollisionShape(
                level,
                pos,
                CollisionContext.empty()
        );

        if (placedShape.isEmpty()) {
            return false;
        }

        AABB query = new AABB(pos);

        List<VoxelShape> equipmentShapes =
                getCollisionShapes(level, query);

        VoxelShape worldPlacedShape =
                placedShape.move(
                        pos.getX(),
                        pos.getY(),
                        pos.getZ()
                );

        for (VoxelShape equipment : equipmentShapes) {

            if (Shapes.joinIsNotEmpty(
                    worldPlacedShape,
                    equipment,
                    BooleanOp.AND
            )) {
                return true;
            }
        }

        return false;
    }
}
