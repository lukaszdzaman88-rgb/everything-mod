package net.hehex.everythingmod.sigil;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.hehex.everythingmod.EverythingMod;
import net.hehex.everythingmod.spawnerblade.SpawnerBladeMinions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Logika Demonic Blade, Corrupted Devil i Missing Texture (tylko serwer).
 *
 * Wspólny schemat:
 *  1. Przytrzymanie PPM = rozpęd (1 s, gracz spowolniony o 75%).
 *  2. Po rozpędzie powstaje sigil (cząsteczki) na czas jego trwania.
 *  3. Broń jest zablokowana na czas sigila + cooldown (pasek w hotbarze).
 *
 * Pociski sigili to nie encje, tylko symulacja po stronie serwera
 * z cząsteczkami - dzięki temu nie potrzeba własnych encji ani rendererów.
 */
public final class SigilWeaponAbility {

    private SigilWeaponAbility() {
    }

    // ==========================================
    // USTAWIENIA - wszystko do zmiany w jednym miejscu
    // ==========================================

    /** Rozpęd zdolności: 1 sekunda przytrzymania PPM. */
    public static final int WINDUP_TICKS = 20;

    /**
     * Spowolnienie podczas rozpędu: -75%. Vanilla przy używaniu przedmiotu sama
     * mnoży ruch przez 0.2, więc +25% daje razem 0.25 (tak samo jak w Spawner Blade).
     */
    public static final double WINDUP_SPEED_BONUS = 0.25D;

    // ---- Demonic Blade ----
    public static final double DEMONIC_DAMAGE_BONUS = 0.30D;      // +30% obrażeń w sigilu
    public static final double DEMONIC_STACK_BONUS = 0.01D;       // +1% za stack
    public static final int DEMONIC_MAX_STACKS = 50;              // limit +50%
    public static final int DEMONIC_STACK_INTERVAL_TICKS = 20;    // stack co sekundę w sigilu
    public static final double DEMONIC_HALF_SIZE = 1.5D;          // sigil 3x3

    // ---- Corrupted Devil ----
    public static final float DEVIL_DAMAGE = 21.0F;
    public static final double DEVIL_RANGE = 8.0D;
    public static final int DEVIL_SHOT_INTERVAL_TICKS = 50;       // co 2,5 s
    public static final double DEVIL_STACK_BONUS = 0.02D;         // +2% za trafienie
    public static final int DEVIL_MAX_STACKS = 50;                // limit +100%

    // ---- Missing Texture ----
    public static final float MISSING_DAMAGE = 45.0F;
    public static final double MISSING_RANGE = 12.0D;
    public static final int MISSING_SHOT_INTERVAL_TICKS = 50;     // co 2,5 s
    public static final float MISSING_NEAR_PLAYER_MULTIPLIER = 1.4F; // +40% dla celów obok gracza
    public static final int MISSING_DEBUFF_TICKS = 60;            // corrupted 3 s
    public static final float MISSING_DEBUFF_MELEE_BONUS = 0.25F; // następny cios +25%
    public static final double MISSING_KILL_BONUS = 0.05D;        // +5% szybkości ataku za zabójstwo
    public static final int MISSING_MAX_KILLS = 80;               // limit +400%

    // ---- Wygląd (kwadratowy sigil i pociski) ----
    /** Bok kwadratowego sigila nad głową (bloki). */
    public static final float SIGIL_SQUARE_SIZE = 0.5F;

    /** Ile bloków nad czubkiem głowy gracza zaczyna się dolna krawędź sigila. */
    public static final float SIGIL_HEIGHT_ABOVE_HEAD = 1.0F;

    /** O ile wyżej od czubka głowy leży środek kwadratu. */
    private static final float SIGIL_LIFT = SIGIL_HEIGHT_ABOVE_HEAD + SIGIL_SQUARE_SIZE / 2.0F;

