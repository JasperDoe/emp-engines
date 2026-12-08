package dev.empengines.tieredfoundry.item;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Raw horse or deer glue, cast from the molten fluid. It can be eaten — it is glue, so it brings on nausea and poison.
 * Combined with an iron plate it becomes {@link AnimalGlueItem}.
 */
public class EdibleGlueItem extends Item {
    public static final FoodProperties FOOD = new FoodProperties.Builder().nutrition(1).saturationModifier(0.1F).alwaysEdible().build();

    public EdibleGlueItem(Properties p) {
        super(p.food(FOOD));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide) {
            entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200));
            entity.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
        }
        return result;
    }
}
