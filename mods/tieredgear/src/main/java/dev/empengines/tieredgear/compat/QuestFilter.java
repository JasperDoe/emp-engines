package dev.empengines.tieredgear.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.item.GearArmorItem;
import dev.ftb.mods.ftbquests.api.FTBQuestsAPI;
import dev.ftb.mods.ftbquests.api.ItemFilterAdapter;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.ItemSubPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;

/**
 * "Any of these" for quests. FTB Quests item tasks ask for one exact item; with the component
 * {@code tieredgear:quest_filter} on that item, the task takes anything in the tag that also passes the predicate:
 * <pre>"tieredgear:quest_filter": {"tag": "emp_engines:quests/basic_armour", "match": {"predicates": {"tieredgear:plated": false}}}</pre>
 */
public record QuestFilter(Optional<TagKey<Item>> tag, Optional<ItemPredicate> match) {
    public static final Codec<QuestFilter> CODEC = RecordCodecBuilder.create(i -> i.group(
            TagKey.codec(Registries.ITEM).optionalFieldOf("tag").forGetter(QuestFilter::tag),
            ItemPredicate.CODEC.optionalFieldOf("match").forGetter(QuestFilter::match)).apply(i, QuestFilter::new));

    public boolean test(ItemStack stack) {
        return !stack.isEmpty() && (tag.isPresent() || match.isPresent()) && tag.map(stack::is).orElse(true) && match.map(m -> m.test(stack)).orElse(true);
    }

    /** Item predicate {@code tieredgear:plated}: Tiered Gear armour with plates on (true), or a lining worn alone (false). */
    public record Plated(boolean plated) implements ItemSubPredicate {
        public static final Codec<Plated> CODEC = Codec.BOOL.xmap(Plated::new, Plated::plated);

        @Override
        public boolean matches(ItemStack stack) {
            return stack.getItem() instanceof GearArmorItem && GearStats.parts(stack) != null && GearStats.liningOnly(stack) != plated;
        }
    }

    /** Item predicate {@code tieredgear:part_cast}: a Tiered Foundry cast of a gear part (true), or of an ingot, plate and so on. */
    public record PartCast(boolean part) implements ItemSubPredicate {
        public static final Codec<PartCast> CODEC = Codec.BOOL.xmap(PartCast::new, PartCast::part);

        @Override
        public boolean matches(ItemStack stack) {
            var type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("tieredfoundry", "pattern"));
            return type != null && stack.get(type) instanceof String shape && shape.startsWith("item:") == part;
        }
    }

    /** Only touched with FTB Quests installed. */
    public static final class Adapter implements ItemFilterAdapter {
        public static void register() {
            FTBQuestsAPI.api().registerFilterAdapter(new Adapter());
        }

        @Override
        public String getName() {
            return "Tiered Gear";
        }

        @Override
        public boolean isFilterStack(ItemStack stack) {
            return stack.has(Registry.QUEST_FILTER.get());
        }

        @Override
        public boolean doesItemMatch(ItemStack filter, ItemStack stack, HolderLookup.Provider registries) {
            return getMatcher(filter, registries).test(stack);
        }

        @Override
        public Matcher getMatcher(ItemStack filter, HolderLookup.Provider registries) {
            QuestFilter f = filter.get(Registry.QUEST_FILTER.get());
            return f == null ? NO_MATCH : f::test;
        }

        @Override
        public boolean hasItemTagFilter() {
            return true;
        }

        @Override
        public ItemStack makeTagFilterStack(TagKey<Item> tag) {
            ItemStack stack = new ItemStack(Items.PAPER);
            stack.set(Registry.QUEST_FILTER.get(), new QuestFilter(Optional.of(tag), Optional.empty()));
            return stack;
        }
    }
}
