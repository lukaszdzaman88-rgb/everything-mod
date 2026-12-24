package net.hehex.everythingmod.reaper;

import net.hehex.everythingmod.EverythingMod;
import net.hehex.everythingmod.melee.MeleeSets;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;

/**
 * Bonusy zestawu "Reaper". Soul damage / soul attack speed działają tylko,
 * gdy w ręce jest kosa. Bonus za komplet: +2 max HP i mocniejsze leczenie kosy.
 */
public final class ReaperSets {

    private ReaperSets() {
    }

    // ==========================================
    // USTAWIENIA (ułamki: 0.02 = 2%)
    // ==========================================

    private static final double HELMET_DAMAGE = 0.02D;

    private static final double CHESTPLATE_DAMAGE = 0.06D;
    private static final double CHESTPLATE_ATTACK_SPEED = 0.06D;

    private static final double LEGGINGS_DAMAGE = 0.04D;

    private static final double BOOTS_ATTACK_SPEED = 0.02D;

    /** +2 max HP (jedno serce). */
    public static final double SET_MAX_HEALTH_BONUS = 2.0D;

    /** Leczący cios kosy: 30% zadanych obrażeń... */
    public static final double BASE_HEAL_FRACTION = 0.30D;

    /** ...a z kompletem o 2,5 punktu procentowego więcej (32,5%). */
    public static final double SET_HEAL_BONUS = 0.025D;

    // ==========================================

    public static final Identifier DAMAGE_ID = id("reaper_set_damage");
    public static final Identifier ATTACK_SPEED_ID = id("reaper_set_attack_speed");
    private static final Identifier HEALTH_ID = id("reaper_set_health");

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, path);
    }

    private static boolean wearing(LivingEntity entity, EquipmentSlot slot, Item item) {
        return entity.getItemBySlot(slot).is(item);
    }

    public static double damageBonus(LivingEntity entity) {
        double bonus = 0.0D;

        if (wearing(entity, EquipmentSlot.HEAD, ReaperItems.REAPER_HELMET)) {
            bonus += HELMET_DAMAGE;
        }
        if (wearing(entity, EquipmentSlot.CHEST, ReaperItems.REAPER_CHESTPLATE)) {
            bonus += CHESTPLATE_DAMAGE;
        }
        if (wearing(entity, EquipmentSlot.LEGS, ReaperItems.REAPER_LEGGINGS)) {
            bonus += LEGGINGS_DAMAGE;
        }

        return bonus;
    }

    public static double attackSpeedBonus(LivingEntity entity) {
        double bonus = 0.0D;

        if (wearing(entity, EquipmentSlot.CHEST, ReaperItems.REAPER_CHESTPLATE)) {
            bonus += CHESTPLATE_ATTACK_SPEED;
        }
        if (wearing(entity, EquipmentSlot.FEET, ReaperItems.REAPER_BOOTS)) {
            bonus += BOOTS_ATTACK_SPEED;
        }

        return bonus;
    }

    public static boolean hasFullSet(LivingEntity entity) {
        return wearing(entity, EquipmentSlot.HEAD, ReaperItems.REAPER_HELMET)
                && wearing(entity, EquipmentSlot.CHEST, ReaperItems.REAPER_CHESTPLATE)
                && wearing(entity, EquipmentSlot.LEGS, ReaperItems.REAPER_LEGGINGS)
                && wearing(entity, EquipmentSlot.FEET, ReaperItems.REAPER_BOOTS);
    }

    /** Jaką część zadanych obrażeń leczy leczący cios. */
    public static double healFraction(LivingEntity entity) {
        return BASE_HEAL_FRACTION + (hasFullSet(entity) ? SET_HEAL_BONUS : 0.0D);
    }

    /** Wywoływane co tick z MeleeSets (przed zaokrąglaniem obrażeń). */
    public static void apply(ServerPlayer player) {

        boolean scythe = ScytheItem.isScythe(player.getMainHandItem());

        MeleeSets.setModifier(player, Attributes.ATTACK_DAMAGE, DAMAGE_ID,
                scythe ? damageBonus(player) : 0.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        MeleeSets.setModifier(player, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID,
                scythe ? attackSpeedBonus(player) : 0.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        MeleeSets.setModifier(player, Attributes.MAX_HEALTH, HEALTH_ID,
                hasFullSet(player) ? SET_MAX_HEALTH_BONUS : 0.0D,
                AttributeModifier.Operation.ADD_VALUE);
    }
}
