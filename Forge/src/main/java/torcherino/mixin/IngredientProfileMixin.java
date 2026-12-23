package torcherino.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import torcherino.compat.RecipeTrace;

@Pseudo
@Mixin(targets = "com.gregtechceu.gtceu.api.recipe.lookup.ingredient.MapIngredientTypeManager", remap = false)
abstract class IngredientProfileMixin {
    @Inject(method = "getFrom", at = @At("HEAD"))
    private static void torcherino$input(Object value, @Coerce Object capability, CallbackInfoReturnable<?> cir) {
        if (!RecipeTrace.collectingInputs()) return;
        if (value instanceof ItemStack item) {
            RecipeTrace.input("item/" + BuiltInRegistries.ITEM.getKey(item.getItem()),
                    item.hasTag() ? item.getTag().copy() : null);
        } else if (value instanceof FluidStack fluid) {
            RecipeTrace.input("fluid/" + BuiltInRegistries.FLUID.getKey(fluid.getFluid()),
                    fluid.hasTag() ? fluid.getTag().copy() : null);
        } else {
            RecipeTrace.unknownInput();
        }
    }
}
