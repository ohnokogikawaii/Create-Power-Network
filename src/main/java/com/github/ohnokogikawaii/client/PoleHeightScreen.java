
package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.network.PoleNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public class PoleHeightScreen extends Screen {

    private final BlockPos polePos;

    private int height;

    private String statusMessage = "";

    private Button decreaseButton;
    private Button increaseButton;

    public PoleHeightScreen(
            BlockPos polePos,
            int height
    ) {
        super(Component.literal("電柱設定"));

        this.polePos = polePos;
        this.height = height;
    }

    public BlockPos getPolePos() {
        return polePos;
    }

    public void updateHeight(
            int newHeight,
            boolean success
    ) {
        this.height = newHeight;

        if (success) {
            statusMessage = "高さを変更しました。";
        } else {
            statusMessage = "変更できません。障害物や取付金具を確認してください。";
        }

        updateButtons();
    }

    @Override
    protected void init() {
        int centerX = width / 2;
        int centerY = height / 2;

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

        addRenderableWidget(
                Button.builder(
                        Component.literal("閉じる"),
                        button -> onClose()
                ).bounds(
                        centerX - 40,
                        centerY + 45,
                        80,
                        20
                ).build()
        );

        updateButtons();
    }

    private void requestHeightChange(int amount) {
        int requestedHeight = height + amount;

        if (requestedHeight < 1
                || requestedHeight >
                com.github.ohnokogikawaii.utility_pole
                        .PoleBlockEntity.MAX_ABOVE_GROUND_HEIGHT) {
            return;
        }

        statusMessage = "変更を確認しています...";

        updateButtons();

        PoleNetwork.requestSetHeight(
                polePos,
                requestedHeight
        );
    }

    private void updateButtons() {
        if (decreaseButton != null) {
            decreaseButton.active = height > 1;
        }

        if (increaseButton != null) {
            increaseButton.active =
                    height <
                            com.github.ohnokogikawaii.utility_pole
                                    .PoleBlockEntity.MAX_ABOVE_GROUND_HEIGHT;
        }
    }

    @Override
    public void render(
            GuiGraphics guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        renderBackground(
                guiGraphics,
                mouseX,
                mouseY,
                partialTick
        );

        int centerX = width / 2;
        int centerY = height / 2;

        guiGraphics.drawCenteredString(
                font,
                "電柱設定",
                centerX,
                centerY - 55,
                0xFFFFFF
        );

        guiGraphics.drawCenteredString(
                font,
                "地上部分の高さ",
                centerX,
                centerY - 30,
                0xFFFFFF
        );

        guiGraphics.drawCenteredString(
                font,
                height + " ブロック",
                centerX,
                centerY - 12,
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
            guiGraphics.drawCenteredString(
                    font,
                    statusMessage,
                    centerX,
                    centerY + 75,
                    0xFFFFFF
            );
        }

        super.render(
                guiGraphics,
                mouseX,
                mouseY,
                partialTick
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
