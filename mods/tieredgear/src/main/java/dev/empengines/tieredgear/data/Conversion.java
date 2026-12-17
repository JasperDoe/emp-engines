package dev.empengines.tieredgear.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * A vanilla (or other mod's) tool that turns into Tiered Gear, from {@code data/<ns>/tieredgear/conversions/*.json}.
 *
 * @param item the item to replace
 * @param gear the gear type ("pickaxe", "axe", "shovel", "hoe", "sword")
 */
public record Conversion(Item item, String gear, ResourceLocation head, ResourceLocation handle, ResourceLocation binding) {
    public static final Codec<Conversion> CODEC = RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(Conversion::item),
            Codec.STRING.fieldOf("gear").forGetter(Conversion::gear),
            ResourceLocation.CODEC.fieldOf("head").forGetter(Conversion::head),
            ResourceLocation.CODEC.fieldOf("handle").forGetter(Conversion::handle),
            ResourceLocation.CODEC.fieldOf("binding").forGetter(Conversion::binding)
    ).apply(i, Conversion::new));
}
