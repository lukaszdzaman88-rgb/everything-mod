package net.hehex.everythingmod.spawnerblade;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.item.v1.EnchantmentEvents;
import net.fabricmc.fabric.api.util.TriState;
import net.hehex.everythingmod.EverythingMod;
import net.hehex.everythingmod.item.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Logika zdolności Spawner Blade (wszystko po stronie serwera).
 *
 *  - Przytrzymanie PPM: broń iskrzy się (cząsteczki jak przy spawnerze),
 *    gracz jest spowolniony.
 *  - Po 2 s: obok gracza pojawia się sługa (zombie / szkielet / pająk),
 *    nakłada się cooldown 15 s. Sługi mają serduszka nad głową, znikają po
 *    120 s, nic nie dropią, a przy limicie 3 najstarszy ustępuje nowemu.
 *  - Przez kolejne 7,5 s broń nadal iskrzy, a zwykłe uderzenia gracza
 *    mają 20% szans na podpalenie celu (jak Fire Aspect I = 4 s ognia).
 *  - Na Spawner Blade nie da się nałożyć Fire Aspect.
 *  - Gracz nie rani sług, a sługi nie ranią gracza.
 */
public final class SpawnerBladeAbility {

    private SpawnerBladeAbility() {
    }

    // ==========================================
    // USTAWIENIA - wszystko do zmiany w jednym miejscu
    // ==========================================

    /** Jak długo trzeba trzymać PPM (2 s). */
    public static final int CHARGE_TICKS = 40;

    /** Cooldown zdolności po udanym przywołaniu (15 s). */
    public static final int ABILITY_COOLDOWN_TICKS = 15 * 20;

    /** Jak długo broń iskrzy się po przywołaniu i podpala (7,5 s). */
    public static final int GLOW_TICKS = 150;

    /**
     * Maksymalna liczba sług jednego gracza naraz.
     * Przy próbie przywołania kolejnego najstarszy znika (patrz completeCharge).
     */
    public static final int MAX_MINIONS = 3;

    /** Szansa na podpalenie przy uderzeniu w trakcie świecenia (20%). */
    public static final float IGNITE_CHANCE = 0.2F;

    /** Fire Aspect I = 4 sekundy ognia. */
    public static final float IGNITE_SECONDS = 4.0F;

    /**
     * Spowolnienie podczas ładowania.
     *
     * Vanilla przy używaniu przedmiotu SAMA mnoży ruch gracza przez 0.2
     * (czyli -80%). Chcemy -75%, czyli ruch x0.25, więc dodajemy bonus
     * 0.25 / 0.2 = x1.25 (czyli +25% do prędkości), tak żeby po
     * złożeniu z vanillowym spowolnieniem wyszło dokładnie 0.25.
     * Jeśli w testach okaże się za szybko / za wolno, zmień tę liczbę.
     */
    public static final double CHARGE_SPEED_BONUS = 0.25D;

    private static final Identifier CHARGE_SLOW_ID =
            Identifier.fromNamespaceAndPath(
                    EverythingMod.MOD_ID,
                    "spawner_blade_charge"
            );

    // ==========================================
    // STAN (tylko serwer)
    // ==========================================

    /** Własny licznik ticków serwera. */
    private static int tickCounter = 0;

    /** Gracz -> tick, do którego broń się iskrzy i podpala. */
    private static final Map<UUID, Integer> GLOW_UNTIL = new HashMap<>();

    public static void initialize() {

        ServerTickEvents.END_SERVER_TICK.register(
                SpawnerBladeAbility::onServerTick
        );

        // Sługi nie mogą zostać zapisane w świecie jako zwykłe wrogie moby.
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            SpawnerBladeMinions.discardAll();
            GLOW_UNTIL.clear();
            tickCounter = 0;
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(
                SpawnerBladeAbility::allowDamage
        );

        ServerLivingEntityEvents.AFTER_DAMAGE.register(
                SpawnerBladeAbility::afterDamage
        );

        // Sługa po "śmierci" po prostu znika: bez dropu przedmiotów i bez XP.
        ServerLivingEntityEvents.ALLOW_DEATH.register(
                (entity, source, damageAmount) -> {
                    if (SpawnerBladeMinions.isMinion(entity)) {
                        SpawnerBladeMinions.vanish(entity);
                        return false;
                    }
                    return true;
                }
        );

        // Spawner Blade nie przyjmuje Fire Aspect (stół, kowadło, loot, itd.).
        EnchantmentEvents.ALLOW_ENCHANTING.register(
                (enchantment, target, context) ->
                        target.is(ModItems.SPAWNER_BLADE)
                                && enchantment.is(Enchantments.FIRE_ASPECT)
                                ? TriState.FALSE
                                : TriState.DEFAULT
        );
    }

    // ==========================================
    // TICK
    // ==========================================

