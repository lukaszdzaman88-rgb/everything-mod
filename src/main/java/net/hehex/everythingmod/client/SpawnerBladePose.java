package net.hehex.everythingmod.client;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Wspólne stałe i obliczenia dla animacji "oburącz" Spawner Blade
 * (używane przez mixiny w pierwszej i trzeciej osobie).
 *
 * Wszystkie liczby do dopasowania "na oko" są tutaj, w jednym miejscu.
 */
public final class SpawnerBladePose {

    private SpawnerBladePose() {
    }

    /** Ile ticków trwa podniesienie broni po wciśnięciu PPM (8 = 0,4 s). */
    public static final int RAISE_TICKS = 8;

    // ---------- PIERWSZA OSOBA ----------

    /** Ile broń i ręce wędrują w górę ekranu (jednostki ekranu; 0.30 = wyraźnie w górę). */
    public static final float FIRST_PERSON_RAISE_Y = 0.30F;

    /** Przesunięcie broni do środka ekranu (domyślnie leży przy prawej krawędzi: 0.56). */
    public static final float FIRST_PERSON_CENTER_X = 0.56F;

    /**
     * O ile każda z rąk zbliża się do środka (ręce domyślnie na +-0.64).
     * 0.48 => ręce na +-0.16, tuż przy broni (mniej = ręce dalej od broni).
     */
    public static final float FIRST_PERSON_ARM_IN = 0.48F;

    // ---------- TRZECIA OSOBA ----------

    /*
     * Chwyt dwiema rękami: ręka trzymająca broń jest wyżej, druga niżej,
     * jak dwie pięści jedna nad drugą na rękojeści. Kąty zbieżności ramion
     * są liczone same (tak, żeby dłonie spotkały się na środku postaci).
     *
     * Kąt uniesienia ramienia (rad): 0 = w dół, -1.57 = poziomo przed siebie,
     * poniżej -1.57 = ramię powyżej poziomu.
     */
    public static final float THIRD_PERSON_MAIN_ARM_X = -1.70F;
    public static final float THIRD_PERSON_OFF_ARM_X = -1.35F;

    /** Odstęp między dłońmi (px modelu). Mniej = dłonie bliżej siebie. */
    public static final float THIRD_PERSON_HAND_GAP_PX = 1.6F;

    /** Geometria modelu gracza (px): oś barku od środka ciała i długość ramienia. */
    private static final float SHOULDER_OFFSET_PX = 5.0F;
    private static final float ARM_LENGTH_PX = 10.0F;

    // ------------------------------------------------------------------

    /** 0 -> 1 z wygładzeniem (smoothstep) przez pierwsze RAISE_TICKS ticków używania. */
    public static float progress(float ticksUsed) {
        float t = Mth.clamp(ticksUsed / (float) RAISE_TICKS, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /**
     * Ustawia jedno ramię w pozie chwytu (trzecia osoba).
     *
     * @param right   czy to prawe ramię
     * @param targetX docelowy kąt uniesienia ramienia
     * @param head    obrót głowy - pozę obracamy razem ze spojrzeniem
     */
    public static void poseGripArm(
            ModelPart arm,
            boolean right,
            float targetX,
            ModelPart head,
            float progress
    ) {
        float armX = targetX + head.xRot * 0.4F;

        // Poziomy zasięg ręki; z niego wynika kąt, pod jakim dłoń ma trafić na środek.
        float reach = ARM_LENGTH_PX * Math.abs((float) Math.sin(armX));
        float half = SHOULDER_OFFSET_PX - THIRD_PERSON_HAND_GAP_PX / 2.0F;

        float inward = reach > 0.01F
                ? (float) Math.asin(Mth.clamp(half / reach, -1.0F, 1.0F))
                : 0.0F;

        float armY = (right ? -inward : inward) + head.yRot;

        arm.xRot = Mth.lerp(progress, arm.xRot, armX);
        arm.yRot = Mth.lerp(progress, arm.yRot, armY);
        arm.zRot = Mth.lerp(progress, arm.zRot, 0.0F);
    }

    /** To samo, ale z ticków używania liczonych jak w vanilla (z płynnym partialTick). */
    public static float firstPersonProgress(
            AbstractClientPlayer player,
            ItemStack stack,
            float frameInterp
    ) {
        float used = (float) stack.getUseDuration(player)
                - ((float) player.getUseItemRemainingTicks() - frameInterp + 1.0F);

        return progress(used);
    }
}
