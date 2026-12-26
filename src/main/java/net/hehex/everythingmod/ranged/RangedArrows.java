package net.hehex.everythingmod.ranged;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.hehex.everythingmod.rune.RuneStats;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Zapamiętuje obrażenia każdej strzały wystrzelonej przez gracza z łuku / kuszy.
 * Przy trafieniu podmienia je mixin RangedCombatMixin.
 *
 * Strzała "pamięta" obrażenia tylko do wyłączenia serwera.
 */
public final class RangedArrows {

    private RangedArrows() {
    }

    private static final Map<UUID, Float> DAMAGE = new HashMap<>();

    public static void initialize() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> onSpawn(entity));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> DAMAGE.remove(entity.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> DAMAGE.clear());
    }

    private static void onSpawn(Entity entity) {

        // Tylko świeżo wystrzelone pociski graczy.
        if (!(entity instanceof Projectile projectile) || entity.tickCount > 0) {
            return;
        }

        if (!(projectile.getOwner() instanceof ServerPlayer player)
                || entity.distanceToSqr(player) > 9.0D) {
            return;
        }

        // Broń, z której wystrzelono (mają ją strzały; fajerwerki z kuszy - nie).
        ItemStack weapon = entity.getWeaponItem();

        if (weapon == null || !RangedWeapons.isRanged(weapon)) {
            return;
        }

        int stage = 0;

        if (weapon.getItem() instanceof BowItem) {
            // Strzała powstaje w trakcie puszczania cięciwy, więc gracz jeszcze "używa" łuku.
            if (!player.isUsingItem()) {
                return;
            }
            stage = RangedWeapons.bowStage(player.getTicksUsingItem());
        }

        DAMAGE.put(entity.getUUID(), (float) RangedWeapons.damage(weapon, player, stage));

        applyVelocityRune(entity, weapon, player);
    }

    /** Velocity Rune: szybsza strzała (od 5.) i szansa na zwrot strzały (10.). */
    private static void applyVelocityRune(Entity arrow, ItemStack weapon, ServerPlayer player) {
        double speed = RuneStats.arrowSpeed(weapon);

        if (speed > 0.0D) {
            arrow.setDeltaMovement(arrow.getDeltaMovement().scale(1.0D + speed));
        }

        // Tylko zwykłe strzały, nie w creative i nie przy Infinity (tam nic nie ubywa).
        if (arrow.getType() == EntityTypes.ARROW
                && !player.isCreative()
                && !hasInfinity(weapon)
                && player.getRandom().nextDouble() < RuneStats.keepArrowChance(weapon)) {
            player.getInventory().add(new ItemStack(Items.ARROW));
        }
    }

    private static boolean hasInfinity(ItemStack weapon) {
        ItemEnchantments enchantments = weapon.get(DataComponents.ENCHANTMENTS);

        if (enchantments == null) {
            return false;
        }

        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            if (entry.getKey().is(Enchantments.INFINITY)) {
                return true;
            }
        }

        return false;
    }

    /** Stałe obrażenia dla tego pocisku albo null (wtedy liczy vanilla). */
    public static Float damageOf(Entity projectile) {
        return projectile == null ? null : DAMAGE.get(projectile.getUUID());
    }
}
