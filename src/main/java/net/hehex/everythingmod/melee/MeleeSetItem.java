package net.hehex.everythingmod.melee;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Część zbroi z zestawu melee. Same bonusy liczy {@link MeleeSets} (co tick, po
 * stronie serwera); ta klasa odpowiada tylko za opis w tooltipie.
 */
public class MeleeSetItem extends Item {

    private final String id;
    private final int statLines;
    private final String setKey;

    /**
     * @param id        nazwa przedmiotu (klucze tooltip.&lt;id&gt;.1, .2, ...)
     * @param statLines ile linii z bonusami tej części (np. 2 dla napierśnika)
     * @param setKey    nazwa zestawu (klucze tooltip.&lt;setKey&gt;.title / .bonus)
     */
    public MeleeSetItem(Properties properties, String id, int statLines, String setKey) {
        super(properties);
        this.id = id;
        this.statLines = statLines;
        this.setKey = setKey;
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
        for (int line = 1; line <= statLines; line++) {
            textConsumer.accept(
                    Component.translatable("tooltip." + id + "." + line)
                            .withStyle(ChatFormatting.BLUE)
            );
        }

        textConsumer.accept(Component.empty());

        textConsumer.accept(
                Component.translatable("tooltip." + setKey + ".title")
                        .withStyle(ChatFormatting.GRAY)
        );
        textConsumer.accept(
                Component.translatable("tooltip." + setKey + ".bonus")
                        .withStyle(ChatFormatting.DARK_GREEN)
        );
    }
}
