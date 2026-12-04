
package com.github.ohnokogikawaii.registry;

import com.github.ohnokogikawaii.PowerNetwork;
import com.github.ohnokogikawaii.insulator.InsulatorBlockEntity;
import com.github.ohnokogikawaii.insulator.StrainInsulatorBlockEntity;
import com.github.ohnokogikawaii.pas.PASBlockEntity;
import com.github.ohnokogikawaii.pas.SOGBlockEntity;
import com.github.ohnokogikawaii.utility_pole.PoleBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModBlockEntities {

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(
                    Registries.BLOCK_ENTITY_TYPE,
                    PowerNetwork.MODID
            );

    /**
     * 固定式碍子の BlockEntity。
     */
    public static final Supplier<BlockEntityType<InsulatorBlockEntity>> INSULATOR =
            BLOCK_ENTITY_TYPES.register(
                    "insulator",
                    () -> BlockEntityType.Builder.of(
                            InsulatorBlockEntity::new,
                            ModBlocks.LOW_VOLTAGE_INSULATOR.get(),
                            ModBlocks.HIGH_VOLTAGE_INSULATOR.get(),
                            ModBlocks.EXTRA_HIGH_VOLTAGE_INSULATOR.get(),
                            ModBlocks.TRANSMISSION_LINE_INSULATOR.get()
                    ).build(null)
            );

    /**
     * 柱上高圧気中負荷開閉器のBlockEntity。
     */
    public static final Supplier<BlockEntityType<PASBlockEntity>> PAS =
            BLOCK_ENTITY_TYPES.register(
                    "pas",
                    () -> BlockEntityType.Builder.of(
                            PASBlockEntity::new,
                            ModBlocks.PAS.get()
                    ).build(null)
            );

    public static final Supplier<BlockEntityType<SOGBlockEntity>> SOG =
            BLOCK_ENTITY_TYPES.register(
                    "sog",
                    () -> BlockEntityType.Builder.of(
                            SOGBlockEntity::new,
                            ModBlocks.SOG.get()
                    ).build(null)
            );

    /**
     * 耐張碍子専用のBlockEntity。
     */
    public static final Supplier<BlockEntityType<StrainInsulatorBlockEntity>>
            STRAIN_INSULATOR =
            BLOCK_ENTITY_TYPES.register(
                    "strain_insulator",
                    () -> BlockEntityType.Builder.of(
                            StrainInsulatorBlockEntity::new,
                            ModBlocks.STRAIN_INSULATOR.get()
                    ).build(null)
            );

    public static final Supplier<BlockEntityType<PoleBlockEntity>>
            UTILITY_POLE =
            BLOCK_ENTITY_TYPES.register(
                    "utility_pole",
                    () -> BlockEntityType.Builder.of(
                            PoleBlockEntity::new,
                            ModBlocks.UTILITY_POLE_CONTROLLER.get()
                    ).build(null)
            );

    private ModBlockEntities() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITY_TYPES.register(modEventBus);
    }
}
