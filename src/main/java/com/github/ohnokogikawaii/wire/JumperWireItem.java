package com.github.ohnokogikawaii.wire;

import com.github.ohnokogikawaii.client.JumperControlPointPlacement;
import com.github.ohnokogikawaii.insulator.StrainInsulatorBlock;
import com.github.ohnokogikawaii.insulator.StrainInsulatorBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class JumperWireItem extends WireItem {

    private record Selection(
            BlockPos pos,
            Vec3 connection
    ) {}

    private record PendingPlacement(
            BlockPos startPos,
            BlockPos endPos,
            Vec3 startConnection,
            Vec3 endConnection,
            net.minecraft.resources.ResourceLocation wireTypeId
    ) {}

    // サーバー側の始点選択
    private static final Map<UUID, Selection> STARTS =
            new ConcurrentHashMap<>();

    // サーバー側の仮設置情報
    private static final Map<UUID, PendingPlacement> PENDING =
            new ConcurrentHashMap<>();

    // クライアント側の始点選択
    private static final Map<UUID, Selection> CLIENT_STARTS =
            new ConcurrentHashMap<>();

    public JumperWireItem(
            Properties properties,
            net.minecraft.resources.ResourceLocation wireTypeId
    ) {
        super(properties, wireTypeId);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {

        Level level = context.getLevel();
        Player player = context.getPlayer();

        if (player == null) {
            return InteractionResult.PASS;
        }

        UUID playerId = player.getUUID();

        // Shift右クリックでキャンセル
        if (player.isShiftKeyDown()) {

            STARTS.remove(playerId);
            PENDING.remove(playerId);
            CLIENT_STARTS.remove(playerId);

            if (!level.isClientSide) {
                player.displayClientMessage(
                        Component.literal(
                                "ジャンパ線の敷設をキャンセルしました。"
                        ).withStyle(ChatFormatting.YELLOW),
                        true
                );
            }

            return InteractionResult.SUCCESS;
        }

        BlockPos clickedPos =
                context.getClickedPos().immutable();

        if (!(level.getBlockState(clickedPos).getBlock()
                instanceof StrainInsulatorBlock strainInsulator)) {
            return InteractionResult.PASS;
        }

        if (!(level.getBlockEntity(clickedPos)
                instanceof StrainInsulatorBlockEntity clickedEntity)) {
            return InteractionResult.SUCCESS;
        }

        Vec3 connection =
                strainInsulator.getJumperWirePosition(
                        level.getBlockState(clickedPos),
                        clickedPos
                );

        /*
         * クライアント側の処理
         *
         * 1つ目の碍子を記憶し、
         * 2つ目の碍子を選択したら仮設置を開始する。
         */
        if (level.isClientSide) {

            Selection start = CLIENT_STARTS.get(playerId);

            if (start == null) {

                if (!clickedEntity.canAddJumperWire()) {
                    return InteractionResult.SUCCESS;
                }

                CLIENT_STARTS.put(
                        playerId,
                        new Selection(clickedPos, connection)
                );

                return InteractionResult.SUCCESS;
            }

            if (start.pos().equals(clickedPos)) {
                return InteractionResult.SUCCESS;
            }

            if (!clickedEntity.canAddJumperWire()) {
                return InteractionResult.SUCCESS;
            }

            CLIENT_STARTS.remove(playerId);

            /*
             * 仮のWireEntityを作成して制御点編集モードへ渡す。
             * このEntityはワールドには登録しない。
             */
            JumperControlPointPlacement.startNewPlacement(
                    level,
                    start.connection(),
                    connection,
                    start.pos(),
                    clickedPos,
                    getWireTypeId()
            );

            return InteractionResult.SUCCESS;
        }

        /*
         * サーバー側の処理
         *
         * この段階ではWireEntityを生成・登録しない。
         * 最終確定パケットを受信した時点で生成する。
         */

        Selection start = STARTS.get(playerId);

        // 1つ目の碍子を選択
        if (start == null) {

            if (!clickedEntity.canAddJumperWire()) {
                player.displayClientMessage(
                        Component.literal(
                                "この耐張碍子には、これ以上ジャンパ線を接続できません。"
                        ).withStyle(ChatFormatting.RED),
                        true
                );

                return InteractionResult.SUCCESS;
            }

            STARTS.put(
                    playerId,
                    new Selection(clickedPos, connection)
            );

            player.displayClientMessage(
                    Component.literal(
                            "ジャンパ線の始点を設定しました。次の耐張碍子を選択してください。"
                    ).withStyle(ChatFormatting.YELLOW),
                    true
            );

            return InteractionResult.SUCCESS;
        }

        // 同じ碍子は選択できない
        if (start.pos().equals(clickedPos)) {
            player.displayClientMessage(
                    Component.literal(
                            "始点とは別の耐張碍子を選択してください。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );

            return InteractionResult.SUCCESS;
        }

        if (!(level.getBlockEntity(start.pos())
                instanceof StrainInsulatorBlockEntity startEntity)
                || !startEntity.canAddJumperWire()) {

            STARTS.remove(playerId);

            player.displayClientMessage(
                    Component.literal(
                            "始点の耐張碍子が無効、または接続数が上限に達しています。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );

            return InteractionResult.SUCCESS;
        }

        if (!clickedEntity.canAddJumperWire()) {
            player.displayClientMessage(
                    Component.literal(
                            "終点の耐張碍子はジャンパ線の接続数が上限に達しています。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );

            return InteractionResult.SUCCESS;
        }

        // 同じ碍子間に既存のジャンパ線がないか確認
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {

            for (UUID wireId : startEntity.getJumperWireIds()) {

                if (!clickedEntity.getJumperWireIds().contains(wireId)) {
                    continue;
                }

                if (serverLevel.getEntity(wireId)
                        instanceof WireEntity existing
                        && existing.isAlive()
                        && existing.isJumperWire()) {

                    player.displayClientMessage(
                            Component.literal(
                                    "この耐張碍子間には既にジャンパ線があります。"
                            ).withStyle(ChatFormatting.RED),
                            true
                    );

                    return InteractionResult.SUCCESS;
                }
            }
        }

        // 電線の長さを確認
        WireType wireType =
                WireTypeManager.get(getWireTypeId());

        if (wireType == null) {
            STARTS.remove(playerId);
            return InteractionResult.SUCCESS;
        }

        double distance =
                start.connection().distanceTo(connection);

        if (distance < wireType.getMinimumLength()
                || distance > wireType.getMaximumLength()) {

            player.displayClientMessage(
                    Component.literal(
                            "ジャンパ線の長さが設定範囲外です。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );

            return InteractionResult.SUCCESS;
        }

        // 終点まで選択した状態を保存する。ここではまだ設置しない。
        PENDING.put(
                playerId,
                new PendingPlacement(
                        start.pos(),
                        clickedPos,
                        start.connection(),
                        connection,
                        getWireTypeId()
                )
        );

        STARTS.remove(playerId);

        player.displayClientMessage(
                Component.literal(
                        "ジャンパ線の経路を調整してください。左クリック2回で設置します。"
                ).withStyle(ChatFormatting.YELLOW),
                true
        );

        return InteractionResult.SUCCESS;
    }

    /**
     * 最終確定時にネットワーク処理から呼び出す。
     */
    public static PendingPlacement getPendingPlacement(UUID playerId) {
        return PENDING.get(playerId);
    }

    /**
     * 仮設置情報を解除する。
     */
    public static void clearPendingPlacement(UUID playerId) {
        PENDING.remove(playerId);
    }
}