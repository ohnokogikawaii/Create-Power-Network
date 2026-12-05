
package com.github.ohnokogikawaii.mixin;

import com.github.ohnokogikawaii.utility_pole.PoleCollisionUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(Entity.class)
public abstract class EntityCollisionMixin {

    @Inject(
            method = "collideBoundingBox",
            at = @At("HEAD")
    )
    private static void powernetwork$addPoleCollisions(
            Entity entity,
            Vec3 movement,
            AABB boundingBox,
            Level level,
            List<VoxelShape> entityColliders,
            CallbackInfoReturnable<Vec3> callback
    ) {
        if (entity == null
                || level == null
                || entityColliders == null
                || entity.isSpectator()
                || entity.noPhysics) {
            return;
        }

        AABB search = boundingBox
                .expandTowards(movement)
                .inflate(0.05);

        List<VoxelShape> poleCollisions =
                PoleCollisionUtil.getCollisionShapes(level, search);

        if (poleCollisions.isEmpty()) {
            return;
        }

        List<VoxelShape> combinedCollisions =
                new ArrayList<>(entityColliders);

        combinedCollisions.addAll(poleCollisions);

        cir.setReturnValue(
                Entity.collideBoundingBox(
                        entity,
                        movement,
                        boundingBox,
                        level,
                        combinedCollisions
                )
        );
    }
}
