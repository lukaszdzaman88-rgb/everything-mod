package net.hehex.everythingmod.reaper;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Gimmick kosy: co X trafień (zależnie od kosy) leczy 30% zadanych obrażeń.
 *
 * Liczą się tylko porządne, naładowane ciosy w główny cel (spamowanie i obszarowe
 * "sweepy" nie nabijają licznika).
 */
public final class ReaperCombat {

    private ReaperCombat() {
    }

    /** Minimalne naładowanie ciosu, żeby się liczył (1.0 = pełne). */
    private static final float MIN_ATTACK_CHARGE = 0.9F;

    /** Stan zamachu zapamiętany tuż przed zadaniem obrażeń. */
    private record Swing(UUID target, float charge, float healthBefore) {
    }

    private static final Map<UUID, Swing> SWINGS = new HashMap<>();
    private static final Map<UUID, Integer> HITS = new HashMap<>();

    public static void initialize() {

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClientSide()
                    && player instanceof ServerPlayer serverPlayer
                    && entity instanceof LivingEntity target
                    && ScytheItem.isScythe(serverPlayer.getMainHandItem())) {

                SWINGS.put(serverPlayer.getUUID(), new Swing(
                        target.getUUID(),
                        serverPlayer.getAttackStrengthScale(0.5F),
                        totalHealth(target)
                ));
            }

            return InteractionResult.PASS;
        });

        // AFTER_DAMAGE nie odpala się, gdy cios zabija - stąd druga rejestracja.
        ServerLivingEntityEvents.AFTER_DAMAGE.register(
                (entity, source, baseDamage, damageTaken, blocked) -> onHit(entity, source, false)
        );
        ServerLivingEntityEvents.AFTER_DEATH.register(
                (entity, source) -> onHit(entity, source, true)
        );

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            SWINGS.clear();
            HITS.clear();
        });
    }

    private static float totalHealth(LivingEntity entity) {
        return entity.getHealth() + entity.getAbsorptionAmount();
    }

    private static void onHit(LivingEntity target, DamageSource source, boolean killed) {

        if (!source.is(DamageTypes.PLAYER_ATTACK)
                || !(source.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        Swing swing = SWINGS.get(player.getUUID());

        if (swing == null || !swing.target().equals(target.getUUID())) {
            return;
        }

        SWINGS.remove(player.getUUID());

        if (!(player.getMainHandItem().getItem() instanceof ScytheItem scythe)
                || swing.charge() < MIN_ATTACK_CHARGE) {
            return;
        }

        float dealt = killed
                ? swing.healthBefore()
                : swing.healthBefore() - totalHealth(target);

        if (dealt <= 0.0F) {
            return;
        }

        int hits = HITS.merge(player.getUUID(), 1, Integer::sum);
        int needed = scythe.hitsPerHeal();

        if (hits < needed) {
            showProgress(player, hits, needed);
            return;
        }

        HITS.remove(player.getUUID());
        showProgress(player, needed, needed);

        player.heal((float) (dealt * ReaperSets.healFraction(player)));

        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(
                    ParticleTypes.SOUL,
                    target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                    10, 0.3D, 0.4D, 0.3D, 0.05D
            );
            level.sendParticles(
                    ParticleTypes.HEART,
                    player.getX(), player.getY() + player.getBbHeight() + 0.3D, player.getZ(),
                    3, 0.3D, 0.2D, 0.3D, 0.0D
            );
        }
    }

    /** Licznik nad paskiem przedmiotów, np. "Soul Harvest ●●○○". */
    private static void showProgress(ServerPlayer player, int hits, int needed) {
        String dots = "●".repeat(hits) + "○".repeat(needed - hits);

        player.sendOverlayMessage(
                Component.translatable("message.everything-mod.soul_harvest", dots)
        );
    }
}
