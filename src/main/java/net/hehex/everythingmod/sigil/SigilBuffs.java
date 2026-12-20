package net.hehex.everythingmod.sigil;

import net.hehex.everythingmod.EverythingMod;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bufy z pasywek broni z sigilem (tylko po stronie serwera, w pamięci).
 *
 * Zasada z opisów: bufy do obrażeń i szybkości ataku działają WYŁĄCZNIE, gdy
 * gracz trzyma odpowiednią broń. Bufy prędkości ruchu działają zawsze.
 * Wszystkie resetują się, gdy gracz dostanie obrażenia.
 */
public final class SigilBuffs {

    private SigilBuffs() {
    }

    private static final class State {
        int demonicStacks;      // +1% prędkości ruchu i ataku za stack
        int devilStacks;        // +2% prędkości ruchu, ataku i obrażeń za stack
        int missingKills;       // +5% szybkości ataku za zabójstwo
        boolean inDemonicSigil; // czy w tym ticku gracz stoi w sigilu Demonic Blade
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private static final Identifier MOVE_ID = id("sigil_buff_move");
    private static final Identifier ATTACK_SPEED_ID = id("sigil_buff_attack_speed");
    private static final Identifier DAMAGE_ID = id("sigil_buff_damage");

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, path);
    }

    private static State of(UUID player) {
        return STATES.computeIfAbsent(player, key -> new State());
    }

    // ==========================================
    // ZMIANY STANU
    // ==========================================

    public static void reset(UUID player) {
        State state = STATES.get(player);

        if (state != null) {
            state.demonicStacks = 0;
            state.devilStacks = 0;
            state.missingKills = 0;
        }
    }

    public static void clearAll() {
        STATES.clear();
    }

    static void clearSigilFlags() {
        for (State state : STATES.values()) {
            state.inDemonicSigil = false;
        }
    }

    static void markInDemonicSigil(UUID player) {
        of(player).inDemonicSigil = true;
    }

    static void addDemonicStack(UUID player) {
        State state = of(player);
        state.demonicStacks = Math.min(
                SigilWeaponAbility.DEMONIC_MAX_STACKS,
                state.demonicStacks + 1
        );
    }

    static void addDevilStack(UUID player) {
        State state = of(player);
        state.devilStacks = Math.min(
                SigilWeaponAbility.DEVIL_MAX_STACKS,
                state.devilStacks + 1
        );
    }

    static void addMissingKill(UUID player) {
        State state = of(player);
        state.missingKills = Math.min(
                SigilWeaponAbility.MISSING_MAX_KILLS,
                state.missingKills + 1
        );
    }

    // ==========================================
    // NAKŁADANIE NA ATRYBUTY
    // ==========================================

    /** Wywoływane co tick dla każdego gracza. */
    static void apply(ServerPlayer player) {

        State state = STATES.get(player.getUUID());

        if (state == null) {
            state = new State();
        }

        ItemStack held = player.getMainHandItem();

        boolean holdsDemonic = held.is(SigilItems.DEMONIC_BLADE);
        boolean holdsDevil = held.is(SigilItems.CORRUPTED_DEVIL);
        boolean holdsMissing = held.is(SigilItems.MISSING_TEXTURE);

        // Prędkość ruchu: działa niezależnie od trzymanej broni.
        double move = state.demonicStacks * SigilWeaponAbility.DEMONIC_STACK_BONUS
                + state.devilStacks * SigilWeaponAbility.DEVIL_STACK_BONUS;

        // Szybkość ataku i obrażenia: tylko z odpowiednią bronią w ręce.
        double attackSpeed = 0.0D;
        double damage = 0.0D;

        if (holdsDemonic) {
            attackSpeed = state.demonicStacks * SigilWeaponAbility.DEMONIC_STACK_BONUS;

            if (state.inDemonicSigil) {
                damage = SigilWeaponAbility.DEMONIC_DAMAGE_BONUS;
            }
        } else if (holdsDevil) {
            attackSpeed = state.devilStacks * SigilWeaponAbility.DEVIL_STACK_BONUS;
            damage = state.devilStacks * SigilWeaponAbility.DEVIL_STACK_BONUS;
        } else if (holdsMissing) {
            attackSpeed = state.missingKills * SigilWeaponAbility.MISSING_KILL_BONUS;
        }

        setModifier(player, Attributes.MOVEMENT_SPEED, MOVE_ID, move);
        setModifier(player, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID, attackSpeed);
        setModifier(player, Attributes.ATTACK_DAMAGE, DAMAGE_ID, damage);
    }

    /** Ustawia (albo usuwa, gdy amount = 0) modyfikator "+amount * 100%" na atrybucie. */
    private static void setModifier(
            ServerPlayer player,
            Holder<Attribute> attribute,
            Identifier modifierId,
            double amount
    ) {
        AttributeInstance instance = player.getAttribute(attribute);

        if (instance == null) {
            return;
        }

        AttributeModifier existing = instance.getModifier(modifierId);

        if (amount <= 0.0D) {
            if (existing != null) {
                instance.removeModifier(modifierId);
            }
            return;
        }

        if (existing != null) {
            if (Math.abs(existing.amount() - amount) < 1.0E-6D) {
                return;
            }
            instance.removeModifier(modifierId);
        }

        instance.addTransientModifier(
                new AttributeModifier(
                        modifierId,
                        amount,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                )
        );
    }
}
