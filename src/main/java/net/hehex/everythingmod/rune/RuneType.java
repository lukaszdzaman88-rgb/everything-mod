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

    POWER("power", 10, "power_rune_weapons");

    public final String id;
    public final int maxLevel;
    private final TagKey<Item> fitsTag;

    RuneType(String id, int maxLevel, String fitsTagName) {
        this.id = id;
        this.maxLevel = maxLevel;
        this.fitsTag = TagKey.create(
                Registries.ITEM,
                Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, fitsTagName)
        );
    }

    /**
     * XP potrzebne na przejście z poziomu "level" na kolejny (XP = zadane obrażenia):
     * 100, 175, 306, 536, 938, 1641, 2872, 5027, 8796, 15393 (razem ok. 35 800).
     */
    public float xpForNextLevel(int level) {
        return Math.round(100.0D * Math.pow(1.75D, level));
    }

    public boolean fits(ItemStack stack) {
        return stack.is(fitsTag);
    }

    public Item item() {
        return switch (this) {
            case POWER -> RuneContent.POWER_RUNE;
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
