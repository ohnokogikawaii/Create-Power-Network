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
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PoleBlockEntity extends BlockEntity {

    public static final int INITIAL_ABOVE_GROUND_HEIGHT = 3;
    public static final int FIXED_UNDERGROUND_DEPTH = 3;
    public static final int MAX_ABOVE_GROUND_HEIGHT = 20;

    private static final String HEIGHT_TAG = "AboveGroundHeight";
    private static final String MOUNTING_BANDS_TAG = "MountingBands";

    private int aboveGroundHeight =
            INITIAL_ABOVE_GROUND_HEIGHT;

    // 制御ブロックからの相対Y座標
    private final List<Integer> mountingBandOffsets =
            new ArrayList<>();

    public PoleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.UTILITY_POLE.get(), pos, state);
    }

    public int getAboveGroundHeight() {
        return aboveGroundHeight;
    }

    public int getUndergroundDepth() {
        return FIXED_UNDERGROUND_DEPTH;
    }

    public List<Integer> getMountingBandOffsets() {
        return Collections.unmodifiableList(mountingBandOffsets);
    }

    public boolean hasMountingBand(int relativeY) {
        return mountingBandOffsets.contains(relativeY);
    }

    public boolean addMountingBand(int relativeY) {
        if (level == null || level.isClientSide) {
            return false;
        }

        if (relativeY < 0
                || relativeY >= aboveGroundHeight) {
            return false;
        }

        if (mountingBandOffsets.contains(relativeY)) {
            return false;
        }

        mountingBandOffsets.add(relativeY);
        syncBlockEntity();

        return true;
    }

    public boolean removeMountingBand(int relativeY) {
        if (level == null || level.isClientSide) {
            return false;
        }

        if (!mountingBandOffsets.remove(
                Integer.valueOf(relativeY))) {
            return false;
        }

        syncBlockEntity();
        return true;
    }

    private void syncBlockEntity() {
        setChanged();

        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(
                    worldPosition,
                    getBlockState(),
                    getBlockState(),
                    3
            );
        }
    }

    public void createInitialStructure() {
        if (level == null || level.isClientSide) {
            return;
        }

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

        for (int i = 1; i < aboveGroundHeight; i++) {
            level.setBlock(
                    worldPosition.above(i),
                    ModBlocks.UTILITY_POLE_SEGMENT.get()
                            .defaultBlockState(),
                    3
            );
        }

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
            for (int i = oldHeight; i < newHeight; i++) {
                BlockPos target = worldPosition.above(i);

                if (!level.isLoaded(target)
                        || !level.getBlockState(target).canBeReplaced()) {
                    return false;
                }
            }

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
            for (int i = newHeight; i < oldHeight; i++) {
                BlockPos target = worldPosition.above(i);

                if (!level.getBlockState(target)
                        .is(ModBlocks.UTILITY_POLE_SEGMENT.get())) {
                    return false;
                }

                // 取り付け金具がある高さは撤去できない
                if (mountingBandOffsets.contains(i)) {
                    return false;
                }

                for (Direction direction : Direction.values()) {
                    BlockPos adjacent = target.relative(direction);

                    if (level.getBlockState(adjacent)
                            .is(POLE_ATTACHMENTS)) {
                        return false;
                    }
                }
            }

            for (int i = newHeight; i < oldHeight; i++) {
                level.removeBlock(
                        worldPosition.above(i),
                        false
                );
            }
        }

        aboveGroundHeight = newHeight;
        syncBlockEntity();

        return true;
    }

    public boolean canRemoveStructure() {
        if (level == null || level.isClientSide) {
            return false;
        }

        // 金具が残っている場合は電柱を撤去できない
        if (!mountingBandOffsets.isEmpty()) {
            return false;
        }

        for (int i = -FIXED_UNDERGROUND_DEPTH;
             i < MAX_ABOVE_GROUND_HEIGHT;
             i++) {

            BlockPos polePartPos =
                    worldPosition.offset(0, i, 0);

            if (!level.isLoaded(polePartPos)) {
                return false;
            }

            for (Direction direction : Direction.values()) {
                BlockPos adjacent =
                        polePartPos.relative(direction);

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

        int[] offsets = mountingBandOffsets.stream()
                .mapToInt(Integer::intValue)
                .toArray();

        tag.putIntArray(MOUNTING_BANDS_TAG, offsets);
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

        mountingBandOffsets.clear();

        if (tag.contains(MOUNTING_BANDS_TAG)) {
            for (int offset : tag.getIntArray(MOUNTING_BANDS_TAG)) {
                if (offset >= 0
                        && offset < aboveGroundHeight
                        && !mountingBandOffsets.contains(offset)) {
                    mountingBandOffsets.add(offset);
                }
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(
            HolderLookup.Provider registries
    ) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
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