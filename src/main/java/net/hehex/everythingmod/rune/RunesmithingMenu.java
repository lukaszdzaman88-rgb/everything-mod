package net.hehex.everythingmod.rune;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu Runesmithing Table:
 *   slot 0: broń / narzędzie
 *   slot 1: runa (wkładana do wolnego gniazda) albo Purity Stone (zdejmuje wszystkie runy)
 *   slot 2: wynik
 *
 * Bez kosztu XP. Purity Stone zabiera 20% maks. wytrzymałości (zostaje min. 1),
 * a zdjęte runy wracają do gracza jako przedmioty z poziomem 0.
 */
public class RunesmithingMenu extends AbstractContainerMenu {

    public static final int WEAPON_SLOT = 0;
    public static final int RUNE_SLOT = 1;
    public static final int RESULT_SLOT = 2;

    private static final int INV_START = 3;
    private static final int HOTBAR_START = 30;
    private static final int INV_END = 39;

    private static final double PURIFY_DURABILITY_COST = 0.20D;

    private final Container inputSlots = new SimpleContainer(2) {
        @Override
        public void setChanged() {
            super.setChanged();
            RunesmithingMenu.this.slotsChanged(this);
        }
    };

    private final Container resultSlots = new ResultContainer();
    private final ContainerLevelAccess access;

    /** Konstruktor klienta. */
    public RunesmithingMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    /** Konstruktor serwera. */
    public RunesmithingMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(RuneContent.MENU, containerId);
        this.access = access;

        this.addSlot(new Slot(this.inputSlots, WEAPON_SLOT, 27, 30) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return Runes.hasSockets(stack);
            }
        });

        this.addSlot(new Slot(this.inputSlots, RUNE_SLOT, 76, 30) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return isRuneIngredient(stack);
            }
        });

        this.addSlot(new Slot(this.resultSlots, RESULT_SLOT, 134, 30) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack carried) {
                RunesmithingMenu.this.finishCrafting(player);
            }
        });

        this.addStandardInventorySlots(inventory, 8, 84);
    }

    private static boolean isRuneIngredient(ItemStack stack) {
        return stack.is(RuneContent.PURITY_STONE) || RuneType.ofItem(stack) != null;
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);

        if (container == this.inputSlots) {
            this.createResult();
        }
    }

    private void createResult() {
        ItemStack weapon = this.inputSlots.getItem(WEAPON_SLOT);
        ItemStack ingredient = this.inputSlots.getItem(RUNE_SLOT);
        ItemStack result = ItemStack.EMPTY;

        if (!weapon.isEmpty() && !ingredient.isEmpty() && this.problemKey() == null) {
            result = weapon.copy();

            if (ingredient.is(RuneContent.PURITY_STONE)) {
                Runes.removeAll(result);
                damageWeapon(result);
            } else {
                Runes.add(result, RuneType.ofItem(ingredient));
            }
        }

        this.resultSlots.setItem(0, result);
        this.broadcastChanges();
    }

    /** Klucz tłumaczenia z powodem, czemu nie ma wyniku, albo null (wszystko OK / puste sloty). */
    public String problemKey() {
        ItemStack weapon = this.inputSlots.getItem(WEAPON_SLOT);
        ItemStack ingredient = this.inputSlots.getItem(RUNE_SLOT);

        if (weapon.isEmpty() || ingredient.isEmpty()) {
            return null;
        }

        if (ingredient.is(RuneContent.PURITY_STONE)) {
            return Runes.get(weapon).isEmpty() ? "gui.everything_mod.rune.no_runes" : null;
        }

        RuneType type = RuneType.ofItem(ingredient);

        if (type == null || !type.fits(weapon)) {
            return "gui.everything_mod.rune.wrong";
        }
        if (Runes.has(weapon, type)) {
            return "gui.everything_mod.rune.duplicate";
        }
        if (Runes.get(weapon).size() >= Runes.SOCKETS) {
            return "gui.everything_mod.rune.full";
        }

        return null;
    }

    /** Purity Stone: -20% maks. wytrzymałości, ale broń nie pęka (zostaje min. 1). */
    private static void damageWeapon(ItemStack stack) {
        if (!stack.isDamageableItem()) {
            return;
        }

        int max = stack.getMaxDamage();
        int cost = (int) Math.ceil(max * PURIFY_DURABILITY_COST);

        stack.setDamageValue(Math.min(max - 1, stack.getDamageValue() + cost));
    }

    private void finishCrafting(Player player) {
        ItemStack weapon = this.inputSlots.getItem(WEAPON_SLOT);
        ItemStack ingredient = this.inputSlots.getItem(RUNE_SLOT);

        // Zdjęte runy (bez poziomów) wracają do gracza.
        List<ItemStack> returned = new ArrayList<>();

        if (ingredient.is(RuneContent.PURITY_STONE)) {
            for (RuneEntry entry : Runes.get(weapon)) {
                RuneType type = RuneType.byId(entry.id());

                if (type != null) {
                    returned.add(new ItemStack(type.item()));
                }
            }
        }

        this.inputSlots.removeItem(WEAPON_SLOT, 1);
        this.inputSlots.removeItem(RUNE_SLOT, 1);

        if (!player.level().isClientSide()) {
            for (ItemStack stack : returned) {
                player.getInventory().placeItemBackInInventory(stack);
            }
        }

        this.access.execute((level, pos) -> level.playSound(
                null,
                pos,
                SoundEvents.SMITHING_TABLE_USE,
                SoundSource.BLOCKS,
                1.0F,
                1.0F
        ));
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, RuneContent.RUNESMITHING_TABLE);
    }

    /** Zamknięcie okna: oddaj graczowi to, co leżało w slotach wejściowych. */
    @Override
    public void removed(Player player) {
        super.removed(player);

        this.access.execute((level, pos) -> {
            for (int i = 0; i < 2; i++) {
                ItemStack stack = this.inputSlots.getItem(i);

                if (!stack.isEmpty()) {
                    this.inputSlots.setItem(i, ItemStack.EMPTY);
                    player.getInventory().placeItemBackInInventory(stack);
                }
            }
        });
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack clicked = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            clicked = stack.copy();

            if (index == RESULT_SLOT) {
                if (!this.moveItemStackTo(stack, INV_START, INV_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stack, clicked);
            } else if (index == WEAPON_SLOT || index == RUNE_SLOT) {
                if (!this.moveItemStackTo(stack, INV_START, INV_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (isRuneIngredient(stack)) {
                if (!this.moveItemStackTo(stack, RUNE_SLOT, RUNE_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (Runes.hasSockets(stack)) {
                if (!this.moveItemStackTo(stack, WEAPON_SLOT, WEAPON_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (index < HOTBAR_START) {
                if (!this.moveItemStackTo(stack, HOTBAR_START, INV_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, INV_START, HOTBAR_START, false)) {
                return ItemStack.EMPTY;
            }

            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (stack.getCount() == clicked.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, stack);
        }

        return clicked;
    }
}
