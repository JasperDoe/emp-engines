package dev.empengines.tieredgear.gear;

import dev.empengines.tieredgear.Config;
import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.data.UpgradeDef;
import dev.empengines.tieredgear.item.TieredGearItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/**
 * Works a gear stack's vanilla components out from its parts, level, upgrades and broken state: max durability,
 * the {@code minecraft:tool} rules (mining speed and harvest tier), attack damage and speed modifiers, and fire
 * resistance. Everything else (mining, combat, the vanilla tooltip, enchanting) then works as for any vanilla tool.
 * Call {@link #recalculate} after anything changes.
 */
public final class GearStats {
    public static final ResourceLocation FIREPROOF = TieredGear.id("fireproof");
    /** Vanilla's ids for a tool's own damage and speed, so the tooltip shows them the vanilla way. */
    private static final ResourceLocation BASE_DAMAGE = ResourceLocation.withDefaultNamespace("base_attack_damage");
    private static final ResourceLocation BASE_SPEED = ResourceLocation.withDefaultNamespace("base_attack_speed");

    public static boolean isGear(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof TieredGearItem && stack.has(Registry.PARTS.get());
    }

    public static GearType type(ItemStack stack) {
        return stack.getItem() instanceof TieredGearItem g ? g.gearType() : null;
    }

    public static GearParts parts(ItemStack stack) {
        return stack.get(Registry.PARTS.get());
    }

    public static GearLevel level(ItemStack stack) {
        return stack.getOrDefault(Registry.LEVEL.get(), GearLevel.NONE);
    }

    public static List<ResourceLocation> upgrades(ItemStack stack) {
        return stack.getOrDefault(Registry.UPGRADES.get(), List.of());
    }

    public static boolean broken(ItemStack stack) {
        return Boolean.TRUE.equals(stack.get(Registry.BROKEN.get()));
    }

    /** How worn gear is, as a share of its durability: 0 new, 1 broken. */
    public static float wear(ItemStack stack) {
        if (broken(stack)) return 1F;
        return stack.getMaxDamage() <= 0 ? 0F : Math.min(1F, (float) stack.getDamageValue() / stack.getMaxDamage());
    }

    /** Sets how worn gear is (see {@link #wear}); at 1 it is broken. Call once its parts are set. */
    public static void setWear(ItemStack stack, float wear) {
        if (wear >= 1F) stack.set(Registry.BROKEN.get(), true);
        else stack.remove(Registry.BROKEN.get());
        stack.setDamageValue(0);   // recalculate would otherwise clamp the old damage to the new maximum
        recalculate(stack);
        stack.setDamageValue(Math.min(stack.getMaxDamage() - 1, Math.round(wear * stack.getMaxDamage())));
    }

    /** A new piece of gear of this type with these parts, fitted now (game time 0 when there is no level). */
    public static ItemStack build(GearType type, GearParts parts) {
        ItemStack stack = new ItemStack(Registry.gearItem(type));
        stack.set(Registry.PARTS.get(), parts);
        recalculate(stack);
        return stack;
    }

    /** Multiplier from levels 1, 4 and 7. */
    public static float statMultiplier(ItemStack stack) {
        double bonus = Config.SERVER_SPEC.isLoaded() ? Config.STAT_BONUS.get() : 0.15;
        return (float) (1 + bonus * level(stack).statLevels());
    }

    /** Armour worn without plates: its parts are all the lining material, which has no plate stats. */
    public static boolean liningOnly(ItemStack stack) {
        GearType type = type(stack);
        GearParts parts = parts(stack);
        if (type == null || !type.isArmour() || parts == null) return false;
        GearMaterial head = GearData.material(parts.head());
        return head != null && head.plates().isEmpty();
    }

    /** A lining piece: armour of this type worn alone, made of the lining material. */
    public static ItemStack liningPiece(GearType type, ResourceLocation lining) {
        return build(type, new GearParts(lining, lining, lining));
    }

