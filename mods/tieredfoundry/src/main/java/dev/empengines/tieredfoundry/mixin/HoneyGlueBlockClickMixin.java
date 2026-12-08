package dev.empengines.tieredfoundry.mixin;

import dev.empengines.tieredfoundry.item.AnimalGlueItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Right-clicking a block with honey glue is handled by Simulated's RightClickBlock listener, which checks for its own
 * honey glue item: let Animal Glue in honey mode through too (except while sneaking, which switches the glue's mode).
 */
@Mixin(targets = "dev.simulated_team.simulated.neoforge.events.SimNeoForgeClientEvents", remap = false)
public abstract class HoneyGlueBlockClickMixin {
    @SuppressWarnings({"unchecked", "rawtypes"})
    @Redirect(method = "playerInteractRightClickBlock",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/core/Holder;)Z"))
    private static boolean tieredfoundry$animalHoneyGlue(ItemStack stack, Holder item) {
        if (stack.is(item)) return true;
        var player = Minecraft.getInstance().player;
        return AnimalGlueItem.isHoneyGlue(stack) && (player == null || !player.isShiftKeyDown());
    }
}
