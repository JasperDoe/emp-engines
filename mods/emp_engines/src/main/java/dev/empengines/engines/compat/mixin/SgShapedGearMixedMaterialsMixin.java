package dev.empengines.engines.compat.mixin;

import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.Level;
import net.silentchaos512.gear.crafting.recipe.ShapedGearRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Silent Gear's shaped gear recipe (used by the pack's direct gear recipes, data/emp_engines/recipe/sg_direct) accepts
 * a grid of mixed materials: its getParts() gives up on a second material and returns no parts, but matches() only
 * checks the parts it got, so an empty list passes and the result is a part-less "example" item. Silent Gear's
 * shapeless gear recipe already rejects an empty part list; do the same here.
 */
@Mixin(value = ShapedGearRecipe.class, remap = false)
public abstract class SgShapedGearMixedMaterialsMixin {
    @Inject(method = "matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z",
            at = @At("RETURN"), cancellable = true)
    private void emp_engines$rejectMixedMaterials(CraftingInput input, Level level, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && ((ShapedGearRecipe) (Object) this).getParts(input).isEmpty()) cir.setReturnValue(false);
    }
}
