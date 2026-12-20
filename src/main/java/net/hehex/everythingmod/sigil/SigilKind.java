package net.hehex.everythingmod.sigil;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Trzy bronie z sigilem. Czasy w tickach (20 ticków = 1 s).
 *
 * Cooldown "zaczyna się po zniknięciu sigila" - w praktyce blokujemy broń na
 * czas trwania sigila + cooldown (jeden wspólny, widoczny w hotbarze pasek).
 */
public enum SigilKind {

    DEMONIC_BLADE("demonic_blade", 15 * 20, 30 * 20, true),
    CORRUPTED_DEVIL("corrupted_devil", 40 * 20, 60 * 20, false),
    MISSING_TEXTURE("missing_texture", 50 * 20, 120 * 20, true);

    public final String id;
    public final int durationTicks;
    public final int cooldownTicks;
    public final boolean needsGround;

    SigilKind(String id, int durationTicks, int cooldownTicks, boolean needsGround) {
        this.id = id;
        this.durationTicks = durationTicks;
        this.cooldownTicks = cooldownTicks;
        this.needsGround = needsGround;
    }

    public Item item() {
        return switch (this) {
            case DEMONIC_BLADE -> SigilItems.DEMONIC_BLADE;
            case CORRUPTED_DEVIL -> SigilItems.CORRUPTED_DEVIL;
            case MISSING_TEXTURE -> SigilItems.MISSING_TEXTURE;
        };
    }

    /** Rodzaj broni z sigilem albo null, jeśli to inny przedmiot. */
    public static SigilKind of(ItemStack stack) {
        for (SigilKind kind : values()) {
            if (stack.is(kind.item())) {
                return kind;
            }
        }
        return null;
    }
}
