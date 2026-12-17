package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.gear.PartType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A wooden part pattern. Crafted with a non-metal material it makes that part, and stays in the grid; on a Tiered
 * Foundry casting table it is what sand and gold casts are made from.
 */
public class PatternItem extends Item {
    private final PartType part;

    public PatternItem(PartType part, Properties props) {
        super(props);
        this.part = part;
    }

    public PartType part() {
        return part;
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return stack.copyWithCount(1);
    }
}
