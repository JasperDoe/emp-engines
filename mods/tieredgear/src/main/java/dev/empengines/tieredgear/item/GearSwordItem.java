package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** Tiered Gear sword: a vanilla sword whose stats come from its parts. */
public class GearSwordItem extends SwordItem implements TieredGearItem {
    public GearSwordItem(Tier tier, Item.Properties props) {
        super(tier, props);
    }

    @Override
    public GearType gearType() {
        return GearType.SWORD;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearItems.name(gearType(), stack);
    }

    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken) {
        return GearItems.damageItem(stack, amount, entity);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return false; // repaired at the Tinkering Table
    }
}
