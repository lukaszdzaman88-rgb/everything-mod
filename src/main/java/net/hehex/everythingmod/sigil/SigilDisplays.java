package net.hehex.everythingmod.sigil;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.hehex.everythingmod.EverythingMod;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.UUID;

/**
 * Kwadratowe "sigile" i pociski jako vanillowe encje item_display.
 *
 * Dlaczego item_display:
 *  - tryb billboard "center" sprawia, że kwadrat ZAWSZE jest zwrócony twarzą do
 *    patrzącego (każdy gracz widzi go frontem), więc nie widać, że jest płaski,
 *  - serwer przesuwa go co tick, a klient go interpoluje (płynny ruch),
 *  - nie trzeba własnych encji ani rendererów - tylko tekstura + model.
 *
 * Encje tworzymy i zmieniamy komendami (/summon, /data merge), bo format NBT
 * display-ów jest stabilny, a ich klasa Java ma prywatne settery.
 */
final class SigilDisplays {

    private SigilDisplays() {
    }

    /** Tag, po którym sprzątamy ewentualne "sieroty" po awarii serwera. */
    private static final String TAG = "everything_mod_display";

    /** Model sigila (assets/everything-mod/items/<nazwa>.json) dla danej broni, albo null. */
    static String modelFor(SigilKind kind) {
        return switch (kind) {
            case CORRUPTED_DEVIL -> "sigil_corrupted_devil";
            case MISSING_TEXTURE -> "sigil_missing_texture";
            default -> null;
        };
    }

    /**
     * Tworzy kwadrat w danym miejscu.
     *
     * @param size  bok kwadratu w blokach (item_display w trybie "none": 1 = 1 blok)
     * @param angle obrót wokół osi patrzenia (radiany)
     * @param lift  przesunięcie kwadratu "w górę" względem encji (używane, gdy siedzi na graczu)
     * @return UUID encji (do późniejszego przesuwania i usuwania)
     */
    static UUID spawn(ServerLevel level, Vec3 pos, String model, float size, float angle, float lift) {

        UUID id = UUID.randomUUID();

        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();

        String nbt = String.format(
                Locale.ROOT,
                "{UUID:[I;%d,%d,%d,%d],Tags:[\"%s\"],billboard:\"center\","
                        + "teleport_duration:1,item_display:\"none\","
                        + "brightness:{sky:15,block:15},view_range:3.0f,"
                        + "item:{id:\"minecraft:stick\",count:1,"
                        + "components:{\"minecraft:item_model\":\"%s:%s\"}},"
                        + "transformation:%s}",
                (int) (most >> 32), (int) most, (int) (least >> 32), (int) least,
                TAG,
                EverythingMod.MOD_ID, model,
                transformation(size, angle, lift)
        );

        run(level, String.format(
                Locale.ROOT,
                "summon minecraft:item_display %.3f %.3f %.3f %s",
                pos.x, pos.y, pos.z, nbt
        ));

        return id;
    }

    /** Ustawia obrót kwadratu (skok, bez płynnej animacji - tak ma wyglądać obrót co 0,25 s). */
    static void rotate(ServerLevel level, UUID id, float size, float angle, float lift) {
        run(level, "data merge entity " + id
                + " {transformation:" + transformation(size, angle, lift) + "}");
    }

    /** Przesuwa kwadrat (klient interpoluje ruch dzięki teleport_duration). */
    static void move(ServerLevel level, UUID id, Vec3 pos) {
        Entity entity = level.getEntity(id);

        if (entity != null) {
            entity.setPos(pos.x, pos.y, pos.z);
        }
    }

    /** Usuwa kwadrat (szuka go w każdym wymiarze). */
    static void discard(MinecraftServer server, UUID id) {
        if (id == null) {
            return;
        }

        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(id);

            if (entity != null) {
                entity.discard();
                return;
            }
        }
    }

    /** Usuwa wszystkie kwadraty tego moda (start/stop serwera). */
    static void killAll(MinecraftServer server) {
        run(server.overworld(), "kill @e[type=minecraft:item_display,tag=" + TAG + "]");
    }

    // ------------------------------------------------------------------

    /** Transformacja display-a: przesunięcie w górę + obrót wokół osi patrzenia + skala. */
    private static String transformation(float size, float angle, float lift) {
        float half = angle / 2.0F;

        return String.format(
                Locale.ROOT,
                "{translation:[0f,%.3ff,0f],left_rotation:[0f,0f,%.5ff,%.5ff],"
                        + "scale:[%.3ff,%.3ff,%.3ff],right_rotation:[0f,0f,0f,1f]}",
                lift,
                (float) Math.sin(half), (float) Math.cos(half),
                size, size, size
        );
    }

    private static void run(ServerLevel level, String command) {

        MinecraftServer server = level.getServer();

        CommandSourceStack source = server.createCommandSourceStack()
                .withLevel(level)
                .withSuppressedOutput();

        try {
            server.getCommands().getDispatcher().execute(command, source);
        } catch (CommandSyntaxException exception) {
            EverythingMod.LOGGER.warn(
                    "[sigil] komenda nie przeszła: {} ({})",
                    command,
                    exception.getMessage()
            );
        }
    }
}
