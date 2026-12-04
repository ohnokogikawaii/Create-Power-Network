package com.github.ohnokogikawaii.network;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.wire.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.github.ohnokogikawaii.insulator.StrainInsulatorBlock;
import com.github.ohnokogikawaii.insulator.StrainInsulatorBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.UUID;

@EventBusSubscriber(
        modid = PowerNetwork.MODID,
        bus = EventBusSubscriber.Bus.MOD
)
public final class JumperControlPointNetwork {

    private JumperControlPointNetwork() {
    }

    /**
     * クライアントからサーバーへ制御点の確定座標を送るパケット。
     */
    public record AddControlPointPayload(
            int wireEntityId,
            double x,
            double y,
            double z
    ) implements CustomPacketPayload {

        public static final Type<AddControlPointPayload> TYPE =
                new Type<>(
                        ResourceLocation.fromNamespaceAndPath(
                                PowerNetwork.MODID,
                                "add_jumper_control_point"
                        )
                );

        public static final StreamCodec<
                RegistryFriendlyByteBuf,
                AddControlPointPayload
                > STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT,
                AddControlPointPayload::wireEntityId,
                ByteBufCodecs.DOUBLE,
                AddControlPointPayload::x,
                ByteBufCodecs.DOUBLE,
                AddControlPointPayload::y,
                ByteBufCodecs.DOUBLE,
                AddControlPointPayload::z,
                AddControlPointPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * 新規ジャンパ線の設置確定要求。
     *
     * 座標は制御点の保存座標（描画位置からYを0.5引いた値）。
     */
    public record CreateJumperWirePayload(
            BlockPos startPos,
            BlockPos endPos,
            ResourceLocation wireTypeId,
            double x,
            double y,
            double z
    ) implements CustomPacketPayload {

        public static final Type<CreateJumperWirePayload> TYPE =
                new Type<>(
                        ResourceLocation.fromNamespaceAndPath(
                                PowerNetwork.MODID,
                                "create_jumper_wire"
                        )
                );

        public static final StreamCodec<
                RegistryFriendlyByteBuf,
                CreateJumperWirePayload
                > STREAM_CODEC = new StreamCodec<>() {

            @Override
            public CreateJumperWirePayload decode(RegistryFriendlyByteBuf buffer) {
                BlockPos startPos = BlockPos.STREAM_CODEC.decode(buffer);
                BlockPos endPos = BlockPos.STREAM_CODEC.decode(buffer);
                ResourceLocation wireTypeId =
                        ResourceLocation.STREAM_CODEC.decode(buffer);

                double x = buffer.readDouble();
                double y = buffer.readDouble();
                double z = buffer.readDouble();

                return new CreateJumperWirePayload(
                        startPos, endPos, wireTypeId, x, y, z
                );
            }

            @Override
            public void encode(
                    RegistryFriendlyByteBuf buffer,
                    CreateJumperWirePayload payload
            ) {
                BlockPos.STREAM_CODEC.encode(buffer, payload.startPos());
                BlockPos.STREAM_CODEC.encode(buffer, payload.endPos());
                ResourceLocation.STREAM_CODEC.encode(buffer, payload.wireTypeId());

                buffer.writeDouble(payload.x());
                buffer.writeDouble(payload.y());
                buffer.writeDouble(payload.z());
            }
        };



        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * 既存の制御点の移動要求。
     */
    public record MoveControlPointPayload(
            int wireEntityId,
            int index,
            double x,
            double y,
            double z
    ) implements CustomPacketPayload {

        public static final Type<MoveControlPointPayload> TYPE =
                new Type<>(
                        ResourceLocation.fromNamespaceAndPath(
                                PowerNetwork.MODID,
                                "move_jumper_control_point"
                        )
                );

        public static final StreamCodec<
                RegistryFriendlyByteBuf,
                MoveControlPointPayload
                > STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT,
                MoveControlPointPayload::wireEntityId,
                ByteBufCodecs.VAR_INT,
                MoveControlPointPayload::index,
                ByteBufCodecs.DOUBLE,
                MoveControlPointPayload::x,
                ByteBufCodecs.DOUBLE,
                MoveControlPointPayload::y,
                ByteBufCodecs.DOUBLE,
                MoveControlPointPayload::z,
                MoveControlPointPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * 制御点の順番変更要求。
     */
    public record ReorderControlPointPayload(
            int wireEntityId,
            int fromIndex,
            int toIndex
    ) implements CustomPacketPayload {

        public static final Type<ReorderControlPointPayload> TYPE =
                new Type<>(
                        ResourceLocation.fromNamespaceAndPath(
                                PowerNetwork.MODID,
                                "reorder_jumper_control_point"
                        )
                );

        public static final StreamCodec<
                RegistryFriendlyByteBuf,
                ReorderControlPointPayload
                > STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT,
                ReorderControlPointPayload::wireEntityId,
                ByteBufCodecs.VAR_INT,
                ReorderControlPointPayload::fromIndex,
                ByteBufCodecs.VAR_INT,
                ReorderControlPointPayload::toIndex,
                ReorderControlPointPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

    }

    /**
     * パケット登録。
     */
    @SubscribeEvent
    public static void registerPayloads(
            RegisterPayloadHandlersEvent event
    ) {
        event.registrar("1").playToServer(
                AddControlPointPayload.TYPE,
                AddControlPointPayload.STREAM_CODEC,
                JumperControlPointNetwork::handleAddControlPoint
        );
        event.registrar("1").playToServer(
                ReorderControlPointPayload.TYPE,
                ReorderControlPointPayload.STREAM_CODEC,
                JumperControlPointNetwork::handleReorderControlPoint
        );

        event.registrar("1").playToServer(
                MoveControlPointPayload.TYPE,
                MoveControlPointPayload.STREAM_CODEC,
                JumperControlPointNetwork::handleMoveControlPoint
        );

        event.registrar("1").playToServer(
                CreateJumperWirePayload.TYPE,
                CreateJumperWirePayload.STREAM_CODEC,
                JumperControlPointNetwork::handleCreateJumperWire
        );
    }

    /**
     * 制御点追加要求をサーバー側で処理する。
     */
    private static void handleAddControlPoint(
            AddControlPointPayload payload,
            IPayloadContext context
    ) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }

        if (!Double.isFinite(payload.x())
                || !Double.isFinite(payload.y())
                || !Double.isFinite(payload.z())) {
            return;
        }

        if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }

        if (!(level.getEntity(payload.wireEntityId())
                instanceof WireEntity wire)) {
            return;
        }

        // ジャンパ線以外には追加しない。
        if (!wire.isAlive() || !wire.isJumperWire()) {
            return;
        }

        Vec3 position = new Vec3(
                payload.x(),
                payload.y(),
                payload.z()
        );

        // プレイヤーから離れすぎた位置への追加を防止する。
        if (player.position().distanceToSqr(position) > 64.0) {
            return;
        }

        // ワールド外の座標を拒否する。
        BlockPos blockPos = BlockPos.containing(position);

        if (!level.isInWorldBounds(blockPos)
                || !level.getWorldBorder().isWithinBounds(blockPos)) {
            return;
        }

        // Geometry側でYを0.5加算するため、
        // 保存座標は描画位置から0.5引いた値にする。
        Vec3 storedPosition = position.add(0.0, -0.5, 0.0);

        if (!wire.addJumperControlPoint(storedPosition)) {
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.literal(
                            "制御点を追加できません。最大数に達している可能性があります。"
                    ),
                    true
            );
        }
        // 制御点追加後の仮経路を生成する。
        var previewPath = JumperWireGeometry.getPath(
                wire,
                storedPosition,
                -1
        );

// 障害物との衝突を確認する。
        if (!WireCollisionUtil.canPlaceJumperPath(
                level,
                wire,
                previewPath
        )) {
            player.displayClientMessage(
                    Component.literal(
                            "制御点を追加すると電線が障害物に接触します。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        if (!wire.addJumperControlPoint(storedPosition)) {
            player.displayClientMessage(
                    Component.literal(
                            "制御点を追加できません。最大数に達している可能性があります。"
                    ),
                    true
            );
        }
    }

    /**
     * クライアントから制御点追加を要求する。
     */
    public static void requestAddControlPoint(
            int wireEntityId,
            Vec3 position
    ) {
        PacketDistributor.sendToServer(
                new AddControlPointPayload(
                        wireEntityId,
                        position.x,
                        position.y,
                        position.z
                )
        );
    }

    /**
     * 制御点の順番変更要求をサーバー側で処理する。
     */
    private static void handleReorderControlPoint(
            ReorderControlPointPayload payload,
            IPayloadContext context
    ) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }

