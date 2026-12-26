package net.hehex.everythingmod.client;

import net.hehex.everythingmod.rune.RuneEntry;
import net.hehex.everythingmod.rune.RuneType;
import net.hehex.everythingmod.rune.Runes;
import net.hehex.everythingmod.rune.RunesmithingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Ekran Runesmithing Table: broń + runa / Purity Stone -> wynik, a pod spodem
 * 3 gniazda pokazujące runy (wyniku, a gdy go nie ma - włożonej broni).
 * Tło rysowane w kodzie, więc nie trzeba tekstury GUI.
 */
public class RunesmithingScreen extends AbstractContainerScreen<RunesmithingMenu> {

    private static final int OUTLINE = 0xFF000000;
    private static final int PANEL_FILL = 0xFFC6C6C6;
    private static final int PANEL_LIGHT = 0xFFFFFFFF;
    private static final int PANEL_DARK = 0xFF555555;
    private static final int SLOT_DARK = 0xFF373737;
    private static final int SLOT_LIGHT = 0xFFFFFFFF;
    private static final int SLOT_FILL = 0xFF8B8B8B;

    private static final int SOCKET_EMPTY = 0xFF6B6B6B;
    private static final int TEXT_LIGHT = 0xFFFFFFFF;
    private static final int TEXT_DARK = 0xFF404040;
    private static final int TEXT_BAD = 0xFFA02020;

    public RunesmithingScreen(RunesmithingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);

        int x = this.leftPos;
        int y = this.topPos;

        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, OUTLINE);
        bevel(graphics, x + 1, y + 1, this.imageWidth - 2, this.imageHeight - 2,
                PANEL_FILL, PANEL_LIGHT, PANEL_DARK);

        for (Slot slot : this.menu.slots) {
            int sx = x + slot.x;
            int sy = y + slot.y;

            if (slot.index == RunesmithingMenu.RESULT_SLOT) {
                bevel(graphics, sx - 5, sy - 5, 26, 26, SLOT_FILL, SLOT_DARK, SLOT_LIGHT);
            } else {
                bevel(graphics, sx - 1, sy - 1, 18, 18, SLOT_FILL, SLOT_DARK, SLOT_LIGHT);
            }
        }

        // "+" między bronią a runą.
        graphics.fill(x + 55, y + 37, x + 64, y + 39, PANEL_DARK);
        graphics.fill(x + 58, y + 34, x + 60, y + 43, PANEL_DARK);

        // Strzałka w stronę wyniku.
        graphics.fill(x + 98, y + 37, x + 114, y + 39, SLOT_FILL);
        for (int i = 0; i < 6; i++) {
            graphics.fill(x + 114 + i, y + 38 - (5 - i), x + 115 + i, y + 39 + (5 - i), SLOT_FILL);
        }

        drawSockets(graphics, x, y);

        String problem = this.menu.problemKey();

        if (problem != null) {
            String text = Component.translatable(problem).getString();
            graphics.text(this.font, text, x + (this.imageWidth - this.font.width(text)) / 2,
                    y + 69, TEXT_BAD, false);
        }
    }

    /** Trzy gniazda: pokazują runy wyniku (podgląd) albo włożonej broni. */
    private void drawSockets(GuiGraphicsExtractor graphics, int x, int y) {
        ItemStack shown = this.menu.getSlot(RunesmithingMenu.RESULT_SLOT).getItem();

        if (shown.isEmpty()) {
            shown = this.menu.getSlot(RunesmithingMenu.WEAPON_SLOT).getItem();
        }

        if (shown.isEmpty()) {
            return;
        }

        List<RuneEntry> runes = Runes.get(shown);

        String label = Component.translatable("gui.everything_mod.rune.sockets").getString();
        graphics.text(this.font, label, x + 8, y + 55, TEXT_DARK, false);

        int start = x + 8 + this.font.width(label) + 4;

        for (int i = 0; i < Runes.SOCKETS; i++) {
            int sx = start + i * 30;
            boolean filled = i < runes.size();

            int color = filled ? socketColor(RuneType.byId(runes.get(i).id())) : SOCKET_EMPTY;

            bevel(graphics, sx, y + 52, 28, 14, color, SLOT_DARK, SLOT_LIGHT);

            if (filled) {
                RuneEntry entry = runes.get(i);
                RuneType type = RuneType.byId(entry.id());
                String name = type == null ? "?" : type.id.substring(0, 1).toUpperCase();

                graphics.text(this.font, name + " " + entry.level(), sx + 6, y + 55, TEXT_LIGHT, false);
            }
        }
    }

    private static int socketColor(RuneType type) {
        if (type == null) {
            return SOCKET_EMPTY;
        }

        return switch (type) {
            case POWER -> 0xFFB0302A;
            case SWIFTNESS -> 0xFF2A8FB0;
            case VELOCITY -> 0xFF3E8A36;
            case EXCAVATION -> 0xFF8A6A2A;
            case LUMBER -> 0xFF6E4A24;
            case HARVEST -> 0xFFB09A20;
        };
    }

    private static void bevel(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height,
            int fill,
            int topLeft,
            int bottomRight
    ) {
        graphics.fill(x, y, x + width, y + height, fill);
        graphics.fill(x, y, x + width - 1, y + 1, topLeft);
        graphics.fill(x, y, x + 1, y + height - 1, topLeft);
        graphics.fill(x + 1, y + height - 1, x + width, y + height, bottomRight);
        graphics.fill(x + width - 1, y + 1, x + width, y + height, bottomRight);
    }
}
