
package com.github.ohnokogikawaii.utility_pole;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.insulator.InsulatorEntity;
import com.github.ohnokogikawaii.registry.ModBlockEntities;
import com.github.ohnokogikawaii.registry.ModBlocks;
import com.github.ohnokogikawaii.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PoleBlockEntity extends BlockEntity {

    public static final int INITIAL_ABOVE_GROUND_HEIGHT = 3;
    public static final int FIXED_UNDERGROUND_DEPTH = 3;
    public static final int MAX_ABOVE_GROUND_HEIGHT = 20;

    private static final String HEIGHT_TAG = "AboveGroundHeight";
    private static final String MOUNTING_BANDS_TAG = "MountingBands";
    private static final String CROSSARMS_TAG = "Crossarms";
    private static final String CROSSARM_INSULATORS_TAG =
            "CrossarmInsulators";
    public static final int MAX_INSULATORS_PER_CROSSARM = 6;

    private int aboveGroundHeight =
            INITIAL_ABOVE_GROUND_HEIGHT;

    // 制御ブロックからの相対Y座標
    private final List<Integer> mountingBandOffsets =
            new ArrayList<>();

    // 腕金の設置情報
    private final List<PoleCrossarm> crossarms =
            new ArrayList<>();

    /**
     * 腕金に取り付けられた碍子。
     *
     * crossarmIndex:
     *   取り付け先の腕金番号
     *
     * longitudinalOffset:
     *   腕金の長手方向の取り付け位置
     *
     * mountingFace:
     *   腕金のローカル座標での取り付け面
     *
     * type:
     *   LOW_VOLTAGE または STRAIN
     */
    public record CrossarmInsulator(
            int crossarmIndex,
            float longitudinalOffset,
            Direction mountingFace,
            CrossarmInsulatorType type
    ) {
    }

    public enum CrossarmInsulatorType {
        LOW_VOLTAGE,
        STRAIN
    }

    private final List<CrossarmInsulator> crossarmInsulators =
            new ArrayList<>();

    /**
     * 腕金の設置情報。
     *
     * relativeY: 電柱制御ブロックからの相対高さ
     * slideOffset: 腕金の長手方向への平行移動量
     * rotationAngle: 電柱中心を軸とした回転角度
     */
    public record PoleCrossarm(
            int relativeY,
            float slideOffset,
            float rotationAngle
    ) {
    }

    public PoleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.UTILITY_POLE.get(), pos, state);
    }

    public int getAboveGroundHeight() {
        return aboveGroundHeight;
    }

    public int getUndergroundDepth() {
        return FIXED_UNDERGROUND_DEPTH;
    }

    // =====================================================
    // 取付金具
    // =====================================================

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

        // 腕金が取り付けられている金具は撤去できない
        for (PoleCrossarm crossarm : crossarms) {
            if (crossarm.relativeY() == relativeY) {
                return false;
            }
        }

        if (!mountingBandOffsets.remove(
                Integer.valueOf(relativeY))) {
            return false;
        }

        syncBlockEntity();
        return true;
    }

    // =====================================================
    // 腕金
    // =====================================================

    public List<PoleCrossarm> getCrossarms() {
        return Collections.unmodifiableList(crossarms);
    }

    /**
     * 腕金を追加する。
     *
     * 腕金は必ず取付金具がある高さに設置する。
     */
    public boolean addCrossarm(
            int relativeY,
            float slideOffset,
            float rotationAngle
    ) {
        if (level == null || level.isClientSide) {
            return false;
        }

        if (relativeY < 0
                || relativeY >= aboveGroundHeight) {
            return false;
        }

        if (!hasMountingBand(relativeY)) {
            return false;
        }

        if (!Float.isFinite(slideOffset)
                || !Float.isFinite(rotationAngle)) {
            return false;
        }

        // スライド量の範囲を制限
        if (Math.abs(slideOffset) > 1.5F) {
            return false;
        }

        if (crossarms.size() >= 32) {
            return false;
        }

        crossarms.add(new PoleCrossarm(
                relativeY,
                slideOffset,
                normalizeAngle(rotationAngle)
        ));

        syncBlockEntity();

        return true;
    }

    public boolean removeCrossarm(int index) {
        if (level == null || level.isClientSide) {
            return false;
        }

        if (index < 0 || index >= crossarms.size()) {
            return false;
        }

        // 碍子が取り付けられている腕金は撤去できない
        for (CrossarmInsulator insulator : crossarmInsulators) {
            if (insulator.crossarmIndex() == index) {
                return false;
            }
        }

        crossarms.remove(index);

        // 後続の腕金に付いている碍子の参照番号を補正
        for (int i = 0; i < crossarmInsulators.size(); i++) {
            CrossarmInsulator insulator = crossarmInsulators.get(i);

            if (insulator.crossarmIndex() > index) {
                crossarmInsulators.set(
                        i,
                        new CrossarmInsulator(
                                insulator.crossarmIndex() - 1,
                                insulator.longitudinalOffset(),
                                insulator.mountingFace(),
                                insulator.type()
                        )
                );
            }
        }

        syncBlockEntity();
        return true;
    }

    /**
     * 角度を0～360度に正規化する。
     */
    private static float normalizeAngle(float angle) {
        return ((angle % 360.0F) + 360.0F) % 360.0F;
    }

    // =====================================================
