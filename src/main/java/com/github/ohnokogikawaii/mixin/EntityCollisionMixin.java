
package com.github.ohnokogikawaii.mixin;

import com.github.ohnokogikawaii.utility_pole.PoleCollisionUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

@Mixin(Entity.class)
public abstract class EntityCollisionMixin {

    /**
     * collideBoundingBox に渡される衝突形状リストを差し替える。
     *
     * 元のリストは変更せず、新しいリストに腕金・取付金具の
     * 衝突形状を追加して返す。
     */
    @ModifyVariable(
            method = "collideBoundingBox",
            at = @At("HEAD"),
            argsOnly = true,
            index = 4
    )
    private static List<VoxelShape> powernetwork$addPoleCollisions(
            List<VoxelShape> entityColliders,
            Entity entity,
            Vec3 movement,
            AABB boundingBox,
            Level level
    ) {
        if (entityColliders == null
                || entity == null
                || level == null
                || boundingBox == null
                || movement == null) {
            return entityColliders;
        }

        // スペクテイターと物理演算無効のEntityは対象外
        if (entity.isSpectator() || entity.noPhysics) {
            return entityColliders;
        }

        // 移動先も含めて衝突形状を検索
        AABB search = boundingBox
                .expandTowards(movement)
                .inflate(0.05);

        // 電柱設備の衝突形状を取得
        List<VoxelShape> poleCollisions =
                PoleCollisionUtil.getCollisionShapes(
                        level,
                        search
                );

        if (poleCollisions.isEmpty()) {
            return entityColliders;
        }

        // Minecraft側のリストを変更しない
        List<VoxelShape> combinedCollisions =
                new ArrayList<>(entityColliders);

        combinedCollisions.addAll(poleCollisions);

        return combinedCollisions;
    }
}
