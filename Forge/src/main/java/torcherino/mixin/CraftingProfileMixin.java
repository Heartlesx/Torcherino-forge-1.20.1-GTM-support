package torcherino.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import torcherino.compat.TorchProfile;

@Pseudo
@Mixin(targets = "appeng.crafting.execution.CraftingCpuLogic", remap = false)
abstract class CraftingProfileMixin {
    @Unique private long torcherino$start;

    @Inject(method = "executeCrafting", at = @At("HEAD"))
    private void torcherino$begin(CallbackInfoReturnable<Integer> cir) {
        if (TorchProfile.active()) torcherino$start = System.nanoTime();
    }

    @Inject(method = "executeCrafting", at = @At("RETURN"))
    private void torcherino$end(CallbackInfoReturnable<Integer> cir) {
        if (torcherino$start != 0) {
            TorchProfile.crafting(torcherino$start);
            torcherino$start = 0;
        }
    }
}
