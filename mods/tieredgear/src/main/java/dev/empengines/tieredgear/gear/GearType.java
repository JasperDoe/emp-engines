package dev.empengines.tieredgear.gear;

import dev.empengines.tieredgear.Config;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.level.block.Block;

/**
 * The tool types. Damage and attack speed follow vanilla: {@link #damage(float)} and {@link #speed(float)} take the
 * head material's damage bonus (vanilla tier bonus: wood/gold 0, stone 1, iron 2, diamond 3, netherite 4) and return
 * the attribute modifier values vanilla uses for that tool and tier.
 * <p>
 * The hammer, excavator and saw are area tools built on a base tool: they fight like it and mine the same blocks,
 * but always break an area (a square facing the player, or the whole tree), mine slower and take durability per block.
 * Their speed, area and durability cost are server config ("area" section); see AreaMining.
 */
public enum GearType {
    PICKAXE("pickaxe", PartType.PICKAXE_HEAD, BlockTags.MINEABLE_WITH_PICKAXE),
    AXE("axe", PartType.AXE_HEAD, BlockTags.MINEABLE_WITH_AXE),
    SHOVEL("shovel", PartType.SHOVEL_HEAD, BlockTags.MINEABLE_WITH_SHOVEL),
    HOE("hoe", PartType.HOE_HEAD, BlockTags.MINEABLE_WITH_HOE),
    SWORD("sword", PartType.SWORD_BLADE, null),
    HAMMER("hammer", PartType.HAMMER_HEAD, BlockTags.MINEABLE_WITH_PICKAXE),
    EXCAVATOR("excavator", PartType.EXCAVATOR_HEAD, BlockTags.MINEABLE_WITH_SHOVEL),
    SAW("saw", PartType.SAW_BLADE, BlockTags.MINEABLE_WITH_AXE),
    HELMET("helmet", PartType.HELMET_PLATING, null),
    CHESTPLATE("chestplate", PartType.CHESTPLATE_PLATING, null),
    LEGGINGS("leggings", PartType.LEGGINGS_PLATING, null),
    BOOTS("boots", PartType.BOOTS_PLATING, null),
    KNIFE("knife", PartType.KNIFE_BLADE, net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "mineable/knife"))),
    BOW("bow", PartType.BOW_LIMBS, null),
    CROSSBOW("crossbow", PartType.CROSSBOW_LIMBS, null),
    ARROW("arrow", PartType.ARROW_HEAD, null);

    /** How an area tool breaks more than one block. */
    public enum Area { NONE, SQUARE, TREE }

    private final String id;
    private final PartType head;
    private final TagKey<Block> mineable;

    GearType(String id, PartType head, TagKey<Block> mineable) {
        this.id = id;
        this.head = head;
        this.mineable = mineable;
    }

    public String id() { return id; }
    public PartType head() { return head; }
    /** Blocks this tool mines fast, or null for the sword. */
    public TagKey<Block> mineable() { return mineable; }

    /**
     * The part this gear takes in a Tinkering Table slot. Armour takes plating, rivets, and a lining piece (a whole
     * armour item, not a part) in the handle slot, so its handle part is null. Bows will name their own.
     */
    public PartType part(PartType.Slot slot) {
        if (isRanged()) return switch (slot) {
            case HEAD -> head;
            case HANDLE -> PartType.BOWSTRING;
            case BINDING -> PartType.GRIP;
        };
        if (this == ARROW) return switch (slot) {
            case HEAD -> head;
            case HANDLE -> PartType.ARROW_SHAFT;
            case BINDING -> PartType.FLETCHING;
        };
        return switch (slot) {
            case HEAD -> head;
            case HANDLE -> isArmour() ? null : PartType.HANDLE;
            case BINDING -> isArmour() ? PartType.RIVETS : PartType.BINDING;
        };
    }

    /** Bows and crossbows: limbs, bowstring and grip; no melee stats. */
    public boolean isRanged() {
        return this == BOW || this == CROSSBOW;
    }

    /** Arrows: head, shaft and fletching; stackable, no durability or level. */
    public boolean isAmmo() {
        return this == ARROW;
    }

    /** How many come out of the Tinkering Table at once (arrows four, like vanilla's recipe). */
    public int makes() {
        return isAmmo() ? 4 : 1;
    }

    public boolean isArmour() {
        return armourType() != null;
    }

    /** The vanilla armour type of an armour piece, or null for tools. */
    public ArmorItem.Type armourType() {
        return switch (this) {
            case HELMET -> ArmorItem.Type.HELMET;
            case CHESTPLATE -> ArmorItem.Type.CHESTPLATE;
            case LEGGINGS -> ArmorItem.Type.LEGGINGS;
            case BOOTS -> ArmorItem.Type.BOOTS;
            default -> null;
        };
    }

    /** Vanilla's empty-slot icon for this gear in the block atlas, or null if vanilla has none. */
    public String vanillaSlotIcon() {
        return switch (this) {
            case PICKAXE, AXE, SHOVEL, HOE, SWORD -> "item/empty_slot_" + id;
            case BOW, CROSSBOW, ARROW -> null;
            case HELMET, CHESTPLATE, LEGGINGS, BOOTS -> "item/empty_armor_slot_" + id;
            default -> null;
        };
    }

    public static java.util.List<GearType> tools() {
        return java.util.Arrays.stream(values()).filter(g -> !g.isArmour()).toList();
    }

    public static java.util.List<GearType> armour() {
        return java.util.Arrays.stream(values()).filter(GearType::isArmour).toList();
    }

    /** The tool an area tool is built on (its damage and attack speed), or itself. */
    public GearType base() {
        return switch (this) {
            case HAMMER -> PICKAXE;
            case EXCAVATOR -> SHOVEL;
            case SAW -> AXE;
            default -> this;
        };
    }

    public Area area() {
        return switch (this) {
            case HAMMER, EXCAVATOR -> Area.SQUARE;
            case SAW -> Area.TREE;
            default -> Area.NONE;
        };
    }

    /** Mining speed multiplier against the base tool (config; 1 for ordinary tools). */
    public float miningMultiplier() {
        if (!Config.SERVER_SPEC.isLoaded()) return 1f;
        return switch (this) {
            case HAMMER -> Config.HAMMER_SPEED.get().floatValue();
            case EXCAVATOR -> Config.EXCAVATOR_SPEED.get().floatValue();
            case SAW -> Config.SAW_SPEED.get().floatValue();
            default -> 1f;
        };
    }

    /** Half the side of the square an area tool breaks (1 = 3x3), from config. */
    public int radius() {
        if (!Config.SERVER_SPEC.isLoaded()) return 1;
        return switch (this) {
            case HAMMER -> Config.HAMMER_RADIUS.get();
            case EXCAVATOR -> Config.EXCAVATOR_RADIUS.get();
            default -> 0;
        };
    }

    /** Attack damage modifier (on top of the player's 1). */
    public float damage(float bonus) {
        if (base() != this) return base().damage(bonus);
        return switch (this) {
            case PICKAXE -> 1f + bonus;
            case SHOVEL -> 1.5f + bonus;
            case SWORD -> 3f + bonus;
            case KNIFE -> 1f + bonus;
            case AXE -> bonus <= 0 ? 6f : bonus < 4 ? 8f : 5f + bonus;
            case HOE -> -bonus;
            default -> 0f;
        };
    }

    /** Attack speed modifier (on top of the player's 4). */
    public float speed(float bonus) {
        if (base() != this) return base().speed(bonus);
        return switch (this) {
            case PICKAXE -> -2.8f;
            case SHOVEL -> -3.0f;
            case SWORD -> -2.4f;
            case KNIFE -> -1.4f;
            case AXE -> bonus <= 1 ? -3.2f : bonus < 3 ? -3.1f : -3.0f;
            case HOE -> Math.min(0f, -3f + bonus);
            default -> 0f;
        };
    }

    public static GearType byId(String id) {
        for (GearType g : values()) if (g.id.equals(id)) return g;
        return null;
    }

    public static GearType byHead(PartType head) {
        for (GearType g : values()) if (g.head == head) return g;
        return null;
    }
}
