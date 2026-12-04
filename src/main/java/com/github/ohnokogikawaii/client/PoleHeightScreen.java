package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.network.PoleNetwork;
import com.github.ohnokogikawaii.utility_pole.PoleBlockEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public class PoleHeightScreen extends Screen {

    private final BlockPos polePos;

    private int poleHeight;

    private String statusMessage = "";

    private boolean removed = false;

    private Button decreaseButton;
    private Button increaseButton;
    private Button removeButton;

    public PoleHeightScreen(
            BlockPos polePos,
            int height
    ) {
        super(Component.literal("電柱設定"));

        this.polePos = polePos;
        this.poleHeight = height;
    }

    public BlockPos getPolePos() {
        return polePos;
    }

    public void updateStatus(
            int newHeight,
            boolean success,
            String message,
            boolean removed
    ) {
        this.poleHeight = newHeight;
        this.statusMessage = message;
        this.removed = removed;

        updateButtons();
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        decreaseButton = addRenderableWidget(
                Button.builder(
                        Component.literal("－"),
                        button -> requestHeightChange(-1)
                ).bounds(
                        centerX - 100,
                        centerY + 5,
                        40,
                        20
                ).build()
        );

        increaseButton = addRenderableWidget(
                Button.builder(
                        Component.literal("＋"),
                        button -> requestHeightChange(1)
                ).bounds(
                        centerX + 60,
                        centerY + 5,
                        40,
                        20
                ).build()
        );

        removeButton = addRenderableWidget(
                Button.builder(
                        Component.literal("電柱を撤去"),
                        button -> requestRemovePole()
                ).bounds(
                        centerX - 55,
                        centerY + 55,
                        110,
                        20
                ).build()
        );

        addRenderableWidget(
                Button.builder(
                        Component.literal("閉じる"),
                        button -> onClose()
                ).bounds(
                        centerX - 40,
                        centerY + 85,
                        80,
                        20
                ).build()
        );

        updateButtons();
    }

    private void requestHeightChange(int amount) {
        if (removed) {
            return;
        }

        int requestedHeight = poleHeight + amount;

        if (requestedHeight < 1
                || requestedHeight >
                PoleBlockEntity.MAX_ABOVE_GROUND_HEIGHT) {
            return;
        }

        statusMessage = "高さを変更しています...";
        updateButtons();

        PoleNetwork.requestSetHeight(
                polePos,
                requestedHeight
        );
    }

    private void requestRemovePole() {
        if (removed) {
            return;
        }

        statusMessage = "撤去可能か確認しています...";
        updateButtons();

        PoleNetwork.requestRemovePole(polePos);
    }

    private void updateButtons() {
        if (decreaseButton != null) {
            decreaseButton.active =
                    !removed && poleHeight > 1;
        }

        if (increaseButton != null) {
            increaseButton.active =
                    !removed &&
                            poleHeight < PoleBlockEntity.MAX_ABOVE_GROUND_HEIGHT;
        }

        if (removeButton != null) {
            removeButton.active = !removed;
        }
    }

    @Override
    public void renderBackground(
            GuiGraphics guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        // ワールドを暗くする。ぼかしは使用しない
        guiGraphics.fill(
                0,
                0,
                this.width,
                this.height,
                0x80000000
        );

        int centerX = this.width / 2;
        int centerY = this.height / 2;

        // GUI本体の背景
        guiGraphics.fill(
                centerX - 125,
                centerY - 75,
                centerX + 125,
                centerY + 125,
                0xFF202020
        );
    }

    @Override
    public void render(
            GuiGraphics guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        // 背景とボタンを先に描画
        super.render(
                guiGraphics,
                mouseX,
                mouseY,
                partialTick
        );

        int centerX = this.width / 2;
        int centerY = this.height / 2;

        // GUIの文字を最後に描画
        guiGraphics.drawCenteredString(
                font,
                "電柱設定",
                centerX,
                centerY - 60,
                0xFFFFFF
        );

        guiGraphics.drawCenteredString(
                font,
                "地上部分の高さ",
                centerX,
                centerY - 35,
                0xFFFFFF
        );

        guiGraphics.drawCenteredString(
                font,
                poleHeight + " ブロック",
                centerX,
                centerY - 17,
                0xFFFF55
        );

        guiGraphics.drawCenteredString(
                font,
                "地中部分の深さ：3ブロック（固定）",
                centerX,
                centerY + 32,
                0xAAAAAA
        );

        if (!statusMessage.isEmpty()) {
            int messageColor = statusMessage.contains("できません")
                    ? 0xFFFF5555
                    : 0xFFFFFF;

            guiGraphics.drawCenteredString(
                    font,
                    statusMessage,
                    centerX,
                    centerY + 112,
                    messageColor
            );
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}