
package com.github.ohnokogikawaii.utility_pole;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.registry.ModBlockEntities;
import com.github.ohnokogikawaii.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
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
            // 延長範囲をすべて先に確認する。
            for (int i = oldHeight; i < newHeight; i++) {
                BlockPos target = worldPosition.above(i);

                if (!level.isLoaded(target)
                        || !level.getBlockState(target).canBeReplaced()) {
                    return false;
                }
            }

            // すべて問題なければ延長する。
            for (int i = oldHeight; i < newHeight; i++) {
                BlockPos target = worldPosition.above(i);

                if (!level.setBlock(
                        target,
                        ModBlocks.UTILITY_POLE_SEGMENT.get()
                                .defaultBlockState(),
                        3
                )) {
                    return false;
                }
            }
        } else {
            // 短縮範囲をすべて先に検査する。
            for (int i = newHeight; i < oldHeight; i++) {
                BlockPos target = worldPosition.above(i);

                // 電柱部分以外がある場合は拒否。
                if (!level.getBlockState(target)
                        .is(ModBlocks.UTILITY_POLE_SEGMENT.get())) {
                    return false;
                }

                // 周囲の取付金具を検査する。
                for (Direction direction : Direction.values()) {
                    BlockPos adjacent = target.relative(direction);

                    if (level.getBlockState(adjacent)
                            .is(POLE_ATTACHMENTS)) {
                        return false;
                    }
                }
            }

            // 全範囲に問題がなければ撤去する。
            for (int i = newHeight; i < oldHeight; i++) {
                level.removeBlock(
                        worldPosition.above(i),
                        false
                );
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
     * 電柱の撤去が可能か確認する。
     * 電柱に取り付け設備がある場合は撤去不可。
     */
    public boolean canRemoveStructure() {
        if (level == null || level.isClientSide) {
            return false;
        }

        // 地中3段、操作ブロック、地上最大19段を検査
        for (int i = -FIXED_UNDERGROUND_DEPTH;
             i < MAX_ABOVE_GROUND_HEIGHT;
             i++) {

            BlockPos polePartPos = worldPosition.offset(0, i, 0);

            if (!level.isLoaded(polePartPos)) {
                return false;
            }

            // 電柱部分の周囲6方向を検査
            for (Direction direction : Direction.values()) {
                BlockPos adjacent = polePartPos.relative(direction);

                if (!level.isLoaded(adjacent)) {
                    return false;
                }

                if (level.getBlockState(adjacent).is(POLE_ATTACHMENTS)) {
                    return false;
                }
            }
        }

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

    private static final TagKey<Block> POLE_ATTACHMENTS =
            TagKey.create(
                    Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath(
                            PowerNetwork.MODID,
                            "pole_attachments"
                    )
            );
}
