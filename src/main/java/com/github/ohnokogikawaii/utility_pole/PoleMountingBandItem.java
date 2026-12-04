package com.github.ohnokogikawaii.utility_pole;

import com.github.ohnokogikawaii.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public class PoleMountingBandItem extends Item {

    public PoleMountingBandItem(Properties properties) {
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

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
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

        // スニーク中は金具を撤去する
        if (context.getPlayer() != null
                && context.getPlayer().isShiftKeyDown()) {

            if (!pole.removeMountingBand(relativeY)) {
                return InteractionResult.FAIL;
            }

            return InteractionResult.SUCCESS;
        }

        // 通常使用時は金具を設置する
        if (!pole.addMountingBand(relativeY)) {
            return InteractionResult.FAIL;
        }

        if (context.getPlayer() == null
                || !context.getPlayer().getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }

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

            BlockEntity entity =
                    level.getBlockEntity(searchPos);

            if (entity instanceof PoleBlockEntity pole) {
                return pole;
            }
        }

        return null;
    }
}