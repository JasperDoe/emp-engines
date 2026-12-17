package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.gear.RangedStats;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Tiered Gear arrow: a head, a shaft and fletching, made four at a time. It flies as a vanilla arrow carrying itself
 * as the item picked back up; its head sets the base damage here, and the shaft's speed and recovery are applied when
 * it enters the world (attribute.ArrowEvents), so they hold whatever fires it.
 */
public class GearArrowItem extends ArrowItem implements TieredGearItem {
    public GearArrowItem(Properties props) {
        super(props);
    }

    @Override
    public GearType gearType() {
        return GearType.ARROW;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearItems.name(gearType(), stack);
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack ammo, LivingEntity shooter, @Nullable ItemStack weapon) {
        Arrow arrow = new Arrow(level, shooter, ammo.copyWithCount(1), weapon);
        arrow.setBaseDamage(RangedStats.arrowDamage(ammo));
        return arrow;
    }

    @Override
    public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
        Arrow arrow = new Arrow(level, pos.x(), pos.y(), pos.z(), stack.copyWithCount(1), null);
        arrow.setBaseDamage(RangedStats.arrowDamage(stack));
        arrow.pickup = AbstractArrow.Pickup.ALLOWED;
        return arrow;
    }
}
