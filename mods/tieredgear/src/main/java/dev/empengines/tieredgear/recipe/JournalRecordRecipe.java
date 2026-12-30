package dev.empengines.tieredgear.recipe;

import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.item.JournalItem;
import dev.empengines.tieredgear.journal.JournalService;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Smithing Journal + one gear material = the same journal. The material is used up and recorded for the crafter's
 * team when the craft is taken (JournalService, on ItemCraftedEvent). A material the team already recorded gives no
 * result; crafting grids that don't say who is crafting (modded ones) still give one, and the material is handed back.
 */
public class JournalRecordRecipe extends CustomRecipe {
    /** Who is using the crafting grid being matched, while it is (mixin.CraftingMenuMixin). */
    public static final ThreadLocal<Player> CRAFTER = new ThreadLocal<>();

    public JournalRecordRecipe(CraftingBookCategory category) {
        super(category);
    }

    /** The material in the grid, or null if this isn't exactly a journal and one material item. */
    public static ResourceLocation material(CraftingInput input) {
        ItemStack journal = ItemStack.EMPTY;
        ResourceLocation material = null;
        int others = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof JournalItem) {
                if (!journal.isEmpty()) return null;
                journal = s;
            } else {
                others++;
                material = GearData.materialOf(s);
            }
        }
        return journal.isEmpty() || others != 1 ? null : material;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ResourceLocation material = material(input);
        if (material == null) return false;
        if (!(CRAFTER.get() instanceof ServerPlayer p) || !JournalService.knows(p, material)) return true;
        JournalService.tellKnown(p, material);
        return false;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.getItem() instanceof JournalItem) return s.copyWithCount(1);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Registry.JOURNAL_RECORD.get();
    }
}
