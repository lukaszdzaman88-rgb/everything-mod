package net.hehex.everythingmod.reaper;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.hehex.everythingmod.item.ModItems;
import net.hehex.everythingmod.itemid.ModItemIDs;
import net.hehex.everythingmod.melee.MeleeSetItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;

/**
 * Kosa i zestaw "Reaper". Obrona i wygląd zbroi na razie kolczugowe
 * (między skórzaną Ranger a żelazną Warrior).
 */
public final class ReaperItems {

    private ReaperItems() {
    }

    public static final String SET_KEY = "reaper_set";

    // 5 obrażeń (żelazny miecz ma 6), 1.4 szybkości ataku (miecz 1.6),
    // co 4. trafienie leczy.
    public static final Item IRON_SCYTHE = ModItems.register(
            ModItemIDs.create("iron_scythe"),
            properties -> new ScytheItem(properties, 4),
            new Item.Properties().sword(ToolMaterial.IRON, 2.0F, -2.4F)
    );

    public static final Item REAPER_HELMET = ModItems.register(
            ModItemIDs.create("reaper_helmet"),
            properties -> new MeleeSetItem(properties, "reaper_helmet", 1, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.CHAINMAIL, ArmorType.HELMET)
    );

    public static final Item REAPER_CHESTPLATE = ModItems.register(
            ModItemIDs.create("reaper_chestplate"),
            properties -> new MeleeSetItem(properties, "reaper_chestplate", 2, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.CHAINMAIL, ArmorType.CHESTPLATE)
    );

    public static final Item REAPER_LEGGINGS = ModItems.register(
            ModItemIDs.create("reaper_leggings"),
            properties -> new MeleeSetItem(properties, "reaper_leggings", 1, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.CHAINMAIL, ArmorType.LEGGINGS)
    );

    public static final Item REAPER_BOOTS = ModItems.register(
            ModItemIDs.create("reaper_boots"),
            properties -> new MeleeSetItem(properties, "reaper_boots", 1, SET_KEY),
            new Item.Properties().humanoidArmor(ArmorMaterials.CHAINMAIL, ArmorType.BOOTS)
    );

    public static void initialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT)
                .register(entries -> {
                    entries.accept(IRON_SCYTHE);
                    entries.accept(REAPER_HELMET);
                    entries.accept(REAPER_CHESTPLATE);
                    entries.accept(REAPER_LEGGINGS);
                    entries.accept(REAPER_BOOTS);
                });
    }
}
