package net.hehex.everythingmod.melee;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.hehex.everythingmod.EverythingMod;
import net.hehex.everythingmod.rune.RunePower;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Zaokrąglanie jak w vanilli: obrażenia do liczby całkowitej, szybkość ataku do 0.1.
 *
 * Zaokrąglane są PRAWDZIWE wartości gracza (nie tylko tooltip): po wszystkich
 * bonusach dokładamy mały modyfikator "korekty", który doprowadza atrybut
 * dokładnie do zaokrąglonej liczby. Tooltip korzysta z tych samych funkcji.
 *
 * Obrażenia zaokrąglamy razem z Sharpness (np. 6.36 + 1.5 = 7.86 -> 8).
 */
public final class MeleeRounding {

    private MeleeRounding() {
    }

    /** Modyfikatory korekty - tooltip musi je pomijać przy liczeniu. */
    public static final Identifier DAMAGE_ROUNDING_ID = id("melee_rounding_damage");
    public static final Identifier SPEED_ROUNDING_ID = id("melee_rounding_attack_speed");

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, path);
    }

    // ==========================================
    // WSPÓLNE (serwer i tooltip)
    // ==========================================

    public static double roundDamage(double damage) {
        // +1e-6: żeby np. 6.4999999 (błąd zmiennoprzecinkowy) nie spadło zamiast wejść w górę.
        return Math.round(damage + 1.0E-6D);
    }

    public static double roundAttackSpeed(double speed) {
        return Math.round(speed * 10.0D + 1.0E-6D) / 10.0D;
    }

    /** Sharpness: +1.0 za poziom I, potem +0.5 za każdy kolejny (jak w grze). */
    public static double sharpnessBonus(ItemStack stack) {

        ItemEnchantments enchantments = stack.get(DataComponents.ENCHANTMENTS);

        if (enchantments == null) {
            return 0.0D;
        }

        double bonus = 0.0D;

        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            if (entry.getKey().is(Enchantments.SHARPNESS)) {
                bonus += 1.0D + 0.5D * (entry.getIntValue() - 1);
            }
        }

        return bonus;
    }

    // ==========================================
    // SERWER
    // ==========================================

    /** Wywoływane co tick, po nałożeniu wszystkich innych bonusów. */
    static void apply(ServerPlayer player) {

        double sharpness = sharpnessBonus(player.getMainHandItem());

        // Power Rune 5+ wzmacnia Sharpness; tę nadwyżkę dokładamy przez korektę.
        double boosted = sharpness * (1.0D + RunePower.enchantBoost(player.getMainHandItem()));

        // Obrażenia: zaokrąglamy sumę (atrybut + Sharpness), a korygujemy sam atrybut.
        correct(player, Attributes.ATTACK_DAMAGE, DAMAGE_ROUNDING_ID,
                value -> roundDamage(value + boosted) - sharpness);

        correct(player, Attributes.ATTACK_SPEED, SPEED_ROUNDING_ID,
                MeleeRounding::roundAttackSpeed);
    }

    private static void correct(
            ServerPlayer player,
            Holder<Attribute> attribute,
            Identifier modifierId,
            java.util.function.DoubleUnaryOperator rounding
    ) {
        AttributeInstance instance = player.getAttribute(attribute);

        if (instance == null) {
            return;
        }

        AttributeModifier existing = instance.getModifier(modifierId);

        double current = existing == null ? 0.0D : existing.amount();

        // Wartość bez naszej korekty (korekta to mnożnik "total", więc dzielimy).
        double raw = instance.getValue() / (1.0D + current);

        double amount = 0.0D;

        if (raw > 1.0E-6D) {
            double target = rounding.applyAsDouble(raw);

            if (target > 0.0D) {
                amount = target / raw - 1.0D;
            }
        }

        // Różnice rzędu błędu zmiennoprzecinkowego ignorujemy.
        if (Math.abs(amount) < 1.0E-6D) {
            if (existing != null) {
                instance.removeModifier(modifierId);
            }
            return;
        }

        if (existing != null) {
            if (Math.abs(current - amount) < 1.0E-9D) {
                return;
            }
            instance.removeModifier(modifierId);
        }

        instance.addTransientModifier(
                new AttributeModifier(modifierId, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
        );
    }
}
