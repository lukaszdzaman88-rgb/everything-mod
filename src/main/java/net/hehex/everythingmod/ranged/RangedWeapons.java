package net.hehex.everythingmod.ranged;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.hehex.everythingmod.melee.MeleeRounding;
import net.hehex.everythingmod.rune.RunePower;
import net.hehex.everythingmod.rune.RuneStats;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Klasa ranged: łuki i kusze. Liczby wspólne dla serwera (strzały) i klienta (tooltip).
 *
 * Każda broń ma stałe obrażenia na każdy etap naciągu (bez losowych krytyków i bez
 * spadku z odległością):
 *   łuk:    etap 1 = 2, etap 2 = 4, etap 3 (pełny naciąg) = 6
 *   kusza:  jeden etap (strzela tylko naładowana) = 9
 * Do tego Power (jak w vanilli) i bonusy % ze zbroi; wynik zaokrąglony do całości.
 */
public final class RangedWeapons {

    private RangedWeapons() {
    }

    // ==========================================
    // USTAWIENIA
    // ==========================================

    private static final double[] BOW_STAGES = {2.0D, 4.0D, 6.0D};
    private static final double[] CROSSBOW_STAGES = {9.0D};

    /** Progi naciągu łuku (ułamek pełnego naciągu) - te same, co zmiany tekstury łuku. */
    private static final double BOW_STAGE_2_PULL = 0.65D;
    private static final double BOW_STAGE_3_PULL = 0.9D;

    private static final double BOW_FULL_DRAW_TICKS = 20.0D;
    private static final int CROSSBOW_CHARGE_TICKS = 25;
    private static final int QUICK_CHARGE_TICKS_PER_LEVEL = 5;

    // ==========================================

    public static boolean isRanged(ItemStack stack) {
        return stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem;
    }

    private static double[] stages(ItemStack weapon) {
        return weapon.getItem() instanceof CrossbowItem ? CROSSBOW_STAGES : BOW_STAGES;
    }

    public static int stageCount(ItemStack weapon) {
        return stages(weapon).length;
    }

    /** Który etap naciągu łuku (0, 1, 2) po tylu tickach trzymania. */
    public static int bowStage(int ticksUsing) {
        double pull = ticksUsing / BOW_FULL_DRAW_TICKS;

        if (pull >= BOW_STAGE_3_PULL) {
            return 2;
        }
        return pull >= BOW_STAGE_2_PULL ? 1 : 0;
    }

    /** Ostateczne obrażenia strzały dla danego etapu (z Power i bonusami, zaokrąglone). */
    public static double damage(ItemStack weapon, LivingEntity wielder, int stage) {
        double[] stages = stages(weapon);
        double base = stages[Math.max(0, Math.min(stage, stages.length - 1))];

        double bonus = wielder == null ? 0.0D : RangedSets.damageBonus(wielder);

        // Power Rune: +2% obrażeń za poziom, od 5. poziomu silniejszy enchant Power.
        bonus += RunePower.damageBonus(weapon);
        double power = 1.0D + (powerMultiplier(weapon) - 1.0D) * (1.0D + RunePower.enchantBoost(weapon));

        return MeleeRounding.roundDamage(base * power * (1.0D + bonus));
    }

    /** Strzały na sekundę (pełne naładowanie), z bonusami, zaokrąglone do 0.1. */
    public static double attackSpeed(ItemStack weapon, LivingEntity wielder) {
        double chargeTicks = BOW_FULL_DRAW_TICKS;

        if (weapon.getItem() instanceof CrossbowItem) {
            int quickCharge = enchantmentLevel(weapon, Enchantments.QUICK_CHARGE);
            chargeTicks = Math.max(1, CROSSBOW_CHARGE_TICKS - QUICK_CHARGE_TICKS_PER_LEVEL * quickCharge);
        }

        double bonus = wielder == null ? 0.0D : RangedSets.attackSpeedBonus(wielder);

        // Velocity Rune: szybszy naciąg.
        bonus += RuneStats.drawSpeed(weapon);

        return MeleeRounding.roundAttackSpeed(20.0D / chargeTicks * (1.0D + bonus));
    }

    /** Power daje tyle samo co w vanilli: mnożnik 1 + 0.25 * (poziom + 1), np. Power V: x2.5. */
    private static double powerMultiplier(ItemStack weapon) {
        int power = enchantmentLevel(weapon, Enchantments.POWER);
        return power > 0 ? 1.0D + 0.25D * (power + 1) : 1.0D;
    }

    private static int enchantmentLevel(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        ItemEnchantments enchantments = stack.get(DataComponents.ENCHANTMENTS);

        if (enchantments == null) {
            return 0;
        }

        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            if (entry.getKey().is(enchantment)) {
                return entry.getIntValue();
            }
        }

        return 0;
    }
}
