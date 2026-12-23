package torcherino.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import torcherino.compat.RecipeTrace;

@Pseudo
@Mixin(targets = "com.gregtechceu.gtceu.api.recipe.lookup.GTRecipeLookup", remap = false)
abstract class LookupProfileMixin {
    @Inject(method = "prepareRecipeFind", at = @At("HEAD"))
    private void torcherino$inputs(CallbackInfoReturnable<?> cir) {
        RecipeTrace.enter(RecipeTrace.Stage.INPUT);
    }

    @Inject(method = "prepareRecipeFind", at = @At("RETURN"))
    private void torcherino$inputsEnd(CallbackInfoReturnable<?> cir) {
        RecipeTrace.exit(RecipeTrace.Stage.INPUT);
    }
}
