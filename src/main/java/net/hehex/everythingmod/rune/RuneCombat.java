package net.hehex.everythingmod.rune;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.hehex.everythingmod.EverythingMod;
import net.hehex.everythingmod.melee.MeleeSets;
import net.hehex.everythingmod.ranged.RangedWeapons;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Efekty Power Rune w walce (serwer) i levelowanie: XP = faktycznie zadane obrażenia.
 */
public final class RuneCombat {

    private RuneCombat() {
    }

    public static final Identifier DAMAGE_ID = id("rune_power_damage");
    public static final Identifier SPEED_ID = id("rune_swift_attack_speed");
    private static final Identifier SWIFT_MOVE_ID = id("rune_swift_movement");
    private static final Identifier KILL_BOOST_ID = id("rune_swift_kill_boost");
    private static final Identifier MINING_ID = id("rune_mining_speed");

    /** Swiftness 10: po zabójstwie +40% prędkości przez 3 sekundy. */
    private static final double KILL_BOOST_AMOUNT = 0.40D;
    private static final int KILL_BOOST_TICKS = 60;

    /** Gracz -> pozostałe ticki przyspieszenia po zabójstwie. */
    private static final Map<UUID, Integer> KILL_BOOST = new HashMap<>();

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, path);
    }

    /** Życie celu tuż przed ciosem gracza (żeby policzyć faktycznie zadane obrażenia). */
    private static final Map<UUID, Float> HEALTH_BEFORE = new HashMap<>();

    /** Cele, którym na końcu ticka wzmacniamy odrzut (runa na 10. poziomie). */
    private static final List<LivingEntity> KNOCKBACK = new ArrayList<>();

    public static void initialize() {

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (source.getEntity() instanceof ServerPlayer) {
                HEALTH_BEFORE.put(entity.getUUID(), totalHealth(entity));
            }
            return true;
        });

        // AFTER_DAMAGE nie odpala się przy zabójstwie - stąd druga rejestracja.
        ServerLivingEntityEvents.AFTER_DAMAGE.register(
                (entity, source, baseDamage, damageTaken, blocked) -> onDamage(entity, source, false)
        );
        ServerLivingEntityEvents.AFTER_DEATH.register(
                (entity, source) -> onDamage(entity, source, true)
        );

        ServerTickEvents.END_SERVER_TICK.register(server -> boostKnockback());

        // Klient musi znać szybkość kopania (vanilla zwykle ją wysyła - na wszelki wypadek).
        Attributes.BLOCK_BREAK_SPEED.value().setSyncable(true);

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            KILL_BOOST.clear();
            HEALTH_BEFORE.clear();
            KNOCKBACK.clear();
        });
    }

    /** Bonusy atrybutów z run na przedmiocie w ręce (wywoływane co tick z MeleeSets). */
    public static void apply(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();

        MeleeSets.setModifier(player, Attributes.ATTACK_DAMAGE, DAMAGE_ID,
                RunePower.damageBonus(held),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        MeleeSets.setModifier(player, Attributes.ATTACK_SPEED, SPEED_ID,
                RuneStats.swiftAttackSpeed(held),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        MeleeSets.setModifier(player, Attributes.MOVEMENT_SPEED, SWIFT_MOVE_ID,
                RuneStats.swiftMovement(held),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        MeleeSets.setModifier(player, Attributes.BLOCK_BREAK_SPEED, MINING_ID,
                RuneStats.miningSpeed(held),
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

        int boost = KILL_BOOST.getOrDefault(player.getUUID(), 0);

        MeleeSets.setModifier(player, Attributes.MOVEMENT_SPEED, KILL_BOOST_ID,
                boost > 0 ? KILL_BOOST_AMOUNT : 0.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

        if (boost > 0) {
            KILL_BOOST.put(player.getUUID(), boost - 1);
        }
    }

    /** Dodaje XP runie i pokazuje komunikat przy awansie. */
    static void gainXp(ServerPlayer player, ItemStack stack, RuneType type, float amount) {
        int newLevel = Runes.addXp(stack, type, amount);

        if (newLevel > 0) {
            player.sendOverlayMessage(Component.translatable(
                    "message.everything-mod.rune_level_up",
                    Component.translatable(type.translationKey()),
                    newLevel
            ));
            player.level().playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.PLAYER_LEVELUP,
                    SoundSource.PLAYERS,
                    0.6F,
                    1.4F
            );
        }
    }

    /**
     * Wywoływane z mixina przy każdym obrażeniu: wzmacnia Smite / Bane / Impaling
     * (runa 5+) i dodaje bonus runy do rzuconego trójzęba.
     */
    public static float modifyDamage(LivingEntity target, DamageSource source, float amount) {

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return amount;
        }

        if (isMeleeHit(source, player)) {
            ItemStack weapon = player.getMainHandItem();
            double boost = RunePower.enchantBoost(weapon);

            if (boost > 0.0D) {
                amount += (float) (conditionalEnchantDamage(weapon, target) * boost);
            }
            return amount;
        }

        ItemStack thrown = source.getWeaponItem();

        if (source.getDirectEntity() instanceof Projectile
                && thrown != null && thrown.is(Items.TRIDENT)) {
            amount *= (float) (1.0D + RunePower.damageBonus(thrown));
            amount += (float) (conditionalEnchantDamage(thrown, target) * RunePower.enchantBoost(thrown));
        }

        return amount;
    }

    private static boolean isMeleeHit(DamageSource source, ServerPlayer player) {
        return source.getDirectEntity() == player
                && !source.is(DamageTypes.MAGIC)
                && !source.is(DamageTypes.INDIRECT_MAGIC)
                && !source.is(DamageTypes.THORNS);
    }

    /** Broń, która zadała obrażenia (i której runa dostaje XP), albo null. */
    private static ItemStack weaponFor(DamageSource source, ServerPlayer player) {

        if (isMeleeHit(source, player)) {
            return player.getMainHandItem();
        }

        if (source.getDirectEntity() instanceof Projectile) {
            ItemStack thrown = source.getWeaponItem();

            if (thrown != null && thrown.is(Items.TRIDENT)) {
                return thrown;
            }
            if (RangedWeapons.isRanged(player.getMainHandItem())) {
                return player.getMainHandItem();
            }
            if (RangedWeapons.isRanged(player.getOffhandItem())) {
                return player.getOffhandItem();
            }
        }

        return null;
    }

    private static void onDamage(LivingEntity target, DamageSource source, boolean killed) {

        Float before = HEALTH_BEFORE.remove(target.getUUID());

        if (before == null
                || !(source.getEntity() instanceof ServerPlayer player)
                || target == player) {
            return;
        }

        ItemStack weapon = weaponFor(source, player);

        if (weapon == null) {
            return;
        }

        float dealt = killed ? before : before - totalHealth(target);

        if (dealt <= 0.0F) {
            return;
        }

        if (!killed && RunePower.knockbackBonus(weapon) > 0.0D) {
            KNOCKBACK.add(target);
        }

        if (killed && RuneStats.swiftKillBoost(weapon)) {
            KILL_BOOST.put(player.getUUID(), KILL_BOOST_TICKS);
        }

        // Runy od walki levelują się z zadanych obrażeń.
        gainXp(player, weapon, RuneType.POWER, dealt);
        gainXp(player, weapon, RuneType.SWIFTNESS, dealt);
        gainXp(player, weapon, RuneType.VELOCITY, dealt);
    }

    private static void boostKnockback() {
        double factor = 1.0D + RunePower.KNOCKBACK_BONUS;

        for (LivingEntity target : KNOCKBACK) {
            if (target.isAlive()) {
                Vec3 velocity = target.getDeltaMovement();
                target.setDeltaMovement(velocity.x * factor, velocity.y, velocity.z * factor);
                target.hurtMarked = true;
            }
        }

        KNOCKBACK.clear();
    }

    private static float totalHealth(LivingEntity entity) {
        return entity.getHealth() + entity.getAbsorptionAmount();
    }

    /** Smite / Bane of Arthropods / Impaling: +2.5 za poziom, tylko przeciw właściwym mobom. */
    private static double conditionalEnchantDamage(ItemStack stack, LivingEntity target) {

        ItemEnchantments enchantments = stack.get(DataComponents.ENCHANTMENTS);

        if (enchantments == null) {
            return 0.0D;
        }

        double damage = 0.0D;

        // W 26.2 EntityType nie ma is(tag) - pytamy o tagi jego wpis w rejestrze.
        Holder<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(target.getType());

        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            Holder<Enchantment> enchantment = entry.getKey();

            boolean applies =
                    enchantment.is(Enchantments.SMITE)
                            && type.is(EntityTypeTags.SENSITIVE_TO_SMITE)
                    || enchantment.is(Enchantments.BANE_OF_ARTHROPODS)
                            && type.is(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS)
                    || enchantment.is(Enchantments.IMPALING)
                            && type.is(EntityTypeTags.SENSITIVE_TO_IMPALING);

            if (applies) {
                damage += 2.5D * entry.getIntValue();
            }
        }

        return damage;
    }
}