        if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }

        if (!(level.getEntity(payload.wireEntityId())
                instanceof WireEntity wire)) {
            return;
        }

        if (!wire.isAlive() || !wire.isJumperWire()) {
            return;
        }

        // 順番変更の対象が存在するか確認する。
        int count = wire.getJumperControlPoints().size();

        if (payload.fromIndex() < 0
                || payload.fromIndex() >= count
                || payload.toIndex() < 0
                || payload.toIndex() >= count) {
            return;
        }

        // 電線の端点または制御点のいずれかに
        // プレイヤーが8ブロック以内にいることを確認する。
        boolean nearWire =
                player.position().distanceToSqr(
                        wire.getEndpointAWorldPosition()
                ) <= 64.0
                        || player.position().distanceToSqr(
                        wire.getEndpointBWorldPosition()
                ) <= 64.0;

        if (!nearWire) {
            for (Vec3 point : wire.getJumperControlPoints()) {
                if (player.position().distanceToSqr(point) <= 64.0) {
                    nearWire = true;
                    break;
                }
            }
        }

        if (!nearWire) {
            return;
        }

        // まず仮に順番を変更する。
        if (!wire.reorderJumperControlPoint(
                payload.fromIndex(),
                payload.toIndex()
        )) {
            return;
        }

// 並べ替え後の経路を検査する。
        var previewPath = JumperWireGeometry.getPath(wire);

        if (!WireCollisionUtil.canPlaceJumperPath(
                level,
                wire,
                previewPath
        )) {
            // 衝突する場合は元の順番に戻す。
            wire.reorderJumperControlPoint(
                    payload.toIndex(),
                    payload.fromIndex()
            );

            player.displayClientMessage(
                    Component.literal(
                            "並べ替えると電線が障害物に接触します。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );
        }
    }

    /**
     * クライアントから制御点の順番変更を要求する。
     */
    public static void requestReorderControlPoint(
            int wireEntityId,
            int fromIndex,
            int toIndex
    ) {
        PacketDistributor.sendToServer(
                new ReorderControlPointPayload(
                        wireEntityId,
                        fromIndex,
                        toIndex
                )
        );
    }

    /**
     * 既存の制御点の移動要求をサーバー側で処理する。
     */
    private static void handleMoveControlPoint(
            MoveControlPointPayload payload,
            IPayloadContext context
    ) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }

        if (!Double.isFinite(payload.x())
                || !Double.isFinite(payload.y())
                || !Double.isFinite(payload.z())) {
            return;
        }

        if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }

        if (!(level.getEntity(payload.wireEntityId())
                instanceof WireEntity wire)) {
            return;
        }

        if (!wire.isAlive() || !wire.isJumperWire()) {
            return;
        }

        var points = wire.getJumperControlPoints();

        if (payload.index() < 0
                || payload.index() >= points.size()) {
            return;
        }

        // 移動前の制御点から8ブロック以内であることを確認。
        Vec3 oldPosition = points.get(payload.index());

        if (player.position().distanceToSqr(oldPosition) > 64.0) {
            return;
        }

        // 描画位置を受信する。
        Vec3 displayPosition = new Vec3(
                payload.x(),
                payload.y(),
                payload.z()
        );

        // 移動先もプレイヤーから8ブロック以内に制限。
        if (player.position().distanceToSqr(displayPosition) > 64.0) {
            return;
        }

        BlockPos blockPos = BlockPos.containing(displayPosition);

        if (!level.isInWorldBounds(blockPos)
                || !level.getWorldBorder().isWithinBounds(blockPos)) {
            return;
        }

        // Geometry側の+0.5Yに合わせて保存座標へ戻す。
        Vec3 storedPosition = displayPosition.add(0.0, -0.5, 0.0);

        // 制御点移動後の仮経路を生成する。
        var previewPath = JumperWireGeometry.getPath(
                wire,
                storedPosition,
                payload.index()
        );

