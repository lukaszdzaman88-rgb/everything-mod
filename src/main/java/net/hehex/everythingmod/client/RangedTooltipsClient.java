package net.hehex.everythingmod.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.hehex.everythingmod.ranged.RangedWeapons;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/**
 * Tooltip łuków i kusz w stylu vanillowego opisu miecza:
 *   When in Main Hand:
 *    6 Ranged Damage
 *    1 Ranged Attack Speed
 *   Draw stages: 2 / 4 / 6
 * Liczby są dynamiczne (zbroja Ranger, Power, Quick Charge).
 */
public class RangedTooltipsClient implements ClientModInitializer {

    private static final DecimalFormat FORMAT =
            new DecimalFormat("#.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    @Override
    public void onInitializeClient() {
        ItemTooltipCallback.EVENT.register(
                (stack, context, type, lines) -> addLines(stack, lines)
        );
    }

    private static void addLines(ItemStack stack, List<Component> lines) {

        if (!RangedWeapons.isRanged(stack)) {
            return;
        }

        Player player = Minecraft.getInstance().player;

        int stages = RangedWeapons.stageCount(stack);
        double fullDamage = RangedWeapons.damage(stack, player, stages - 1);
        double attackSpeed = RangedWeapons.attackSpeed(stack, player);

        lines.add(Component.empty());
        lines.add(Component.translatable("item.modifiers.mainhand").withStyle(ChatFormatting.GRAY));
        lines.add(statLine(fullDamage, "attribute.name.everything-mod.ranged_damage"));
        lines.add(statLine(attackSpeed, "attribute.name.everything-mod.ranged_attack_speed"));

        if (stages > 1) {
            StringBuilder values = new StringBuilder();

            for (int stage = 0; stage < stages; stage++) {
                if (stage > 0) {
                    values.append(" / ");
                }
                values.append(FORMAT.format(RangedWeapons.damage(stack, player, stage)));
            }

            lines.add(
                    Component.translatable("tooltip.everything-mod.ranged_stages", values.toString())
                            .withStyle(ChatFormatting.GRAY)
            );
        }
    }

    private static Component statLine(double value, String nameKey) {
        return Component.literal(" ")
                .append(Component.translatable(
                        "attribute.modifier.equals.0",
                        FORMAT.format(value),
                        Component.translatable(nameKey)
                ))
                .withStyle(ChatFormatting.DARK_GREEN);
    }
}
