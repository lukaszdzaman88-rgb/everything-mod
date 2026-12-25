package net.hehex.everythingmod.melee;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.hehex.everythingmod.EverythingMod;
import net.hehex.everythingmod.reaper.ReaperSets;
import net.hehex.everythingmod.reaper.ScytheItem;
import net.hehex.everythingmod.rune.RuneCombat;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Bonusy melee z zestawów zbroi (tylko serwer; atrybuty synchronizują się z klientem,
 * więc dynamiczny tooltip widzi te same liczby).
 *
 * "Melee damage" i "melee attack speed" to vanillowe atrybuty ATTACK_DAMAGE i
 * ATTACK_SPEED z modyfikatorem procentowym. Bonusy z różnych części SUMUJĄ się
 * (ADD_MULTIPLIED_BASE), a nie mnożą: 2% + 6% + 4% = +12%.
 */
public final class MeleeSets {

    private MeleeSets() {
    }

    // ==========================================
    // USTAWIENIA - bonusy zestawu "Warrior" (ułamki: 0.02 = 2%)
    // ==========================================

    private static final double HELMET_DAMAGE = 0.02D;

    private static final double CHESTPLATE_DAMAGE = 0.06D;
    private static final double CHESTPLATE_ATTACK_SPEED = 0.06D;

    private static final double LEGGINGS_DAMAGE = 0.04D;

    private static final double BOOTS_ATTACK_SPEED = 0.02D;

    /** Bonus za komplet 4 części: 30% mniej obrażeń od upadku. */
    public static final double SET_FALL_DAMAGE_REDUCTION = 0.30D;

    // ==========================================

    public static final Identifier DAMAGE_ID = id("melee_set_damage");
    public static final Identifier ATTACK_SPEED_ID = id("melee_set_attack_speed");
    private static final Identifier FALL_ID = id("melee_set_fall_damage");

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, path);
    }

    public static void initialize() {

        // Vanilla NIE wysyła klientowi atrybutu obrażeń (speed wysyła), więc bez tego
        // tooltip nie widziałby bonusów z zbroi, Strength itp.
        Attributes.ATTACK_DAMAGE.value().setSyncable(true);

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                apply(player);
                ReaperSets.apply(player);
                RuneCombat.apply(player);
                // Na końcu: zaokrąglenie po wszystkich bonusach (zbroja, sigile, efekty).
                MeleeRounding.apply(player);
            }
        });
    }

    public static double damageBonus(LivingEntity entity) {
        double bonus = 0.0D;

        if (entity.getItemBySlot(EquipmentSlot.HEAD).is(MeleeItems.WARRIOR_HELMET)) {
            bonus += HELMET_DAMAGE;
        }
        if (entity.getItemBySlot(EquipmentSlot.CHEST).is(MeleeItems.WARRIOR_CHESTPLATE)) {
            bonus += CHESTPLATE_DAMAGE;
        }
        if (entity.getItemBySlot(EquipmentSlot.LEGS).is(MeleeItems.WARRIOR_LEGGINGS)) {
            bonus += LEGGINGS_DAMAGE;
        }

        return bonus;
    }

    public static double attackSpeedBonus(LivingEntity entity) {
        double bonus = 0.0D;

        if (entity.getItemBySlot(EquipmentSlot.CHEST).is(MeleeItems.WARRIOR_CHESTPLATE)) {
            bonus += CHESTPLATE_ATTACK_SPEED;
        }
        if (entity.getItemBySlot(EquipmentSlot.FEET).is(MeleeItems.WARRIOR_BOOTS)) {
            bonus += BOOTS_ATTACK_SPEED;
        }

        return bonus;
    }

    private static boolean hasFullSet(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(MeleeItems.WARRIOR_HELMET)
                && entity.getItemBySlot(EquipmentSlot.CHEST).is(MeleeItems.WARRIOR_CHESTPLATE)
                && entity.getItemBySlot(EquipmentSlot.LEGS).is(MeleeItems.WARRIOR_LEGGINGS)
                && entity.getItemBySlot(EquipmentSlot.FEET).is(MeleeItems.WARRIOR_BOOTS);
    }

    private static void apply(ServerPlayer player) {

        // Kosy to osobna klasa (Reaper) - bonusy melee ich nie dotyczą.
        boolean scythe = ScytheItem.isScythe(player.getMainHandItem());

        setModifier(player, Attributes.ATTACK_DAMAGE, DAMAGE_ID,
                scythe ? 0.0D : damageBonus(player),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        setModifier(player, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID,
                scythe ? 0.0D : attackSpeedBonus(player),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        // Mnożnik obrażeń od upadku wynosi 1.0; modyfikator -0.30 daje 0.70.
        setModifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, FALL_ID,
                hasFullSet(player) ? -SET_FALL_DAMAGE_REDUCTION : 0.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    /** Ustawia modyfikator albo usuwa go, gdy wartość to 0 (nie dubluje przy zmianie). */
    public static void setModifier(
            ServerPlayer player,
            Holder<Attribute> attribute,
            Identifier modifierId,
            double amount,
            AttributeModifier.Operation operation
    ) {
        AttributeInstance instance = player.getAttribute(attribute);

        if (instance == null) {
            return;
        }

        AttributeModifier existing = instance.getModifier(modifierId);

        if (Math.abs(amount) < 1.0E-9D) {
            if (existing != null) {
                instance.removeModifier(modifierId);
            }
            return;
        }

        if (existing != null) {
            if (Math.abs(existing.amount() - amount) < 1.0E-9D) {
                return;
            }
            instance.removeModifier(modifierId);
        }

        instance.addTransientModifier(new AttributeModifier(modifierId, amount, operation));
    }
}
