package dev.empengines.tieredgear.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Numbers for an attribute, from {@code data/<ns>/tieredgear/attributes/<name>.json}. What the attribute does is code
 * ({@link dev.empengines.tieredgear.attribute.AttributeEvents}); how strong it is at each level lives here.
 *
 * @param values   strength at level I, II, III, IV... (a level past the end uses the last value)
 * @param downside true if this attribute is a drawback (Galvanising cancels it, and it never levels up)
 */
public record AttributeDef(List<Double> values, boolean downside) {
    public static final Codec<AttributeDef> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.listOf().optionalFieldOf("values", List.of(1.0)).forGetter(AttributeDef::values),
            Codec.BOOL.optionalFieldOf("downside", false).forGetter(AttributeDef::downside)
    ).apply(i, AttributeDef::new));

    public double value(int level) {
        if (values.isEmpty()) return 0;
        return values.get(Math.max(0, Math.min(level, values.size()) - 1));
    }

    /** Whether Precious can strengthen it: it has several levels and is stronger at higher ones. Kindling's cost
     * and Overgrown's interval fall as they level up, and an on/off attribute has nothing to scale. */
    public boolean scalable() {
        return values.size() > 1 && values.get(values.size() - 1) > values.get(0);
    }

    public static Component name(ResourceLocation id) {
        return Component.translatable("attribute." + id.getNamespace() + "." + id.getPath());
    }

    public static Component description(ResourceLocation id) {
        return Component.translatable("attribute." + id.getNamespace() + "." + id.getPath() + ".desc");
    }
}
