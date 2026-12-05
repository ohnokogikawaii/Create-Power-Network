
package com.github.ohnokogikawaii.utility_pole;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

public final class PoleCollisionEvents {

    private PoleCollisionEvents() {
    }

    public static void onUseItemOnBlock(
            UseItemOnBlockEvent event
    ) {
        if (event.getUsePhase()
                != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK) {
            return;
        }

        if (!(event.getItemStack().getItem()
                instanceof BlockItem blockItem)) {
            return;
        }

        Level level = event.getLevel();

        BlockPlaceContext context =
                new BlockPlaceContext(event.getUseOnContext());

        BlockPos pos = context.getClickedPos();

        var state = blockItem.getBlock()
                .getStateForPlacement(context);

        if (state == null) {
            return;
        }

        if (PoleCollisionUtil.intersectsPlacedBlock(
                level,
                pos,
                state
        )) {
            event.cancelWithResult(
                    ItemInteractionResult.FAIL
            );

            if (level.isClientSide
                    && event.getPlayer() != null) {
                event.getPlayer().displayClientMessage(
                        net.minecraft.network.chat.Component.literal(
                                "腕金または取付金具があるため設置できません"
                        ),
                        true
                );
            }
        }
    }

    public static void onBlockPlace(
            BlockEvent.EntityPlaceEvent event
    ) {
        if (!(event.getLevel() instanceof Level level)) {
            return;
        }

        if (level.isClientSide) {
            return;
        }

        // プレイヤーは設置前イベントで検査する
        if (event.getEntity()
                instanceof net.minecraft.world.entity.player.Player) {
            return;
        }

        if (PoleCollisionUtil.intersectsPlacedBlock(
                level,
                event.getPos(),
                event.getPlacedBlock()
        )) {
            event.setCanceled(true);
        }
    }
}
