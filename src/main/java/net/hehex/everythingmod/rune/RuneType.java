package net.hehex.everythingmod.rune;

import net.hehex.everythingmod.EverythingMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Rodzaje run. Kolejna runa = nowa stała tutaj, przedmiot w RuneContent i tag
 * z listą broni / narzędzi, na które pasuje.
 */
public enum RuneType {

    //        id            tag z pasującymi przedmiotami   XP na 1. poziom
    POWER("power", "power_rune_weapons", 100),           // XP = zadane obrażenia
    SWIFTNESS("swiftness", "swift_rune_weapons", 100),   // XP = zadane obrażenia
    VELOCITY("velocity", "velocity_rune_weapons", 100),  // XP = obrażenia strzał
    EXCAVATION("excavation", "excavation_rune_tools", 32), // XP = bloki (ruda = 5)
    LUMBER("lumber", "lumber_rune_tools", 16),           // XP = ścięte pnie
    HARVEST("harvest", "harvest_rune_tools", 32);        // XP = zebrane dojrzałe plony

    public final String id;
    public final int maxLevel = 10;
    private final int xpBase;
    private final TagKey<Item> fitsTag;

    RuneType(String id, String fitsTagName, int xpBase) {
        this.id = id;
        this.xpBase = xpBase;
        this.fitsTag = TagKey.create(
                Registries.ITEM,
                Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, fitsTagName)
        );
    }

    /**
     * XP potrzebne na przejście z poziomu "level" na kolejny: xpBase * 1.75^level.
     * Dla run od obrażeń: 100, 175, 306, ... 15393 (razem ok. 35 800).
     */
    public float xpForNextLevel(int level) {
        return Math.round(xpBase * Math.pow(1.75D, level));
    }

    public boolean fits(ItemStack stack) {
        return stack.is(fitsTag);
    }

    public Item item() {
        return switch (this) {
            case POWER -> RuneContent.POWER_RUNE;
            case SWIFTNESS -> RuneContent.SWIFTNESS_RUNE;
            case VELOCITY -> RuneContent.VELOCITY_RUNE;
            case EXCAVATION -> RuneContent.EXCAVATION_RUNE;
            case LUMBER -> RuneContent.LUMBER_RUNE;
            case HARVEST -> RuneContent.HARVEST_RUNE;
        };
    }

    public String translationKey() {
        return "rune.everything-mod." + id;
    }

    /** Jaka runa to przedmiot (np. power_rune -> POWER) albo null. */
    public static RuneType ofItem(ItemStack stack) {
        for (RuneType type : values()) {
            if (stack.is(type.item())) {
                return type;
            }
        }
        return null;
    }

    public static RuneType byId(String id) {
        for (RuneType type : values()) {
            if (type.id.equals(id)) {
                return type;
            }
        }
        return null;
    }
}
