package net.hehex.everythingmod.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.hehex.everythingmod.rune.RuneContent;
import net.hehex.everythingmod.rune.RuneEntry;
import net.hehex.everythingmod.rune.RunePower;
import net.hehex.everythingmod.rune.RuneStats;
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

        // Sam przedmiot-runa: opis, na co pasuje i co daje.
        RuneType runeItem = RuneType.ofItem(stack);

        if (runeItem != null) {
            for (int line = 1; line <= 4; line++) {
                lines.add(Component.translatable("tooltip.everything-mod." + runeItem.id + "_rune." + line)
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

            addBonuses(stack, type, lines);
        }

        for (int i = runes.size(); i < Runes.SOCKETS; i++) {
            lines.add(Component.translatable("tooltip.everything-mod.socket_empty")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static void addBonuses(ItemStack stack, RuneType type, List<Component> lines) {
        switch (type) {
            case POWER -> {
                percent(lines, "power_damage", RunePower.damageBonus(stack));
                percent(lines, "power_enchants", RunePower.enchantBoost(stack));
                percent(lines, "power_knockback", RunePower.knockbackBonus(stack));
            }
            case SWIFTNESS -> {
                percent(lines, "swift_attack_speed", RuneStats.swiftAttackSpeed(stack));
                percent(lines, "swift_movement", RuneStats.swiftMovement(stack));
                flag(lines, "swift_kill", RuneStats.swiftKillBoost(stack));
            }
            case VELOCITY -> {
                percent(lines, "velocity_draw", RuneStats.drawSpeed(stack));
                percent(lines, "velocity_arrow", RuneStats.arrowSpeed(stack));
                percent(lines, "velocity_keep", RuneStats.keepArrowChance(stack));
            }
            case EXCAVATION -> {
                percent(lines, "mining_speed", RuneStats.miningSpeed(stack));
                percent(lines, "double_ore", RuneStats.doubleOreChance(stack));
                flag(lines, "area_mining", RuneStats.areaMining(stack));
            }
            case LUMBER -> {
                percent(lines, "mining_speed", RuneStats.miningSpeed(stack));
                percent(lines, "save_durability", RuneStats.saveDurabilityChance(stack));
                flag(lines, "tree_felling", RuneStats.treeFelling(stack));
            }
            case HARVEST -> {
                flag(lines, "replant", true);
                percent(lines, "extra_crops", RuneStats.extraCropChance(stack));
                flag(lines, "area_harvest", RuneStats.areaHarvest(stack));
                flag(lines, "fast_regrowth", RuneStats.fastRegrowth(stack));
            }
        }
    }

    /** Linia "+X% ..." - tylko gdy bonus jest większy od zera. */
    private static void percent(List<Component> lines, String key, double fraction) {
        if (fraction > 0.0D) {
            lines.add(Component.literal("   ")
                    .append(Component.translatable("tooltip.everything-mod." + key, Math.round(fraction * 100.0D)))
                    .withStyle(ChatFormatting.BLUE));
        }
    }

    private static void flag(List<Component> lines, String key, boolean active) {
        if (active) {
            lines.add(Component.literal("   ")
                    .append(Component.translatable("tooltip.everything-mod." + key))
                    .withStyle(ChatFormatting.BLUE));
        }
    }
}
