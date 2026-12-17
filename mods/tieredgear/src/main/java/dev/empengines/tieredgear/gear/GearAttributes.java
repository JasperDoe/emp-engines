package dev.empengines.tieredgear.gear;

import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.AttributeDef;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.data.UpgradeDef;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The attributes a piece of gear has and at what level. Each attribute counts once however many parts give it
 * (attributes don't stack). Every attribute starts at level I and gains a level at gear levels 2, 5 and 8; drawbacks
 * stay at level I, and Galvanising removes them.
 */
public final class GearAttributes {
    public static final ResourceLocation GALVANISING = TieredGear.id("galvanising");
    /** Precious: the gear's other attributes are this much stronger (silver, electrum). */
    public static final ResourceLocation PRECIOUS = TieredGear.id("precious");
    public static final ResourceLocation RESONANT = TieredGear.id("resonant");

    /** Attribute id to level (1 = I). Empty for anything that isn't Tiered Gear, and for broken gear. */
    public static Map<ResourceLocation, Integer> of(ItemStack stack) {
        Map<ResourceLocation, Integer> out = new LinkedHashMap<>();
        GearParts parts = GearStats.parts(stack);
        if (parts == null || GearStats.broken(stack)) return out;
        int level = 1 + GearStats.level(stack).attributeLevels();
        for (PartType.Slot slot : PartType.Slot.values()) {
            GearMaterial m = GearData.material(parts.get(slot));
            if (m != null) for (ResourceLocation a : m.attributes()) out.putIfAbsent(a, level);
        }
        for (ResourceLocation u : GearStats.upgrades(stack)) {
            UpgradeDef def = GearData.upgrades().get(u);
            if (def != null) out.putIfAbsent(def.attribute(), level);
        }
        boolean galvanised = out.containsKey(GALVANISING);
        out.replaceAll((id, l) -> GearData.attribute(id).downside() ? 1 : l);
        if (galvanised) out.keySet().removeIf(id -> GearData.attribute(id).downside());
        return out;
    }

    /** Level of one attribute on this stack, or 0. */
    public static int level(ItemStack stack, ResourceLocation attribute) {
        return of(stack).getOrDefault(attribute, 0);
    }

    /** The attribute's value at this stack's level, or 0 if the stack doesn't have it; Precious on the same stack
     * makes another attribute that grows with its level stronger by its own value (+10% at I). */
    public static double value(ItemStack stack, ResourceLocation attribute) {
        Map<ResourceLocation, Integer> all = of(stack);
        int l = all.getOrDefault(attribute, 0);
        if (l <= 0) return 0;
        AttributeDef def = GearData.attribute(attribute);
        double v = def.value(l);
        // Precious (silver) and Resonant (azure electrum, a stronger Precious): the stronger one counts
        if (!attribute.equals(PRECIOUS) && !attribute.equals(RESONANT) && def.scalable()) {
            double boost = 0;
            int precious = all.getOrDefault(PRECIOUS, 0);
            if (precious > 0) boost = GearData.attribute(PRECIOUS).value(precious);
            int resonant = all.getOrDefault(RESONANT, 0);
            if (resonant > 0) boost = Math.max(boost, GearData.attribute(RESONANT).value(resonant));
            v *= 1 + boost;
        }
        return v;
    }

    /** Highest level of this attribute across the entity's hands and armour (it doesn't stack between items). */
    public static int held(LivingEntity entity, ResourceLocation attribute) {
        int best = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = entity.getItemBySlot(slot);
            if (!GearStats.isGear(s)) continue;
            best = Math.max(best, level(s, attribute));
        }
        return best;
    }

    /** Strongest value of this attribute across the entity's hands and armour. */
    public static double heldValue(LivingEntity entity, ResourceLocation attribute) {
        double best = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = entity.getItemBySlot(slot);
            if (GearStats.isGear(s)) best = Math.max(best, value(s, attribute));
        }
        return best;
    }

    /** Which slot a material gives this attribute through, for the ALT view. */
    public static Map<PartType.Slot, ResourceLocation> materials(ItemStack stack) {
        Map<PartType.Slot, ResourceLocation> out = new LinkedHashMap<>();
        GearParts parts = GearStats.parts(stack);
        if (parts != null) for (PartType.Slot s : PartType.Slot.values()) out.put(s, parts.get(s));
        return out;
    }

    public static AttributeDef def(ResourceLocation id) {
        return GearData.attribute(id);
    }

    private GearAttributes() {}
}
