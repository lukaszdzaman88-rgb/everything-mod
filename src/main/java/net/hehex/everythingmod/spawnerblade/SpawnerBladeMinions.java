package net.hehex.everythingmod.spawnerblade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Sługi przywoływane przez Spawner Blade.
 *
 * Zachowują się podobnie do wilka:
 *  - chodzą za właścicielem,
 *  - same atakują wrogie moby, które widzą,
 *  - gdy właściciel uderzy jakiegoś moba (albo ktoś uderzy właściciela),
 *    przerzucają się na tego moba,
 *  - nigdy nie atakują graczy ani innych sług.
 *
 * Sługi są śledzone w pamięci (nie zapisują się w świecie): przy wyłączeniu
 * serwera, wylogowaniu właściciela, jego śmierci lub zmianie wymiaru znikają.
 */
public final class SpawnerBladeMinions {

    private SpawnerBladeMinions() {
    }

    /** Z równą szansą wybierany jest jeden z tych trzech. */
    private static final List<EntityType<? extends Mob>> TYPES = List.of(
            EntityTypes.ZOMBIE,
            EntityTypes.SKELETON,
            EntityTypes.SPIDER
    );

    /** Sługa znika po 120 sekundach od przywołania. */
    public static final int LIFETIME_TICKS = 120 * 20;

    /** Co ile ticków nad sługą pojawia się serduszko (jak przy breedingu). */
    private static final int HEART_INTERVAL_TICKS = 10;

    /** Maksymalna odległość od właściciela, w której sługa szuka celów. */
    private static final double MAX_TARGET_DISTANCE_FROM_OWNER = 32.0D;

    /** Dalej niż to - sługa teleportuje się do właściciela. */
    private static final double TELEPORT_DISTANCE = 24.0D;

    /** Dalej niż to - sługa idzie do właściciela (gdy nie ma celu). */
    private static final double FOLLOW_DISTANCE = 5.0D;

    private static final class Minion {
        final Mob mob;
        final UUID owner;

        /** Tick serwera, w którym sługa został przywołany (do limitu 120 s). */
        final int spawnTick;

        /** Ostatnie widziane "uderzenia" właściciela (jak w OwnerHurtTargetGoal wilka). */
        int seenOwnerAttackTimestamp;
        int seenOwnerHurtTimestamp;

        /** Cel wskazany przez właściciela - atakowany nawet, jeśli nie jest wrogim mobem. */
        UUID forcedTarget;

        Minion(Mob mob, UUID owner, int spawnTick) {
            this.mob = mob;
            this.owner = owner;
            this.spawnTick = spawnTick;
        }
    }

    private static final List<Minion> MINIONS = new ArrayList<>();

    // ==========================================
    // ZAPYTANIA
    // ==========================================

    public static boolean isMinion(Entity entity) {
        for (Minion minion : MINIONS) {
            if (minion.mob == entity) {
                return true;
            }
        }
        return false;
    }

