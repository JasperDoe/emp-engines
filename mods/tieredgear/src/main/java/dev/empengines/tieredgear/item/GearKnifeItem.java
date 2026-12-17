package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.gear.GearType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/**
 * Tiered Gear knife: quick, light strikes (no sweep). It is a knife wherever one is needed through item tags
 * (#c:tools/knife, #farmersdelight:tools/knives): the cutting board, straw and knife recipes.
 */
public class GearKnifeItem extends GearSwordItem {
    public GearKnifeItem(Tier tier, Properties props) {
        super(tier, props);
    }

    @Override
    public GearType gearType() {
        return GearType.KNIFE;
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return ability != ItemAbilities.SWORD_SWEEP && super.canPerformAction(stack, ability);
    }
}
