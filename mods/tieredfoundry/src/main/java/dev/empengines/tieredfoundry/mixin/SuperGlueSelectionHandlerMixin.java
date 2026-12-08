package dev.empengines.tieredfoundry.mixin;

import com.simibubi.create.content.contraptions.glue.SuperGlueSelectionHandler;
import dev.empengines.tieredfoundry.item.AnimalGlueItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Animal Glue is a SuperGlueItem; hide it from Create's selection while it's in honey mode. */
@Mixin(value = SuperGlueSelectionHandler.class, remap = false)
public abstract class SuperGlueSelectionHandlerMixin {
    @Inject(method = "isGlue", at = @At("HEAD"), cancellable = true)
    private void tieredfoundry$skipHoneyMode(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (AnimalGlueItem.isHoneyGlue(stack)) cir.setReturnValue(false);
    }
}
