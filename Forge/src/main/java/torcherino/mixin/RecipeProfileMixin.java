package torcherino.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import torcherino.compat.TorchProfile;
import torcherino.compat.RecipeTrace;
import torcherino.compat.RecipeTrace.Stage;

@Pseudo
@Mixin(targets = "com.gregtechceu.gtceu.api.machine.trait.RecipeLogic", remap = false)
abstract class RecipeProfileMixin {
    @Inject(method = "findAndHandleRecipe", at = @At("HEAD"))
    private void torcherino$begin(CallbackInfo ci) {
        RecipeTrace.begin(this, true);
    }

    @Inject(method = "onRecipeFinish", at = @At("HEAD"))
    private void torcherino$finish(CallbackInfo ci) {
        RecipeTrace.begin(this, false);
    }

    @Inject(method = {"findAndHandleRecipe", "onRecipeFinish"}, at = @At("RETURN"))
    private void torcherino$end(CallbackInfo ci) {
        RecipeTrace.end(this);
    }

    // The iterator continues searching in handleSearchingRecipes after searchRecipe returns.
    @Inject(method = "searchRecipe", at = @At("HEAD"))
    private void torcherino$lookup(CallbackInfoReturnable<?> cir) {
        RecipeTrace.enter(Stage.LOOKUP);
    }

    @Inject(method = "matchRecipe", at = @At("HEAD"))
    private void torcherino$match(@Coerce Object recipe, CallbackInfoReturnable<?> cir) {
        RecipeTrace.candidate(recipe);
        RecipeTrace.enter(Stage.MATCH);
    }

    @Inject(method = "matchRecipe", at = @At("RETURN"))
    private void torcherino$matched(@Coerce Object recipe, CallbackInfoReturnable<?> cir) {
        RecipeTrace.matched(this, recipe, cir.getReturnValue());
    }

    @Inject(method = "checkRecipe", at = @At("HEAD"))
    private void torcherino$conditions(CallbackInfoReturnable<?> cir) {
        RecipeTrace.enter(Stage.CONDITION);
    }

    @Inject(method = "checkRecipe", at = @At("RETURN"))
    private void torcherino$checked(CallbackInfoReturnable<?> cir) {
        RecipeTrace.exit(Stage.CONDITION);
        RecipeTrace.checkResult(cir.getReturnValue());
    }

    @Inject(method = "onRecipeFinish", at = @At(value = "INVOKE", remap = false,
            target = "Lcom/gregtechceu/gtceu/api/machine/trait/RecipeLogic;markLastRecipeDirty()V", ordinal = 0))
    private void torcherino$rejected(CallbackInfo ci) {
        RecipeTrace.reject("配方修改失败");
    }

    @Inject(method = "onRecipeFinish", at = @At(value = "INVOKE", remap = false,
            target = "Lcom/gregtechceu/gtceu/api/machine/trait/RecipeLogic;markLastRecipeDirty()V", ordinal = 1))
    private void torcherino$missing(CallbackInfo ci) {
        RecipeTrace.reject("缺少原配方");
    }

    @Inject(method = "setupRecipe", at = @At("HEAD"))
    private void torcherino$setup(CallbackInfo ci) {
        RecipeTrace.enter(Stage.SETUP);
    }

    @Inject(method = "setupRecipe", at = @At("RETURN"))
    private void torcherino$setupEnd(CallbackInfo ci) {
        RecipeTrace.exit(Stage.SETUP);
    }

    @Inject(method = "setupRecipe", at = @At(value = "INVOKE",
            target = "Lcom/gregtechceu/gtceu/api/machine/trait/RecipeLogic;setStatus(Lcom/gregtechceu/gtceu/api/machine/trait/RecipeLogic$Status;)V",
            remap = false, ordinal = 1))
    private void torcherino$opened(CallbackInfo ci) {
        RecipeTrace.opened();
    }

    @Inject(method = "onRecipeFinish", at = @At(value = "INVOKE", remap = false, shift = At.Shift.BEFORE,
            target = "Lcom/gregtechceu/gtceu/api/machine/feature/IRecipeLogicMachine;fullModifyRecipe(Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;)Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;"))
    private void torcherino$modifyPreviousBefore(CallbackInfo ci) {
        RecipeTrace.enter(Stage.MODIFY);
    }

    @Inject(method = "onRecipeFinish", at = @At(value = "INVOKE", remap = false, shift = At.Shift.AFTER,
            target = "Lcom/gregtechceu/gtceu/api/machine/feature/IRecipeLogicMachine;fullModifyRecipe(Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;)Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;"))
    private void torcherino$modifyPreviousAfter(CallbackInfo ci) {
        RecipeTrace.exit(Stage.MODIFY);
    }

    @Inject(method = "checkMatchedRecipeAvailable", at = @At(value = "INVOKE", remap = false, shift = At.Shift.BEFORE,
            target = "Lcom/gregtechceu/gtceu/api/machine/feature/IRecipeLogicMachine;fullModifyRecipe(Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;)Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;"))
    private void torcherino$modifyCandidateBefore(CallbackInfoReturnable<Boolean> ci) {
        RecipeTrace.enter(Stage.MODIFY);
    }

    @Inject(method = "checkMatchedRecipeAvailable", at = @At(value = "INVOKE", remap = false, shift = At.Shift.AFTER,
            target = "Lcom/gregtechceu/gtceu/api/machine/feature/IRecipeLogicMachine;fullModifyRecipe(Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;)Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;"))
    private void torcherino$modifyCandidateAfter(CallbackInfoReturnable<Boolean> ci) {
        RecipeTrace.exit(Stage.MODIFY);
    }

    @Inject(method = "checkMatchedRecipeAvailable", at = @At("RETURN"))
    private void torcherino$check(@Coerce Object recipe, CallbackInfoReturnable<Boolean> cir) {
        if (!TorchProfile.active() || cir.getReturnValueZ()) return;
        TorchProfile.Target target = TorchProfile.lookup(this);
        if (target != null) target.failure(recipe);
    }
}
