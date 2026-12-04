
package com.github.ohnokogikawaii.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.List;

public final class WireCollisionEvents {

    /*
     * WireEntityの位置は基本的に両端点の中間にある。
     * 通常の最大電線長を考慮して、設置位置から
     * 周囲64ブロック以内のWireEntityを検索する。
     */
    private static final double SEARCH_RADIUS = 64.0;

    private WireCollisionEvents() {
    }

    /**
     * ブロック設置時に既存の電線との衝突を確認する。
     */
    public static void onBlockPlace(
            BlockEvent.EntityPlaceEvent event
    ) {
        if (!(event.getLevel() instanceof Level level)) {
            return;
        }

        // サーバー側だけで判定する。
        if (level.isClientSide()) {
            return;
        }

        BlockPos placedPos = event.getPos();

        // 設置されたブロックの衝突形状を取得する。
        var placedState = level.getBlockState(placedPos);

        // 衝突形状がないブロックは対象外。
        if (placedState.getCollisionShape(
                level,
                placedPos
        ).isEmpty()) {
            return;
        }

        // 電線の中間地点を検索範囲に含める。
        AABB searchArea = new AABB(placedPos)
                .inflate(SEARCH_RADIUS);

        List<WireEntity> wires =
                level.getEntitiesOfClass(
                        WireEntity.class,
                        searchArea
                );

        for (WireEntity wire : wires) {

            if (wire == null || !wire.isAlive()) {
                continue;
            }

            // 電線の実際の経路と設置ブロックの衝突を確認。
            if (WireCollisionUtil.intersectsBlock(
                    level,
                    placedPos,
                    placedState,
                    wire
            )) {
                // 衝突する場合は設置をキャンセルする。
                event.setCanceled(true);
                return;
            }
        }
    }
}
