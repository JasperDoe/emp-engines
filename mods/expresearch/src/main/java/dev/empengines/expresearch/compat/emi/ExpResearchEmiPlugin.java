package dev.empengines.expresearch.compat.emi;

import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.stage.ClientStageCache;
import com.gabinx.chapters.stage.ClientStageIndices;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

/**
 * Locked (not yet researched) items are hidden from EMI's item list and the recipes that make them are removed until
 * the research is done. Where a locked item still shows up (as an ingredient in another recipe), it is drawn greyed
 * out ({@link LockedStacks}, ItemEmiStackMixin).
 */
@EmiEntrypoint
public class ExpResearchEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        Set<ResourceLocation> locked = ClientStageView.computeFlagRestricted(
                ClientStageIndices.itemsView(), ClientStageIndices.itemJeiView(), ClientStageCache.snapshot());
        LockedStacks.set(locked);
        if (locked.isEmpty()) return;
        registry.removeEmiStacks(stack -> isLocked(stack, locked));
        registry.removeRecipes(recipe -> recipe.getOutputs().stream().anyMatch(s -> isLocked(s, locked)));
    }

    private static boolean isLocked(EmiStack stack, Set<ResourceLocation> locked) {
        ItemStack item = stack.getItemStack();
        return !item.isEmpty() && locked.contains(BuiltInRegistries.ITEM.getKey(item.getItem()));
    }
}
