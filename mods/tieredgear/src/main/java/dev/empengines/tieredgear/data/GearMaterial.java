package dev.empengines.tieredgear.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.empengines.tieredgear.gear.PartType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Optional;

/**
 * A gear material, from {@code data/<ns>/tieredgear/materials/<name>.json}. The file name is the material id; the
 * name shown to players is {@code material.<ns>.<name>}, and tools are named with {@code material.<ns>.<name>.prefix}
 * ("Wooden Pickaxe").
 *
 * @param item       the items that are this material (for patterns, repairs, the Smithing Journal and casting)
 * @param castable   true for metals: parts are cast in the Tiered Foundry instead of made with a pattern
 * @param color      tint for part textures
 * @param attributes attribute ids this material gives every part made of it
 * @param head       stats as a head, if it can be one
 * @param handle     stats as a handle, if it can be one
 * @param binding    whether it can be a binding (bindings have no stats)
 * @param basic      parts the raw item already is, without a pattern ("handle" for a stick, "binding" for string)
 */
public record GearMaterial(Ingredient item, boolean castable, int color, List<ResourceLocation> attributes,
                           Optional<HeadStats> head, Optional<HandleStats> handle, boolean binding, List<String> basic,
                           Optional<BowStats> bow, Optional<ArrowStats> arrow, Optional<ArmourStats> armour) {

    // ---- bows, arrows and armour ----------------------------------------------------------------------------------

    /** Bow and crossbow limbs: durability, draw power (x) and draw time (seconds). */
    public record Limbs(int durability, float drawPower, float drawTime) {
        public static final Codec<Limbs> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("durability").forGetter(Limbs::durability),
                Codec.FLOAT.fieldOf("draw_power").forGetter(Limbs::drawPower),
                Codec.FLOAT.fieldOf("draw_time").forGetter(Limbs::drawTime)
        ).apply(i, Limbs::new));
    }

    /** Bow string: percentages (0.1 = +10%). */
    public record BowString(float drawSpeed, float accuracy, float arrowSpeed) {
        public static final Codec<BowString> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.optionalFieldOf("draw_speed", 0f).forGetter(BowString::drawSpeed),
                Codec.FLOAT.optionalFieldOf("accuracy", 0f).forGetter(BowString::accuracy),
                Codec.FLOAT.optionalFieldOf("arrow_speed", 0f).forGetter(BowString::arrowSpeed)
        ).apply(i, BowString::new));
    }

    public record BowStats(Optional<Limbs> limbs, Optional<BowString> string, boolean grip) {
        public static final Codec<BowStats> CODEC = RecordCodecBuilder.create(i -> i.group(
                Limbs.CODEC.optionalFieldOf("limbs").forGetter(BowStats::limbs),
                BowString.CODEC.optionalFieldOf("string").forGetter(BowStats::string),
                Codec.BOOL.optionalFieldOf("grip", false).forGetter(BowStats::grip)
        ).apply(i, BowStats::new));
    }

    /** Arrow shaft: percentages; recovery is the chance the arrow can be picked up again. */
    public record Shaft(float arrowSpeed, float accuracy, float recovery) {
        public static final Codec<Shaft> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.optionalFieldOf("arrow_speed", 0f).forGetter(Shaft::arrowSpeed),
                Codec.FLOAT.optionalFieldOf("accuracy", 0f).forGetter(Shaft::accuracy),
                Codec.FLOAT.optionalFieldOf("recovery", 0f).forGetter(Shaft::recovery)
        ).apply(i, Shaft::new));
    }

    /** {@code head} is the arrow head's base damage. */
    public record ArrowStats(Optional<Float> head, Optional<Shaft> shaft, boolean fletching) {
        public static final Codec<ArrowStats> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.optionalFieldOf("head").forGetter(ArrowStats::head),
                Shaft.CODEC.optionalFieldOf("shaft").forGetter(ArrowStats::shaft),
                Codec.BOOL.optionalFieldOf("fletching", false).forGetter(ArrowStats::fletching)
        ).apply(i, ArrowStats::new));
    }

    /**
     * Colours taken from another texture: its opaque colours, darkest to lightest (tinted first, as vanilla tints
     * leather), replace the worn texture's own shades in the same order; {@code trim} drops that many of the darkest and
     * lightest (an icon's outline and shine). With {@code tile} the source (a block texture) is laid over the worn texture
     * pixel for pixel instead, keeping its shading, so wool looks knitted. {@code lift} (0 to 1) brings the darker half of
     * the colours that far towards the middle one, for a softer look. Read from the game at load; nothing copied.
     */
    public record Palette(ResourceLocation source, int tint, int trim, boolean tile, float lift) {
        static final Codec<Integer> HEX = Codec.STRING.comapFlatMap(s -> {
            try {
                return DataResult.success(Integer.parseInt(s.startsWith("#") ? s.substring(1) : s, 16));
            } catch (NumberFormatException e) {
                return DataResult.error(() -> "Not a colour: " + s);
            }
        }, c -> String.format("#%06X", c & 0xFFFFFF));
        public static final Codec<Palette> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("source").forGetter(Palette::source),
                HEX.optionalFieldOf("tint", 0xFFFFFF).forGetter(Palette::tint),
                Codec.INT.optionalFieldOf("trim", 0).forGetter(Palette::trim),
                Codec.BOOL.optionalFieldOf("tile", false).forGetter(Palette::tile),
                Codec.FLOAT.optionalFieldOf("lift", 0F).forGetter(Palette::lift)
        ).apply(i, Palette::new));
    }

    /**
     * How a part looks on the body: an armour texture set ("minecraft:iron" is
     * minecraft:textures/models/armor/iron_layer_1.png and _layer_2), whether it is tinted by the material's colour,
     * optionally a fixed colour to tint it with instead, and optionally a palette to recolour it with. Under plates,
     * {@code shape} names a box model (assets/&lt;ns&gt;/&lt;path&gt;.json, client.MailLayer's format) that draws the chest and
     * arms with the worn texture itself, in place of the vanilla layer (leather, set in from the plates).
     */
    public record Worn(ResourceLocation texture, boolean tint, Optional<Integer> colour, Optional<Palette> palette, Optional<ResourceLocation> shape) {
        public static final Codec<Worn> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("texture").forGetter(Worn::texture),
                Codec.BOOL.optionalFieldOf("tint", true).forGetter(Worn::tint),
                Palette.HEX.optionalFieldOf("colour").forGetter(Worn::colour),
                Palette.CODEC.optionalFieldOf("palette").forGetter(Worn::palette),
                ResourceLocation.CODEC.optionalFieldOf("shape").forGetter(Worn::shape)
        ).apply(i, Worn::new));
        public static final Worn PLATES = new Worn(ResourceLocation.withDefaultNamespace("iron"), true, Optional.empty(), Optional.empty(), Optional.empty());
        public static final Worn LINING_ALONE = new Worn(ResourceLocation.fromNamespaceAndPath("tieredgear", "lining_alone"), true, Optional.empty(), Optional.empty(), Optional.empty());
        public static final Worn MAIL = new Worn(ResourceLocation.fromNamespaceAndPath("tieredgear", "mail_cloth"), true, Optional.empty(), Optional.empty(), Optional.empty());

        public ResourceLocation layer(boolean inner) {
            return ResourceLocation.fromNamespaceAndPath(texture.getNamespace(),
                    "textures/models/armor/" + texture.getPath() + "_layer_" + (inner ? 2 : 1) + ".png");
        }

        /** The texture of the separate mail model (chest and arms), for a lining's look under plates. */
        public ResourceLocation model() {
            return ResourceLocation.fromNamespaceAndPath(texture.getNamespace(), "textures/models/armor/" + texture.getPath() + "_model.png");
        }
    }

    /**
     * Armour plates: points and toughness for a full set, vanilla durability multiplier, knockback resistance, and how
     * they look worn (default: vanilla iron, tinted).
     */
    public record Plates(int armour, float toughness, int durability, float knockback, Worn worn) {
        public static final Codec<Plates> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("armour").forGetter(Plates::armour),
                Codec.FLOAT.optionalFieldOf("toughness", 0f).forGetter(Plates::toughness),
                Codec.INT.fieldOf("durability").forGetter(Plates::durability),
                Codec.FLOAT.optionalFieldOf("knockback", 0f).forGetter(Plates::knockback),
                Worn.CODEC.optionalFieldOf("worn", Worn.PLATES).forGetter(Plates::worn)
        ).apply(i, Plates::new));
    }

    /**
     * A lining: worn alone (armour points, durability multiplier) and under plates (durability x, knockback).
     * {@code under} is how it looks under plates (the mail model and the mail on the helmet, boots and leggings),
     * {@code worn} how it looks worn alone.
     */
    /** {@code dyeable}: dyed like leather armour (crafting with dyes, washed in a cauldron), alone or under plates. */
    public record Lining(int armour, int durability, float underDurability, float knockback, Worn under, Worn worn, boolean dyeable) {
        public static final Codec<Lining> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("armour").forGetter(Lining::armour),
                Codec.INT.fieldOf("durability").forGetter(Lining::durability),
                Codec.FLOAT.optionalFieldOf("under_durability", 1f).forGetter(Lining::underDurability),
                Codec.FLOAT.optionalFieldOf("knockback", 0f).forGetter(Lining::knockback),
                Worn.CODEC.optionalFieldOf("under", Worn.MAIL).forGetter(Lining::under),
                Worn.CODEC.optionalFieldOf("worn", Worn.LINING_ALONE).forGetter(Lining::worn),
                Codec.BOOL.optionalFieldOf("dyeable", false).forGetter(Lining::dyeable)
        ).apply(i, Lining::new));
    }

    /** Rivets: durability multiplier on the armour piece. */
    public record Rivets(float durability) {
        public static final Codec<Rivets> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.optionalFieldOf("durability", 1f).forGetter(Rivets::durability)
        ).apply(i, Rivets::new));
    }

    public record ArmourStats(Optional<Plates> plates, Optional<Lining> lining, Optional<Rivets> rivets) {
        public static final Codec<ArmourStats> CODEC = RecordCodecBuilder.create(i -> i.group(
                Plates.CODEC.optionalFieldOf("plates").forGetter(ArmourStats::plates),
                Lining.CODEC.optionalFieldOf("lining").forGetter(ArmourStats::lining),
                Rivets.CODEC.optionalFieldOf("rivets").forGetter(ArmourStats::rivets)
        ).apply(i, ArmourStats::new));
    }

    public Optional<Plates> plates() {
        return armour.flatMap(ArmourStats::plates);
    }

    public Optional<Lining> lining() {
        return armour.flatMap(ArmourStats::lining);
    }

    public Optional<Rivets> rivets() {
        return armour.flatMap(ArmourStats::rivets);
    }

    /** Journal categories. */
    public enum Category { TOOLS, BOWS, ARMOUR }

    public boolean in(Category c) {
        return switch (c) {
            case TOOLS -> head.isPresent() || handle.isPresent() || binding;
            case BOWS -> bow.isPresent() || arrow.isPresent();
            case ARMOUR -> armour.isPresent();
        };
    }

    /** Everything this material can be, in a category, as lang keys under journal.tieredgear.use. */
    public List<String> uses(Category c) {
        List<String> out = new java.util.ArrayList<>();
        switch (c) {
            case TOOLS -> {
                if (head.isPresent()) {
                    out.add("toolhead");
                    out.add("hammer_head");
                    out.add("saw_blade");
                    out.add("excavator_head");
                    out.add("knife_blade");
                }
                if (handle.isPresent()) out.add("handle");
                if (binding) out.add("binding");
            }
            case BOWS -> {
                bow.ifPresent(b -> {
                    if (b.limbs().isPresent()) out.add("limbs");
                    if (b.string().isPresent()) out.add("string");
                    if (b.grip()) out.add("grip");
                });
                arrow.ifPresent(a -> {
                    if (a.head().isPresent()) out.add("arrow_head");
                    if (a.shaft().isPresent()) out.add("shaft");
                    if (a.fletching()) out.add("fletching");
                });
            }
            case ARMOUR -> {
                armour.ifPresent(a -> {
                    if (a.plates().isPresent()) out.add("plates");
                    if (a.rivets().isPresent()) out.add("rivets");
                    if (a.lining().isPresent()) out.add("lining");
                });
            }
        }
        return out;
    }

    public record HeadStats(TagKey<Block> incorrectFor, int durability, float miningSpeed, float damage) {
        public static final Codec<HeadStats> CODEC = RecordCodecBuilder.create(i -> i.group(
                TagKey.codec(Registries.BLOCK).fieldOf("incorrect_for").forGetter(HeadStats::incorrectFor),
                Codec.INT.fieldOf("durability").forGetter(HeadStats::durability),
                Codec.FLOAT.fieldOf("mining_speed").forGetter(HeadStats::miningSpeed),
                Codec.FLOAT.fieldOf("damage").forGetter(HeadStats::damage)
        ).apply(i, HeadStats::new));
    }

    /** Multipliers and percentages: durability 1.5 is x1.5, attack_speed -0.1 is -10%. */
    public record HandleStats(float durability, float attackSpeed, float miningSpeed) {
        public static final Codec<HandleStats> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.optionalFieldOf("durability", 1f).forGetter(HandleStats::durability),
                Codec.FLOAT.optionalFieldOf("attack_speed", 0f).forGetter(HandleStats::attackSpeed),
                Codec.FLOAT.optionalFieldOf("mining_speed", 0f).forGetter(HandleStats::miningSpeed)
        ).apply(i, HandleStats::new));
    }

    public static final Codec<Integer> COLOR = Codec.STRING.comapFlatMap(s -> {
        try {
            return DataResult.success(Integer.parseInt(s.startsWith("#") ? s.substring(1) : s, 16));
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "Not a colour: " + s);
        }
    }, c -> String.format("#%06X", c & 0xFFFFFF));

    public static final Codec<GearMaterial> CODEC = RecordCodecBuilder.create(i -> i.group(
            Ingredient.CODEC.fieldOf("item").forGetter(GearMaterial::item),
            Codec.BOOL.optionalFieldOf("castable", false).forGetter(GearMaterial::castable),
            COLOR.optionalFieldOf("color", 0xFFFFFF).forGetter(GearMaterial::color),
            ResourceLocation.CODEC.listOf().optionalFieldOf("attributes", List.of()).forGetter(GearMaterial::attributes),
            HeadStats.CODEC.optionalFieldOf("head").forGetter(GearMaterial::head),
            HandleStats.CODEC.optionalFieldOf("handle").forGetter(GearMaterial::handle),
            Codec.BOOL.optionalFieldOf("binding", false).forGetter(GearMaterial::binding),
            Codec.STRING.listOf().optionalFieldOf("basic", List.of()).forGetter(GearMaterial::basic),
            BowStats.CODEC.optionalFieldOf("bow").forGetter(GearMaterial::bow),
            ArrowStats.CODEC.optionalFieldOf("arrow").forGetter(GearMaterial::arrow),
            ArmourStats.CODEC.optionalFieldOf("armour").forGetter(GearMaterial::armour)
    ).apply(i, GearMaterial::new));

    public boolean fits(PartType part) {
        if (part.plating()) return plates().isPresent();
        if (part == PartType.RIVETS) return rivets().isPresent();
        if (part.limbs()) return bow.flatMap(BowStats::limbs).isPresent();
        if (part == PartType.BOWSTRING) return bow.flatMap(BowStats::string).isPresent();
        if (part == PartType.GRIP) return bow.map(BowStats::grip).orElse(false);
        if (part == PartType.ARROW_HEAD) return arrow.flatMap(ArrowStats::head).isPresent();
        if (part == PartType.ARROW_SHAFT) return arrow.flatMap(ArrowStats::shaft).isPresent();
        if (part == PartType.FLETCHING) return arrow.map(ArrowStats::fletching).orElse(false);
        return switch (part.slot()) {
            case HEAD -> head.isPresent();
            case HANDLE -> handle.isPresent();
            case BINDING -> binding;
        };
    }

    /** True if the raw item is this part on its own (a stick is a wooden handle). */
    public boolean isBasic(PartType.Slot slot) {
        return basic.contains(slot.key());
    }

    /** True if vanilla's stick is this material's handle: a handle pattern turns the rest of the material into sticks. */
    public boolean makesSticks() {
        return isBasic(PartType.Slot.HANDLE) && item.test(new ItemStack(Items.STICK));
    }

    /**
     * True if a pattern (or a cast) shapes this material into that part item. Not where the raw item already is the
     * part, except that a raw rod such as a bone can still be shaped into a handle.
     */
    public boolean shapes(PartType part) {
        return fits(part) && (!isBasic(part.slot()) || part == PartType.HANDLE && !makesSticks());
    }

    public boolean matches(ItemStack stack) {
        return !stack.isEmpty() && item.test(stack);
    }

    public static Component name(ResourceLocation id) {
        return Component.translatable("material." + id.getNamespace() + "." + id.getPath());
    }

    public static Component prefix(ResourceLocation id) {
        return Component.translatable("material." + id.getNamespace() + "." + id.getPath() + ".prefix");
    }
}
