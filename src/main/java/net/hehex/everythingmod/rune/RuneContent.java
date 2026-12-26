package net.hehex.everythingmod.rune;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.hehex.everythingmod.EverythingMod;
import net.hehex.everythingmod.item.ModItems;
import net.hehex.everythingmod.itemid.ModItemIDs;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.List;

/** Rejestracje: komponent run, Power Rune, Purity Stone i Runesmithing Table. */
public final class RuneContent {

    private RuneContent() {
    }

    private static final Identifier TABLE_ID =
            Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, "runesmithing_table");

    private static final ResourceKey<Block> TABLE_BLOCK_KEY = ResourceKey.create(Registries.BLOCK, TABLE_ID);
    private static final ResourceKey<Item> TABLE_ITEM_KEY = ResourceKey.create(Registries.ITEM, TABLE_ID);

    public static final DataComponentType<List<RuneEntry>> RUNES = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, "runes"),
            DataComponentType.<List<RuneEntry>>builder()
                    .persistent(RuneEntry.CODEC.listOf())
                    .networkSynchronized(ByteBufCodecs.fromCodec(RuneEntry.CODEC.listOf()))
                    .build()
    );

    public static final Item POWER_RUNE = ModItems.register(
            ModItemIDs.create("power_rune"),
            Item::new,
            new Item.Properties().stacksTo(16)
    );

    public static final Item SWIFTNESS_RUNE = rune("swiftness_rune");
    public static final Item VELOCITY_RUNE = rune("velocity_rune");
    public static final Item EXCAVATION_RUNE = rune("excavation_rune");
    public static final Item LUMBER_RUNE = rune("lumber_rune");
    public static final Item HARVEST_RUNE = rune("harvest_rune");

    private static Item rune(String name) {
        return ModItems.register(
                ModItemIDs.create(name),
                Item::new,
                new Item.Properties().stacksTo(16)
        );
    }

    public static final Item PURITY_STONE = ModItems.register(
            ModItemIDs.create("purity_stone"),
            Item::new,
            new Item.Properties().stacksTo(16)
    );

    public static final Block RUNESMITHING_TABLE = Registry.register(
            BuiltInRegistries.BLOCK,
            TABLE_BLOCK_KEY,
            new RunesmithingTableBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.SMITHING_TABLE).setId(TABLE_BLOCK_KEY)
            )
    );

    public static final Item RUNESMITHING_TABLE_ITEM = Registry.register(
            BuiltInRegistries.ITEM,
            TABLE_ITEM_KEY,
            new BlockItem(RUNESMITHING_TABLE, new Item.Properties().setId(TABLE_ITEM_KEY))
    );

    public static final MenuType<RunesmithingMenu> MENU = Registry.register(
            BuiltInRegistries.MENU,
            TABLE_ID,
            new MenuType<>(RunesmithingMenu::new, FeatureFlags.VANILLA_SET)
    );

    public static void initialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(RUNESMITHING_TABLE_ITEM));

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS)
                .register(entries -> {
                    for (RuneType type : RuneType.values()) {
                        entries.accept(type.item());
                    }
                    entries.accept(PURITY_STONE);
                });
    }
}
