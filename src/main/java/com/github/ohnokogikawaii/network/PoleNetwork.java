package com.github.ohnokogikawaii.network;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.utility_pole.PoleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(
        modid = PowerNetwork.MODID,
        bus = EventBusSubscriber.Bus.MOD
)
public final class PoleNetwork {

    private PoleNetwork() {
    }

    public record OpenPoleScreenPayload(
            BlockPos pos,
            int height,
            boolean success,
            String message,
            boolean removed
    ) implements CustomPacketPayload {

        public static final Type<OpenPoleScreenPayload> TYPE =
                new Type<>(
                        ResourceLocation.fromNamespaceAndPath(
                                PowerNetwork.MODID,
                                "open_pole_screen"
                        )
                );

        public static final StreamCodec<
                RegistryFriendlyByteBuf,
                OpenPoleScreenPayload
                > STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC,
                OpenPoleScreenPayload::pos,
                ByteBufCodecs.VAR_INT,
                OpenPoleScreenPayload::height,
                ByteBufCodecs.BOOL,
                OpenPoleScreenPayload::success,
                ByteBufCodecs.STRING_UTF8,
                OpenPoleScreenPayload::message,
                ByteBufCodecs.BOOL,
                OpenPoleScreenPayload::removed,
                OpenPoleScreenPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SetPoleHeightPayload(
            BlockPos pos,
            int height
    ) implements CustomPacketPayload {

        public static final Type<SetPoleHeightPayload> TYPE =
                new Type<>(
                        ResourceLocation.fromNamespaceAndPath(
                                PowerNetwork.MODID,
                                "set_pole_height"
                        )
                );

        public static final StreamCodec<
                RegistryFriendlyByteBuf,
                SetPoleHeightPayload
                > STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC,
                SetPoleHeightPayload::pos,
                ByteBufCodecs.VAR_INT,
                SetPoleHeightPayload::height,
                SetPoleHeightPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record RemovePolePayload(
            BlockPos pos
    ) implements CustomPacketPayload {

        public static final Type<RemovePolePayload> TYPE =
                new Type<>(
                        ResourceLocation.fromNamespaceAndPath(
                                PowerNetwork.MODID,
                                "remove_pole"
                        )
                );

        public static final StreamCodec<
                RegistryFriendlyByteBuf,
                RemovePolePayload
                > STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC,
                RemovePolePayload::pos,
                RemovePolePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    public static void registerPayloads(
            RegisterPayloadHandlersEvent event
    ) {
        var registrar = event.registrar("1");

        registrar.playToClient(
                OpenPoleScreenPayload.TYPE,
                OpenPoleScreenPayload.STREAM_CODEC,
                (payload, context) -> {
                    // クライアント側の処理はPoleClientNetworkで登録
                }
        );

        registrar.playToServer(
                SetPoleHeightPayload.TYPE,
                SetPoleHeightPayload.STREAM_CODEC,
                PoleNetwork::handleSetHeight
        );

        registrar.playToServer(
                RemovePolePayload.TYPE,
                RemovePolePayload.STREAM_CODEC,
                PoleNetwork::handleRemovePole
        );
    }

    private static void handleSetHeight(
            SetPoleHeightPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (!(player.level() instanceof ServerLevel level)) {
                return;
            }

            BlockPos pos = payload.pos();

            if (player.distanceToSqr(pos.getCenter()) > 64.0
                    || !level.isLoaded(pos)) {
                return;
            }

            BlockEntity entity = level.getBlockEntity(pos);

            if (!(entity instanceof PoleBlockEntity pole)) {
                return;
            }

            boolean success = pole.setAboveGroundHeight(
                    payload.height()
            );

            sendScreenUpdate(
                    player,
                    pos,
                    pole.getAboveGroundHeight(),
                    success,
                    success
                            ? "高さを変更しました。"
                            : "変更できません。障害物や取付設備を確認してください。",
                    false
            );
        });
    }

    private static void handleRemovePole(
            RemovePolePayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (!(player.level() instanceof ServerLevel level)) {
                return;
            }

            BlockPos pos = payload.pos();

            if (player.distanceToSqr(pos.getCenter()) > 64.0
                    || !level.isLoaded(pos)) {
                return;
            }

            BlockEntity entity = level.getBlockEntity(pos);

            if (!(entity instanceof PoleBlockEntity pole)) {
                return;
            }

            // 取り付け設備があれば撤去しない
            if (!pole.canRemoveStructure()) {
                sendScreenUpdate(
                        player,
                        pos,
                        pole.getAboveGroundHeight(),
                        false,
                        "取り付け設備があるため撤去できません。",
                        false
                );
                return;
            }

            int oldHeight = pole.getAboveGroundHeight();

            // 操作ブロックを削除するとonRemoveから電柱構造も削除される
            level.removeBlock(pos, false);

            sendScreenUpdate(
                    player,
                    pos,
                    oldHeight,
                    true,
                    "電柱を撤去しました。",
                    true
            );
        });
    }

    private static void sendScreenUpdate(
            ServerPlayer player,
            BlockPos pos,
            int height,
            boolean success,
            String message,
            boolean removed
    ) {
        PacketDistributor.sendToPlayer(
                player,
                new OpenPoleScreenPayload(
                        pos,
                        height,
                        success,
                        message,
                        removed
                )
        );
    }

    public static void openPoleScreen(
            ServerPlayer player,
            BlockPos pos,
            int height
    ) {
        sendScreenUpdate(
                player,
                pos,
                height,
                true,
                "",
                false
        );
    }

    public static void requestSetHeight(
            BlockPos pos,
            int height
    ) {
        PacketDistributor.sendToServer(
                new SetPoleHeightPayload(pos, height)
        );
    }

    public static void requestRemovePole(BlockPos pos) {
        PacketDistributor.sendToServer(
                new RemovePolePayload(pos)
        );
    }
}