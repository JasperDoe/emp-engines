package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.gear.PartType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A gear part ("Iron Pickaxe Head"). Its material is the {@code tieredgear:material} component. */
public class PartItem extends Item {
    private final PartType part;

    public PartItem(PartType part, Properties props) {
        super(props);
        this.part = part;
    }

    public PartType part() {
        return part;
    }

    public static ItemStack of(PartType part, ResourceLocation material) {
        ItemStack s = new ItemStack(Registry.PART_ITEMS.get(part).get());
        s.set(Registry.MATERIAL.get(), material);
        return s;
    }

    public static ResourceLocation material(ItemStack stack) {
        return stack.get(Registry.MATERIAL.get());
    }

    /** How worn a head part is: 0 new, 1 broken. */
    public static float wear(ItemStack stack) {
        return stack.getItem() instanceof PartItem ? stack.getOrDefault(Registry.WEAR.get(), 0F) : 0F;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return wear(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13F * (1 - wear(stack)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb((1 - wear(stack)) / 3F, 1F, 1F);
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation m = material(stack);
        if (m == null) return super.getName(stack);
        return Component.translatable("item.tieredgear." + part.id() + ".named", GearMaterial.name(m));
    }
}
