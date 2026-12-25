package net.hehex.everythingmod.rune;

import net.hehex.everythingmod.EverythingMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Odczyt i zapis run na przedmiocie (komponent danych). */
public final class Runes {

    private Runes() {
    }

    /** Liczba gniazd na runy w każdej broni i narzędziu. */
    public static final int SOCKETS = 3;

    private static final TagKey<Item> SOCKETABLE = TagKey.create(
            Registries.ITEM,
            Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, "rune_sockets")
    );

    public static boolean hasSockets(ItemStack stack) {
        return stack.is(SOCKETABLE);
    }

    public static List<RuneEntry> get(ItemStack stack) {
        List<RuneEntry> runes = stack.get(RuneContent.RUNES);
        return runes == null ? List.of() : runes;
    }

    public static RuneEntry find(ItemStack stack, RuneType type) {
        for (RuneEntry entry : get(stack)) {
            if (entry.id().equals(type.id)) {
                return entry;
            }
        }
        return null;
    }

    public static boolean has(ItemStack stack, RuneType type) {
        return find(stack, type) != null;
    }

    public static void add(ItemStack stack, RuneType type) {
        List<RuneEntry> runes = new ArrayList<>(get(stack));
        runes.add(new RuneEntry(type.id, 0, 0.0F));
        stack.set(RuneContent.RUNES, List.copyOf(runes));
    }

    public static void removeAll(ItemStack stack) {
        stack.remove(RuneContent.RUNES);
    }

    /** Dodaje XP runie na przedmiocie. Zwraca nowy poziom, jeśli runa awansowała, inaczej -1. */
    public static int addXp(ItemStack stack, RuneType type, float amount) {
        RuneEntry entry = find(stack, type);

        if (entry == null || entry.level() >= type.maxLevel || amount <= 0.0F) {
            return -1;
        }

        int level = entry.level();
        float xp = entry.xp() + amount;
        boolean leveled = false;

        while (level < type.maxLevel && xp >= type.xpForNextLevel(level)) {
            xp -= type.xpForNextLevel(level);
            level++;
            leveled = true;
        }

        if (level >= type.maxLevel) {
            xp = 0.0F;
        }

        List<RuneEntry> runes = new ArrayList<>(get(stack));
        runes.set(runes.indexOf(entry), new RuneEntry(type.id, level, xp));
        stack.set(RuneContent.RUNES, List.copyOf(runes));

        return leveled ? level : -1;
    }
}