    /** The plain second and third parts a type is shown with (creative tab, EMI): a stick and a wood binding, a string
     * bowstring and leather grip, a stick shaft and feather fletching. Its head is the wood placeholder. */
    public static GearParts plainParts(GearType type) {
        ResourceLocation wood = TieredGear.id("wood");
        if (type.isRanged()) return new GearParts(wood, TieredGear.id("string"), TieredGear.id("leather"));
        if (type.isAmmo()) return new GearParts(TieredGear.id("flint"), wood, TieredGear.id("feather"));
        return new GearParts(wood, wood, wood);
    }

    public static void recalculate(ItemStack stack) {
        GearType type = type(stack);
        GearParts parts = parts(stack);
        if (type == null || parts == null) return;
        if (type.isAmmo()) {   // arrows: no durability, level or attack stats; they stack
            stack.remove(DataComponents.MAX_DAMAGE);
            fireproof(stack, parts);
            return;
        }
        if (type.isRanged()) {
            float up = 0;
            for (ResourceLocation id : upgrades(stack)) {
                UpgradeDef u = GearData.upgrades().get(id);
                if (u != null) up += u.durability();
            }
            int max = Math.max(1, Math.round(RangedStats.durability(stack) * statMultiplier(stack) * (1 + up)));
            stack.set(DataComponents.MAX_DAMAGE, max);
            if (stack.getDamageValue() >= max) stack.setDamageValue(max - 1);
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            fireproof(stack, parts);
            return;
        }
        if (type.isArmour()) {
            armour(stack, type, parts);
            fireproof(stack, parts);
            return;
        }
        GearMaterial head = GearData.material(parts.head());
        GearMaterial handle = GearData.material(parts.handle());
        // Data not loaded yet (e.g. a stack read before the server finished loading): leave the stack alone.
        if (head == null || head.head().isEmpty()) return;
        GearMaterial.HeadStats hs = head.head().get();
        GearMaterial.HandleStats hd = handle != null && handle.handle().isPresent() ? handle.handle().get() : new GearMaterial.HandleStats(1, 0, 0);

        float upDurability = 0, upMining = 0, upDamage = 0, upSpeed = 0;
        for (ResourceLocation id : upgrades(stack)) {
            UpgradeDef u = GearData.upgrades().get(id);
            if (u == null) continue;
            upDurability += u.durability();
            upMining += u.miningSpeed();
            upDamage += u.damage();
            upSpeed += u.attackSpeed();
        }
        float mult = statMultiplier(stack);

        int durability = Math.max(1, Math.round(hs.durability() * hd.durability() * mult * (1 + upDurability)));
        stack.set(DataComponents.MAX_DAMAGE, durability);
        if (stack.getDamageValue() >= durability) stack.setDamageValue(durability - 1);

        boolean broken = broken(stack);
        float mining = hs.miningSpeed() * (1 + hd.miningSpeed()) * mult * (1 + upMining) * type.miningMultiplier();
        stack.set(DataComponents.TOOL, broken ? new Tool(List.of(), 1.0F, 1) : tool(type, hs, mining));

        if (broken) {
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        } else {
            double damage = (1 + type.damage(hs.damage())) * mult * (1 + upDamage) - 1;
            double speed = (4 + type.speed(hs.damage())) * (1 + hd.attackSpeed() + upSpeed) - 4;
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                    .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_DAMAGE, damage, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                    .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_SPEED, speed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                    .build());
        }

