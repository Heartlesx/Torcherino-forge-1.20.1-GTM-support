package torcherino.recipe.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import torcherino.compat.GTCEuCompat;

@Pseudo
@Mixin(targets = "com.gregtechceu.gtceu.api.machine.trait.RecipeLogic", remap = false)
abstract class CwuMixin {
    @Inject(method = "handleRecipeWorking()V", at = @At("HEAD"))
    private void torcherino$cwuBefore(CallbackInfo ci) {
        GTCEuCompat.cwuBefore(this);
    }

    @Inject(method = "handleRecipeWorking()V", at = @At("RETURN"))
    private void torcherino$cwuAfter(CallbackInfo ci) {
        GTCEuCompat.cwuAfter(this);
    }
}
