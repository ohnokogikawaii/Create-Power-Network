
package com.github.ohnokogikawaii.utility_pole;

import com.github.ohnokogikawaii.registry.ModBlockEntities;
import com.github.ohnokogikawaii.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class PoleBlockEntity extends BlockEntity {

    public static final int INITIAL_ABOVE_GROUND_HEIGHT = 3;
    public static final int FIXED_UNDERGROUND_DEPTH = 3;
    public static final int MAX_ABOVE_GROUND_HEIGHT = 20;

    private static final String HEIGHT_TAG = "AboveGroundHeight";

    private int aboveGroundHeight =
            INITIAL_ABOVE_GROUND_HEIGHT;

    public PoleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.UTILITY_POLE.get(), pos, state);
    }

    public int getAboveGroundHeight() {
        return aboveGroundHeight;
    }

    public int getUndergroundDepth() {
        return FIXED_UNDERGROUND_DEPTH;
    }

    /**
     * 電柱の初期構造を生成する。
     *
     * 制御ブロック自身が地上1段目。
     * その上に地上2段目・3段目を生成する。
     * 制御ブロックの下に地中3段を生成する。
     */
    public void createInitialStructure() {
        if (level == null || level.isClientSide) {
            return;
        }

        // 生成予定位置をすべて確認してから設置する。
        for (int i = 1; i < aboveGroundHeight; i++) {
            BlockPos target = worldPosition.above(i);

            if (!level.getBlockState(target).canBeReplaced()) {
                return;
            }
        }

        for (int i = 1; i <= FIXED_UNDERGROUND_DEPTH; i++) {
            BlockPos target = worldPosition.below(i);

            if (!PoleControllerBlock.isSuitableGround(
                    level.getBlockState(target)
            )) {
                return;
            }
        }

        // 地上部分
        for (int i = 1; i < aboveGroundHeight; i++) {
            level.setBlock(
                    worldPosition.above(i),
                    ModBlocks.UTILITY_POLE_SEGMENT.get()
                            .defaultBlockState(),
                    3
            );
        }

        // 地中部分
        for (int i = 1; i <= FIXED_UNDERGROUND_DEPTH; i++) {
            level.setBlock(
                    worldPosition.below(i),
                    ModBlocks.UTILITY_POLE_SEGMENT.get()
                            .defaultBlockState(),
                    3
            );
        }

        setChanged();
    }

    /**
     * 将来のGUIから使用する高さ変更処理。
     * 現時点ではGUI・通信からは呼び出さない。
     */
    public boolean setAboveGroundHeight(int newHeight) {
        if (level == null || level.isClientSide) {
            return false;
        }

        if (newHeight < 1
                || newHeight > MAX_ABOVE_GROUND_HEIGHT) {
            return false;
        }

        int oldHeight = aboveGroundHeight;

        if (newHeight == oldHeight) {
            return true;
        }

        if (newHeight > oldHeight) {
            // 延長する範囲をすべて確認する。
            for (int i = oldHeight; i < newHeight; i++) {
                BlockPos target = worldPosition.above(i);

                if (!level.getBlockState(target).canBeReplaced()) {
                    return false;
                }
            }

            // 問題がなければ延長する。
            for (int i = oldHeight; i < newHeight; i++) {
                level.setBlock(
                        worldPosition.above(i),
                        ModBlocks.UTILITY_POLE_SEGMENT.get()
                                .defaultBlockState(),
                        3
                );
            }
        } else {
            // 短縮する範囲に取付金具があるか確認する。
            // 現段階では取付金具ブロックが未実装のため、
            // 専用の判定処理は腕金実装時に追加する。

            // 先に撤去対象が電柱ブロックであることを確認する。
            for (int i = newHeight; i < oldHeight; i++) {
                BlockPos target = worldPosition.above(i);

                if (!level.getBlockState(target)
                        .is(ModBlocks.UTILITY_POLE_SEGMENT.get())) {
                    return false;
                }
            }

            for (int i = newHeight; i < oldHeight; i++) {
                level.removeBlock(worldPosition.above(i), false);
            }
        }

        aboveGroundHeight = newHeight;
        setChanged();

        level.sendBlockUpdated(
                worldPosition,
                getBlockState(),
                getBlockState(),
                3
        );

        return true;
    }

    /**
     * 制御ブロックを撤去したときに、
     * この電柱に属する縦方向の電柱部分を撤去する。
     */
    public void removeStructure() {
        if (level == null || level.isClientSide) {
            return;
        }

        for (int i = 1; i < MAX_ABOVE_GROUND_HEIGHT; i++) {
            BlockPos target = worldPosition.above(i);

            if (level.getBlockState(target)
                    .is(ModBlocks.UTILITY_POLE_SEGMENT.get())) {
                level.removeBlock(target, false);
            }
        }

        for (int i = 1; i <= FIXED_UNDERGROUND_DEPTH; i++) {
            BlockPos target = worldPosition.below(i);

            if (level.getBlockState(target)
                    .is(ModBlocks.UTILITY_POLE_SEGMENT.get())) {
                level.removeBlock(target, false);
            }
        }
    }

    @Override
    protected void saveAdditional(
            CompoundTag tag,
            HolderLookup.Provider registries
    ) {
        super.saveAdditional(tag, registries);

        tag.putInt(HEIGHT_TAG, aboveGroundHeight);
    }

    @Override
    protected void loadAdditional(
            CompoundTag tag,
            HolderLookup.Provider registries
    ) {
        super.loadAdditional(tag, registries);

        aboveGroundHeight = tag.contains(HEIGHT_TAG)
                ? tag.getInt(HEIGHT_TAG)
                : INITIAL_ABOVE_GROUND_HEIGHT;

        aboveGroundHeight = Math.max(
                1,
                Math.min(MAX_ABOVE_GROUND_HEIGHT, aboveGroundHeight)
        );
    }
}
