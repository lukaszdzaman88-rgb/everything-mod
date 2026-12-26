package net.hehex.everythingmod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;

import net.hehex.everythingmod.component.ModComponents;
import net.hehex.everythingmod.item.ModItems;
import net.hehex.everythingmod.loot.SpawnerLoot;
import net.hehex.everythingmod.loot.SpawnerSoulLoot;
import net.hehex.everythingmod.melee.MeleeItems;
import net.hehex.everythingmod.melee.MeleeSets;
import net.hehex.everythingmod.ranged.RangedArrows;
import net.hehex.everythingmod.ranged.RangedItems;
import net.hehex.everythingmod.ranged.RangedSets;
import net.hehex.everythingmod.reaper.ReaperCombat;
import net.hehex.everythingmod.reaper.ReaperItems;
import net.hehex.everythingmod.rune.RuneCombat;
import net.hehex.everythingmod.rune.RuneContent;
import net.hehex.everythingmod.rune.RuneTools;
import net.hehex.everythingmod.sigil.SigilItems;
import net.hehex.everythingmod.sigil.SigilWeaponAbility;
import net.hehex.everythingmod.spawnerblade.SpawnerBladeAbility;
import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EverythingMod implements ModInitializer {
	public static final String MOD_ID = "everything-mod";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModItems.registerModItems();
		ModItems.initialize();
		ModComponents.initialize();
		SpawnerLoot.initialize();
		SpawnerSoulLoot.initialize();
		SpawnerBladeAbility.initialize();
		SigilItems.initialize();
		SigilWeaponAbility.initialize();
		MeleeItems.initialize();
		MeleeSets.initialize();
		RangedItems.initialize();
		RangedSets.initialize();
		RangedArrows.initialize();
		ReaperItems.initialize();
		ReaperCombat.initialize();
		RuneContent.initialize();
		RuneCombat.initialize();
		RuneTools.initialize();

	}

}