// 腕金用碍子
// =====================================================

    public List<CrossarmInsulator> getCrossarmInsulators() {
        return Collections.unmodifiableList(crossarmInsulators);
    }

    public boolean addCrossarmInsulator(
            int crossarmIndex,
            float longitudinalOffset,
            Direction mountingFace,
            CrossarmInsulatorType type
    ) {
        if (level == null || level.isClientSide) {
            return false;
        }

        if (crossarmIndex < 0
                || crossarmIndex >= crossarms.size()) {
            return false;
        }

        if (!Float.isFinite(longitudinalOffset)
                || Math.abs(longitudinalOffset) > 1.4F) {
            return false;
        }

        if (mountingFace == null || type == null) {
            return false;
        }

        // 上面には低圧碍子、側面には耐張碍子
        if (type == CrossarmInsulatorType.LOW_VOLTAGE
                && mountingFace != Direction.UP) {
            return false;
        }

        if (type == CrossarmInsulatorType.STRAIN
                && mountingFace != Direction.NORTH
                && mountingFace != Direction.SOUTH) {
            return false;
        }

        // 同じ腕金の同じ位置・同じ面への重複設置を防止
        for (CrossarmInsulator existing : crossarmInsulators) {
            if (existing.crossarmIndex() == crossarmIndex
                    && existing.mountingFace() == mountingFace
                    && Math.abs(
                    existing.longitudinalOffset()
                            - longitudinalOffset
            ) < 0.12F) {
                return false;
            }
        }

        // 腕金1本につき碍子は最大6個
        long attachedCount = crossarmInsulators.stream()
                .filter(insulator ->
                        insulator.crossarmIndex() == crossarmIndex)
                .count();

        if (attachedCount >= MAX_INSULATORS_PER_CROSSARM) {
            return false;
        }

        crossarmInsulators.add(
                new CrossarmInsulator(
                        crossarmIndex,
                        longitudinalOffset,
                        mountingFace,
                        type
                )
        );

        int newIndex = crossarmInsulators.size() - 1;

        if (!createCrossarmInsulatorEntity(
                newIndex,
                crossarmInsulators.get(newIndex)
        )) {
            crossarmInsulators.remove(newIndex);
            return false;
        }

        syncBlockEntity();
        return true;
    }


    public boolean removeCrossarmInsulator(int index) {
        if (level == null || level.isClientSide) {
            return false;
        }

        if (index < 0 || index >= crossarmInsulators.size()) {
            return false;
        }

        CrossarmInsulator insulator =
                crossarmInsulators.get(index);

        // 対応する碍子エンティティを削除
        AABB searchArea = new AABB(worldPosition)
                .inflate(2.0, MAX_ABOVE_GROUND_HEIGHT + 2.0, 2.0);

        List<InsulatorEntity> entities =
                level.getEntitiesOfClass(
                        InsulatorEntity.class,
                        searchArea,
                        entity -> entity.isAlive()
                                && entity.isMountedAt(
                                worldPosition,
                                insulator.crossarmIndex(),
                                insulator.longitudinalOffset(),
                                insulator.mountingFace()
                        )
                );

        for (InsulatorEntity entity : entities) {
            entity.discard();
        }

        // 保存データからも削除
        crossarmInsulators.remove(index);

        syncBlockEntity();
        return true;
    }




    private boolean createCrossarmInsulatorEntity(
            int index,
            CrossarmInsulator insulator
    ) {
        if (level == null || level.isClientSide) {
            return false;
        }

        if (index < 0 || index >= crossarmInsulators.size()) {
            return false;
        }

        int crossarmIndex = insulator.crossarmIndex();

        if (crossarmIndex < 0 || crossarmIndex >= crossarms.size()) {
            return false;
        }

        PoleCrossarm crossarm = crossarms.get(crossarmIndex);

        AABB searchArea = new AABB(worldPosition)
                .inflate(2.0, MAX_ABOVE_GROUND_HEIGHT + 2.0, 2.0);

        // 同じ取付情報を持つエンティティを検索
        List<InsulatorEntity> existingEntities =
                level.getEntitiesOfClass(
                        InsulatorEntity.class,
                        searchArea,
                        entity -> entity.isAlive()
                                && entity.isMountedAt(
                                worldPosition,
                                crossarmIndex,
                                insulator.longitudinalOffset(),
                                insulator.mountingFace()
                        )
                );

        InsulatorEntity entity;

        if (existingEntities.isEmpty()) {
            entity = ModEntities.INSULATOR.get().create(level);

            if (entity == null) {
                return false;
            }
        } else {
            // 既存のものを再利用
            entity = existingEntities.get(0);

            // 重複しているものは削除
            for (int i = 1; i < existingEntities.size(); i++) {
                existingEntities.get(i).discard();
            }
        }

        // 碍子の種類
        boolean isStrain =
                insulator.type() == CrossarmInsulatorType.STRAIN;

        entity.setInsulatorType(
                isStrain
                        ? InsulatorEntity.InsulatorType.STRAIN
                        : InsulatorEntity.InsulatorType.LOW_VOLTAGE
        );

        entity.setCrossarmMount(
                worldPosition,
                crossarmIndex,
                insulator.longitudinalOffset(),
                insulator.mountingFace()
        );

        /*
         * 腕金の描画座標に合わせて碍子の中心位置を計算する。
         *
         * 腕金の描画:
         *   中心位置       (0.5, relativeY + 0.5, 0.5)
         *   平行移動       (slideOffset, 0, -0.59)
         *
         * 低圧碍子:
         *   長手方向       longitudinalOffset
         *   高さ           0.56
         *
         * 耐張碍子:
         *   腕金側面に合わせて位置を調整
         */

        double localX =
                crossarm.slideOffset()
                        + insulator.longitudinalOffset();

        double localY;
        double localZ;

        float yaw;
        float pitch;

        if (isStrain) {
            double sideZ =
                    insulator.mountingFace() == Direction.NORTH
                            ? -0.06
                            : 0.06;

            localY = -0.375;
            localZ = -0.59 + sideZ + 0.0625;

            // 耐張碍子は下向きにする
            yaw = crossarm.rotationAngle() + 180.0F;
            pitch = 90.0F;

        } else {
            localY = 0.56;
            localZ = -0.59;

            // 低圧碍子の溝方向を腕金に合わせる
            yaw = crossarm.rotationAngle() + 90.0F;
            pitch = 0.0F;
        }

        // 腕金の回転角度をラジアンに変換
        double radians = Math.toRadians(
                crossarm.rotationAngle()
        );

        double cos = Math.cos(radians);
        double sin = Math.sin(radians);

        // 腕金のローカル座標をワールド座標へ変換
        double rotatedX =
                localX * cos + localZ * sin;

        double rotatedZ =
                -localX * sin + localZ * cos;

        double worldX =
                worldPosition.getX() + rotatedX;

        double worldY =
                worldPosition.getY()
                        + crossarm.relativeY()
                        + localY;

        double worldZ =
                worldPosition.getZ() + rotatedZ;

        entity.setPos(worldX, worldY, worldZ);

        entity.setOrientation(
                yaw,
                pitch,
                0.0F
        );

        // 新規生成した場合のみワールドへ追加
        if (entity.level() != level) {
            return false;
        }

        if (entity.getUUID() == null) {
            return false;
        }

        if (entity.isAddedToLevel()) {
            return true;
        }

        return level.addFreshEntity(entity);
    }



    private void reconcileCrossarmInsulatorEntities() {
        if (level == null || level.isClientSide) {
            return;
        }

        AABB searchArea = new AABB(worldPosition)
                .inflate(2.0, MAX_ABOVE_GROUND_HEIGHT + 2.0, 2.0);

        List<InsulatorEntity> entities =
                level.getEntitiesOfClass(
                        InsulatorEntity.class,
                        searchArea,
                        entity -> entity.isAlive()
                                && entity.hasCrossarmMount()
                                && worldPosition.equals(
                                entity.getMountAnchor()
                        )
                );

        // 保存データに存在しない碍子エンティティを削除
        for (InsulatorEntity entity : entities) {
            boolean registered = false;

            for (CrossarmInsulator insulator : crossarmInsulators) {
                if (entity.isMountedAt(
                        worldPosition,
                        insulator.crossarmIndex(),
                        insulator.longitudinalOffset(),
                        insulator.mountingFace()
                )) {
                    registered = true;
                    break;
                }
            }

            if (!registered) {
                entity.discard();
            }
        }

        // 保存データとエンティティを照合
        // 既存エンティティは再利用し、位置と姿勢を更新する
        for (int i = 0; i < crossarmInsulators.size(); i++) {
            createCrossarmInsulatorEntity(
                    i,
                    crossarmInsulators.get(i)
            );
        }
    }




    @Override
    public void onLoad() {
        super.onLoad();

        if (level == null || level.isClientSide) {
            return;
        }

        reconcileCrossarmInsulatorEntities();
    }


    // =====================================================
    // 同期
    // =====================================================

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

    // =====================================================
    // 電柱構造の生成
    // =====================================================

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

    // =====================================================
    // 電柱の高さ変更
    // =====================================================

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

            // 電柱を延長する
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

            // 電柱を短縮する
            for (int i = newHeight; i < oldHeight; i++) {
                BlockPos target = worldPosition.above(i);

                if (!level.getBlockState(target)
                        .is(ModBlocks.UTILITY_POLE_SEGMENT.get())) {
                    return false;
                }

                // 取付金具がある高さは撤去できない
                if (mountingBandOffsets.contains(i)) {
                    return false;
                }

                // 腕金がある高さは撤去できない
                for (PoleCrossarm crossarm : crossarms) {
                    if (crossarm.relativeY() == i) {
                        return false;
                    }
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

    // =====================================================
    // 電柱撤去の確認
    // =====================================================

    public boolean canRemoveStructure() {
        if (level == null || level.isClientSide) {
            return false;
        }

        // 金具が残っている場合は撤去できない
        if (!mountingBandOffsets.isEmpty()) {
            return false;
        }

        // 腕金が残っている場合は撤去できない
        if (!crossarms.isEmpty()) {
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

    // =====================================================
    // 電柱構造の撤去
    // =====================================================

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

    // =====================================================
    // NBT保存
    // =====================================================

    @Override
    protected void saveAdditional(
            CompoundTag tag,
            HolderLookup.Provider registries
    ) {
        super.saveAdditional(tag, registries);

        tag.putInt(HEIGHT_TAG, aboveGroundHeight);

        // 取付金具
        int[] offsets = mountingBandOffsets.stream()
                .mapToInt(Integer::intValue)
                .toArray();

        tag.putIntArray(MOUNTING_BANDS_TAG, offsets);

        // 腕金
        CompoundTag crossarmsTag = new CompoundTag();

        int[] crossarmOffsets = new int[crossarms.size()];
        ListTag slideOffsets = new ListTag();
        ListTag rotationAngles = new ListTag();

        for (int i = 0; i < crossarms.size(); i++) {
            PoleCrossarm crossarm = crossarms.get(i);

            crossarmOffsets[i] = crossarm.relativeY();

            slideOffsets.add(
                    FloatTag.valueOf(crossarm.slideOffset())
            );

            rotationAngles.add(
                    FloatTag.valueOf(crossarm.rotationAngle())
            );
        }

        crossarmsTag.putIntArray("Offsets", crossarmOffsets);
        crossarmsTag.put("SlideOffsets", slideOffsets);
        crossarmsTag.put("RotationAngles", rotationAngles);

        tag.put("Crossarms", crossarmsTag);

        // 腕金用碍子
        ListTag insulatorList = new ListTag();

        for (CrossarmInsulator insulator : crossarmInsulators) {
            CompoundTag entry = new CompoundTag();

            entry.putInt(
                    "CrossarmIndex",
                    insulator.crossarmIndex()
            );

            entry.putFloat(
                    "LongitudinalOffset",
                    insulator.longitudinalOffset()
            );

            entry.putString(
                    "MountingFace",
                    insulator.mountingFace().getName()
            );

            entry.putString(
                    "Type",
                    insulator.type().name()
            );

            insulatorList.add(entry);
        }

        tag.put(CROSSARM_INSULATORS_TAG, insulatorList);
    }

    // =====================================================
    // NBT読み込み
    // =====================================================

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

        // 取付金具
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

        // 腕金
        crossarms.clear();

        if (tag.contains("Crossarms", Tag.TAG_COMPOUND)) {
            CompoundTag crossarmsTag = tag.getCompound("Crossarms");

            int[] offsets = crossarmsTag.getIntArray("Offsets");

            ListTag rotationAngles = crossarmsTag.getList(
                    "RotationAngles",
                    Tag.TAG_FLOAT
            );

            boolean hasNewFormat =
                    crossarmsTag.contains("SlideOffsets", Tag.TAG_LIST);

            ListTag slideOffsets = hasNewFormat
                    ? crossarmsTag.getList("SlideOffsets", Tag.TAG_FLOAT)
                    : crossarmsTag.getList("MountAngles", Tag.TAG_FLOAT);

            int count = Math.min(
                    offsets.length,
                    Math.min(slideOffsets.size(), rotationAngles.size())
            );

            for (int i = 0; i < count; i++) {
                int relativeY = offsets[i];

                float slideOffset;
                float rotationAngle = rotationAngles.getFloat(i);

                if (hasNewFormat) {
                    slideOffset = slideOffsets.getFloat(i);
                } else {
                    /*
                     * 旧データ互換処理。
                     *
                     * 旧MountAnglesは電柱周囲の回転角度だったため、
                     * 旧RotationAnglesと合成して新しい回転角度にする。
                     */
                    float oldMountAngle = slideOffsets.getFloat(i);

                    slideOffset = 0.0F;
                    rotationAngle += oldMountAngle;
                }

                if (mountingBandOffsets.contains(relativeY)
                        && Float.isFinite(slideOffset)
                        && Float.isFinite(rotationAngle)
                        && Math.abs(slideOffset) <= 1.5F) {

                    crossarms.add(
                            new PoleCrossarm(
                                    relativeY,
                                    slideOffset,
                                    normalizeAngle(rotationAngle)
                            )
                    );
                }
            }
        }

        // 腕金用碍子
        crossarmInsulators.clear();

        if (tag.contains(
                CROSSARM_INSULATORS_TAG,
                Tag.TAG_LIST
        )) {
            ListTag insulatorList = tag.getList(
                    CROSSARM_INSULATORS_TAG,
                    Tag.TAG_COMPOUND
            );

            for (int i = 0; i < insulatorList.size(); i++) {
                CompoundTag entry = insulatorList.getCompound(i);

                int crossarmIndex =
                        entry.getInt("CrossarmIndex");

                float longitudinalOffset =
                        entry.getFloat("LongitudinalOffset");

                Direction mountingFace =
                        Direction.byName(
                                entry.getString("MountingFace")
                        );

                CrossarmInsulatorType type;

                try {
                    type = CrossarmInsulatorType.valueOf(
                            entry.getString("Type")
                    );
                } catch (IllegalArgumentException exception) {
                    continue;
                }

                if (crossarmIndex < 0
                        || crossarmIndex >= crossarms.size()
                        || !Float.isFinite(longitudinalOffset)
                        || Math.abs(longitudinalOffset) > 1.4F
                        || mountingFace == null) {
                    continue;
                }

                if (type == CrossarmInsulatorType.LOW_VOLTAGE
                        && mountingFace != Direction.UP) {
                    continue;
                }

                if (type == CrossarmInsulatorType.STRAIN
                        && mountingFace != Direction.NORTH
                        && mountingFace != Direction.SOUTH) {
                    continue;
                }

                crossarmInsulators.add(
                        new CrossarmInsulator(
                                crossarmIndex,
                                longitudinalOffset,
                                mountingFace,
                                type
                        )
                );
            }
        }
    }

    // =====================================================
    // クライアント同期パケット
    // =====================================================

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

    // =====================================================
    // 電柱に取り付けられる設備タグ
    // =====================================================

    private static final TagKey<Block> POLE_ATTACHMENTS =
            TagKey.create(
                    Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath(
                            PowerNetwork.MODID,
                            "pole_attachments"
                    )
            );
}
