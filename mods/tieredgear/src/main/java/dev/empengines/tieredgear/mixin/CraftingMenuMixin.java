package dev.empengines.tieredgear.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.empengines.tieredgear.recipe.JournalRecordRecipe;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/** Tells the journal recipe who is crafting, so it offers nothing for a material their team already recorded. */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {
    @WrapMethod(method = "slotChangedCraftingGrid")
    private static void tieredgear$crafter(AbstractContainerMenu menu, Level level, Player player, CraftingContainer grid, ResultContainer result,
                                           RecipeHolder<CraftingRecipe> last, Operation<Void> original) {
        JournalRecordRecipe.CRAFTER.set(player);
        try {
            original.call(menu, level, player, grid, result, last);
        } finally {
            JournalRecordRecipe.CRAFTER.remove();
        }
    }
}
