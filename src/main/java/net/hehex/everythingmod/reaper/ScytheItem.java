package net.hehex.everythingmod.reaper;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Kosa - broń klasy Reaper. Gorsze statystyki niż miecz, ale co któreś
 * trafienie leczy część zadanych obrażeń (patrz {@link ReaperCombat}).
 */
public class ScytheItem extends Item {

    /** Co które trafienie leczy (zależy od kosy). */
    private final int hitsPerHeal;

    public ScytheItem(Properties properties, int hitsPerHeal) {
        super(properties);
        this.hitsPerHeal = hitsPerHeal;
    }

    public int hitsPerHeal() {
        return hitsPerHeal;
    }

    public static boolean isScythe(ItemStack stack) {
        return stack.getItem() instanceof ScytheItem;
    }
}
