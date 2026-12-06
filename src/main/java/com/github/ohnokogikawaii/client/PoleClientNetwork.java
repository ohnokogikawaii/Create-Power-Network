package com.github.ohnokogikawaii.client;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.network.PoleNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(
        modid = PowerNetwork.MODID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT
)
public final class PoleClientNetwork {

    private PoleClientNetwork() {
    }

    @SubscribeEvent
    public static void registerPayloads(
            RegisterPayloadHandlersEvent event
    ) {
        event.registrar("1").playToClient(
                PoleNetwork.OpenPoleScreenPayload.TYPE,
                PoleNetwork.OpenPoleScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    Minecraft minecraft = Minecraft.getInstance();

                    if (minecraft.screen instanceof PoleHeightScreen screen
                            && screen.getPolePos().equals(payload.pos())) {

                        screen.updateStatus(
                                payload.height(),
                                payload.success(),
                                payload.message(),
                                payload.removed()
                        );

                    } else {
                        PoleHeightScreen screen =
                                new PoleHeightScreen(
                                        payload.pos(),
                                        payload.height()
                                );

                        minecraft.setScreen(screen);

                        screen.updateStatus(
                                payload.height(),
                                payload.success(),
                                payload.message(),
                                payload.removed()
                        );
                    }
                })
        );

        event.registrar("1").playToClient(
                PoleNetwork.CrossarmPlacementResultPayload.TYPE,
                PoleNetwork.CrossarmPlacementResultPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    PoleCrossarmPlacement.handlePlacementResult(
                            payload.success(),
                            payload.message()
                    );
                })
        );

        event.registrar("1").playToClient(
                PoleNetwork.CrossarmInsulatorPlacementResultPayload.TYPE,
                PoleNetwork.CrossarmInsulatorPlacementResultPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    PoleInsulatorPlacement.handlePlacementResult(
                            payload.success(),
                            payload.message()
                    );
                })
        );
    }
}