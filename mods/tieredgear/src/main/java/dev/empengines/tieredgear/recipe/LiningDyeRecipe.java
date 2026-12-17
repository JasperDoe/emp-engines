package dev.empengines.tieredgear.recipe;

import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.item.GearArmorItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.stats.Stats;
import net.minecraft.util.FastColor;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LayeredCauldronBlock;

import java.util.ArrayList;
import java.util.List;

/**
 * Tiered Gear armour with a dyeable lining (leather, wool: the material's "dyeable") + dyes, dyed the way vanilla dyes
 * leather armour, alone or under plates. Not in #minecraft:dyeable, since that would make every lining dyeable.
 */
public class LiningDyeRecipe extends CustomRecipe {
    public LiningDyeRecipe(CraftingBookCategory category) {
        super(category);
    }

    /** The armour and its dyes, or null if the grid isn't exactly one dyeable armour piece and at least one dye. */
    private static ItemStack armour(CraftingInput input, List<DyeItem> dyes) {
        ItemStack armour = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (GearArmorItem.dyeable(s)) {
                if (!armour.isEmpty()) return null;
                armour = s;
            } else if (s.getItem() instanceof DyeItem d) {
                dyes.add(d);
            } else return null;
        }
        return armour.isEmpty() || dyes.isEmpty() ? null : armour;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return armour(input, new ArrayList<>()) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        List<DyeItem> dyes = new ArrayList<>();
        ItemStack armour = armour(input, dyes);
        return armour == null ? ItemStack.EMPTY : dye(armour, dyes);
    }

    /** Vanilla's leather dye mixing (DyedItemColor.applyDyes, which only takes #minecraft:dyeable items). */
    public static ItemStack dye(ItemStack stack, List<DyeItem> dyes) {
        ItemStack out = stack.copyWithCount(1);
        int r = 0, g = 0, b = 0, max = 0, n = 0;
        DyedItemColor old = out.get(DataComponents.DYED_COLOR);
        List<Integer> colours = new ArrayList<>();
        if (old != null) colours.add(old.rgb());
        for (DyeItem d : dyes) colours.add(d.getDyeColor().getTextureDiffuseColor());
        for (int c : colours) {
            int cr = FastColor.ARGB32.red(c), cg = FastColor.ARGB32.green(c), cb = FastColor.ARGB32.blue(c);
            max += Math.max(cr, Math.max(cg, cb));
            r += cr;
            g += cg;
            b += cb;
            n++;
        }
        r /= n;
        g /= n;
        b /= n;
        float avgMax = (float) max / n, top = Math.max(r, Math.max(g, b));
        int rgb = FastColor.ARGB32.color(0, (int) (r * avgMax / top), (int) (g * avgMax / top), (int) (b * avgMax / top));
        out.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb, old == null || old.showInTooltip()));
        return out;
    }

    /** A water cauldron washes the dye out, as it does leather armour. */
    public static final CauldronInteraction WASH = (state, level, pos, player, hand, stack) -> {
        if (!GearArmorItem.dyeable(stack) || !stack.has(DataComponents.DYED_COLOR))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            stack.remove(DataComponents.DYED_COLOR);
            player.awardStat(Stats.CLEAN_ARMOR);
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    };

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Registry.LINING_DYE.get();
    }
}