    public static int count(UUID owner) {
        int count = 0;
        for (Minion minion : MINIONS) {
            if (minion.owner.equals(owner) && minion.mob.isAlive()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Usuwa najstarszego żywego sługę danego gracza (lista jest w kolejności
     * przywołania). Zwraca false, jeśli nie było kogo usunąć.
     */
    public static boolean discardOldest(UUID owner) {
        for (Minion minion : MINIONS) {
            if (minion.owner.equals(owner) && minion.mob.isAlive()) {
                poofAndDiscard(minion.mob);
                return true;
            }
        }
        return false;
    }

    /** Sługa znika w obłoczku dymu (bez dropu, bez XP, bez animacji śmierci). */
    public static void vanish(Entity entity) {
        if (entity instanceof Mob mob && isMinion(mob)) {
            poofAndDiscard(mob);
        }
    }

    private static void poofAndDiscard(Mob mob) {

        if (mob.level() instanceof ServerLevel level) {
            level.sendParticles(
                    ParticleTypes.SMOKE,
                    mob.getX(), mob.getY() + mob.getBbHeight() * 0.5D, mob.getZ(),
                    12,
                    0.3D, 0.4D, 0.3D,
                    0.02D
            );
        }

        mob.discard();
    }

    public static void discardAll() {
        for (Minion minion : MINIONS) {
            minion.mob.discard();
        }
        MINIONS.clear();
    }

    // ==========================================
    // PRZYWOŁANIE
    // ==========================================

    public static void spawn(ServerPlayer owner, ServerLevel level, int serverTick) {

        RandomSource random = owner.getRandom();

        EntityType<? extends Mob> type = TYPES.get(random.nextInt(TYPES.size()));

        Mob mob = type.create(level, EntitySpawnReason.MOB_SUMMONED);

        if (mob == null) {
            return;
        }

        Vec3 pos = findSpawnPosition(owner, level, random);

        mob.setPos(pos.x, pos.y, pos.z);
        mob.setYRot(random.nextFloat() * 360.0F);

        // Bez finalizeSpawn (żadnych dzieci-zombie, jeźdźców ani losowego
        // ekwipunku), więc szkielet dostaje łuk ręcznie.
        if (type == EntityTypes.SKELETON) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        }

        mob.setPersistenceRequired();

        level.addFreshEntity(mob);

        MINIONS.add(new Minion(mob, owner.getUUID(), serverTick));

        level.sendParticles(
                ParticleTypes.FLAME,
                pos.x, pos.y + 0.6D, pos.z,
                20,
                0.3D, 0.5D, 0.3D,
                0.02D
        );
        level.sendParticles(
                ParticleTypes.SMOKE,
                pos.x, pos.y + 0.6D, pos.z,
                15,
                0.3D, 0.5D, 0.3D,
                0.02D
        );
    }

    /** Losowe miejsce w obszarze 5x5 wokół gracza. */
    private static Vec3 findSpawnPosition(
            ServerPlayer owner,
            ServerLevel level,
            RandomSource random
    ) {
        BlockPos base = owner.blockPosition();

        for (int attempt = 0; attempt < 16; attempt++) {

            int dx = random.nextInt(5) - 2;
            int dz = random.nextInt(5) - 2;

            if (dx == 0 && dz == 0) {
                continue;
            }

            // Szukamy podłogi od 1 bloku nad graczem do 2 bloków pod nim.
            for (int dy = 1; dy >= -2; dy--) {

                BlockPos feet = base.offset(dx, dy, dz);

                if (isFreeSpot(level, feet)) {
                    return Vec3.atBottomCenterOf(feet);
                }
            }
        }

        // Nic nie pasuje (ciasna jaskinia) - tuż obok gracza.
        return owner.position();
    }

    private static boolean isFreeSpot(ServerLevel level, BlockPos feet) {

        BlockPos below = feet.below();
        BlockPos head = feet.above();

        return !level.getBlockState(below).getCollisionShape(level, below).isEmpty()
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(head).getCollisionShape(level, head).isEmpty()
                && level.getFluidState(feet).isEmpty();
    }

    // ==========================================
    // TICK
    // ==========================================

    public static void tick(MinecraftServer server, int serverTick) {

        if (MINIONS.isEmpty()) {
            return;
        }

        Iterator<Minion> iterator = MINIONS.iterator();

        while (iterator.hasNext()) {

            Minion minion = iterator.next();
            Mob mob = minion.mob;

            if (mob.isRemoved()) {
                iterator.remove();
                continue;
            }

            if (!mob.isAlive()) {
                continue;
            }

            ServerPlayer owner = server.getPlayerList().getPlayer(minion.owner);

            // Właściciel wyszedł / zginął / zmienił wymiar - sługa znika.
            if (owner == null || !owner.isAlive() || owner.level() != mob.level()) {
                mob.discard();
                iterator.remove();
                continue;
            }

            // Minął limit czasu (120 s) - sługa znika.
            if (serverTick - minion.spawnTick >= LIFETIME_TICKS) {
                poofAndDiscard(mob);
                iterator.remove();
                continue;
            }

            // Serduszka jak przy breedingu - dzięki nim sługi odróżnisz od zwykłych mobów.
            if ((serverTick + mob.getId()) % HEART_INTERVAL_TICKS == 0
                    && mob.level() instanceof ServerLevel level) {
                level.sendParticles(
                        ParticleTypes.HEART,
                        mob.getX(), mob.getY() + mob.getBbHeight() + 0.2D, mob.getZ(),
                        1,
                        0.3D, 0.15D, 0.3D,
                        0.0D
                );
            }

            // Słońce nie podpala sług (zombie i szkielety normalnie by płonęły).
            mob.clearFire();

            // Vanillowe cele (gracz, wieśniacy, golemy...) odrzucamy co tick.
            LivingEntity target = mob.getTarget();
            if (target != null && !isValidTarget(minion, owner, target)) {
                mob.setTarget(null);
            }

            // Reszta "myślenia" co 4 ticki (rozłożone po id, żeby nie robić skoków).
            if ((serverTick + mob.getId()) % 4 == 0) {
                think(minion, owner);
            }
        }
    }

    private static void think(Minion minion, ServerPlayer owner) {

        Mob mob = minion.mob;

        // 1. Właściciel kogoś uderzył -> sługa przerzuca się na ten cel.
        int attackTimestamp = owner.getLastHurtMobTimestamp();

        if (attackTimestamp != minion.seenOwnerAttackTimestamp) {

            minion.seenOwnerAttackTimestamp = attackTimestamp;

            LivingEntity victim = owner.getLastHurtMob();

            if (victim != null && isOwnerChosenTarget(minion, owner, victim)) {
                minion.forcedTarget = victim.getUUID();
                mob.setTarget(victim);
                return;
            }
        }

        // 2. Ktoś uderzył właściciela -> sługa broni właściciela.
        int hurtTimestamp = owner.getLastHurtByMobTimestamp();

        if (hurtTimestamp != minion.seenOwnerHurtTimestamp) {

            minion.seenOwnerHurtTimestamp = hurtTimestamp;

            LivingEntity attacker = owner.getLastHurtByMob();

            if (attacker != null && isOwnerChosenTarget(minion, owner, attacker)) {
                minion.forcedTarget = attacker.getUUID();
                mob.setTarget(attacker);
                return;
            }
        }

        // 3. Ma poprawny cel - trzyma się go.
        LivingEntity current = mob.getTarget();

        if (current != null && isValidTarget(minion, owner, current)) {
            return;
        }

        // 4. Szuka wrogiego moba w zasięgu widzenia.
        LivingEntity found = findNearestEnemy(minion, owner);

        if (found != null) {
            mob.setTarget(found);
            return;
        }

        mob.setTarget(null);

        // 5. Brak celu - chodzi za właścicielem.
        follow(mob, owner);
    }

    private static LivingEntity findNearestEnemy(Minion minion, ServerPlayer owner) {

        Mob mob = minion.mob;

        double range = Math.min(
                16.0D,
                mob.getAttributeValue(Attributes.FOLLOW_RANGE)
        );

        AABB box = mob.getBoundingBox().inflate(range);

        List<LivingEntity> candidates = mob.level().getEntitiesOfClass(
                LivingEntity.class,
                box,
                entity -> isValidTarget(minion, owner, entity)
                        && mob.getSensing().hasLineOfSight(entity)
        );

        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;

        for (LivingEntity candidate : candidates) {

            double distance = mob.distanceToSqr(candidate);

            if (distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }

        return best;
    }

    private static void follow(Mob mob, ServerPlayer owner) {

        double distanceSqr = mob.distanceToSqr(owner);

        if (distanceSqr > TELEPORT_DISTANCE * TELEPORT_DISTANCE) {
            mob.getNavigation().stop();
            mob.setPos(owner.getX(), owner.getY(), owner.getZ());
            return;
        }

        if (distanceSqr > FOLLOW_DISTANCE * FOLLOW_DISTANCE) {
            mob.getNavigation().moveTo(owner, 1.0D);
        } else if (distanceSqr < 3.0D * 3.0D) {
            mob.getNavigation().stop();
        }
    }

    // ==========================================
    // WALIDACJA CELÓW
    // ==========================================

    /** Cel wskazany przez właściciela: może to być też np. krowa. Graczy i sług nigdy. */
    private static boolean isOwnerChosenTarget(
            Minion minion,
            ServerPlayer owner,
            LivingEntity target
    ) {
        return target.isAlive()
                && target != owner
                && !(target instanceof Player)
                && !isMinion(target)
                && target.level() == minion.mob.level()
                && target.distanceToSqr(owner)
                <= MAX_TARGET_DISTANCE_FROM_OWNER * MAX_TARGET_DISTANCE_FROM_OWNER;
    }

    /** Cel jest poprawny, jeśli to wrogi mob albo cel wskazany przez właściciela. */
    private static boolean isValidTarget(
            Minion minion,
            ServerPlayer owner,
            LivingEntity target
    ) {
        if (!isOwnerChosenTarget(minion, owner, target)) {
            return false;
        }

        return target.getType().getCategory() == MobCategory.MONSTER
                || target.getUUID().equals(minion.forcedTarget);
    }
}
