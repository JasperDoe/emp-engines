package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.attribute.AttributeEvents;
import dev.empengines.tieredgear.gear.GearAttributes;
import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.gear.RangedStats;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Tiered Gear bow: vanilla's bow, with the draw time, arrow speed and spread from its parts (RangedStats). The bow
 * is full drawn after its draw time instead of vanilla's one second; Quiet makes the shot silent.
 */
public class GearBowItem extends BowItem implements TieredGearItem {
    public GearBowItem(Item.Properties props) {
        super(props);
    }

    @Override
    public GearType gearType() {
        return GearType.BOW;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearItems.name(gearType(), stack);
    }

    /** Vanilla's power curve, over this bow's draw time. */
    public static float power(ItemStack bow, int ticks) {
        float f = ticks / (RangedStats.drawSeconds(bow) * 20F);
        f = (f * f + f * 2.0F) / 3.0F;
        return Math.min(1F, f);
    }

    @Override
    public void releaseUsing(ItemStack bow, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player)) return;
        ItemStack ammo = player.getProjectile(bow);
        if (ammo.isEmpty()) return;
        int i = this.getUseDuration(bow, entity) - timeLeft;
        i = net.neoforged.neoforge.event.EventHooks.onArrowLoose(bow, level, player, i, true);
        if (i < 0) return;
        float f = power(bow, i);
        if (f < 0.1F) return;
        List<ItemStack> list = draw(bow, ammo, player);
        if (level instanceof ServerLevel sl && !list.isEmpty()) {
            float speed = f * RangedStats.BOW_SPEED * RangedStats.drawPower(bow) * RangedStats.stringSpeed(bow);
            float spread = RangedStats.inaccuracy(bow) * (RangedStats.isGearArrow(list.get(0)) ? RangedStats.arrowInaccuracy(list.get(0)) : 1F);
            this.shoot(sl, player, player.getUsedItemHand(), bow, list, speed, spread, f == 1.0F, null);
        }
        if (GearAttributes.value(bow, AttributeEvents.QUIET) <= 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F,
                    1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + f * 0.5F);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float velocity, float inaccuracy, float angle,
                                   @Nullable LivingEntity target) {
        super.shootProjectile(shooter, projectile, index, velocity, inaccuracy, angle, target);
    }

    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken) {
        return GearItems.damageItem(stack, amount, entity);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return false;
    }
}
