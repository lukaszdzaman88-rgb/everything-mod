package net.hehex.everythingmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Spawner Blade - miecz o parametrach żelaznego miecza (patrz ModItems).
 *
 * Sama klasa robi tylko jedno: po przytrzymaniu prawego przycisku myszy
 * rozpoczyna "używanie" przedmiotu. CAŁA logika zdolności (ładowanie,
 * iskry, spowolnienie, spawn sługi, cooldown, podpalanie) siedzi w
 * {@link net.hehex.everythingmod.spawnerblade.SpawnerBladeAbility},
 * bo działa na serwerze w każdym ticku.
 */
public class SpawnerBladeItem extends Item {

    /** Praktycznie "w nieskończoność" - zdolność sama przerywa używanie po 2 s. */
    private static final int USE_DURATION_TICKS = 72000;

    public SpawnerBladeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(
            Level level,
            Player player,
            InteractionHand hand
    ) {
        ItemStack stack = player.getItemInHand(hand);

        // Cooldown zdolności (synchronizowany z klientem przez vanilla).
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.PASS;
        }

        player.startUsingItem(hand);

        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return USE_DURATION_TICKS;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> textConsumer,
            TooltipFlag type
    ) {
        textConsumer.accept(
                Component.translatable("tooltip.spawner_blade.ability")
                        .withStyle(ChatFormatting.GOLD)
        );
        textConsumer.accept(
                Component.translatable("tooltip.spawner_blade.hold")
                        .withStyle(ChatFormatting.GRAY)
        );
        textConsumer.accept(
                Component.translatable("tooltip.spawner_blade.limit")
                        .withStyle(ChatFormatting.GRAY)
        );
        textConsumer.accept(
                Component.translatable("tooltip.spawner_blade.glow")
                        .withStyle(ChatFormatting.GRAY)
        );
    }
}
