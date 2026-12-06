
package com.github.ohnokogikawaii.utility_pole;

import com.github.ohnokogikawaii.client.PoleInsulatorPlacement;
import com.github.ohnokogikawaii.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

public class PoleInsulatorItem extends BlockItem {

    private final boolean strain;

    public PoleInsulatorItem(
            Block block,
            Properties properties,
            boolean strain
    ) {
        super(block, properties);
        this.strain = strain;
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
            return super.useOn(context);
        }

        PoleBlockEntity pole = findPole(level, clickedPos);

        if (pole == null) {
            return InteractionResult.FAIL;
        }

        if (level.isClientSide) {
            boolean started = PoleInsulatorPlacement.start(
                    pole.getBlockPos(),
                    strain
            );

            return started
                    ? InteractionResult.SUCCESS
                    : InteractionResult.FAIL;
        }

        // アイテム消費は設置確定時にサーバー側で行う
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