    /**
     * Wyprzedzenie kwadratu w ticków ruchu gracza. Pozycja kwadratu idzie przez serwer
     * i sieć (ok. 2 ticki), a Twój własny gracz jest rysowany bez opóźnienia, więc bez
     * wyprzedzenia kwadrat zostaje z tyłu i "odbija się" przy skoku.
     * Za dużo = kwadrat wyprzedza gracza, za mało = zostaje z tyłu. 0 = bez wyprzedzenia.
     */
    public static final float SIGIL_LEAD_TICKS = 2.0F;

    /** Wygładzanie prędkości gracza (0..1; więcej = szybsza reakcja, ale bardziej "szarpie"). */
    private static final double SIGIL_VELOCITY_SMOOTHING = 0.5D;

    /** Co ile ticków sigil obraca się o 45 stopni (5 ticków = 0,25 s). */
    public static final int SIGIL_ROTATION_STEP_TICKS = 5;

    /** Bok kwadratowego pocisku (ten sam kwadrat, mniejszy). */
    public static final float BOLT_SQUARE_SIZE = 0.15F;

    private static final float QUARTER_TURN_STEP = (float) (Math.PI / 4.0D); // 45 stopni

    // ---- Pociski ----
    private static final double BOLT_SPEED = 1.1D;                // bloków na tick
    private static final int BOLT_MAX_AGE_TICKS = 80;

