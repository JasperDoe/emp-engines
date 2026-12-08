package dev.empengines.expresearch.mixin;

import dev.emi.emi.api.stack.ItemEmiStack;
import dev.empengines.expresearch.compat.emi.LockedStacks;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Greys out item stacks still locked behind research, wherever EMI draws them (index, recipes, favourites). */
@Mixin(value = ItemEmiStack.class, remap = false)
public abstract class ItemEmiStackMixin {
    private static final int GREY = 0xA0404048;

    @Inject(method = "isUnbatchable", at = @At("HEAD"), cancellable = true)
    private void expresearch$drawLockedAlone(CallbackInfoReturnable<Boolean> cir) {
        // batched stacks skip render(); locked ones are drawn one by one so the overlay below applies
        if (LockedStacks.isLocked(((ItemEmiStack) (Object) this).getItemStack().getItem())) cir.setReturnValue(true);
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIFI)V", at = @At("TAIL"))
    private void expresearch$greyLocked(GuiGraphics draw, int x, int y, float delta, int flags, CallbackInfo ci) {
        if (!LockedStacks.isLocked(((ItemEmiStack) (Object) this).getItemStack().getItem())) return;
        draw.pose().pushPose();
        draw.pose().translate(0, 0, 250);
        draw.fill(x, y, x + 16, y + 16, GREY);
        draw.pose().popPose();
    }
}
