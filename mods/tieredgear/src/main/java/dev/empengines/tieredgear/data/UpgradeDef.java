package dev.empengines.tieredgear.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * An upgrade, from {@code data/<ns>/tieredgear/upgrades/<name>.json}: a rare item applied at the Tinkering Table,
 * once per gear, giving small stat boosts plus an attribute. Stat values are fractions (0.1 = +10%).
 */
public record UpgradeDef(Ingredient item, ResourceLocation attribute, float durability, float miningSpeed,
                         float damage, float attackSpeed) {
    public static final Codec<UpgradeDef> CODEC = RecordCodecBuilder.create(i -> i.group(
            Ingredient.CODEC.fieldOf("item").forGetter(UpgradeDef::item),
            ResourceLocation.CODEC.fieldOf("attribute").forGetter(UpgradeDef::attribute),
            Codec.FLOAT.optionalFieldOf("durability", 0f).forGetter(UpgradeDef::durability),
            Codec.FLOAT.optionalFieldOf("mining_speed", 0f).forGetter(UpgradeDef::miningSpeed),
            Codec.FLOAT.optionalFieldOf("damage", 0f).forGetter(UpgradeDef::damage),
            Codec.FLOAT.optionalFieldOf("attack_speed", 0f).forGetter(UpgradeDef::attackSpeed)
    ).apply(i, UpgradeDef::new));

    public static Component name(ResourceLocation id) {
        return Component.translatable("upgrade." + id.getNamespace() + "." + id.getPath());
    }
}
