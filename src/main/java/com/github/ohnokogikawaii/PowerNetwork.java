
package com.github.ohnokogikawaii;

import com.github.ohnokogikawaii.registry.ModBlockEntities;
import com.github.ohnokogikawaii.registry.ModBlocks;
import com.github.ohnokogikawaii.registry.ModEntities;
import com.github.ohnokogikawaii.registry.ModItems;
import com.github.ohnokogikawaii.wire.WireCollisionEvents;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import com.github.ohnokogikawaii.utility_pole.PoleCollisionEvents;

@Mod(PowerNetwork.MODID)
public class PowerNetwork {

    public static final String MODID = "powernetwork";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> POWER_NETWORK_TAB =
            CREATIVE_MODE_TABS.register(
                    "power_network",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.powernetwork"))
                            .withTabsBefore(CreativeModeTabs.REDSTONE_BLOCKS)
                            .icon(() -> ModItems.COPPER_WIRE.get().getDefaultInstance())
                            .displayItems((parameters, output) -> {
                                output.accept(ModItems.TERMINAL.get());
                                output.accept(ModItems.HUB_CONNECTOR.get());
                                output.accept(ModItems.COPPER_WIRE.get());
                                output.accept(ModItems.WIRE_BRANCH_CONNECTOR_DOWN.get());
                                output.accept(ModItems.WIRE_BRANCH_CONNECTOR_ANGLED.get());
                                output.accept(ModItems.WIRE_CUTTER.get());
                                output.accept(ModItems.LOW_VOLTAGE_INSULATOR.get());
                                output.accept(ModItems.HIGH_VOLTAGE_INSULATOR.get());
                                output.accept(ModItems.EXTRA_HIGH_VOLTAGE_INSULATOR.get());
                                output.accept(ModItems.TRANSMISSION_LINE_INSULATOR.get());
                                output.accept(ModItems.STRAIN_INSULATOR.get());
                                output.accept(ModItems.PAS.get());
                                output.accept(ModItems.PAS_OPERATING_LEVER.get());
                                output.accept(ModItems.PAS_OPERATING_ROPE.get());
                                output.accept(ModItems.SOG.get());
                                output.accept(ModItems.SOG_LINKER.get());
                                output.accept(ModItems.PAS_CONTROL_CABLE.get());
                                output.accept(ModItems.JUMPER_WIRE_EDITOR.get());
                                output.accept(ModItems.UTILITY_POLE_CONTROLLER.get());
                                output.accept(ModItems.POLE_MOUNTING_BAND.get());
                                output.accept(ModItems.POLE_CROSSARM.get());
                            })
                            .build()
            );

    public PowerNetwork(IEventBus modEventBus, ModContainer modContainer) {
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModEntities.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);

        // ブロック設置前の電線衝突判定
        NeoForge.EVENT_BUS.addListener(
                WireCollisionEvents::onUseItemOnBlock
        );

        // プレイヤー以外によるブロック設置の衝突判定
        NeoForge.EVENT_BUS.addListener(
                WireCollisionEvents::onBlockPlace
        );

        // 腕金・取付金具のブロック設置衝突判定
        NeoForge.EVENT_BUS.addListener(
                PoleCollisionEvents::onUseItemOnBlock
        );

        NeoForge.EVENT_BUS.addListener(
                PoleCollisionEvents::onBlockPlace
        );
    }
}