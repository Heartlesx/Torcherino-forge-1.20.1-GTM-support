package torcherino.recipe.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import torcherino.compat.GTCEuCompat;
import torcherino.recipe.FailedMatches;

import java.util.function.Predicate;

@Pseudo
@Mixin(targets = "com.gregtechceu.gtceu.api.machine.trait.RecipeLogic", remap = false)
abstract class RecipeSearchMixin implements GTCEuCompat.AcceleratedLogic {
    @Unique private MinecraftServer torcherino$server;
    @Unique private Block torcherino$block;
    @Unique private int torcherino$lastTick;
    @Unique private boolean torcherino$searching;
    @Unique private FailedMatches torcherino$active;

    @Override
    public void torcherino$markAccelerated(Object entity) {
        if (!(entity instanceof BlockEntity block) || !(block.getLevel() instanceof ServerLevel level)) return;
        Block type = block.getBlockState().getBlock();
        if (type != torcherino$block) {
            torcherino$block = type;
            String id = BuiltInRegistries.BLOCK.getKey(type).toString();
            torcherino$server = FailedMatches.supported(id) ? level.getServer() : null;
        }
        if (torcherino$server != null) torcherino$lastTick = torcherino$server.getTickCount();
    }

    @Inject(method = "findAndHandleRecipe()V", at = @At(value = "INVOKE",
            target = "Lcom/gregtechceu/gtceu/api/machine/trait/RecipeLogic;searchRecipe()Ljava/util/Iterator;"))
    private void torcherino$beforeSearch(CallbackInfo ci) {
        // Machines can tick before their torch. Only eligibility survives that ordering, never results.
        torcherino$searching = torcherino$server != null && torcherino$server.isSameThread()
                && Integer.compareUnsigned(torcherino$server.getTickCount() - torcherino$lastTick, 1) <= 0;
    }

    @ModifyArg(method = "searchRecipe()Ljava/util/Iterator;", at = @At(value = "INVOKE",
            target = "Lcom/gregtechceu/gtceu/api/recipe/GTRecipeType;searchRecipe(Lcom/gregtechceu/gtceu/api/capability/recipe/IRecipeCapabilityHolder;Ljava/util/function/Predicate;)Ljava/util/Iterator;"),
            index = 1)
    private Predicate<Object> torcherino$wrapSearch(Predicate<Object> original) {
        if (!torcherino$searching) return original;
        torcherino$searching = false;
        torcherino$active = new FailedMatches(original, torcherino$server::getTickCount, this);
        return torcherino$active;
    }

    @Inject(method = {"updateTickSubscription()V", "markLastRecipeDirty()V", "findAndHandleRecipe()V"},
            at = @At("HEAD"))
    private void torcherino$invalidate(CallbackInfo ci) {
        torcherino$clearSearch();
    }

    @Inject(method = "findAndHandleRecipe()V", at = @At("RETURN"))
    private void torcherino$endSearch(CallbackInfo ci) {
        torcherino$clearSearch();
    }

    @Unique
    private void torcherino$clearSearch() {
        torcherino$searching = false;
        if (torcherino$active != null) {
            torcherino$active.invalidate();
            torcherino$active = null;
        }
    }
}
