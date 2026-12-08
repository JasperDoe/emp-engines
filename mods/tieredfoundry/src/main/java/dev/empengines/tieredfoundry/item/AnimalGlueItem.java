package dev.empengines.tieredfoundry.item;

import com.simibubi.create.content.contraptions.glue.SuperGlueItem;
import dev.empengines.tieredfoundry.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Animal Glue: works as Create super glue, or (sneak + use to switch) as
 * Simulated honey glue. Super mode is native because this extends
 * SuperGlueItem; honey mode is wired in by the mixins in
 * dev.empengines.tieredfoundry.mixin, which also keep Create's glue
 * selection out of the way while in honey mode.
 */
public class AnimalGlueItem extends SuperGlueItem {
    public static final int DURABILITY = 100; // same as Create super glue

    public AnimalGlueItem(Item.Properties props) {
        super(props.durability(DURABILITY));
    }

    public static boolean honey(ItemStack stack) {
        return stack.getOrDefault(Registry.GLUE_MODE.get(), false);
    }

    /** True for an Animal Glue stack currently set to honey glue. */
    public static boolean isHoneyGlue(ItemStack stack) {
        return stack.getItem() instanceof AnimalGlueItem && honey(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) return super.use(level, player, hand);
        boolean toHoney = !honey(stack);
        if (!level.isClientSide) {
            stack.set(Registry.GLUE_MODE.get(), toHoney);
            player.displayClientMessage(Component.translatable(
                    toHoney ? "message.tieredfoundry.glue_honey" : "message.tieredfoundry.glue_super"), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(honey(stack)
                ? "item.tieredfoundry.animal_glue.honey"
                : "item.tieredfoundry.animal_glue.super");
    }
}
