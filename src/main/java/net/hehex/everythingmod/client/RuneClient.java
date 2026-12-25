package net.hehex.everythingmod.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.hehex.everythingmod.rune.RuneContent;
import net.hehex.everythingmod.rune.RuneEntry;
import net.hehex.everythingmod.rune.RunePower;
import net.hehex.everythingmod.rune.RuneType;
import net.hehex.everythingmod.rune.Runes;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Ekran Runesmithing Table i tooltipy run. */
public class RuneClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        MenuScreens.register(RuneContent.MENU, RunesmithingScreen::new);

        ItemTooltipCallback.EVENT.register(
                (stack, context, type, lines) -> addLines(stack, lines)
        );
    }

    private static void addLines(ItemStack stack, List<Component> lines) {

        if (stack.is(RuneContent.POWER_RUNE)) {
            for (int line = 1; line <= 4; line++) {
                lines.add(Component.translatable("tooltip.everything-mod.power_rune." + line)
                        .withStyle(ChatFormatting.GRAY));
            }
            return;
        }

        if (stack.is(RuneContent.PURITY_STONE)) {
            lines.add(Component.translatable("tooltip.everything-mod.purity_stone")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }

        if (!Runes.hasSockets(stack)) {
            return;
        }

        List<RuneEntry> runes = Runes.get(stack);

        if (runes.isEmpty()) {
            lines.add(Component.translatable("tooltip.everything-mod.sockets_empty")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }

        for (RuneEntry entry : runes) {
            RuneType type = RuneType.byId(entry.id());

            if (type == null) {
                continue;
            }

            lines.add(Component.literal("◆ ")
                    .append(Component.translatable(type.translationKey()))
                    .append(" " + entry.level() + "/" + type.maxLevel)
                    .withStyle(ChatFormatting.AQUA));

            Component progress = entry.level() >= type.maxLevel
                    ? Component.translatable("tooltip.everything-mod.rune_max")
                    : Component.translatable(
                            "tooltip.everything-mod.rune_xp",
                            (int) entry.xp(),
                            (int) type.xpForNextLevel(entry.level()));

            lines.add(Component.literal("   ").append(progress).withStyle(ChatFormatting.GRAY));

            if (type == RuneType.POWER && entry.level() > 0) {
                addPowerBonuses(stack, lines);
            }
        }

        for (int i = runes.size(); i < Runes.SOCKETS; i++) {
            lines.add(Component.translatable("tooltip.everything-mod.socket_empty")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static void addPowerBonuses(ItemStack stack, List<Component> lines) {
        lines.add(Component.literal("   ").append(Component.translatable(
                "tooltip.everything-mod.power_damage",
                Math.round(RunePower.damageBonus(stack) * 100.0D)
        )).withStyle(ChatFormatting.BLUE));

        if (RunePower.enchantBoost(stack) > 0.0D) {
            lines.add(Component.literal("   ").append(Component.translatable(
                    "tooltip.everything-mod.power_enchants",
                    Math.round(RunePower.enchantBoost(stack) * 100.0D)
            )).withStyle(ChatFormatting.BLUE));
        }

        if (RunePower.knockbackBonus(stack) > 0.0D) {
            lines.add(Component.literal("   ").append(Component.translatable(
                    "tooltip.everything-mod.power_knockback",
                    Math.round(RunePower.knockbackBonus(stack) * 100.0D)
            )).withStyle(ChatFormatting.BLUE));
        }
    }
}
