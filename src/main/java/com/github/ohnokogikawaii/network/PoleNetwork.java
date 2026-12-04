
package com.github.ohnokogikawaii.network;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.client.PoleHeightScreen;
import com.github.ohnokogikawaii.utility_pole.PoleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.api.distmarker.Dist;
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

    /**
     * サーバーからクライアントへGUIの表示・更新情報を送る。
     */
    public record OpenPoleScreenPayload(
            BlockPos pos,
            int height,
            boolean success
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
                OpenPoleScreenPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * クライアントからサーバーへ高さ変更を要求する。
     */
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

    @SubscribeEvent
    public static void registerPayloads(
            RegisterPayloadHandlersEvent event
    ) {
        event.registrar("1").playToClient(
                OpenPoleScreenPayload.TYPE,
                OpenPoleScreenPayload.STREAM_CODEC,
                PoleNetwork::handleOpenScreen
        );

        event.registrar("1").playToServer(
                SetPoleHeightPayload.TYPE,
                SetPoleHeightPayload.STREAM_CODEC,
                PoleNetwork::handleSetHeight
        );
    }

    /**
     * クライアント側でGUIを開く・更新する。
     */
    private static void handleOpenScreen(
            OpenPoleScreenPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            net.minecraft.client.Minecraft minecraft =
                    net.minecraft.client.Minecraft.getInstance();

            if (minecraft.screen instanceof PoleHeightScreen screen
                    && screen.getPolePos().equals(payload.pos())) {

                screen.updateHeight(
                        payload.height(),
                        payload.success()
                );
            } else {
                minecraft.setScreen(
                        new PoleHeightScreen(
                                payload.pos(),
                                payload.height()
                        )
                );

                if (!payload.success()
                        && minecraft.screen instanceof PoleHeightScreen screen) {
                    screen.updateHeight(
                            payload.height(),
                            false
                    );
                }
            }
        });
    }

    /**
     * 高さ変更要求をサーバー側で検証する。
     */
    private static void handleSetHeight(
            SetPoleHeightPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (!(player.level()
                    instanceof net.minecraft.server.level.ServerLevel level)) {
                return;
            }

            BlockPos pos = payload.pos();

            // プレイヤーが電柱から離れすぎていないか確認。
            if (player.distanceToSqr(pos.getCenter()) > 64.0) {
                return;
            }

            // チャンクが読み込まれているか確認。
            if (!level.isLoaded(pos)) {
                return;
            }

            BlockEntity entity = level.getBlockEntity(pos);

            if (!(entity instanceof PoleBlockEntity pole)) {
                return;
            }

            int requestedHeight = payload.height();

            boolean success = pole.setAboveGroundHeight(
                    requestedHeight
            );

            // 実際に保存されている高さを返す。
            PacketDistributor.sendToPlayer(
                    player,
                    new OpenPoleScreenPayload(
                            pos,
                            pole.getAboveGroundHeight(),
                            success
                    )
            );
        });
    }

    /**
     * GUIを開く。
     */
    public static void openPoleScreen(
            ServerPlayer player,
            BlockPos pos,
            int height
    ) {
        PacketDistributor.sendToPlayer(
                player,
                new OpenPoleScreenPayload(
                        pos,
                        height,
                        true
                )
        );
    }

    /**
     * 高さ変更要求を送る。
     */
    public static void requestSetHeight(
            BlockPos pos,
            int height
    ) {
        PacketDistributor.sendToServer(
                new SetPoleHeightPayload(
                        pos,
                        height
                )
        );
    }
}
