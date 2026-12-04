
package com.github.ohnokogikawaii.utility_pole;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public class PoleSegmentBlock extends Block {

    public PoleSegmentBlock(Properties properties) {
        super(properties);
    }

    /**
     * プレイヤーによる破壊を禁止する。
     * クリエイティブモードでも破壊できない。
     */
    @Override
    public boolean onDestroyedByPlayer(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            boolean willHarvest,
            FluidState fluid
    ) {
        return false;
    }
}
