package net.hehex.everythingmod.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.hehex.everythingmod.melee.MeleeRounding;
import net.hehex.everythingmod.melee.MeleeSets;
import net.hehex.everythingmod.reaper.ReaperSets;
import net.hehex.everythingmod.reaper.ScytheItem;
import net.hehex.everythingmod.rune.RuneCombat;
import net.hehex.everythingmod.rune.RunePower;
import net.hehex.everythingmod.rune.RuneStats;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/**
 * Dynamiczny tooltip melee.
 *
 * Vanilla pokazuje w opisie broni stałą liczbę ("6 Attack Damage"). Tutaj ta liczba
 * jest przeliczana tak, jak policzy ją gra przy uderzeniu:
 *
 *   obrażenia = (wartość z tooltipa + dodatki płaskie, np. Strength)
 *               * (1 + suma bonusów %) * (iloczyn mnożników "total") + Sharpness
 *
 * czyli np. broń z 10 obrażeniami przy +10% z zbroi pokaże 11. Tak samo szybkość ataku.
 * Same nazwy ("Melee Damage", "Melee Attack Speed") przestawia assets/minecraft/lang.
 *
 * Smite i Bane of Arthropods na razie NIE są wliczane (działają tylko na część mobów,
 * więc nie mają jednej "prawdziwej" liczby).
 */
public class MeleeTooltipsClient implements ClientModInitializer {

    private static final String DAMAGE_NAME_KEY = "attribute.name.attack_damage";
    private static final String SPEED_NAME_KEY = "attribute.name.attack_speed";
    private static final String EQUALS_KEY_PREFIX = "attribute.modifier.equals.";

