package net.hehex.everythingmod.melee;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.hehex.everythingmod.item.ModItems;
import net.hehex.everythingmod.itemid.ModItemIDs;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;

/**
 * Przykładowy zestaw zbroi "Warrior" - skupiony na melee damage i melee attack speed.
 *
 * Wartości obronne i wygląd założonej zbroi są tymczasowo żelazne
 * (ArmorMaterials.IRON), do wymiany, gdy będzie własny model i tekstury.
 * Same bonusy melee są w {@link MeleeSets}.
 */
public final class MeleeItems {

    private MeleeItems() {
    }

    public static final String SET_KEY = "warrior_set";

    public static final Item WARRIOR_HELMET = ModItems.register(
            ModItemIDs.create("warrior_helmet"),
            properties -> new MeleeSetItem(properties, "warrior_helmet", 1, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.IRON, ArmorType.HELMET)
    );

    public static final Item WARRIOR_CHESTPLATE = ModItems.register(
            ModItemIDs.create("warrior_chestplate"),
            properties -> new MeleeSetItem(properties, "warrior_chestplate", 2, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.IRON, ArmorType.CHESTPLATE)
    );

    public static final Item WARRIOR_LEGGINGS = ModItems.register(
            ModItemIDs.create("warrior_leggings"),
            properties -> new MeleeSetItem(properties, "warrior_leggings", 1, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.IRON, ArmorType.LEGGINGS)
    );

    public static final Item WARRIOR_BOOTS = ModItems.register(
            ModItemIDs.create("warrior_boots"),
            properties -> new MeleeSetItem(properties, "warrior_boots", 1, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.IRON, ArmorType.BOOTS)
    );

    public static void initialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT)
                .register(entries -> {
                    entries.accept(WARRIOR_HELMET);
                    entries.accept(WARRIOR_CHESTPLATE);
                    entries.accept(WARRIOR_LEGGINGS);
                    entries.accept(WARRIOR_BOOTS);
                });
    }
}
