package com.github.ohnokogikawaii.insulator;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class InsulatorEntity extends Entity {

    public enum InsulatorType {
        LOW_VOLTAGE,
        HIGH_VOLTAGE,
        EXTRA_HIGH_VOLTAGE,
        TRANSMISSION_LINE,
        STRAIN
    }

    private static final EntityDataAccessor<Integer> DATA_TYPE =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.INT
            );

    private static final EntityDataAccessor<Float> DATA_ROLL =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.FLOAT
            );

    private static final EntityDataAccessor<Boolean> DATA_HAS_ANCHOR =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.BOOLEAN
            );

    private static final EntityDataAccessor<Integer> DATA_ANCHOR_X =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.INT
            );

    private static final EntityDataAccessor<Integer> DATA_ANCHOR_Y =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.INT
            );

    private static final EntityDataAccessor<Integer> DATA_ANCHOR_Z =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.INT
            );

    private static final EntityDataAccessor<Float> DATA_OFFSET_X =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.FLOAT
            );

    private static final EntityDataAccessor<Float> DATA_OFFSET_Y =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.FLOAT
            );

    private static final EntityDataAccessor<Float> DATA_OFFSET_Z =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.FLOAT
            );

    private static final EntityDataAccessor<Boolean> DATA_CROSSARM_MOUNT =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.BOOLEAN
            );

    private static final EntityDataAccessor<Integer> DATA_CROSSARM_INDEX =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.INT
            );

    private static final EntityDataAccessor<Float> DATA_LONGITUDINAL_OFFSET =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.FLOAT
            );

    private static final EntityDataAccessor<Integer> DATA_MOUNTING_FACE =
            SynchedEntityData.defineId(
                    InsulatorEntity.class,
                    EntityDataSerializers.INT
            );

    /**
     * 接続している電線のUUID。
     *
     * 固定碍子は最大2本、
     * 耐張碍子は引き留め線1本とジャンパ線3本を想定する。
     */
    private final List<UUID> connectedWireIds = new ArrayList<>();

    public InsulatorEntity(
            EntityType<? extends InsulatorEntity> entityType,
            Level level
    ) {
        super(entityType, level);

        noPhysics = true;
        setNoGravity(true);
    }


    @Override
    protected void defineSynchedData(
            SynchedEntityData.Builder builder
    ) {
        builder.define(DATA_TYPE, InsulatorType.LOW_VOLTAGE.ordinal());
        builder.define(DATA_ROLL, 0.0F);

        builder.define(DATA_HAS_ANCHOR, false);

        builder.define(DATA_ANCHOR_X, 0);
        builder.define(DATA_ANCHOR_Y, 0);
        builder.define(DATA_ANCHOR_Z, 0);

        builder.define(DATA_OFFSET_X, 0.0F);
        builder.define(DATA_OFFSET_Y, 0.0F);
        builder.define(DATA_OFFSET_Z, 0.0F);

        // 腕金取付情報
        builder.define(DATA_CROSSARM_MOUNT, false);
        builder.define(DATA_CROSSARM_INDEX, 0);
        builder.define(DATA_LONGITUDINAL_OFFSET, 0.0F);
        builder.define(
                DATA_MOUNTING_FACE,
                net.minecraft.core.Direction.UP.get3DDataValue()
        );
    }


    // =====================================================
    // 碍子の種類
    // =====================================================

    public InsulatorType getInsulatorType() {
        int ordinal = entityData.get(DATA_TYPE);

        if (ordinal < 0 || ordinal >= InsulatorType.values().length) {
            return InsulatorType.LOW_VOLTAGE;
        }

        return InsulatorType.values()[ordinal];
    }

    public void setInsulatorType(InsulatorType type) {
        if (type == null) {
            return;
        }

        entityData.set(DATA_TYPE, type.ordinal());
    }

    // =====================================================
    // 姿勢
    // =====================================================

    public void setOrientation(
            float yaw,
            float pitch,
            float roll
    ) {
        setYRot(yaw);
        setXRot(pitch);

        entityData.set(DATA_ROLL, normalizeAngle(roll));
    }

    public float getRoll() {
        return entityData.get(DATA_ROLL);
    }

    private static float normalizeAngle(float angle) {
        return ((angle % 360.0F) + 360.0F) % 360.0F;
    }

    public void setCrossarmMount(
            BlockPos anchor,
            int crossarmIndex,
            float longitudinalOffset,
            net.minecraft.core.Direction mountingFace
    ) {
        if (anchor == null || mountingFace == null) {
            return;
        }

        setMountAnchor(anchor, Vec3.ZERO);

        entityData.set(DATA_CROSSARM_MOUNT, true);
        entityData.set(DATA_CROSSARM_INDEX, crossarmIndex);
        entityData.set(DATA_LONGITUDINAL_OFFSET, longitudinalOffset);
        entityData.set(
                DATA_MOUNTING_FACE,
                mountingFace.get3DDataValue()
        );
    }

    public boolean hasCrossarmMount() {
        return entityData.get(DATA_CROSSARM_MOUNT);
    }

    public int getCrossarmIndex() {
        return entityData.get(DATA_CROSSARM_INDEX);
    }

    public float getLongitudinalOffset() {
        return entityData.get(DATA_LONGITUDINAL_OFFSET);
    }

    public net.minecraft.core.Direction getMountingFace() {
        int id = entityData.get(DATA_MOUNTING_FACE);

        if (id < 0 || id >= 6) {
            return net.minecraft.core.Direction.UP;
        }

        return net.minecraft.core.Direction.from3DDataValue(id);
    }

    public boolean isMountedAt(
            BlockPos anchor,
            int crossarmIndex,
            float offset,
            net.minecraft.core.Direction face
    ) {
        BlockPos currentAnchor = getMountAnchor();

        return hasCrossarmMount()
                && currentAnchor != null
                && currentAnchor.equals(anchor)
                && getCrossarmIndex() == crossarmIndex
                && getMountingFace() == face
                && Math.abs(getLongitudinalOffset() - offset) < 0.001F;
    }

    // =====================================================
    // 取付先情報
    // =====================================================

    /**
     * 碍子を取り付けている構造物の基準ブロックと、
     * そのブロックからの相対位置を設定する。
     *
     * 現段階では情報の保存・同期のみ。
     * 取付先への追従処理は後の段階で追加する。
     */
    public void setMountAnchor(
            BlockPos anchor,
            Vec3 localOffset
    ) {
        if (anchor == null || localOffset == null) {
            clearMountAnchor();
            return;
        }

        entityData.set(DATA_HAS_ANCHOR, true);

        entityData.set(DATA_ANCHOR_X, anchor.getX());
        entityData.set(DATA_ANCHOR_Y, anchor.getY());
        entityData.set(DATA_ANCHOR_Z, anchor.getZ());

        entityData.set(DATA_OFFSET_X, (float) localOffset.x);
        entityData.set(DATA_OFFSET_Y, (float) localOffset.y);
        entityData.set(DATA_OFFSET_Z, (float) localOffset.z);
    }

    public boolean hasMountAnchor() {
        return entityData.get(DATA_HAS_ANCHOR);
    }

    public BlockPos getMountAnchor() {
        if (!hasMountAnchor()) {
            return null;
        }

        return new BlockPos(
                entityData.get(DATA_ANCHOR_X),
                entityData.get(DATA_ANCHOR_Y),
                entityData.get(DATA_ANCHOR_Z)
        );
    }

    public Vec3 getMountOffset() {
        return new Vec3(
                entityData.get(DATA_OFFSET_X),
                entityData.get(DATA_OFFSET_Y),
                entityData.get(DATA_OFFSET_Z)
        );
    }

    public void clearMountAnchor() {
        entityData.set(DATA_HAS_ANCHOR, false);

        entityData.set(DATA_ANCHOR_X, 0);
        entityData.set(DATA_ANCHOR_Y, 0);
        entityData.set(DATA_ANCHOR_Z, 0);

        entityData.set(DATA_OFFSET_X, 0.0F);
        entityData.set(DATA_OFFSET_Y, 0.0F);
        entityData.set(DATA_OFFSET_Z, 0.0F);
    }

    // =====================================================
    // 電線接続情報
    // =====================================================

    public List<UUID> getConnectedWireIds() {
        return Collections.unmodifiableList(connectedWireIds);
    }

    public boolean isConnectedTo(UUID wireId) {
        return wireId != null && connectedWireIds.contains(wireId);
    }

    public boolean addConnectedWire(UUID wireId) {
        if (wireId == null
                || connectedWireIds.contains(wireId)
                || connectedWireIds.size() >= 4) {
            return false;
        }

        connectedWireIds.add(wireId);
        return true;
    }

    public boolean removeConnectedWire(UUID wireId) {
        return wireId != null && connectedWireIds.remove(wireId);
    }

    public void clearConnectedWires() {
        connectedWireIds.clear();
    }

    // =====================================================
    // エンティティ
    // =====================================================

    @Override
    public void tick() {
        super.tick();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return new AABB(
                getX() - 1.0,
                getY() - 1.0,
                getZ() - 1.0,
                getX() + 1.0,
                getY() + 1.0,
                getZ() + 1.0
        );
    }

    // =====================================================
    // 保存
    // =====================================================

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("InsulatorType", getInsulatorType().ordinal());
        tag.putFloat("Roll", getRoll());

        tag.putBoolean("HasAnchor", hasMountAnchor());

        if (hasMountAnchor()) {
            BlockPos anchor = getMountAnchor();
            Vec3 offset = getMountOffset();

            tag.putInt("AnchorX", anchor.getX());
            tag.putInt("AnchorY", anchor.getY());
            tag.putInt("AnchorZ", anchor.getZ());

            tag.putFloat("OffsetX", (float) offset.x);
            tag.putFloat("OffsetY", (float) offset.y);
            tag.putFloat("OffsetZ", (float) offset.z);
        }

        ListTag wires = new ListTag();

        for (UUID wireId : connectedWireIds) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("UUID", wireId);
            wires.add(entry);
        }

        tag.putBoolean("CrossarmMount", hasCrossarmMount());
        tag.putInt("CrossarmIndex", getCrossarmIndex());
        tag.putFloat("LongitudinalOffset", getLongitudinalOffset());
        tag.putInt("MountingFace", entityData.get(DATA_MOUNTING_FACE));
        tag.put("ConnectedWires", wires);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        int typeOrdinal = tag.getInt("InsulatorType");

        if (typeOrdinal >= 0
                && typeOrdinal < InsulatorType.values().length) {
            setInsulatorType(InsulatorType.values()[typeOrdinal]);
        } else {
            setInsulatorType(InsulatorType.LOW_VOLTAGE);
        }

        entityData.set(
                DATA_ROLL,
                normalizeAngle(tag.getFloat("Roll"))
        );

        if (tag.getBoolean("HasAnchor")) {
            BlockPos anchor = new BlockPos(
                    tag.getInt("AnchorX"),
                    tag.getInt("AnchorY"),
                    tag.getInt("AnchorZ")
            );

            Vec3 offset = new Vec3(
                    tag.getFloat("OffsetX"),
                    tag.getFloat("OffsetY"),
                    tag.getFloat("OffsetZ")
            );

            setMountAnchor(anchor, offset);
        } else {
            clearMountAnchor();
        }

        connectedWireIds.clear();

        if (tag.contains("ConnectedWires", Tag.TAG_LIST)) {
            ListTag wires = tag.getList(
                    "ConnectedWires",
                    Tag.TAG_COMPOUND
            );

            for (int i = 0; i < wires.size(); i++) {
                CompoundTag entry = wires.getCompound(i);

                if (!entry.hasUUID("UUID")) {
                    continue;
                }

                UUID wireId = entry.getUUID("UUID");

                if (!connectedWireIds.contains(wireId)
                        && connectedWireIds.size() < 4) {
                    connectedWireIds.add(wireId);
                }
            }
        }

        entityData.set(
                DATA_CROSSARM_MOUNT,
                tag.getBoolean("CrossarmMount")
        );

        entityData.set(
                DATA_CROSSARM_INDEX,
                tag.getInt("CrossarmIndex")
        );

        entityData.set(
                DATA_LONGITUDINAL_OFFSET,
                tag.getFloat("LongitudinalOffset")
        );

        entityData.set(
                DATA_MOUNTING_FACE,
                tag.contains("MountingFace")
                        ? tag.getInt("MountingFace")
                        : 1
        );

    }
}