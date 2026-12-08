package dev.empengines.engines.compat.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;

/**
 * Point Blank's workstation crafts through its own packets, so Chapters' crafting lock never sees it. Before the
 * workstation starts a recipe, ask Chapters whether the result is craft-locked for this player (the gun-class stages
 * written by tools/guns/build_guns.py), and refuse it with Chapters' own message if so.
 */
@Pseudo
@Mixin(targets = "com.vicmatskiv.pointblank.block.entity.PrinterBlockEntity", remap = false)
public abstract class PointBlankCraftLockMixin {
    private static Method emp_engines$isRestricted;
    private static Object emp_engines$craft;
    private static boolean emp_engines$missing;

    @Inject(method = "tryCrafting", at = @At("HEAD"), cancellable = true)
    private void emp_engines$stageLock(Player player, ResourceLocation recipeId,
                                       @org.spongepowered.asm.mixin.injection.Coerce Object handler,
                                       CallbackInfoReturnable<Boolean> cir) {
        if (!(player instanceof ServerPlayer sp) || emp_engines$missing) return;
        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() == null) return;
        try {
            if (emp_engines$isRestricted == null) {
                Class<?> restriction = Class.forName("com.gabinx.chapters.logic.Restriction");
                emp_engines$craft = restriction.getField("CRAFT").get(null);
                emp_engines$isRestricted = Class.forName("com.gabinx.chapters.stage.LockResolver")
                        .getMethod("isRestricted", ServerPlayer.class, ItemStack.class, restriction);
            }
            ItemStack result = self.getLevel().getRecipeManager().byKey(recipeId)
                    .map(h -> h.value().getResultItem(self.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
            if (result.isEmpty()) return;
            if ((boolean) emp_engines$isRestricted.invoke(null, sp, result, emp_engines$craft)) {
                sp.displayClientMessage(Component.translatable("message.emp_engines.gun_locked", result.getHoverName()), true);
                cir.setReturnValue(false);
            }
        } catch (ClassNotFoundException | NoSuchMethodException | NoSuchFieldException e) {
            emp_engines$missing = true;   // Chapters isn't there: nothing to enforce
        } catch (Throwable t) {
            // leave the workstation to itself
        }
    }
}
