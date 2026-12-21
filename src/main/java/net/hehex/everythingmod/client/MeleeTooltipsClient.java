package net.hehex.everythingmod.client;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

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
 *   obrażenia = (wartość z tooltipa) * (1 + suma bonusów % z atrybutu gracza)
 *               * (iloczyn mnożników "total") + Sharpness
 *
 * czyli np. broń z 10 obrażeniami przy +10% z zbroi pokaże 11. Tak samo szybkość ataku.
 * Same nazwy ("Melee Damage", "Melee Attack Speed") przestawia plik lang.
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

        if (!(args[1] instanceof Component nameComponent)
                || !(nameComponent.getContents() instanceof TranslatableContents nameContents)) {
            return null;
        }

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

        double value = shown * multiplier(
                player,
                damage ? Attributes.ATTACK_DAMAGE : Attributes.ATTACK_SPEED
        );

        if (damage) {
            value += sharpnessBonus(stack);
        }

        // Bez zmian - zostawiamy linię z vanilla.
        if (Math.abs(value - shown) < 0.005D) {
            return null;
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
     * Łączny mnożnik procentowy gracza dla atrybutu - tak jak liczy go gra:
     * (1 + suma "base") * iloczyn (1 + każdy "total").
     */
    private static double multiplier(Player player, Holder<Attribute> attribute) {

        AttributeInstance instance = player.getAttribute(attribute);

        if (instance == null) {
            return 1.0D;
        }

        double sumBase = 0.0D;
        double product = 1.0D;

        for (AttributeModifier modifier : instance.getModifiers()) {
            if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) {
                sumBase += modifier.amount();
            } else if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
                product *= 1.0D + modifier.amount();
            }
        }

        return (1.0D + sumBase) * product;
    }

    /** Sharpness: +1.0 za poziom I, potem +0.5 za każdy kolejny (jak w grze). */
    private static double sharpnessBonus(ItemStack stack) {

        ItemEnchantments enchantments = stack.get(DataComponents.ENCHANTMENTS);

        if (enchantments == null) {
            return 0.0D;
        }

        double bonus = 0.0D;

        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            if (entry.getKey().is(Enchantments.SHARPNESS)) {
                bonus += 1.0D + 0.5D * (entry.getIntValue() - 1);
            }
        }

        return bonus;
    }
}
