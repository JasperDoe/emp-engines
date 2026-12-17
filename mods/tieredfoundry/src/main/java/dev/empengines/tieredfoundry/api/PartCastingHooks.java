package dev.empengines.tieredfoundry.api;

import dev.empengines.tieredfoundry.recipe.PartCastingRecipe;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lets other mods make the item a {@code tieredfoundry:part_casting} recipe casts. Each hook is asked in turn; the
 * first that returns a result wins. Register from common setup.
 */
public final class PartCastingHooks {
    /** What a pour makes and how many mB it takes. */
    public record Result(ItemStack stack, int amount) {}

    @FunctionalInterface
    public interface Hook {
        /** The part this recipe makes from this fluid, or null if this hook doesn't handle it. */
        Result cast(Level level, PartCastingRecipe recipe, FluidStack fluid);
    }

    private static final List<Hook> HOOKS = new CopyOnWriteArrayList<>();

    public static void register(Hook hook) {
        HOOKS.add(hook);
    }

    public static Result cast(Level level, PartCastingRecipe recipe, FluidStack fluid) {
        for (Hook h : HOOKS) {
            Result r = h.cast(level, recipe, fluid);
            if (r != null && !r.stack().isEmpty()) return r;
        }
        return null;
    }

    private PartCastingHooks() {}
}
