package net.hehex.everythingmod.sigil;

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
 * Wspólna klasa dla Demonic Blade, Corrupted Devil i Missing Texture.
 *
 * Tak jak Spawner Blade: PPM rozpoczyna "używanie" (przygotowanie zdolności),
 * a cała logika - rozpęd, sigil, bufy - jest w {@link SigilWeaponAbility}.
 */
public class SigilWeaponItem extends Item {

    private static final int USE_DURATION_TICKS = 72000;

    private final String id;
    private final int tooltipLines;
    private final boolean needsGround;

    public SigilWeaponItem(
            Properties properties,
            String id,
            int tooltipLines,
            boolean needsGround
    ) {
        super(properties);
        this.id = id;
        this.tooltipLines = tooltipLines;
        this.needsGround = needsGround;
    }

    @Override
    public InteractionResult use(
            Level level,
            Player player,
            InteractionHand hand
    ) {
        ItemStack stack = player.getItemInHand(hand);

        // Cooldown (obejmuje czas trwania sigila) - synchronizowany z klientem.
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.PASS;
        }

        // Część zdolności wymaga stania na ziemi.
        if (needsGround && !player.onGround()) {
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
        for (int line = 1; line <= tooltipLines; line++) {
            textConsumer.accept(
                    Component.translatable("tooltip." + id + "." + line)
                            .withStyle(line == 1 ? ChatFormatting.GOLD : ChatFormatting.GRAY)
            );
        }
    }
}
