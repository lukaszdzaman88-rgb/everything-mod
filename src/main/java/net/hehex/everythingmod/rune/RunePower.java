package net.hehex.everythingmod.rune;

import net.minecraft.world.item.ItemStack;

/**
 * Efekty Power Rune (wspólne dla serwera i tooltipów):
 *   każdy poziom od 1:  +2% obrażeń broni
 *   każdy poziom od 5:  +5% do siły Sharpness / Power / Smite / Bane / Impaling
 *   poziom 10:          +15% knockbacku
 */
public final class RunePower {

    private RunePower() {
    }

    public static final double DAMAGE_PER_LEVEL = 0.02D;
    public static final int ENCHANT_BOOST_FROM_LEVEL = 5;
    public static final double ENCHANT_BOOST_PER_LEVEL = 0.05D;
    public static final int KNOCKBACK_LEVEL = 10;
    public static final double KNOCKBACK_BONUS = 0.15D;

    public static int level(ItemStack stack) {
        RuneEntry entry = Runes.find(stack, RuneType.POWER);
        return entry == null ? 0 : entry.level();
    }

    public static double damageBonus(ItemStack stack) {
        return DAMAGE_PER_LEVEL * level(stack);
    }

    /** 0 poniżej 5. poziomu; 5% na 5., 10% na 6., ... 30% na 10. */
    public static double enchantBoost(ItemStack stack) {
        int level = level(stack);
        return level < ENCHANT_BOOST_FROM_LEVEL
                ? 0.0D
                : ENCHANT_BOOST_PER_LEVEL * (level - ENCHANT_BOOST_FROM_LEVEL + 1);
    }

    public static double knockbackBonus(ItemStack stack) {
        return level(stack) >= KNOCKBACK_LEVEL ? KNOCKBACK_BONUS : 0.0D;
    }
}
