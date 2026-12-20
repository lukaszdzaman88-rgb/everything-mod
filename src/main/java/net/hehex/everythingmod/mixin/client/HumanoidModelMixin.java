package net.hehex.everythingmod.mixin.client;

import net.hehex.everythingmod.client.SpawnerBladePose;
import net.hehex.everythingmod.item.ModItems;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Trzecia osoba: gdy postać ładuje Spawner Blade (trzyma PPM),
 * obie ręce unoszą się i zbiegają przed nią, jakby ściskała broń oburącz.
 * Po przywołaniu moba (koniec używania) poza znika sama.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {

    @Final
    @Shadow
    public ModelPart head;

    @Final
    @Shadow
    public ModelPart rightArm;

    @Final
    @Shadow
    public ModelPart leftArm;

    @Inject(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
            at = @At("TAIL")
    )
    private void everythingMod$spawnerBladeTwoHandedPose(
            HumanoidRenderState state,
            CallbackInfo ci
    ) {
        if (!state.isUsingItem) {
            return;
        }

        HumanoidArm usedArm = state.useItemHand == InteractionHand.MAIN_HAND
                ? state.mainArm
                : state.mainArm.getOpposite();

        ItemStack used = state.getUseItemStackForArm(usedArm);

        if (!used.is(ModItems.SPAWNER_BLADE)) {
            return;
        }

        float progress = SpawnerBladePose.progress(state.ticksUsingItem);

        boolean usedIsRight = usedArm == HumanoidArm.RIGHT;

        ModelPart usedPart = usedIsRight ? this.rightArm : this.leftArm;
        ModelPart otherPart = usedIsRight ? this.leftArm : this.rightArm;

        // Ręka z bronią wyżej, druga ręka niżej na rękojeści.
        SpawnerBladePose.poseGripArm(
                usedPart,
                usedIsRight,
                SpawnerBladePose.THIRD_PERSON_MAIN_ARM_X,
                this.head,
                progress
        );

        SpawnerBladePose.poseGripArm(
                otherPart,
                !usedIsRight,
                SpawnerBladePose.THIRD_PERSON_OFF_ARM_X,
                this.head,
                progress
        );
    }
}