// 障害物との衝突を確認する。
        if (!WireCollisionUtil.canPlaceJumperPath(
                level,
                wire,
                previewPath
        )) {
            player.displayClientMessage(
                    Component.literal(
                            "制御点を移動すると電線が障害物に接触します。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

// 問題がなければ移動を確定する。
        wire.moveJumperControlPoint(
                payload.index(),
                storedPosition
        );
    }

    /**
     * クライアントから既存制御点の移動を要求する。
     *
     * positionは箱の描画位置。
     */
    public static void requestMoveControlPoint(
            int wireEntityId,
            int index,
            Vec3 position
    ) {
        PacketDistributor.sendToServer(
                new MoveControlPointPayload(
                        wireEntityId,
                        index,
                        position.x,
                        position.y,
                        position.z
                )
        );
    }

    /**
     * 新規ジャンパ線の設置をサーバー側で確定する。
     */
    private static void handleCreateJumperWire(
            CreateJumperWirePayload payload,
            IPayloadContext context
    ) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }

        if (!(player.level()
                instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }

        /*
         * 仮設置情報を取得する。
         * 一度取得したら直ちに消し、同じ要求の再送を防ぐ。
         */
        JumperWireItem.PendingPlacement pending =
                JumperWireItem.getPendingPlacement(player.getUUID());

        JumperWireItem.clearPendingPlacement(player.getUUID());

        if (pending == null) {
            return;
        }

        // クライアントから送られた碍子位置・電線種類が一致するか確認。
        if (!pending.startPos().equals(payload.startPos())
                || !pending.endPos().equals(payload.endPos())
                || !pending.wireTypeId().equals(payload.wireTypeId())) {
            return;
        }

        // 座標の不正値を拒否。
        if (!Double.isFinite(payload.x())
                || !Double.isFinite(payload.y())
                || !Double.isFinite(payload.z())) {
            return;
        }

        Vec3 storedPosition = new Vec3(
                payload.x(),
                payload.y(),
                payload.z()
        );

        Vec3 displayPosition = storedPosition.add(0.0, 0.5, 0.0);

        BlockPos controlBlockPos = BlockPos.containing(displayPosition);

        if (!level.isInWorldBounds(controlBlockPos)
                || !level.getWorldBorder().isWithinBounds(controlBlockPos)) {
            return;
        }

        // 両方の碍子が現在も存在することを確認。
        if (!level.hasChunkAt(pending.startPos())
                || !level.hasChunkAt(pending.endPos())) {
            return;
        }

        if (!(level.getBlockState(pending.startPos()).getBlock()
                instanceof StrainInsulatorBlock)
                || !(level.getBlockState(pending.endPos()).getBlock()
                instanceof StrainInsulatorBlock)) {
            return;
        }

        BlockEntity startBlockEntity =
                level.getBlockEntity(pending.startPos());

        BlockEntity endBlockEntity =
                level.getBlockEntity(pending.endPos());

        if (!(startBlockEntity instanceof StrainInsulatorBlockEntity startEntity)
                || !(endBlockEntity instanceof StrainInsulatorBlockEntity endEntity)) {
            return;
        }

        // 両方の碍子に接続余裕があることを確認。
        if (!startEntity.canAddJumperWire()
                || !endEntity.canAddJumperWire()) {
            player.displayClientMessage(
                    Component.literal(
                            "碍子のジャンパ線接続数が上限に達しています。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        // プレイヤーから極端に離れた位置への設置を拒否。
        if (player.position().distanceToSqr(displayPosition) > 64.0
                || player.position().distanceToSqr(
                pending.startConnection()) > 64.0
                || player.position().distanceToSqr(
                pending.endConnection()) > 64.0) {
            return;
        }

        // 電線種類を取得。
        WireType wireType;

        try {
            wireType = WireTypeManager.get(pending.wireTypeId());
        } catch (RuntimeException exception) {
            player.displayClientMessage(
                    Component.literal(
                            "電線の種類を読み込めませんでした。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        if (wireType == null) {
            return;
        }

        // 両端間の長さを再確認。
        double distance =
                pending.startConnection().distanceTo(
                        pending.endConnection()
                );

        if (distance < wireType.getMinimumLength()
                || distance > wireType.getMaximumLength()) {
            player.displayClientMessage(
                    Component.literal(
                            "ジャンパ線の長さが設定範囲外です。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        // 同じ碍子間に既存のジャンパ線がないか確認。
        for (UUID wireId : startEntity.getJumperWireIds()) {

            if (!endEntity.getJumperWireIds().contains(wireId)) {
                continue;
            }

            if (level.getEntity(wireId) instanceof WireEntity existing
                    && existing.isAlive()
                    && existing.isJumperWire()) {

                player.displayClientMessage(
                        Component.literal(
                                "この耐張碍子間には既にジャンパ線があります。"
                        ).withStyle(ChatFormatting.RED),
                        true
                );
                return;
            }
        }

        // 新しいジャンパ線を生成する。
        WireEntity wire = new WireEntity(
                level,
                pending.startConnection(),
                pending.endConnection(),
                pending.startPos(),
                pending.endPos(),
                false,
                false,
                pending.wireTypeId()
        );

        wire.setJumperWire(true);

        // 編集した中間制御点を登録。
        if (!wire.addJumperControlPoint(storedPosition)) {
            player.displayClientMessage(
                    Component.literal(
                            "ジャンパ線の制御点を登録できませんでした。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        /*
         * 設置前に経路全体の衝突を確認する。
         * 障害物があればエンティティを生成しない。
         */
        if (!WireCollisionUtil.canPlaceWire(level, wire)) {
            player.displayClientMessage(
                    Component.literal(
                            "ジャンパ線の経路に障害物があります。経路を変更してください。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        // ワールドへ追加。
        if (!level.addFreshEntity(wire)) {
            player.displayClientMessage(
                    Component.literal(
                            "ジャンパ線を設置できませんでした。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        // 始点の碍子へ登録。
        if (!startEntity.addJumperWire(wire.getUUID())) {
            wire.discard();

            player.displayClientMessage(
                    Component.literal(
                            "始点の碍子にジャンパ線を登録できませんでした。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        // 終点の碍子へ登録。
        if (!endEntity.addJumperWire(wire.getUUID())) {
            startEntity.removeJumperWire(wire.getUUID());
            wire.discard();

            player.displayClientMessage(
                    Component.literal(
                            "終点の碍子にジャンパ線を登録できませんでした。"
                    ).withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        player.displayClientMessage(
                Component.literal(
                        "ジャンパ線を設置しました。"
                ).withStyle(ChatFormatting.GREEN),
                true
        );
    }

    /**
     * クライアントから新規ジャンパ線の設置を要求する。
     *
     * storedPositionはYを0.5引いた保存座標。
     */
    public static void requestCreateJumperWire(
            BlockPos startPos,
            BlockPos endPos,
            ResourceLocation wireTypeId,
            Vec3 storedPosition
    ) {
        PacketDistributor.sendToServer(
                new CreateJumperWirePayload(
                        startPos,
                        endPos,
                        wireTypeId,
                        storedPosition.x,
                        storedPosition.y,
                        storedPosition.z
                )
        );
    }
}