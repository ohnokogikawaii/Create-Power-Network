
package com.github.ohnokogikawaii.utility_pole;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class CrossarmInsulatorUtil {

    private static final double CROSSARM_BASE_OFFSET = 0.09;
    private static final double HIT_DISTANCE = 0.28;

    private CrossarmInsulatorUtil() {
    }

    public record Hit(
            BlockPos polePos,
            int insulatorIndex,
            Vec3 position,
            double distanceToRay,
            double distanceAlongRay
    ) {
    }

    /**
     * 腕金上の耐張碍子の接続位置を取得する。
     *
     * PoleMountingBandRenderer と同じ変換順序を使用する。
     */
    public static Vec3 getConnectionPosition(
            PoleBlockEntity pole,
            int insulatorIndex
    ) {
        if (pole == null
                || insulatorIndex < 0
                || insulatorIndex >= pole.getCrossarmInsulators().size()) {
            return null;
        }

        PoleBlockEntity.CrossarmInsulator insulator =
                pole.getCrossarmInsulators().get(insulatorIndex);

        if (insulator.type()
                != PoleBlockEntity.CrossarmInsulatorType.STRAIN) {
            return null;
        }

        int crossarmIndex = insulator.crossarmIndex();

        if (crossarmIndex < 0
                || crossarmIndex >= pole.getCrossarms().size()) {
            return null;
        }

        PoleBlockEntity.PoleCrossarm crossarm =
                pole.getCrossarms().get(crossarmIndex);

        float sideZ =
                insulator.mountingFace().getAxisDirection()
                        == net.minecraft.core.Direction.AxisDirection.NEGATIVE
                        ? -0.06F
                        : 0.06F;

        /*
         * レンダラーと同じ変換:
         *
         * 1. 電柱中心へ移動
         * 2. 腕金を回転
         * 3. 腕金をスライド
         * 4. 碍子の取付位置へ移動
         * 5. 碍子を下向きに回転
         * 6. 接続部を軸に水平反転
         */
        Matrix4f transform = new Matrix4f()
                .translate(
                        0.5F,
                        crossarm.relativeY() + 0.5F,
                        0.5F
                )
                .rotateY(
                        (float) Math.toRadians(
                                crossarm.rotationAngle()
                        )
                )
                .translate(
                        crossarm.slideOffset(),
                        0.0F,
                        (float) (-0.5F - CROSSARM_BASE_OFFSET)
                )
                .translate(
                        insulator.longitudinalOffset() - 0.5F,
                        0.0F,
                        sideZ - 0.4375F
                )
                .rotateX((float) Math.PI / 2.0F)
                .translate(0.5F, 0.0F, 0.4375F)
                .rotateY((float) Math.PI)
                .translate(-0.5F, 0.0F, -0.4375F);

        /*
         * StrainInsulatorBlock.getConnectionPoints() と同じ
         * ローカル接続座標を使用する。
         */
        Vector3f localPosition = new Vector3f(
                8.0F / 16.0F,
                7.0F / 16.0F,
                0.625F / 16.0F
        );

        transform.transformPosition(localPosition);

        BlockPos origin = pole.getBlockPos();

        return new Vec3(
                origin.getX() + localPosition.x,
                origin.getY() + localPosition.y,
                origin.getZ() + localPosition.z
        );
    }

    /**
     * プレイヤーの視線上にある腕金用耐張碍子を検索する。
     *
     * 未ロードチャンクは読み込まない。
     */
    public static Hit findHit(
            Level level,
            Vec3 eyePosition,
            Vec3 lookDirection,
            double reach
    ) {
        if (level == null
                || eyePosition == null
                || lookDirection == null
                || reach <= 0.0) {
            return null;
        }

        Vec3 direction = lookDirection.normalize();

        Vec3 rayEnd = eyePosition.add(
                direction.scale(reach)
        );

        AABB search = new AABB(
                eyePosition,
                rayEnd
        ).inflate(
                3.0,
                PoleBlockEntity.MAX_ABOVE_GROUND_HEIGHT + 1.0,
                3.0
        );

        int minChunkX = Math.floorDiv(
                (int) Math.floor(search.minX),
                16
        );

        int maxChunkX = Math.floorDiv(
                (int) Math.floor(search.maxX),
                16
        );

        int minChunkZ = Math.floorDiv(
                (int) Math.floor(search.minZ),
                16
        );

        int maxChunkZ = Math.floorDiv(
                (int) Math.floor(search.maxZ),
                16
        );

        Hit bestHit = null;

        for (int chunkX = minChunkX;
             chunkX <= maxChunkX;
             chunkX++) {

            for (int chunkZ = minChunkZ;
                 chunkZ <= maxChunkZ;
                 chunkZ++) {

                BlockPos chunkPos = new BlockPos(
                        chunkX << 4,
                        (int) Math.floor(eyePosition.y),
                        chunkZ << 4
                );

                if (!level.hasChunkAt(chunkPos)) {
                    continue;
                }

                var chunk = level.getChunkAt(chunkPos);

                for (BlockEntity blockEntity :
                        chunk.getBlockEntities().values()) {

                    if (!(blockEntity instanceof PoleBlockEntity pole)) {
                        continue;
                    }

                    if (!pole.getBlockPos().closerToCenterThan(
                            search.getCenter(),
                            32.0
                    )) {
                        continue;
                    }

                    for (int i = 0;
                         i < pole.getCrossarmInsulators().size();
                         i++) {

                        Vec3 connectionPosition =
                                getConnectionPosition(pole, i);

                        if (connectionPosition == null) {
                            continue;
                        }

                        Vec3 fromEye =
                                connectionPosition.subtract(eyePosition);

                        double along =
                                fromEye.dot(direction);

                        if (along < 0.0 || along > reach) {
                            continue;
                        }

                        Vec3 closestPoint =
                                eyePosition.add(
                                        direction.scale(along)
                                );

                        double distance =
                                connectionPosition.distanceTo(closestPoint);

                        if (distance > HIT_DISTANCE) {
                            continue;
                        }

                        if (bestHit == null
                                || along < bestHit.distanceAlongRay()) {

                            bestHit = new Hit(
                                    pole.getBlockPos().immutable(),
                                    i,
                                    connectionPosition,
                                    distance,
                                    along
                            );
                        }
                    }
                }
            }
        }

        return bestHit;
    }


    /**
     * 指定された電柱・座標が、現在設置されている
     * 腕金用耐張碍子の接続位置か確認する。
     */
    public static boolean isCrossarmStrainEndpoint(
            Level level,
            BlockPos polePos,
            Vec3 endpointPosition
    ) {
        if (level == null
                || polePos == null
                || endpointPosition == null
                || !level.hasChunkAt(polePos)) {
            return false;
        }

        if (!(level.getBlockEntity(polePos)
                instanceof PoleBlockEntity pole)) {
            return false;
        }

        for (int i = 0;
             i < pole.getCrossarmInsulators().size();
             i++) {

            Vec3 installedPosition =
                    getConnectionPosition(pole, i);

            if (installedPosition != null
                    && installedPosition.distanceToSqr(
                    endpointPosition
            ) < 0.0004) {
                return true;
            }
        }

        return false;
    }

    /**
     * 指定された接続位置に、既存の電線があるか確認する。
     * 腕金用耐張碍子は1個につき引き留め電線1本とする。
     */
    public static boolean hasWireAtEndpoint(
            Level level,
            Vec3 endpointPosition
    ) {
        if (level == null || endpointPosition == null) {
            return false;
        }

        AABB search = new AABB(
                endpointPosition,
                endpointPosition
        ).inflate(0.2);

        return !level.getEntitiesOfClass(
                com.github.ohnokogikawaii.wire.WireEntity.class,
                search,
                wire -> wire.isAlive()
                        && (
                        wire.getEndpointAWorldPosition()
                                .distanceToSqr(endpointPosition) < 0.0004
                                || wire.getEndpointBWorldPosition()
                                .distanceToSqr(endpointPosition) < 0.0004
                )
        ).isEmpty();
    }

}
