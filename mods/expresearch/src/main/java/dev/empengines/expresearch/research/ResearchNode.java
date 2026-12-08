package dev.empengines.expresearch.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * One research. File: data/<ns>/expresearch/research/<name>.json
 *
 * x/y place the node in its category's tree (grid cells). Researching costs
 * {@code xp} experience points plus the sample items, and grants every Chapters
 * stage in {@code stages} to the whole FTB team. {@code locks} are Chapters stages too, but the recipe locks:
 * granted the same way, and also granted to everyone while research locks are lifted
 * ({@code /expresearch unlock all}).
 */
public record ResearchNode(ResourceLocation category, String title, String description, ResourceLocation icon,
                           int x, int y, List<ResourceLocation> parents, int xp, List<Sample> samples,
                           List<ResourceLocation> stages, List<ResourceLocation> locks) {

    /** An item the researcher must have; used up unless {@code keep} (then it only has to be shown). */
    public record Sample(ResourceLocation item, int count, boolean keep) {
        public static final Codec<Sample> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(Sample::item),
                Codec.INT.optionalFieldOf("count", 1).forGetter(Sample::count),
                Codec.BOOL.optionalFieldOf("keep", false).forGetter(Sample::keep)
        ).apply(i, Sample::new));
    }

    public static final Codec<ResearchNode> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("category").forGetter(ResearchNode::category),
            Codec.STRING.fieldOf("title").forGetter(ResearchNode::title),
            Codec.STRING.optionalFieldOf("description", "").forGetter(ResearchNode::description),
            ResourceLocation.CODEC.fieldOf("icon").forGetter(ResearchNode::icon),
            Codec.INT.optionalFieldOf("x", 0).forGetter(ResearchNode::x),
            Codec.INT.optionalFieldOf("y", 0).forGetter(ResearchNode::y),
            ResourceLocation.CODEC.listOf().optionalFieldOf("parents", List.of()).forGetter(ResearchNode::parents),
            Codec.INT.optionalFieldOf("xp", 0).forGetter(ResearchNode::xp),
            Sample.CODEC.listOf().optionalFieldOf("samples", List.of()).forGetter(ResearchNode::samples),
            ResourceLocation.CODEC.listOf().optionalFieldOf("stages", List.of()).forGetter(ResearchNode::stages),
            ResourceLocation.CODEC.listOf().optionalFieldOf("locks", List.of()).forGetter(ResearchNode::locks)
    ).apply(i, ResearchNode::new));
}
