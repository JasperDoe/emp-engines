package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.attribute.AttributeEvents;
import dev.empengines.tieredgear.gear.GearAttributes;
import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.gear.RangedStats;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Tiered Gear crossbow: vanilla's crossbow, with the charge time, arrow speed and spread from its parts (RangedStats).
 * Vanilla's charge time is a static method, so charging, loading and shooting are vanilla's code over this
 * crossbow's own charge time. Quiet silences loading and shooting.
 */
public class GearCrossbowItem extends CrossbowItem implements TieredGearItem {
    private static final ChargingSounds DEFAULT_SOUNDS = new ChargingSounds(
            Optional.of(SoundEvents.CROSSBOW_LOADING_START), Optional.of(SoundEvents.CROSSBOW_LOADING_MIDDLE), Optional.of(SoundEvents.CROSSBOW_LOADING_END));
    private boolean startSoundPlayed, midLoadSoundPlayed;

    public GearCrossbowItem(Item.Properties props) {
        super(props);
    }

    @Override
    public GearType gearType() {
        return GearType.CROSSBOW;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearItems.name(gearType(), stack);
    }

    private static boolean quiet(ItemStack s) {
        return GearAttributes.value(s, AttributeEvents.QUIET) > 0;
    }

    /** Charge time in ticks: this crossbow's, through Quick Charge like vanilla's. */
    public static int chargeTicks(ItemStack s, LivingEntity e) {
        float seconds = EnchantmentHelper.modifyCrossbowChargingTime(s, e, RangedStats.drawSeconds(s));
        return Math.max(1, (int) Math.floor(seconds * 20F));
    }

    private ChargingSounds sounds(ItemStack s) {
        return EnchantmentHelper.pickHighestLevel(s, EnchantmentEffectComponents.CROSSBOW_CHARGING_SOUNDS).orElse(DEFAULT_SOUNDS);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        ChargedProjectiles charged = s.get(DataComponents.CHARGED_PROJECTILES);
        if (charged != null && !charged.isEmpty()) {
            float power = (charged.contains(Items.FIREWORK_ROCKET) ? 1.6F : RangedStats.CROSSBOW_SPEED)
                    * RangedStats.drawPower(s) * RangedStats.stringSpeed(s);
            ItemStack first = charged.getItems().get(0);
            float spread = RangedStats.inaccuracy(s) * (RangedStats.isGearArrow(first) ? RangedStats.arrowInaccuracy(first) : 1F);
            this.performShooting(level, player, hand, s, power, spread, null);
            return InteractionResultHolder.consume(s);
        }
        if (!player.getProjectile(s).isEmpty()) {
            startSoundPlayed = false;
            midLoadSoundPlayed = false;
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(s);
        }
        return InteractionResultHolder.fail(s);
    }

    @Override
    public void releaseUsing(ItemStack s, Level level, LivingEntity e, int timeLeft) {
        int i = this.getUseDuration(s, e) - timeLeft;
        if (i >= chargeTicks(s, e) && !isCharged(s)) {
            List<ItemStack> list = draw(s, e.getProjectile(s), e);
            if (!list.isEmpty()) {
                s.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(list));
                if (!quiet(s)) sounds(s).end().ifPresent(snd -> level.playSound(null, e.getX(), e.getY(), e.getZ(), snd.value(), e.getSoundSource(),
                        1.0F, 1.0F / (level.getRandom().nextFloat() * 0.5F + 1.0F) + 0.2F));
            }
        }
    }

    @Override
    public void onUseTick(Level level, LivingEntity e, ItemStack s, int timeLeft) {
        if (level.isClientSide || quiet(s)) return;
        ChargingSounds snd = sounds(s);
        float f = (float) (s.getUseDuration(e) - timeLeft) / (float) chargeTicks(s, e);
        if (f < 0.2F) {
            startSoundPlayed = false;
            midLoadSoundPlayed = false;
        }
        if (f >= 0.2F && !startSoundPlayed) {
            startSoundPlayed = true;
            snd.start().ifPresent(x -> level.playSound(null, e.getX(), e.getY(), e.getZ(), x.value(), SoundSource.PLAYERS, 0.5F, 1.0F));
        }
        if (f >= 0.5F && !midLoadSoundPlayed) {
            midLoadSoundPlayed = true;
            snd.mid().ifPresent(x -> level.playSound(null, e.getX(), e.getY(), e.getZ(), x.value(), SoundSource.PLAYERS, 0.5F, 1.0F));
        }
    }

    @Override
    public int getUseDuration(ItemStack s, LivingEntity e) {
        return chargeTicks(s, e) + 3;
    }

    /** Vanilla's aim (towards a target, or along the view with the multishot angle); Quiet skips the shot sound. */
    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float velocity, float inaccuracy, float angle,
                                   @Nullable LivingEntity target) {
        ItemStack weapon = shooter.getUseItem().getItem() == this ? shooter.getUseItem()
                : shooter.getMainHandItem().getItem() == this ? shooter.getMainHandItem() : shooter.getOffhandItem();
        if (!quiet(weapon)) {
            super.shootProjectile(shooter, projectile, index, velocity, inaccuracy, angle, target);
            return;
        }
        Vector3f dir;
        if (target != null) {
            double dx = target.getX() - shooter.getX(), dz = target.getZ() - shooter.getZ();
            double dy = target.getY(0.3333333333333333) - projectile.getY() + Math.sqrt(dx * dx + dz * dz) * 0.2F;
            Vector3f v = new Vec3(dx, dy, dz).toVector3f().normalize();
            Vector3f side = new Vector3f(v).cross(new Vector3f(0, 1, 0));
            if (side.lengthSquared() <= 1.0E-7) side = new Vector3f(v).cross(shooter.getUpVector(1.0F).toVector3f());
            Vector3f up = new Vector3f(v).rotateAxis((float) (Math.PI / 2), side.x, side.y, side.z);
            dir = new Vector3f(v).rotateAxis(angle * (float) (Math.PI / 180.0), up.x, up.y, up.z);
        } else {
            Vec3 up = shooter.getUpVector(1.0F);
            Quaternionf q = new Quaternionf().setAngleAxis((double) (angle * (float) (Math.PI / 180.0)), up.x, up.y, up.z);
            dir = shooter.getViewVector(1.0F).toVector3f().rotate(q);
        }
        projectile.shoot(dir.x(), dir.y(), dir.z(), velocity, inaccuracy);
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