    private static final Identifier WINDUP_SLOW_ID =
            Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, "sigil_windup");

    // ==========================================
    // STAN (tylko serwer)
    // ==========================================

    private static final class Sigil {
        final SigilKind kind;
        final UUID owner;
        final ResourceKey<Level> dimension;
        final int endTick;
        Vec3 center;                                  // środek sigila na ziemi
        int nextShotTick;
        int insideTicks;                              // ile ticków gracz stał w sigilu (Demonic)
        UUID displayId;                               // kwadratowy sigil nad głową (Devil, Missing Texture)
        Vec3 lastOwnerPos;                            // pozycja właściciela w poprzednim ticku
        Vec3 ownerVelocity = Vec3.ZERO;               // wygładzona prędkość właściciela (bloków na tick)
        float angle;                                  // aktualny obrót kwadratu (radiany)
        final Set<Long> protectedBlocks = new HashSet<>();

        Sigil(SigilKind kind, UUID owner, ResourceKey<Level> dimension, int endTick) {
            this.kind = kind;
            this.owner = owner;
            this.dimension = dimension;
            this.endTick = endTick;
        }
    }

    private static final class Bolt {
        final ResourceKey<Level> dimension;
        final SigilKind kind;
        final UUID owner;
        final UUID target;
        final float damage;
        Vec3 pos;
        Vec3 velocity;
        int age;
        UUID displayId;                               // kwadratowy pocisk

        Bolt(ResourceKey<Level> dimension, SigilKind kind, UUID owner, UUID target,
             float damage, Vec3 pos, Vec3 velocity) {
            this.dimension = dimension;
            this.kind = kind;
            this.owner = owner;
            this.target = target;
            this.damage = damage;
            this.pos = pos;
            this.velocity = velocity;
        }
    }

    private record Corrupted(ResourceKey<Level> dimension, int expiryTick) {
    }

    private static int tickCounter = 0;

    private static final List<Sigil> SIGILS = new ArrayList<>();
    private static final List<Bolt> BOLTS = new ArrayList<>();

    /** Cele z debuffem "corrupted" (Missing Texture): następny cios gracza zadaje +25%. */
    private static final Map<UUID, Corrupted> CORRUPTED = new HashMap<>();

    // ==========================================
    // START
    // ==========================================

    public static void initialize() {

        ServerTickEvents.END_SERVER_TICK.register(SigilWeaponAbility::onServerTick);

        // Po awarii serwera mogły zostać kwadraty w świecie - sprzątamy je przy starcie.
        ServerLifecycleEvents.SERVER_STARTED.register(SigilDisplays::killAll);

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            SigilDisplays.killAll(server);
            SIGILS.clear();
            BOLTS.clear();
            CORRUPTED.clear();
            SigilBuffs.clearAll();
            tickCounter = 0;
        });

        ServerLivingEntityEvents.AFTER_DAMAGE.register(SigilWeaponAbility::afterDamage);

        // Bloki pod sigilem Demonic Blade nie mogą zostać zniszczone.
        PlayerBlockBreakEvents.BEFORE.register(
                (world, player, pos, state, blockEntity) -> !isProtectedBlock(world, pos)
        );
    }

    // ==========================================
    // TICK
    // ==========================================

    private static void onServerTick(MinecraftServer server) {
        tickCounter++;

        SigilBuffs.clearSigilFlags();

        tickSigils(server);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player);
        }

        tickBolts(server);
        tickCorrupted(server);
    }

    // ==========================================
    // GRACZ: rozpęd zdolności
    // ==========================================

    private static void tickPlayer(ServerPlayer player) {

        if (!player.isAlive()) {
            SigilBuffs.reset(player.getUUID());
        }

        SigilKind kind = player.isUsingItem() ? SigilKind.of(player.getUseItem()) : null;

        updateWindupSlow(player, kind != null);

        SigilBuffs.apply(player);

        if (kind == null) {
            return;
        }

        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        int used = player.getTicksUsingItem();

        windupParticles(level, player, kind, used);

        if (used >= WINDUP_TICKS) {
            completeWindup(level, player, kind);
        }
    }

    private static void completeWindup(ServerLevel level, ServerPlayer player, SigilKind kind) {

        // Stack zapamiętujemy PRZED stopUsingItem (potem useItem jest puste).
        ItemStack stack = player.getUseItem();

        player.stopUsingItem();

        // W trakcie rozpędu gracz oderwał się od ziemi - zdolność się nie udaje.
        if (kind.needsGround && !player.onGround()) {
            player.getCooldowns().addCooldown(stack, 20);
            return;
        }

        activate(level, player, kind);

        // Blokada na czas sigila + cooldown (cooldown "startuje po zniknięciu sigila").
        player.getCooldowns().addCooldown(stack, kind.durationTicks + kind.cooldownTicks);
    }

    private static void activate(ServerLevel level, ServerPlayer owner, SigilKind kind) {

        Sigil sigil = new Sigil(kind, owner.getUUID(), level.dimension(), tickCounter + kind.durationTicks);

        BlockPos below = owner.blockPosition().below();

        sigil.center = new Vec3(below.getX() + 0.5D, below.getY() + 1.0D, below.getZ() + 0.5D);

        // Pierwszy strzał od razu, gdy tylko pojawi się cel.
        sigil.nextShotTick = tickCounter;

        if (kind == SigilKind.DEMONIC_BLADE) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    sigil.protectedBlocks.add(below.offset(dx, 0, dz).asLong());
                }
            }
        }

        SIGILS.add(sigil);

        Vec3 pos = sigilPosition(sigil, owner);

        // Devil i Missing Texture: kwadratowy sigil unosi się nad głową.
        String model = SigilDisplays.modelFor(kind);

        if (model != null) {
            sigil.displayId = SigilDisplays.spawn(level, pos, model, SIGIL_SQUARE_SIZE, 0.0F, 0.0F);
        }

        level.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y + 0.2D, pos.z, 25, 0.5D, 0.2D, 0.5D, 0.02D);
        level.sendParticles(burstParticle(kind), pos.x, pos.y + 0.2D, pos.z, 25, 0.6D, 0.3D, 0.6D, 0.05D);
    }

    // ==========================================
    // SPOWOLNIENIE W TRAKCIE ROZPĘDU
    // ==========================================

    private static void updateWindupSlow(ServerPlayer player, boolean winding) {

        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);

        if (speed == null) {
            return;
        }

        if (winding) {
            if (!speed.hasModifier(WINDUP_SLOW_ID)) {
                speed.addTransientModifier(
                        new AttributeModifier(
                                WINDUP_SLOW_ID,
                                WINDUP_SPEED_BONUS,
                                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                        )
                );
            }
        } else if (speed.hasModifier(WINDUP_SLOW_ID)) {
            speed.removeModifier(WINDUP_SLOW_ID);
        }
    }

    // ==========================================
    // SIGILE
    // ==========================================

    /** Sigile, które unoszą się nad głową właściciela i za nim podążają. */
    private static boolean followsOwner(SigilKind kind) {
        return kind == SigilKind.CORRUPTED_DEVIL || kind == SigilKind.MISSING_TEXTURE;
    }

    /**
     * Środek sigila: Devil i Missing Texture zawsze dokładnie SIGIL_HEIGHT_ABOVE_HEAD
     * nad czubkiem głowy właściciela, Demonic leży na ziemi.
     */
    private static Vec3 sigilPosition(Sigil sigil, ServerPlayer owner) {
        if (followsOwner(sigil.kind)) {
            return owner.position().add(0.0D, owner.getBbHeight() + SIGIL_LIFT, 0.0D);
        }
        return sigil.center;
    }

    private static void tickSigils(MinecraftServer server) {

        Iterator<Sigil> iterator = SIGILS.iterator();

        while (iterator.hasNext()) {

            Sigil sigil = iterator.next();

            ServerPlayer owner = server.getPlayerList().getPlayer(sigil.owner);
            ServerLevel level = server.getLevel(sigil.dimension);

            boolean ownerGone = owner == null || !owner.isAlive();
            boolean expired = tickCounter >= sigil.endTick;
            boolean devilLeftLevel = followsOwner(sigil.kind)
                    && owner != null && owner.level() != level;

            if (level == null || ownerGone || expired || devilLeftLevel) {

                SigilDisplays.discard(server, sigil.displayId);

                if (level != null) {
                    Vec3 pos = owner != null && followsOwner(sigil.kind)
                            ? sigilPosition(sigil, owner)
                            : sigil.center;

                    level.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y + 0.2D, pos.z, 20, 0.5D, 0.2D, 0.5D, 0.02D);
                }

                iterator.remove();
                continue;
            }

            if (sigil.displayId != null) {
                updateSigilSquare(level, owner, sigil);
            }

            switch (sigil.kind) {
                case DEMONIC_BLADE -> tickDemonic(level, owner, sigil);
                case CORRUPTED_DEVIL -> tickDevil(level, owner, sigil);
                case MISSING_TEXTURE -> tickMissingTexture(level, owner, sigil);
            }
        }
    }

    /**
     * Kwadrat podąża za głową gracza z lekkim wyprzedzeniem (patrz SIGIL_LEAD_TICKS),
     * a co 0,25 s obraca się o kolejne 45 stopni.
     *
     * Posadzenie kwadratu na graczu jako pasażera nie działa (vanilla odrzuca takie
     * jeżdżenie), więc ruch kompensujemy wyprzedzeniem.
     */
    private static void updateSigilSquare(ServerLevel level, ServerPlayer owner, Sigil sigil) {

        Entity display = level.getEntity(sigil.displayId);

        if (display == null) {
            return;
        }

        // Prędkość właściciela z różnicy pozycji (serwer jej dla graczy nie trzyma).
        Vec3 ownerPos = owner.position();

        if (sigil.lastOwnerPos != null) {
            Vec3 step = ownerPos.subtract(sigil.lastOwnerPos);

            // Teleport / zmiana wymiaru: nie traktujemy skoku pozycji jak prędkości.
            if (step.lengthSqr() > 4.0D) {
                step = Vec3.ZERO;
            }

            sigil.ownerVelocity = sigil.ownerVelocity
                    .scale(1.0D - SIGIL_VELOCITY_SMOOTHING)
                    .add(step.scale(SIGIL_VELOCITY_SMOOTHING));
        }

        sigil.lastOwnerPos = ownerPos;

        Vec3 pos = sigilPosition(sigil, owner)
                .add(sigil.ownerVelocity.scale(SIGIL_LEAD_TICKS));

        display.setPos(pos.x, pos.y, pos.z);

        int elapsed = tickCounter - (sigil.endTick - sigil.kind.durationTicks);

        if (elapsed > 0 && elapsed % SIGIL_ROTATION_STEP_TICKS == 0) {
            sigil.angle = (elapsed / SIGIL_ROTATION_STEP_TICKS) * QUARTER_TURN_STEP;

            SigilDisplays.rotate(level, sigil.displayId, SIGIL_SQUARE_SIZE, sigil.angle, 0.0F);
        }
    }

    // ---------- Demonic Blade ----------

    private static void tickDemonic(ServerLevel level, ServerPlayer owner, Sigil sigil) {

        boolean inside = owner.level() == level
                && Math.abs(owner.getX() - sigil.center.x) <= DEMONIC_HALF_SIZE
                && Math.abs(owner.getZ() - sigil.center.z) <= DEMONIC_HALF_SIZE
                && owner.getY() >= sigil.center.y - 0.5D
                && owner.getY() <= sigil.center.y + 3.0D;

        if (inside) {
            SigilBuffs.markInDemonicSigil(owner.getUUID());

            sigil.insideTicks++;

            // Co sekundę spędzoną w sigilu: +1% prędkości ruchu i ataku.
            if (sigil.insideTicks % DEMONIC_STACK_INTERVAL_TICKS == 0) {
                SigilBuffs.addDemonicStack(owner.getUUID());
            }
        }

        if (tickCounter % 4 == 0) {
            double rotation = tickCounter * 0.05D;

            ring(level, sigil.center, 1.5D, 24, rotation, ParticleTypes.SOUL_FIRE_FLAME);
            ring(level, sigil.center, 0.8D, 10, -rotation, ParticleTypes.FLAME);

            level.sendParticles(
                    ParticleTypes.CRIMSON_SPORE,
                    sigil.center.x, sigil.center.y + 0.1D, sigil.center.z,
                    2, 0.6D, 0.05D, 0.6D, 0.0D
            );
        }
    }

    // ---------- Corrupted Devil ----------

    private static void tickDevil(ServerLevel level, ServerPlayer owner, Sigil sigil) {

        Vec3 pos = sigilPosition(sigil, owner);

        if (tickCounter % 3 == 0) {
            // "Zepsuty" sigil: losowe iskry wokół kwadratu.
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 2, 0.25D, 0.25D, 0.05D, 0.05D);
        }

        if (tickCounter < sigil.nextShotTick) {
            return;
        }

        // Cel: najsilniejszy (z największą ilością życia) wróg w zasięgu 8 bloków.
        LivingEntity strongest = null;

        for (LivingEntity candidate : hostilesInRange(level, pos, DEVIL_RANGE)) {
            if (strongest == null || candidate.getHealth() > strongest.getHealth()) {
                strongest = candidate;
            }
        }

        // Brak celu: czekamy, a strzał pada zaraz po wejściu wroga w zasięg.
        if (strongest == null) {
            return;
        }

        fireBolt(level, owner, sigil, pos, strongest, DEVIL_DAMAGE);

        sigil.nextShotTick = tickCounter + DEVIL_SHOT_INTERVAL_TICKS;
    }

    // ---------- Missing Texture ----------

    private static void tickMissingTexture(ServerLevel level, ServerPlayer owner, Sigil sigil) {

        Vec3 pos = sigilPosition(sigil, owner);

        if (tickCounter % 3 == 0) {
            // "Zepsuty kod" wokół kwadratu.
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, pos.x, pos.y, pos.z, 2, 0.25D, 0.25D, 0.05D, 0.0D);
        }

        if (tickCounter < sigil.nextShotTick) {
            return;
        }

        // Zasięg 12 bloków liczony od sigila (nad głową).
        List<LivingEntity> targets = hostilesInRange(level, pos, MISSING_RANGE);

        // Brak celów: czekamy, strzały padną zaraz po wejściu wroga w zasięg.
        if (targets.isEmpty()) {
            return;
        }

        // Strzela do WSZYSTKICH wrogów w zasięgu naraz.
        for (LivingEntity target : targets) {
            fireBolt(level, owner, sigil, pos, target, MISSING_DAMAGE);
        }

        sigil.nextShotTick = tickCounter + MISSING_SHOT_INTERVAL_TICKS;
    }

    // ==========================================
    // CELE
    // ==========================================

    private static boolean isHostile(LivingEntity entity) {
        return entity.isAlive()
                && !(entity instanceof Player)
                && entity.getType().getCategory() == MobCategory.MONSTER
                && !SpawnerBladeMinions.isMinion(entity);
    }

    private static List<LivingEntity> hostilesInRange(ServerLevel level, Vec3 center, double range) {

        AABB box = new AABB(
                center.x - range, center.y - range, center.z - range,
                center.x + range, center.y + range, center.z + range
        );

        return level.getEntitiesOfClass(
                LivingEntity.class,
                box,
                entity -> isHostile(entity)
                        && entity.position().distanceToSqr(center) <= range * range
        );
    }

    // ==========================================
    // POCISKI
    // ==========================================

    private static void fireBolt(
            ServerLevel level,
            ServerPlayer owner,
            Sigil sigil,
            Vec3 from,
            LivingEntity target,
            float damage
    ) {
        Vec3 aim = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 direction = aim.subtract(from);

        if (direction.lengthSqr() < 1.0E-6D) {
            direction = new Vec3(0.0D, 1.0D, 0.0D);
        }

        // Lekki losowy rozrzut startu: pociski są "zepsute" i nie lecą idealnie prosto.
        Vec3 jitter = new Vec3(
                (owner.getRandom().nextDouble() - 0.5D) * 0.6D,
                (owner.getRandom().nextDouble() - 0.5D) * 0.6D,
                (owner.getRandom().nextDouble() - 0.5D) * 0.6D
        );

        Vec3 velocity = direction.normalize().add(jitter).normalize().scale(BOLT_SPEED);

        Bolt bolt = new Bolt(
                sigil.dimension,
                sigil.kind,
                owner.getUUID(),
                target.getUUID(),
                damage,
                from,
                velocity
        );

        // Pocisk to ten sam kwadrat co sigil, tylko mniejszy (ustawiony jak "diament").
        String model = SigilDisplays.modelFor(sigil.kind);

        if (model != null) {
            bolt.displayId = SigilDisplays.spawn(level, from, model, BOLT_SQUARE_SIZE, QUARTER_TURN_STEP, 0.0F);
        }

        BOLTS.add(bolt);

        level.sendParticles(burstParticle(sigil.kind), from.x, from.y, from.z, 10, 0.2D, 0.2D, 0.2D, 0.1D);
    }

    private static void tickBolts(MinecraftServer server) {

        Iterator<Bolt> iterator = BOLTS.iterator();

        while (iterator.hasNext()) {

            Bolt bolt = iterator.next();

            ServerLevel level = server.getLevel(bolt.dimension);
            ServerPlayer owner = server.getPlayerList().getPlayer(bolt.owner);

            bolt.age++;

            if (level == null || owner == null || bolt.age > BOLT_MAX_AGE_TICKS) {
                SigilDisplays.discard(server, bolt.displayId);
                iterator.remove();
                continue;
            }

            Entity entity = level.getEntity(bolt.target);

            if (!(entity instanceof LivingEntity target) || !target.isAlive()) {
                level.sendParticles(ParticleTypes.SMOKE, bolt.pos.x, bolt.pos.y, bolt.pos.z, 8, 0.2D, 0.2D, 0.2D, 0.02D);
                SigilDisplays.discard(server, bolt.displayId);
                iterator.remove();
                continue;
            }

            Vec3 aim = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            Vec3 toTarget = aim.subtract(bolt.pos);
            double distance = toTarget.length();

            // Trafienie.
            if (distance <= BOLT_SPEED + 0.6D) {
                hitTarget(level, owner, bolt, target);
                SigilDisplays.discard(server, bolt.displayId);
                iterator.remove();
                continue;
            }

            // Naprowadzanie: prędkość skręca w stronę celu.
            Vec3 desired = toTarget.scale(BOLT_SPEED / distance);

            bolt.velocity = bolt.velocity.lerp(desired, 0.4D);

            double speed = bolt.velocity.length();

            if (speed > 1.0E-4D) {
                bolt.velocity = bolt.velocity.scale(BOLT_SPEED / speed);
            }

            bolt.pos = bolt.pos.add(bolt.velocity);

            if (bolt.displayId != null) {
                SigilDisplays.move(level, bolt.displayId, bolt.pos);
            }

            // Lekki trail za pociskiem (dwa rodzaje cząsteczek, po jednej na tick).
            level.sendParticles(trailMain(bolt.kind), bolt.pos.x, bolt.pos.y, bolt.pos.z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
            level.sendParticles(trailAccent(bolt.kind), bolt.pos.x, bolt.pos.y, bolt.pos.z, 1, 0.12D, 0.12D, 0.12D, 0.0D);
        }
    }

    private static void hitTarget(ServerLevel level, ServerPlayer owner, Bolt bolt, LivingEntity target) {

        float damage = bolt.damage;

        // Missing Texture - pasywka 2: cele w obszarze 3x3 obok gracza dostają +40%.
        if (bolt.kind == SigilKind.MISSING_TEXTURE && isNextToPlayer(owner, target)) {
            damage *= MISSING_NEAR_PLAYER_MULTIPLIER;
        }

        // Zerujemy "ramki nietykalności", żeby pociski nie gubiły obrażeń po innym ciosie.
        target.invulnerableTime = 0;

        target.hurtServer(
                level,
                level.damageSources().indirectMagic(owner, owner),
                damage
        );

        level.sendParticles(
                burstParticle(bolt.kind),
                target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                20, 0.3D, 0.4D, 0.3D, 0.1D
        );

        if (bolt.kind == SigilKind.CORRUPTED_DEVIL) {
            // Każde trafienie sigila: +2% ruchu, ataku i obrażeń.
            SigilBuffs.addDevilStack(owner.getUUID());
        }

        if (bolt.kind == SigilKind.MISSING_TEXTURE) {
            if (target.isAlive()) {
                CORRUPTED.put(
                        target.getUUID(),
                        new Corrupted(level.dimension(), tickCounter + MISSING_DEBUFF_TICKS)
                );
            } else {
                // Zabójstwo sigilem: +5% szybkości ataku.
                SigilBuffs.addMissingKill(owner.getUUID());
            }
        }
    }

    private static boolean isNextToPlayer(ServerPlayer owner, LivingEntity target) {
        AABB area = new AABB(
                owner.getX() - 1.5D, owner.getY() - 1.5D, owner.getZ() - 1.5D,
                owner.getX() + 1.5D, owner.getY() + 1.5D, owner.getZ() + 1.5D
        );

        return target.getBoundingBox().intersects(area);
    }

    // ==========================================
    // DEBUFF "CORRUPTED"
    // ==========================================

    private static void tickCorrupted(MinecraftServer server) {

        Iterator<Map.Entry<UUID, Corrupted>> iterator = CORRUPTED.entrySet().iterator();

        while (iterator.hasNext()) {

            Map.Entry<UUID, Corrupted> entry = iterator.next();
            Corrupted corrupted = entry.getValue();

            ServerLevel level = server.getLevel(corrupted.dimension());

            if (level == null || tickCounter >= corrupted.expiryTick()) {
                iterator.remove();
                continue;
            }

            Entity entity = level.getEntity(entry.getKey());

            if (entity == null || !entity.isAlive()) {
                iterator.remove();
                continue;
            }

            // Widoczny znacznik debuffa.
            if (tickCounter % 5 == 0) {
                level.sendParticles(
                        ParticleTypes.ENCHANTED_HIT,
                        entity.getX(), entity.getY() + entity.getBbHeight() + 0.2D, entity.getZ(),
                        3, 0.3D, 0.1D, 0.3D, 0.0D
                );
            }
        }
    }

    // ==========================================
    // OBRAŻENIA (reset bufów, debuff corrupted)
    // ==========================================

    private static void afterDamage(
            LivingEntity entity,
            DamageSource source,
            float baseDamageTaken,
            float damageTaken,
            boolean blocked
    ) {
        if (damageTaken <= 0.0F) {
            return;
        }

        // Gracz oberwał: wszystkie bufy z pasywek się resetują.
        if (entity instanceof ServerPlayer player) {
            SigilBuffs.reset(player.getUUID());
            return;
        }

        if (blocked || !entity.isAlive()) {
            return;
        }

        // Missing Texture: cel z debuffem "corrupted" - następny zwykły cios gracza +25%.
        if (!source.is(DamageTypes.PLAYER_ATTACK)
                || !(source.getEntity() instanceof ServerPlayer attacker)) {
            return;
        }

        Corrupted corrupted = CORRUPTED.get(entity.getUUID());

        if (corrupted == null || tickCounter >= corrupted.expiryTick()) {
            return;
        }

        CORRUPTED.remove(entity.getUUID());

        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }

        entity.invulnerableTime = 0;

        entity.hurtServer(
                level,
                level.damageSources().indirectMagic(attacker, attacker),
                damageTaken * MISSING_DEBUFF_MELEE_BONUS
        );

        level.sendParticles(
                ParticleTypes.ENCHANTED_HIT,
                entity.getX(), entity.getY() + entity.getBbHeight() * 0.5D, entity.getZ(),
                15, 0.3D, 0.4D, 0.3D, 0.1D
        );
    }

    // ==========================================
    // OCHRONA BLOKÓW POD SIGILEM
    // ==========================================

    private static boolean isProtectedBlock(Level world, BlockPos pos) {

        long packed = pos.asLong();

        for (Sigil sigil : SIGILS) {
            if (sigil.kind == SigilKind.DEMONIC_BLADE
                    && sigil.dimension.equals(world.dimension())
                    && sigil.protectedBlocks.contains(packed)) {
                return true;
            }
        }

        return false;
    }

    // ==========================================
    // CZĄSTECZKI
    // ==========================================

    private static void ring(
            ServerLevel level,
            Vec3 center,
            double radius,
            int points,
            double rotation,
            ParticleOptions particle
    ) {
        for (int i = 0; i < points; i++) {
            double angle = rotation + i * (Math.PI * 2.0D / points);

            level.sendParticles(
                    particle,
                    center.x + Math.cos(angle) * radius,
                    center.y + 0.1D,
                    center.z + Math.sin(angle) * radius,
                    1, 0.0D, 0.0D, 0.0D, 0.0D
            );
        }
    }

    private static ParticleOptions burstParticle(SigilKind kind) {
        return switch (kind) {
            case DEMONIC_BLADE -> ParticleTypes.SOUL_FIRE_FLAME;
            case CORRUPTED_DEVIL -> ParticleTypes.PORTAL;
            case MISSING_TEXTURE -> ParticleTypes.END_ROD;
        };
    }

    /** Główna cząsteczka trailu: fiolet/róż (Missing Texture) albo portalowa (Devil). */
    private static ParticleOptions trailMain(SigilKind kind) {
        return kind == SigilKind.MISSING_TEXTURE ? ParticleTypes.WITCH : ParticleTypes.PORTAL;
    }

    /** Dodatkowa cząsteczka trailu: czarny dym (Missing Texture) albo iskry (Devil). */
    private static ParticleOptions trailAccent(SigilKind kind) {
        return kind == SigilKind.MISSING_TEXTURE ? ParticleTypes.SMOKE : ParticleTypes.ELECTRIC_SPARK;
    }

    private static void windupParticles(ServerLevel level, ServerPlayer player, SigilKind kind, int used) {

        Vec3 look = player.getLookAngle();

        Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D));
        right = right.lengthSqr() < 1.0E-4D ? Vec3.ZERO : right.normalize();

        Vec3 pos = player.getEyePosition()
                .add(look.scale(0.8D))
                .add(right.scale(0.35D))
                .add(0.0D, -0.3D, 0.0D);

        level.sendParticles(burstParticle(kind), pos.x, pos.y, pos.z, 1 + used / 7, 0.12D, 0.12D, 0.12D, 0.02D);

        // Pod stopami zaczyna się zarysowywać sigil.
        if (used % 4 == 0) {
            ring(
                    level,
                    player.position(),
                    Math.min(1.5D, used * 0.1D),
                    12,
                    used * 0.2D,
                    burstParticle(kind)
            );
        }
    }
}
