package net.hehex.everythingmod.ranged;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.hehex.everythingmod.EverythingMod;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Bonusy zestawu "Ranger". Obrażenia i szybkość naciągu liczone są z tego, co gracz
 * ma na sobie (działa tak samo na serwerze i kliencie). Bonus za komplet (+10%
 * prędkości ruchu) nakłada serwer jako modyfikator atrybutu.
 */
public final class RangedSets {

    private RangedSets() {
    }

    // ==========================================
    // USTAWIENIA (ułamki: 0.02 = 2%)
    // ==========================================

    private static final double HELMET_DAMAGE = 0.02D;

    private static final double CHESTPLATE_DAMAGE = 0.06D;
    private static final double CHESTPLATE_ATTACK_SPEED = 0.06D;

    private static final double LEGGINGS_DAMAGE = 0.04D;

    private static final double BOOTS_ATTACK_SPEED = 0.02D;

    public static final double SET_MOVEMENT_SPEED_BONUS = 0.10D;

    // ==========================================

    private static final Identifier MOVE_ID =
            Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, "ranged_set_movement");

    private static boolean wearing(LivingEntity entity, EquipmentSlot slot, net.minecraft.world.item.Item item) {
        return entity.getItemBySlot(slot).is(item);
    }

    public static double damageBonus(LivingEntity entity) {
        double bonus = 0.0D;

        if (wearing(entity, EquipmentSlot.HEAD, RangedItems.RANGER_HELMET)) {
            bonus += HELMET_DAMAGE;
        }
        if (wearing(entity, EquipmentSlot.CHEST, RangedItems.RANGER_CHESTPLATE)) {
            bonus += CHESTPLATE_DAMAGE;
        }
        if (wearing(entity, EquipmentSlot.LEGS, RangedItems.RANGER_LEGGINGS)) {
            bonus += LEGGINGS_DAMAGE;
        }

        return bonus;
    }

    public static double attackSpeedBonus(LivingEntity entity) {
        double bonus = 0.0D;

        if (wearing(entity, EquipmentSlot.CHEST, RangedItems.RANGER_CHESTPLATE)) {
            bonus += CHESTPLATE_ATTACK_SPEED;
        }
        if (wearing(entity, EquipmentSlot.FEET, RangedItems.RANGER_BOOTS)) {
            bonus += BOOTS_ATTACK_SPEED;
        }

        return bonus;
    }

    private static boolean hasFullSet(LivingEntity entity) {
        return wearing(entity, EquipmentSlot.HEAD, RangedItems.RANGER_HELMET)
                && wearing(entity, EquipmentSlot.CHEST, RangedItems.RANGER_CHESTPLATE)
                && wearing(entity, EquipmentSlot.LEGS, RangedItems.RANGER_LEGGINGS)
                && wearing(entity, EquipmentSlot.FEET, RangedItems.RANGER_BOOTS);
    }

    public static void initialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                applyMovement(player);
            }
        });
    }

    private static void applyMovement(ServerPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);

        if (speed == null) {
            return;
        }

        boolean full = hasFullSet(player);

        if (full && !speed.hasModifier(MOVE_ID)) {
            speed.addTransientModifier(new AttributeModifier(
                    MOVE_ID,
                    SET_MOVEMENT_SPEED_BONUS,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ));
        } else if (!full && speed.hasModifier(MOVE_ID)) {
            speed.removeModifier(MOVE_ID);
        }
    }
}
