
package com.github.ohnokogikawaii.utility_pole;

import com.github.ohnokogikawaii.network.PoleNetwork;
import com.github.ohnokogikawaii.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.mojang.serialization.MapCodec;

public class PoleControllerBlock extends BaseEntityBlock {

    private static final VoxelShape SHAPE =
            Block.box(0, 0, 0, 16, 16, 16);

    public PoleControllerBlock(Properties properties) {
        super(properties);
    }

    /**
     * 地中に電柱を埋設できる地形か確認する。
     */
    public static boolean isSuitableGround(BlockState state) {
        return state.is(BlockTags.DIRT)
                || state.is(BlockTags.BASE_STONE_OVERWORLD);
    }


    @Override
    public BlockState getStateForPlacement(
            BlockPlaceContext context
    ) {
        // 地面の上面をクリックした場合のみ設置可能。
        if (context.getClickedFace() != Direction.UP) {
            return null;
        }

        // getClickedPos() は既に設置予定位置。
        // ここでさらに above() してはいけない。
        BlockPos controllerPos = context.getClickedPos();

        // 地上部分の設置予定位置を確認。
        for (int i = 1;
             i < PoleBlockEntity.INITIAL_ABOVE_GROUND_HEIGHT;
             i++) {

            BlockPos target = controllerPos.above(i);

            if (!context.getLevel()
                    .getBlockState(target)
                    .canBeReplaced()) {
                return null;
            }
        }

        // 地中3ブロックが土・石系であることを確認。
        for (int i = 1;
             i <= PoleBlockEntity.FIXED_UNDERGROUND_DEPTH;
             i++) {

            BlockPos target = controllerPos.below(i);

            if (!isSuitableGround(
                    context.getLevel().getBlockState(target)
            )) {
                return null;
            }
        }

        return defaultBlockState();
    }


    @Override
    public BlockEntity newBlockEntity(
            BlockPos pos,
            BlockState state
    ) {
        return new PoleBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(
            Level level,
            BlockPos pos,
            BlockState state,
            net.minecraft.world.entity.LivingEntity placer,
            net.minecraft.world.item.ItemStack stack
    ) {
        super.setPlacedBy(level, pos, state, placer, stack);

        if (level.isClientSide) {
            return;
        }

        BlockEntity entity = level.getBlockEntity(pos);

        if (entity instanceof PoleBlockEntity pole) {
            pole.createInitialStructure();
        }
    }

    @Override
    public void onRemove(
            BlockState state,
            Level level,
            BlockPos pos,
            BlockState newState,
            boolean isMoving
    ) {
        if (!state.is(newState.getBlock())) {
            BlockEntity entity = level.getBlockEntity(pos);

            if (entity instanceof PoleBlockEntity pole) {
                pole.removeStructure();
            }
        }

        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            CollisionContext context
    ) {
        return SHAPE;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return MapCodec.unit(this);
    }

    /**
     * プレイヤーによる制御ブロックの破壊を禁止する。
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

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            net.minecraft.world.entity.player.Player player,
            BlockHitResult hit
    ) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            BlockEntity entity = level.getBlockEntity(pos);

            if (entity instanceof PoleBlockEntity pole) {
                PoleNetwork.openPoleScreen(
                        serverPlayer,
                        pos,
                        pole.getAboveGroundHeight()
                );
            }
        }

        return InteractionResult.SUCCESS;
    }
}
