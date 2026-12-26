package net.hehex.everythingmod.mixin;

import net.hehex.everythingmod.ranged.RangedArrows;
import net.hehex.everythingmod.ranged.RangedSets;
import net.hehex.everythingmod.ranged.RangedWeapons;
import net.hehex.everythingmod.rune.RuneCombat;
import net.hehex.everythingmod.rune.RuneStats;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class RangedCombatMixin {

    @Shadow
    protected int useItemRemaining;

    /** Nazbierany "dodatkowy czas" naciągu z bonusu ranged attack speed. */
    @Unique
    private double everythingMod$drawAccumulator;

    /** Strzały gracza z łuku / kuszy zadają stałe obrażenia z RangedWeapons. */
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float everythingMod$fixedArrowDamage(
            float amount,
            ServerLevel level,
            DamageSource source
    ) {
        Float fixed = RangedArrows.damageOf(source.getDirectEntity());

        if (fixed != null) {
            return fixed;
        }

        // Power Rune: wzmocnione Smite / Bane / Impaling i rzucony trójząb.
        return RuneCombat.modifyDamage((LivingEntity) (Object) this, source, amount);
    }

    /** Ranged attack speed: łuk / kusza ładują się szybciej (serwer i klient). */
    @Inject(method = "updateUsingItem", at = @At("HEAD"))
    private void everythingMod$fasterDraw(ItemStack usingItem, CallbackInfo ci) {

        if (!RangedWeapons.isRanged(usingItem)) {
            return;
        }

        LivingEntity self = (LivingEntity) (Object) this;

        // Nowe naciąganie: 0.5 = zaokrąglenie do najbliższego ticka.
        if (self.getTicksUsingItem() <= 0) {
            this.everythingMod$drawAccumulator = 0.5D;
        }

        this.everythingMod$drawAccumulator += RangedSets.attackSpeedBonus(self) + RuneStats.drawSpeed(usingItem);

        while (this.everythingMod$drawAccumulator >= 1.0D && this.useItemRemaining > 1) {
            this.everythingMod$drawAccumulator -= 1.0D;
            this.useItemRemaining--;
        }
    }
}