    private static void onServerTick(MinecraftServer server) {
        tickCounter++;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player);
        }

        SpawnerBladeMinions.tick(server, tickCounter);
    }

    private static void tickPlayer(ServerPlayer player) {

        boolean charging = player.isUsingItem()
                && player.getUseItem().is(ModItems.SPAWNER_BLADE);

        updateChargeSlow(player, charging);

        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        // ---- ładowanie (PPM wciśnięty) ----
        if (charging) {

            int used = player.getTicksUsingItem();

            // Im dłużej trzymasz, tym mocniej się iskrzy.
            sparks(level, player, 1 + (used * 3) / CHARGE_TICKS, used % 3 == 0);

            if (used >= CHARGE_TICKS) {
                completeCharge(level, player);
            }

            return;
        }

        // ---- 7,5 s świecenia po przywołaniu ----
        Integer until = GLOW_UNTIL.get(player.getUUID());

        if (until == null) {
            return;
        }

        if (tickCounter >= until) {
            GLOW_UNTIL.remove(player.getUUID());
            return;
        }

        if (player.getMainHandItem().is(ModItems.SPAWNER_BLADE)
                && tickCounter % 2 == 0) {
            sparks(level, player, 1, false);
        }
    }

    private static void completeCharge(ServerLevel level, ServerPlayer player) {

        // Stack zapamiętujemy PRZED stopUsingItem (potem useItem jest puste).
        ItemStack stack = player.getUseItem();

        player.stopUsingItem();

        // Limit sług: zamiast odmawiać, najstarszy ustępuje miejsca nowemu.
        while (SpawnerBladeMinions.count(player.getUUID()) >= MAX_MINIONS) {
            if (!SpawnerBladeMinions.discardOldest(player.getUUID())) {
                break;
            }
        }

        SpawnerBladeMinions.spawn(player, level, tickCounter);

        player.getCooldowns().addCooldown(stack, ABILITY_COOLDOWN_TICKS);

        GLOW_UNTIL.put(player.getUUID(), tickCounter + GLOW_TICKS);
    }

    // ==========================================
    // SPOWOLNIENIE
    // ==========================================

    private static void updateChargeSlow(ServerPlayer player, boolean charging) {

        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);

        if (speed == null) {
            return;
        }

        if (charging) {
            if (!speed.hasModifier(CHARGE_SLOW_ID)) {
                speed.addTransientModifier(
                        new AttributeModifier(
                                CHARGE_SLOW_ID,
                                CHARGE_SPEED_BONUS,
                                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                        )
                );
            }
        } else if (speed.hasModifier(CHARGE_SLOW_ID)) {
            speed.removeModifier(CHARGE_SLOW_ID);
        }
    }

    // ==========================================
    // ISKRY
    // ==========================================

    private static void sparks(
            ServerLevel level,
            ServerPlayer player,
            int count,
            boolean withSmoke
    ) {
        Vec3 look = player.getLookAngle();

        // Wektor "w prawo" od kierunku patrzenia.
        Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D));
        right = right.lengthSqr() < 1.0E-4D ? Vec3.ZERO : right.normalize();

        // Mniej więcej tam, gdzie w pierwszej osobie widać czubek broni.
        Vec3 pos = player.getEyePosition()
                .add(look.scale(0.8D))
                .add(right.scale(0.35D))
                .add(0.0D, -0.3D, 0.0D);

        level.sendParticles(
                ParticleTypes.FLAME,
                pos.x, pos.y, pos.z,
                count,
                0.12D, 0.12D, 0.12D,
                0.01D
        );

        if (withSmoke) {
            level.sendParticles(
                    ParticleTypes.SMOKE,
                    pos.x, pos.y, pos.z,
                    1,
                    0.1D, 0.1D, 0.1D,
                    0.0D
            );
        }
    }

    // ==========================================
    // OBRAŻENIA
    // ==========================================

    /** Gracz nie rani sług, sługi nie ranią gracza (ani siebie nawzajem). */
    private static boolean allowDamage(
            LivingEntity entity,
            DamageSource source,
            float amount
    ) {
        Entity attacker = source.getEntity();

        if (attacker == null) {
            return true;
        }

        boolean attackerIsMinion = SpawnerBladeMinions.isMinion(attacker);

        if (SpawnerBladeMinions.isMinion(entity)) {
            return !(attacker instanceof Player) && !attackerIsMinion;
        }

        return !(attackerIsMinion && entity instanceof Player);
    }

    /** 20% szans na podpalenie przy zwykłym uderzeniu w trakcie świecenia. */
    private static void afterDamage(
            LivingEntity entity,
            DamageSource source,
            float baseDamageTaken,
            float damageTaken,
            boolean blocked
    ) {
        if (blocked || damageTaken <= 0.0F) {
            return;
        }

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        // Tylko "główny atak" (lewy przycisk), nie strzały itp.
        if (!source.is(DamageTypes.PLAYER_ATTACK)) {
            return;
        }

        if (!player.getMainHandItem().is(ModItems.SPAWNER_BLADE)) {
            return;
        }

        if (!isGlowing(player)) {
            return;
        }

        if (player.getRandom().nextFloat() < IGNITE_CHANCE) {
            entity.igniteForSeconds(IGNITE_SECONDS);
        }
    }

    private static boolean isGlowing(ServerPlayer player) {
        Integer until = GLOW_UNTIL.get(player.getUUID());
        return until != null && tickCounter < until;
    }
}
