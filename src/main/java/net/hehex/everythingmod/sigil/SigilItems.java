package net.hehex.everythingmod.sigil;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.hehex.everythingmod.item.ModItems;
import net.hehex.everythingmod.itemid.ModItemIDs;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;

/**
 * Rejestracja broni z sigilem.
 *
 * Obrażenia: gracz ma bazowo 1, a ToolMaterial.NETHERITE dodaje 4, więc
 * parametr sword(...) = obrażenia - 1 - 4. Szybkość ataku: parametr = szybkość - 4.
 */
public final class SigilItems {

    private SigilItems() {
    }

    // 11 obrażeń, 1.2 szybkości ataku
    public static final Item DEMONIC_BLADE = ModItems.register(
            ModItemIDs.create("demonic_blade"),
            properties -> new SigilWeaponItem(properties, "demonic_blade", 5, true),
            new Item.Properties()
                    .sword(ToolMaterial.NETHERITE, 5.0F, -2.4F)
    );

    // 23 obrażenia, 0.9 szybkości ataku
    public static final Item CORRUPTED_DEVIL = ModItems.register(
            ModItemIDs.create("corrupted_devil"),
            properties -> new SigilWeaponItem(properties, "corrupted_devil", 5, false),
            new Item.Properties()
                    .sword(ToolMaterial.NETHERITE, 15.0F, -2.4F)
    );

    // 60 obrażeń, 0.5 szybkości ataku
    public static final Item MISSING_TEXTURE = ModItems.register(
            ModItemIDs.create("missing_texture"),
            properties -> new SigilWeaponItem(properties, "missing_texture", 6, true),
            new Item.Properties()
                    .sword(ToolMaterial.NETHERITE, 45.0F, -2.4F)
    );

    public static void initialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT)
                .register(entries -> {
                    entries.accept(DEMONIC_BLADE);
                    entries.accept(CORRUPTED_DEVIL);
                    entries.accept(MISSING_TEXTURE);
                });
    }
}
