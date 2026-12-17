package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.gear.PartType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation m = material(stack);
        if (m == null) return super.getName(stack);
        return Component.translatable("item.tieredgear." + part.id() + ".named", GearMaterial.name(m));
    }
}
