package com.github.ohnokogikawaii.registry;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.pas.PASControlCableItem;
import com.github.ohnokogikawaii.pas.SOGLinkerItem;
import com.github.ohnokogikawaii.utility_pole.PoleCrossarmItem;
import com.github.ohnokogikawaii.utility_pole.PoleInsulatorItem;
import com.github.ohnokogikawaii.utility_pole.PoleMountingBandItem;
import com.github.ohnokogikawaii.wire.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(PowerNetwork.MODID);

    public static final DeferredItem<BlockItem> TERMINAL =
            ITEMS.register(
                    "terminal",
                    () -> new BlockItem(
                            ModBlocks.TERMINAL.get(),
                            new Item.Properties()
                    )
            );

    public static final DeferredItem<BlockItem> HUB_CONNECTOR =
            ITEMS.register(
                    "hub_connector",
                    () -> new BlockItem(
                            ModBlocks.HUB_CONNECTOR.get(),
                            new Item.Properties()
                    )
            );

    public static final DeferredItem<WireItem> COPPER_WIRE =
            registerWire(
                    "copper_wire",
                    "powernetwork:copper"
            );

    public static final DeferredItem<WireBranchConnectorItem>
            WIRE_BRANCH_CONNECTOR_DOWN =
            ITEMS.register(
                    "wire_branch_connector_down",
                    () -> new WireBranchConnectorItem(
                            new Item.Properties(),
                            true
                    )
            );

    public static final DeferredItem<WireBranchConnectorItem>
            WIRE_BRANCH_CONNECTOR_ANGLED =
            ITEMS.register(
                    "wire_branch_connector_angled",
                    () -> new WireBranchConnectorItem(
                            new Item.Properties(),
                            false
                    )
            );

    public static final DeferredItem<WireCutterItem> WIRE_CUTTER =
            ITEMS.register(
                    "wire_cutter",
                    () -> new WireCutterItem(
                            new Item.Properties().stacksTo(1)
                    )
            );

    public static final DeferredItem<PoleInsulatorItem> LOW_VOLTAGE_INSULATOR =
            ITEMS.register(
                    "low_voltage_insulator",
                    () -> new PoleInsulatorItem(
                            ModBlocks.LOW_VOLTAGE_INSULATOR.get(),
                            new Item.Properties(),
                            false
                    )
            );

    public static final DeferredItem<BlockItem> HIGH_VOLTAGE_INSULATOR =
            ITEMS.registerSimpleBlockItem(
                    "high_voltage_insulator",
                    ModBlocks.HIGH_VOLTAGE_INSULATOR
            );

    public static final DeferredItem<BlockItem> EXTRA_HIGH_VOLTAGE_INSULATOR =
            ITEMS.registerSimpleBlockItem(
                    "extra_high_voltage_insulator",
                    ModBlocks.EXTRA_HIGH_VOLTAGE_INSULATOR
            );

    public static final DeferredItem<BlockItem> TRANSMISSION_LINE_INSULATOR =
            ITEMS.registerSimpleBlockItem(
                    "transmission_line_insulator",
                    ModBlocks.TRANSMISSION_LINE_INSULATOR
            );

    public static final DeferredItem<BlockItem> PAS =
            ITEMS.registerSimpleBlockItem(
                    "pas",
                    ModBlocks.PAS
            );

    public static final DeferredItem<BlockItem> PAS_OPERATING_LEVER =
            ITEMS.registerSimpleBlockItem(
                    "pas_operating_lever",
                    ModBlocks.PAS_OPERATING_LEVER
            );

    public static final DeferredItem<BlockItem> PAS_OPERATING_ROPE =
            ITEMS.registerSimpleBlockItem(
                    "pas_operating_rope",
                    ModBlocks.PAS_OPERATING_ROPE
            );

    public static final DeferredItem<BlockItem> SOG =
            ITEMS.registerSimpleBlockItem(
                    "sog",
                    ModBlocks.SOG
            );

    public static final DeferredItem<SOGLinkerItem> SOG_LINKER =
            ITEMS.register(
                    "sog_linker",
                    () -> new SOGLinkerItem(
                            new Item.Properties().stacksTo(1)
                    )
            );

    public static final DeferredItem<PASControlCableItem>
            PAS_CONTROL_CABLE =
            ITEMS.register(
                    "pas_control_cable",
                    () -> new PASControlCableItem(
                            new Item.Properties().stacksTo(1)
                    )
            );

    public static final DeferredItem<PoleInsulatorItem> STRAIN_INSULATOR =
            ITEMS.register(
                    "strain_insulator",
                    () -> new PoleInsulatorItem(
                            ModBlocks.STRAIN_INSULATOR.get(),
                            new Item.Properties(),
                            true
                    )
            );

    public static final DeferredItem<JumperWireItem> JUMPER_WIRE =
            ITEMS.register(
                    "jumper_wire",
                    () -> new JumperWireItem(
                            new Item.Properties().stacksTo(64),
                            ResourceLocation.parse("powernetwork:copper")
                    )
            );

    public static final DeferredItem<JumperWireEditorItem>
            JUMPER_WIRE_EDITOR =
            ITEMS.register(
                    "jumper_wire_editor",
                    () -> new JumperWireEditorItem(
                            new Item.Properties()
                    )
            );

    public static final DeferredItem<BlockItem> UTILITY_POLE_CONTROLLER =
            ITEMS.registerSimpleBlockItem(
                    "utility_pole_controller",
                    ModBlocks.UTILITY_POLE_CONTROLLER
            );

    public static final DeferredItem<PoleMountingBandItem>
            POLE_MOUNTING_BAND =
            ITEMS.register(
                    "pole_mounting_band",
                    () -> new PoleMountingBandItem(
                            new Item.Properties().stacksTo(64)
                    )
            );

    public static final DeferredItem<PoleCrossarmItem>
            POLE_CROSSARM =
            ITEMS.register(
                    "pole_crossarm",
                    () -> new PoleCrossarmItem(
                            new Item.Properties().stacksTo(64)
                    )
            );

    private ModItems() {
    }

    private static DeferredItem<WireItem> registerWire(
            String itemId,
            String wireTypeId
    ) {
        return ITEMS.register(
                itemId,
                () -> new WireItem(
                        new Item.Properties().stacksTo(64),
                        ResourceLocation.parse(wireTypeId)
                )
        );
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}

