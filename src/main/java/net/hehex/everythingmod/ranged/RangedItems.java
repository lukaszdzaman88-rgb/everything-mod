package net.hehex.everythingmod.ranged;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.hehex.everythingmod.item.ModItems;
import net.hehex.everythingmod.itemid.ModItemIDs;
import net.hehex.everythingmod.melee.MeleeSetItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;

/**
 * Przykładowy zestaw "Ranger". Obrona i wygląd na razie skórzane (najmniej
 * defensywna klasa). MeleeSetItem to po prostu "część zestawu z opisem".
 */
public final class RangedItems {

    private RangedItems() {
    }

    public static final String SET_KEY = "ranger_set";

    public static final Item RANGER_HELMET = ModItems.register(
            ModItemIDs.create("ranger_helmet"),
            properties -> new MeleeSetItem(properties, "ranger_helmet", 1, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.LEATHER, ArmorType.HELMET)
    );

    public static final Item RANGER_CHESTPLATE = ModItems.register(
            ModItemIDs.create("ranger_chestplate"),
            properties -> new MeleeSetItem(properties, "ranger_chestplate", 2, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.LEATHER, ArmorType.CHESTPLATE)
    );

    public static final Item RANGER_LEGGINGS = ModItems.register(
            ModItemIDs.create("ranger_leggings"),
            properties -> new MeleeSetItem(properties, "ranger_leggings", 1, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.LEATHER, ArmorType.LEGGINGS)
    );

    public static final Item RANGER_BOOTS = ModItems.register(
            ModItemIDs.create("ranger_boots"),
            properties -> new MeleeSetItem(properties, "ranger_boots", 1, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.LEATHER, ArmorType.BOOTS)
    );

    public static void initialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT)
                .register(entries -> {
                    entries.accept(RANGER_HELMET);
                    entries.accept(RANGER_CHESTPLATE);
                    entries.accept(RANGER_LEGGINGS);
                    entries.accept(RANGER_BOOTS);
                });
    }
}
