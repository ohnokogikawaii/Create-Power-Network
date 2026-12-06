package com.github.ohnokogikawaii.mixin;

import com.github.ohnokogikawaii.client.JumperControlPointPlacement;
import com.github.ohnokogikawaii.client.PoleCrossarmPlacement;
import com.github.ohnokogikawaii.client.PoleInsulatorPlacement;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @Shadow
    private double accumulatedDX;

    @Shadow
    private double accumulatedDY;

    /**
     * ジャンパ制御点の移動中はカメラ回転を止め、
     * マウス上下の移動量を制御点の高さへ渡す。
     */
    @Inject(
            method = "handleAccumulatedMovement",
            at = @At("HEAD"),
            cancellable = true
    )
    private void powernetwork$handleJumperControlPointMouse(
            CallbackInfo callback
    ) {
        // 碍子設置プレビュー中
        if (PoleInsulatorPlacement.isActive()) {
            PoleInsulatorPlacement.applyMouseDelta(
                    this.accumulatedDX,
                    this.accumulatedDY
            );

            this.accumulatedDX = 0.0;
            this.accumulatedDY = 0.0;

            callback.cancel();
            return;
        }

        // 腕金設置プレビュー中
        if (PoleCrossarmPlacement.isActive()) {
            PoleCrossarmPlacement.applyMouseDelta(
                    this.accumulatedDX,
                    this.accumulatedDY
            );

            this.accumulatedDX = 0.0;
            this.accumulatedDY = 0.0;

            callback.cancel();
            return;
        }

        // 既存のジャンパ制御点操作
        if (!JumperControlPointPlacement.isMoving()) {
            return;
        }

        JumperControlPointPlacement.applyMouseVerticalDelta(
                this.accumulatedDY
        );

        this.accumulatedDX = 0.0;
        this.accumulatedDY = 0.0;

        callback.cancel();
    }
}