package dev.empengines.tieredgear.compat;

import dev.empengines.tieredfoundry.api.PartCastingHooks;
import dev.empengines.tieredfoundry.recipe.MeltingRecipe;
import dev.empengines.tieredfoundry.recipe.PartCastingRecipe;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.gear.PartType;
import dev.empengines.tieredgear.item.PartItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Casting metal parts in the Tiered Foundry. A cast made from a Tiered Gear pattern, filled with molten metal, gives
 * that part in the metal. The metal is matched to a castable material through the foundry's own melting recipes:
 * whatever melts into one ingot's worth (90 mB) of that fluid. Recipes are
 * {@code tieredfoundry:part_casting} with {@code "part": "tieredgear:<part>_pattern"} and
 * {@code "part_type": "tieredgear:<part>"}; one part takes {@link PartType#count()} ingots' worth.
 */
public final class FoundryCompat {
    private static final int UNIT = 90;

    public static void register() {
        PartCastingHooks.register(FoundryCompat::cast);
    }

    /** The castable material this fluid is, or null. */
    public static ResourceLocation material(Level level, FluidStack fluid, PartType part) {
        if (fluid.isEmpty()) return null;
        for (RecipeHolder<MeltingRecipe> h : level.getRecipeManager().getAllRecipesFor(dev.empengines.tieredfoundry.Registry.MELTING.get())) {
            MeltingRecipe r = h.value();
            if (r.ore() || r.result().getAmount() != UNIT || !FluidStack.isSameFluid(r.result(), fluid)) continue;
            for (ItemStack s : r.ingredient().getItems()) {
                ResourceLocation id = GearData.materialOf(s);
                GearMaterial m = GearData.material(id);
                if (m != null && m.castable() && m.fits(part)) return id;
            }
        }
        return null;
    }

    private static PartCastingHooks.Result cast(Level level, PartCastingRecipe recipe, FluidStack fluid) {
        if (!recipe.part().getNamespace().equals(TieredGear.MODID)) return null;
        PartType part = PartType.byId(recipe.partType().getPath());
        if (part == null) return null;
        ResourceLocation material = material(level, fluid, part);
        if (material == null) return null;
        return new PartCastingHooks.Result(PartItem.of(part, material), part.count() * UNIT);
    }

    private FoundryCompat() {}
}
