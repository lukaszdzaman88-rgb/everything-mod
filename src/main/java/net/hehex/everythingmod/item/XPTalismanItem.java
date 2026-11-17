package net.hehex.everythingmod.item;

import net.hehex.everythingmod.component.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

public class XPTalismanItem extends Item {

    private static final int COOLDOWN_TICKS = 15;

    // Wartość XP zapisywana w orbie jest w NBT typu short,
    // dlatego jeden orb nie może mieć więcej niż 32767 XP.
    private static final int MAX_ORB_VALUE = Short.MAX_VALUE;

    public XPTalismanItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(
            Level level,
            Player player,
            InteractionHand hand
    ) {
        ItemStack stack = player.getItemInHand(hand);

        // Logikę wykonujemy tylko na serwerze.
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }

        // Cooldown
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.SUCCESS;
        }

        int storedXp = stack.getOrDefault(
                ModComponents.STORED_XP,
                0
        );

        // ==========================================
        // ODDAWANIE XP Z TALIZMANU
        // ==========================================

        if (storedXp > 0) {

            // Usuwamy komponenty.
            // Talizman wraca do tekstury inactive i traci połysk.
            stack.remove(ModComponents.STORED_XP);
            stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);

            // Cooldown ustawiamy PRZED hurtAndBreak, bo przy ostatnim
            // użyciu talizman znika ze stacka.
            player.getCooldowns().addCooldown(
                    stack,
                    COOLDOWN_TICKS
            );

            // XP wraca jako zwykłe orby (jak z Bottle o' Enchanting).
            spawnOrbs(serverLevel, player, storedXp);

            playPickupSound(serverLevel, player, 1.2F);

            // Zużycie 1 durability.
            EquipmentSlot slot =
                    hand == InteractionHand.MAIN_HAND
                            ? EquipmentSlot.MAINHAND
                            : EquipmentSlot.OFFHAND;

            stack.hurtAndBreak(
                    1,
                    player,
                    slot
            );

            return InteractionResult.SUCCESS;
        }

        // ==========================================
        // ZABIERANIE XP OD GRACZA
        // ==========================================

        int currentXp = getCurrentXp(player);

        if (currentXp > 0) {

            // Zapisujemy XP w komponencie.
            // Od tego momentu model przełączy się na ACTIVE.
            stack.set(
                    ModComponents.STORED_XP,
                    currentXp
            );

            // Połysk jak na zaklętych przedmiotach.
            stack.set(
                    DataComponents.ENCHANTMENT_GLINT_OVERRIDE,
                    true
            );

            player.giveExperiencePoints(-currentXp);

            playPickupSound(serverLevel, player, 0.8F);

            player.getCooldowns().addCooldown(
                    stack,
                    COOLDOWN_TICKS
            );

            return InteractionResult.SUCCESS;
        }

        // ==========================================
        // NIE MA CO ZABRAĆ
        // ==========================================

        player.sendOverlayMessage(
                Component.translatable("message.xptalisman.no_xp")
        );

        player.getCooldowns().addCooldown(
                stack,
                COOLDOWN_TICKS
        );

        return InteractionResult.SUCCESS;
    }

    // ==========================================
    // ORBY XP
    // ==========================================

    private static void spawnOrbs(
            ServerLevel level,
            Player player,
            int xp
    ) {
        // Środek ciała gracza - orb od razu leży w zasięgu zbierania.
        Vec3 position = new Vec3(
                player.getX(),
                player.getY(0.5D),
                player.getZ()
        );

        int remaining = xp;

        while (remaining > 0) {

            int value = Math.min(remaining, MAX_ORB_VALUE);
            remaining -= value;

            ExperienceOrb orb = new ExperienceOrb(
                    level,
                    position,
                    Vec3.ZERO,
                    value
            );

            // Konstruktor nadaje orbowi losową prędkość (stąd "latanie"
            // wokół gracza). Zerujemy ją, żeby orb został w miejscu
            // i został zebrany w kolejnym ticku.
            orb.setDeltaMovement(Vec3.ZERO);

            level.addFreshEntity(orb);
        }
    }

    // ==========================================
    // DŹWIĘK
    // ==========================================

    private static void playPickupSound(
            ServerLevel level,
            Player player,
            float pitch
    ) {
        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS,
                0.8F,
                pitch
        );
    }

    // ==========================================
    // TOOLTIP
    // ==========================================

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> textConsumer,
            TooltipFlag type
    ) {
        int storedXp = stack.getOrDefault(
                ModComponents.STORED_XP,
                0
        );

        // Pusty talizman: krótki szary napis zamiast "0 (0 XP)".
        if (storedXp <= 0) {
            textConsumer.accept(
                    Component.translatable("tooltip.xptalisman.empty")
                            .withStyle(ChatFormatting.GRAY)
            );
            return;
        }

        int storedLevel = getLevelFromXp(storedXp);

        textConsumer.accept(
                Component.translatable(
                        "tooltip.xptalisman.stored_xp",
                        storedLevel,
                        storedXp
                ).withStyle(ChatFormatting.GREEN)
        );
    }

    // ==========================================
    // CAŁKOWITE XP GRACZA
    // ==========================================

    private static int getCurrentXp(Player player) {

        int level = player.experienceLevel;

        long xpForLevel = getXpForLevel(level);

        long progressXp = Math.round(
                player.experienceProgress
                        * player.getXpNeededForNextLevel()
        );

        long totalXp = xpForLevel + progressXp;

        return (int) Math.min(
                totalXp,
                Integer.MAX_VALUE
        );
    }

    // ==========================================
    // XP POTRZEBNE DO OSIĄGNIĘCIA POZIOMU
    // ==========================================

    private static long getXpForLevel(int level) {

        if (level <= 16) {
            return (long) level * level
                    + 6L * level;
        }

        if (level <= 31) {
            return Math.round(
                    2.5D * level * level
                            - 40.5D * level
                            + 360.0D
            );
        }

        return Math.round(
                4.5D * level * level
                        - 162.5D * level
                        + 2220.0D
        );
    }

    // ==========================================
    // POZIOM ODPOWIADAJĄCY ILOŚCI XP
    // ==========================================

    private static int getLevelFromXp(int xp) {

        int low = 0;
        int high = 30000;

        while (low <= high) {

            int middle =
                    low + (high - low) / 2;

            long xpForLevel =
                    getXpForLevel(middle);

            if (xpForLevel <= xp) {
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }

        return high;
    }
}