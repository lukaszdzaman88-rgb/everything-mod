package net.hehex.everythingmod.rune;

import net.minecraft.world.item.ItemStack;

/**
 * Efekty nowych run (Power ma własne w RunePower). Wartości 0 = brak efektu.
 * Schemat: bonus co poziom, dodatek od 5. poziomu, specjalność na 10.
 */
public final class RuneStats {

    private RuneStats() {
    }

    public static int level(ItemStack stack, RuneType type) {
        RuneEntry entry = Runes.find(stack, type);
        return entry == null ? 0 : entry.level();
    }

    /** Ile "poziomów dodatkowych" od 5. włącznie: 5 -> 1, ..., 10 -> 6. */
    private static int extraLevels(int level) {
        return Math.max(0, level - 4);
    }

    // ---- Swiftness (broń biała) ----
    public static double swiftAttackSpeed(ItemStack stack) {
        return 0.02D * level(stack, RuneType.SWIFTNESS);
    }

    public static double swiftMovement(ItemStack stack) {
        return 0.02D * extraLevels(level(stack, RuneType.SWIFTNESS));
    }

    public static boolean swiftKillBoost(ItemStack stack) {
        return level(stack, RuneType.SWIFTNESS) >= 10;
    }

    // ---- Velocity (łuk, kusza) ----
    public static double drawSpeed(ItemStack stack) {
        return 0.02D * level(stack, RuneType.VELOCITY);
    }

    public static double arrowSpeed(ItemStack stack) {
        return 0.04D * extraLevels(level(stack, RuneType.VELOCITY));
    }

    public static double keepArrowChance(ItemStack stack) {
        return level(stack, RuneType.VELOCITY) >= 10 ? 0.20D : 0.0D;
    }

    // ---- Excavation (kilof, łopata) i Lumber (siekiera) ----
    public static double miningSpeed(ItemStack stack) {
        return 0.04D * (level(stack, RuneType.EXCAVATION) + level(stack, RuneType.LUMBER));
    }

    public static double doubleOreChance(ItemStack stack) {
        return 0.03D * extraLevels(level(stack, RuneType.EXCAVATION));
    }

    public static boolean areaMining(ItemStack stack) {
        return level(stack, RuneType.EXCAVATION) >= 10;
    }

    public static double saveDurabilityChance(ItemStack stack) {
        return 0.05D * extraLevels(level(stack, RuneType.LUMBER));
    }

    public static boolean treeFelling(ItemStack stack) {
        return level(stack, RuneType.LUMBER) >= 10;
    }

    // ---- Harvest (motyka) ----
    public static double extraCropChance(ItemStack stack) {
        return 0.04D * level(stack, RuneType.HARVEST);
    }

    public static boolean areaHarvest(ItemStack stack) {
        return level(stack, RuneType.HARVEST) >= 5;
    }

    public static boolean fastRegrowth(ItemStack stack) {
        return level(stack, RuneType.HARVEST) >= 10;
    }
}
