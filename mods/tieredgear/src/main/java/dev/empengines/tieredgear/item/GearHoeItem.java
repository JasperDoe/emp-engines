package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.context.UseOnContext;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** Tiered Gear hoe: a vanilla hoe whose stats come from its parts. */
public class GearHoeItem extends HoeItem implements TieredGearItem {
    public GearHoeItem(Tier tier, Item.Properties props) {
        super(tier, props);
    }

    @Override
    public GearType gearType() {
        return GearType.HOE;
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

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (GearStats.broken(ctx.getItemInHand())) return InteractionResult.PASS;
        return super.useOn(ctx);
    }
}
