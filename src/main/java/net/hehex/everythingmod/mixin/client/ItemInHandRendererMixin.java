package net.hehex.everythingmod.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.hehex.everythingmod.client.SpawnerBladePose;
import net.hehex.everythingmod.item.ModItems;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pierwsza osoba: podczas ładowania Spawner Blade broń unosi się i wędruje
 * na środek ekranu, a po obu jej stronach pojawiają się dwie ręce, które ją
 * chwytają. Po przywołaniu moba wszystko wraca do normalnego miejsca.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Shadow
    private ItemStack offHandItem;

    @Shadow
    protected abstract void renderPlayerArm(
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            int lightCoords,
            float inverseArmHeight,
            float attackValue,
            HumanoidArm arm
    );

    /** partialTick z aktualnej klatki - renderItem go nie dostaje, więc zapamiętujemy. */
    @Unique
    private float everythingMod$frameInterp;

    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void everythingMod$rememberFrame(
            AbstractClientPlayer player,
            float frameInterp,
            float xRot,
            InteractionHand hand,
            float attack,
            ItemStack itemStack,
            float inverseArmHeight,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            int lightCoords,
            CallbackInfo ci
    ) {
        this.everythingMod$frameInterp = frameInterp;
    }

    /** Unosi i centruje samą broń (jeszcze przed jej narysowaniem). */
    @Inject(method = "renderItem", at = @At("HEAD"))
    private void everythingMod$raiseBlade(
            LivingEntity mob,
            ItemStack itemStack,
            ItemDisplayContext type,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            int lightCoords,
            CallbackInfo ci
    ) {
        if (!(mob instanceof AbstractClientPlayer player)
                || !itemStack.is(ModItems.SPAWNER_BLADE)
                || !player.isUsingItem()
                || player.getUsedItemHand() != InteractionHand.MAIN_HAND) {
            return;
        }

        HumanoidArm arm = player.getMainArm();

        ItemDisplayContext expected = arm == HumanoidArm.RIGHT
                ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;

        if (type != expected) {
            return;
        }

        float progress = SpawnerBladePose.firstPersonProgress(
                player,
                itemStack,
                this.everythingMod$frameInterp
        );

        if (progress <= 0.0F) {
            return;
        }

        float invert = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;

        // Na środek ekranu tylko, gdy druga ręka jest pusta (inaczej zasłoni jej przedmiot).
        float centerX = this.offHandItem.isEmpty()
                ? -invert * SpawnerBladePose.FIRST_PERSON_CENTER_X * progress
                : 0.0F;

        poseStack.translate(
                centerX,
                SpawnerBladePose.FIRST_PERSON_RAISE_Y * progress,
                0.0F
        );
    }

    /** Dorysowuje obie ręce po bokach broni (po tym, jak vanilla skończy rysować). */
    @Inject(method = "submitArmWithItem", at = @At("TAIL"))
    private void everythingMod$gripWithBothHands(
            AbstractClientPlayer player,
            float frameInterp,
            float xRot,
            InteractionHand hand,
            float attack,
            ItemStack itemStack,
            float inverseArmHeight,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            int lightCoords,
            CallbackInfo ci
    ) {
        if (hand != InteractionHand.MAIN_HAND
                || !itemStack.is(ModItems.SPAWNER_BLADE)
                || !player.isUsingItem()
                || player.getUsedItemHand() != hand
                || player.isScoping()
                || player.isInvisible()
                || !this.offHandItem.isEmpty()) {
            return;
        }

        float progress = SpawnerBladePose.firstPersonProgress(player, itemStack, frameInterp);

        if (progress <= 0.0F) {
            return;
        }

        HumanoidArm mainArm = player.getMainArm();

        for (HumanoidArm arm : new HumanoidArm[]{mainArm, mainArm.getOpposite()}) {

            float invert = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;

            poseStack.pushPose();

            poseStack.translate(
                    -invert * SpawnerBladePose.FIRST_PERSON_ARM_IN * progress,
                    SpawnerBladePose.FIRST_PERSON_RAISE_Y * progress,
                    0.0F
            );

            this.renderPlayerArm(
                    poseStack,
                    submitNodeCollector,
                    lightCoords,
                    inverseArmHeight,
                    0.0F,
                    arm
            );

            poseStack.popPose();
        }
    }
}
