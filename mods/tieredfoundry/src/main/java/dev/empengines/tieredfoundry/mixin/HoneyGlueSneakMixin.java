package dev.empengines.tieredfoundry.mixin;

import dev.empengines.tieredfoundry.item.AnimalGlueItem;
import dev.simulated_team.simulated.util.click_interactions.InteractCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Simulated eats sneak + right-click; let it through for Animal Glue so it can switch back to super mode. */
@Mixin(targets = "dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueClientHandler", remap = false)
public abstract class HoneyGlueSneakMixin {
    @Inject(method = "onUse", at = @At("HEAD"), cancellable = true)
    private void tieredfoundry$letAnimalGlueToggle(int button, int action, KeyMapping key,
                                                   CallbackInfoReturnable<InteractCallback.Result> cir) {
        Player p = Minecraft.getInstance().player;
        if (p == null || !p.isShiftKeyDown()) return;
        if (AnimalGlueItem.isHoneyGlue(p.getMainHandItem())
                || (p.getMainHandItem().isEmpty() && AnimalGlueItem.isHoneyGlue(p.getOffhandItem())))
            cir.setReturnValue(InteractCallback.Result.empty());
    }
}
