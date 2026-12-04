package com.github.ohnokogikawaii.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.List;

public final class WireCollisionEvents {

    private static final double SEARCH_RADIUS = 64.0;

    private WireCollisionEvents() {
    }

    /**
     * プレイヤーがブロックを設置する前に、
     * ワイヤーとの衝突を確認する。
     */
    public static void onUseItemOnBlock(
            UseItemOnBlockEvent event
    ) {
        // ブロック設置処理の段階だけを対象にする。
        if (event.getUsePhase()
                != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK) {
            return;
        }

        // ブロックアイテム以外は対象外。
        if (!(event.getItemStack().getItem()
                instanceof BlockItem blockItem)) {
            return;
        }

        Level level = event.getLevel();

        // 設置先と向きを含む配置コンテキストを取得。
        BlockPlaceContext context =
                new BlockPlaceContext(event.getUseOnContext());

        BlockPos placedPos = context.getClickedPos();

        // 実際に設置されるブロック状態を取得。
        var placedState =
                blockItem.getBlock().getStateForPlacement(context);

        if (placedState == null) {
            return;
        }

        // 衝突形状がないブロックは対象外。
        if (placedState.getCollisionShape(
                level,
                placedPos
        ).isEmpty()) {
            return;
        }

        // ワイヤーが存在する可能性のある範囲を検索。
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

            // 設置予定ブロックとワイヤーの衝突を確認。
            if (WireCollisionUtil.intersectsBlock(
                    level,
                    placedPos,
                    placedState,
                    wire
            )) {

                // 設置処理そのものをキャンセルする。
                event.cancelWithResult(
                        ItemInteractionResult.FAIL
                );

                // クライアント側でメッセージを表示。
                if (level.isClientSide()
                        && event.getPlayer() != null) {
                    event.getPlayer().displayClientMessage(
                            net.minecraft.network.chat.Component.literal(
                                    "ワイヤーがあるため設置できません"
                            ),
                            true
                    );
                }

                return;
            }
        }
    }

    /**
     * プレイヤー以外によるブロック設置の保護。
     * プレイヤーの通常設置は事前判定で処理する。
     */
    public static void onBlockPlace(
            BlockEvent.EntityPlaceEvent event
    ) {
        if (!(event.getLevel() instanceof Level level)) {
            return;
        }

        if (level.isClientSide()) {
            return;
        }

        // プレイヤーの設置は事前判定側で処理済み。
        if (event.getEntity() instanceof Player) {
            return;
        }

        BlockPos placedPos = event.getPos();
        var placedState = event.getPlacedBlock();

        if (placedState.getCollisionShape(
                level,
                placedPos
        ).isEmpty()) {
            return;
        }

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

            if (WireCollisionUtil.intersectsBlock(
                    level,
                    placedPos,
                    placedState,
                    wire
            )) {
                event.setCanceled(true);
                return;
            }
        }
    }
}