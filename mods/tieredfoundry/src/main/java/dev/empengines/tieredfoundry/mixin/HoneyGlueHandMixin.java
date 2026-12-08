package dev.empengines.tieredfoundry.mixin;

import dev.empengines.tieredfoundry.item.AnimalGlueItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Simulated only accepts its own honey glue item; also accept Animal Glue in honey mode. */
@Mixin(targets = {
        "dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueClientHandler",
        "dev.simulated_team.simulated.network.packets.honey_glue.HoneyGlueSpawnPacket"
}, remap = false)
public abstract class HoneyGlueHandMixin {
    @Inject(method = "getHoneyGlueHand", at = @At("RETURN"), cancellable = true)
    private void tieredfoundry$animalGlue(Player player, CallbackInfoReturnable<InteractionHand> cir) {
        if (cir.getReturnValue() != null) return;
        if (AnimalGlueItem.isHoneyGlue(player.getMainHandItem())) cir.setReturnValue(InteractionHand.MAIN_HAND);
        else if (AnimalGlueItem.isHoneyGlue(player.getOffhandItem())) cir.setReturnValue(InteractionHand.OFF_HAND);
    }
}
