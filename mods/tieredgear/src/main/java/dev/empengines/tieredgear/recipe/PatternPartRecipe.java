package dev.empengines.tieredgear.recipe;

import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.gear.PartType;
import dev.empengines.tieredgear.item.PartItem;
import dev.empengines.tieredgear.item.PatternItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * A pattern plus the right number of one non-metal material makes that part ("Pickaxe Head Pattern" + 3 cobblestone =
 * Stone Pickaxe Head). The pattern stays in the grid. Metals are cast in the foundry instead.
 */
public class PatternPartRecipe extends CustomRecipe {
    public PatternPartRecipe(CraftingBookCategory category) {
        super(category);
    }

    private record Match(PartType part, ResourceLocation material) {}

    private static Match find(CraftingInput input) {
        PartType part = null;
        ResourceLocation material = null;
        int count = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof PatternItem p) {
                if (part != null) return null;
                part = p.part();
                continue;
            }
            ResourceLocation m = GearData.materialOf(s);
            if (m == null || (material != null && !material.equals(m))) return null;
            material = m;
            count++;
        }
        if (part == null || material == null) return null;
        GearMaterial gm = GearData.material(material);
        if (gm == null || gm.castable() || !gm.fits(part) || gm.isBasic(part.slot()) || count != part.count()) return null;
        return new Match(part, material);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return find(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Match m = find(input);
        return m == null ? ItemStack.EMPTY : PartItem.of(m.part(), m.material());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Registry.PATTERN_PART.get();
    }
}
