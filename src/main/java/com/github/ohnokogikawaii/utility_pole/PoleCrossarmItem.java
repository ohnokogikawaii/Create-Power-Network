package com.github.ohnokogikawaii.utility_pole;

import com.github.ohnokogikawaii.client.PoleCrossarmPlacement;
import com.github.ohnokogikawaii.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public class PoleCrossarmItem extends Item {

    public PoleCrossarmItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();

        boolean isPole =
                level.getBlockState(clickedPos)
                        .is(ModBlocks.UTILITY_POLE_CONTROLLER.get())
                        || level.getBlockState(clickedPos)
                        .is(ModBlocks.UTILITY_POLE_SEGMENT.get());

        if (!isPole) {
            return InteractionResult.PASS;
        }

        PoleBlockEntity pole = findPole(level, clickedPos);

        if (pole == null) {
            return InteractionResult.FAIL;
        }

        int relativeY =
                clickedPos.getY() - pole.getBlockPos().getY();

        if (relativeY < 0
                || relativeY >= pole.getAboveGroundHeight()) {
            return InteractionResult.FAIL;
        }

        if (!pole.hasMountingBand(relativeY)) {
            return InteractionResult.FAIL;
        }

        if (level.isClientSide) {
            boolean started = PoleCrossarmPlacement.start(
                    pole.getBlockPos(),
                    relativeY
            );

            return started
                    ? InteractionResult.SUCCESS
                    : InteractionResult.FAIL;
        }

        // アイテム消費と設置保存は確定時のサーバー処理で行う
        return InteractionResult.SUCCESS;
    }

    private PoleBlockEntity findPole(
            Level level,
            BlockPos clickedPos
    ) {
        for (int i = 0;
             i <= PoleBlockEntity.MAX_ABOVE_GROUND_HEIGHT;
             i++) {

            BlockPos searchPos = clickedPos.below(i);

            BlockEntity entity = level.getBlockEntity(searchPos);

            if (entity instanceof PoleBlockEntity pole) {
                return pole;
            }
        }

        return null;
    }
}