    /** Ten sam format liczb co w vanilla ("#.##"). */
    private static final DecimalFormat FORMAT =
            new DecimalFormat("#.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    @Override
    public void onInitializeClient() {
        ItemTooltipCallback.EVENT.register(
                (stack, context, type, lines) -> rewriteLines(stack, lines)
        );
    }

    private static void rewriteLines(ItemStack stack, List<Component> lines) {

        Player player = Minecraft.getInstance().player;

        if (player == null) {
            return;
        }

        for (int i = 0; i < lines.size(); i++) {

            Component replacement = rewriteLine(stack, player, lines.get(i));

            if (replacement != null) {
                lines.set(i, replacement);
            }
        }

        // Kosa: opis gimmicku (procent zależy od tego, czy masz komplet Reaper).
        if (stack.getItem() instanceof ScytheItem scythe) {
            lines.add(
                    Component.translatable(
                            "tooltip.everything-mod.soul_harvest",
                            scythe.hitsPerHeal(),
                            FORMAT.format(ReaperSets.healFraction(player) * 100.0D)
                    ).withStyle(ChatFormatting.DARK_AQUA)
            );
        }
    }

    /** Zwraca nową linię albo null, jeśli to nie jest linia z obrażeniami / szybkością ataku. */
    private static Component rewriteLine(ItemStack stack, Player player, Component line) {

        // Vanilla składa linię jako " " + tłumaczenie (sibling); na wszelki wypadek
        // obsługujemy też wariant, w którym linia sama jest tłumaczeniem.
        boolean direct = line.getContents() instanceof TranslatableContents;

        Component source = line;

        if (!direct) {
            if (line.getSiblings().size() != 1) {
                return null;
            }
            source = line.getSiblings().get(0);
        }

        if (!(source.getContents() instanceof TranslatableContents translatable)) {
            return null;
        }

        if (!translatable.getKey().startsWith(EQUALS_KEY_PREFIX)) {
            return null;
        }

        Object[] args = translatable.getArgs();

        if (args.length != 2 || !(args[0] instanceof String shownText)) {
            return null;
        }

        if (!(args[1] instanceof Component originalName)
                || !(originalName.getContents() instanceof TranslatableContents nameContents)) {
            return null;
        }

        Component nameComponent = originalName;

        boolean damage = nameContents.getKey().equals(DAMAGE_NAME_KEY);
        boolean speed = nameContents.getKey().equals(SPEED_NAME_KEY);

        if (!damage && !speed) {
            return null;
        }

        double shown;

        try {
            shown = Double.parseDouble(shownText);
        } catch (NumberFormatException exception) {
            return null;
        }

        // Kosy liczą bonusy Reapera, reszta broni - Melee.
        boolean scythe = ScytheItem.isScythe(stack);

        double classBonus;

        if (damage) {
            classBonus = scythe ? ReaperSets.damageBonus(player) : MeleeSets.damageBonus(player);
        } else {
            classBonus = scythe ? ReaperSets.attackSpeedBonus(player) : MeleeSets.attackSpeedBonus(player);
        }

        // Power Rune na oglądanej broni (+2% obrażeń za poziom).
        if (damage) {
            classBonus += RunePower.damageBonus(stack);
        } else {
            classBonus += RuneStats.swiftAttackSpeed(stack); // Swiftness Rune
        }

        double value = withPlayerBonuses(
                player,
                damage ? Attributes.ATTACK_DAMAGE : Attributes.ATTACK_SPEED,
                damage ? Item.BASE_ATTACK_DAMAGE_ID : Item.BASE_ATTACK_SPEED_ID,
                shown,
                classBonus
        );

        // Ta sama kolejność co na serwerze: Sharpness, potem zaokrąglenie.
        if (damage) {
            value = MeleeRounding.roundDamage(value + MeleeRounding.sharpnessBonus(stack)
                    * (1.0D + RunePower.enchantBoost(stack)));
        } else {
            value = MeleeRounding.roundAttackSpeed(value);
        }

        // Bez zmian - zostawiamy linię z vanilla (kosy i tak dostają nazwę "Soul ...").
        if (!scythe && Math.abs(value - shown) < 0.005D) {
            return null;
        }

        if (scythe) {
            nameComponent = Component.translatable(damage
                    ? "attribute.name.everything-mod.soul_damage"
                    : "attribute.name.everything-mod.soul_attack_speed");
        }

        MutableComponent rebuilt = Component.translatable(
                translatable.getKey(),
                FORMAT.format(value),
                nameComponent
        );

        if (!direct) {
            rebuilt = Component.literal(" ").append(rebuilt);
        }

        return rebuilt.withStyle(line.getStyle());
    }

    /**
     * Dolicza bonusy gracza do liczby z tooltipa - tak jak liczy je gra:
     * (wartość + dodatki płaskie) * (1 + suma "base") * iloczyn (1 + każdy "total").
     *
     * @param weaponBaseId modyfikator bazowy broni - pomijany, bo to on jest już
     *                     w liczbie z tooltipa (i może pochodzić z innej broni w ręce)
     */
    private static double withPlayerBonuses(
            Player player,
            Holder<Attribute> attribute,
            Identifier weaponBaseId,
            double shown,
            double classBonus
    ) {
        AttributeInstance instance = player.getAttribute(attribute);

        if (instance == null) {
            return shown * (1.0D + classBonus);
        }

        double flat = 0.0D;
        // Bonus zestawu liczymy dla broni z tooltipa, nie dla tej w ręce.
        double sumBase = classBonus;
        double product = 1.0D;

        for (AttributeModifier modifier : instance.getModifiers()) {
            // Korekty zaokrąglające i bonusy zestawów dotyczą broni w ręce -
            // tooltip liczy je sam dla oglądanej broni.
            if (modifier.id().equals(MeleeRounding.DAMAGE_ROUNDING_ID)
                    || modifier.id().equals(MeleeRounding.SPEED_ROUNDING_ID)
                    || modifier.id().equals(MeleeSets.DAMAGE_ID)
                    || modifier.id().equals(MeleeSets.ATTACK_SPEED_ID)
                    || modifier.id().equals(ReaperSets.DAMAGE_ID)
                    || modifier.id().equals(ReaperSets.ATTACK_SPEED_ID)
                    || modifier.id().equals(RuneCombat.DAMAGE_ID)
                    || modifier.id().equals(RuneCombat.SPEED_ID)) {
                continue;
            }

            if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                if (!modifier.id().equals(weaponBaseId)) {
                    flat += modifier.amount();
                }
            } else if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) {
                sumBase += modifier.amount();
            } else if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
                product *= 1.0D + modifier.amount();
            }
        }

        return (shown + flat) * (1.0D + sumBase) * product;
    }
}