        fireproof(stack, parts);
    }

    /** Checked on the parts directly: broken gear has no active attributes but must still not burn. */
    private static void fireproof(ItemStack stack, GearParts parts) {
        boolean fireproof = false;
        for (PartType.Slot slot : PartType.Slot.values()) {
            GearMaterial m = GearData.material(parts.get(slot));
            if (m != null && m.attributes().contains(FIREPROOF)) fireproof = true;
        }
        if (fireproof) stack.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE);
        else stack.remove(DataComponents.FIRE_RESISTANT);
    }

    /** Share of a full set's armour points each piece gives (vanilla diamond's 3 / 8 / 6 / 3 of 20). */
    private static double armourShare(ArmorItem.Type t) {
        return switch (t) {
            case HELMET, BOOTS -> 0.15;
            case CHESTPLATE -> 0.40;
            case LEGGINGS -> 0.30;
            default -> 0.25;
        };
    }

    /**
     * Armour stats. Plated: the plates give armour, toughness and knockback resistance for a full set (split per piece),
     * the vanilla piece durability times the plates', lining's and rivets' multipliers; the lining adds its knockback
     * resistance per piece. Lining alone: the lining's armour and durability. Levels raise armour and durability.
     */
    private static void armour(ItemStack stack, GearType type, GearParts parts) {
        GearMaterial head = GearData.material(parts.head());
        GearMaterial lining = GearData.material(parts.handle());
        if (head == null || lining == null || lining.lining().isEmpty()) return;
        ArmorItem.Type at = type.armourType();
        GearMaterial.Lining ln = lining.lining().get();
        float mult = statMultiplier(stack);
        double share = armourShare(at);
        double armour, toughness = 0, knockback = 0;
        float durability;
        if (head.plates().isPresent()) {
            GearMaterial.Plates pl = head.plates().get();
            GearMaterial rivets = GearData.material(parts.binding());
            float rv = rivets != null && rivets.rivets().isPresent() ? rivets.rivets().get().durability() : 1f;
            armour = pl.armour() * share;
            toughness = pl.toughness() / 4.0;
            knockback = pl.knockback() / 4.0 + ln.knockback();
            durability = at.getDurability(pl.durability()) * ln.underDurability() * rv;
        } else {
            armour = ln.armour() * share;
            durability = at.getDurability(ln.durability());
        }
        armour = Math.round(armour * mult * 2) / 2.0;   // half points, so a full set adds up as written
        int max = Math.max(1, Math.round(durability * mult));
        stack.set(DataComponents.MAX_DAMAGE, max);
        if (stack.getDamageValue() >= max) stack.setDamageValue(max - 1);

        if (broken(stack)) {
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            return;
        }
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(at.getSlot());
        ResourceLocation id = ResourceLocation.withDefaultNamespace("armor." + at.getName());
        ItemAttributeModifiers.Builder b = ItemAttributeModifiers.builder()
                .add(Attributes.ARMOR, new AttributeModifier(id, armour, AttributeModifier.Operation.ADD_VALUE), group);
        if (toughness > 0) b.add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id, toughness, AttributeModifier.Operation.ADD_VALUE), group);
        if (knockback > 0) b.add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(id, knockback, AttributeModifier.Operation.ADD_VALUE), group);
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, b.build());
    }

    private static Tool tool(GearType type, GearMaterial.HeadStats hs, float speed) {
        List<Tool.Rule> rules = new ArrayList<>();
        if (type == GearType.KNIFE) {   // cuts what a knife cuts (Farmer's Delight's tag), and cobwebs like a sword
            rules.add(Tool.Rule.minesAndDrops(List.of(Blocks.COBWEB), 15.0F));
            rules.add(Tool.Rule.minesAndDrops(type.mineable(), speed));
            return new Tool(rules, 1.0F, 1);
        }
        if (type == GearType.SWORD) {
            rules.add(Tool.Rule.minesAndDrops(List.of(Blocks.COBWEB), 15.0F));
            rules.add(Tool.Rule.overrideSpeed(BlockTags.SWORD_EFFICIENT, 1.5F));
            return new Tool(rules, 1.0F, 2);
        }
        rules.add(Tool.Rule.deniesDrops(hs.incorrectFor()));
        rules.add(Tool.Rule.minesAndDrops(type.mineable(), speed));
        int perBlock = type.area() != GearType.Area.NONE && Config.SERVER_SPEC.isLoaded() ? Config.AREA_DURABILITY.get() : 1;
        return new Tool(rules, 1.0F, perBlock);
    }

    private GearStats() {}
}
