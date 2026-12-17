package dev.empengines.tieredgear.gear;

import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Bow, crossbow and arrow numbers, worked out from the parts (materials sheet: limbs give durability, draw power and
 * draw time; the bowstring changes draw speed, accuracy and arrow speed; an arrow's head gives its damage and the
 * shaft changes speed, accuracy and recovery). Levels raise draw power like other stats.
 */
public final class RangedStats {
    /** Vanilla's: bow draw 1 s and arrow speed 3; crossbow charge 1.25 s and arrow speed 3.15; arrow damage 2. */
    public static final float BOW_DRAW = 1.0F, BOW_SPEED = 3.0F, CROSSBOW_CHARGE = 1.25F, CROSSBOW_SPEED = 3.15F, ARROW_DAMAGE = 2.0F;

    private static Optional<GearMaterial> mat(ItemStack stack, PartType.Slot slot) {
        GearParts p = GearStats.parts(stack);
        return p == null ? Optional.empty() : Optional.ofNullable(GearData.material(p.get(slot)));
    }

    private static Optional<GearMaterial.Limbs> limbs(ItemStack bow) {
        return mat(bow, PartType.Slot.HEAD).flatMap(GearMaterial::bow).flatMap(GearMaterial.BowStats::limbs);
    }

    private static Optional<GearMaterial.BowString> string(ItemStack bow) {
        return mat(bow, PartType.Slot.HANDLE).flatMap(GearMaterial::bow).flatMap(GearMaterial.BowStats::string);
    }

    private static Optional<GearMaterial.Shaft> shaft(ItemStack arrow) {
        return mat(arrow, PartType.Slot.HANDLE).flatMap(GearMaterial::arrow).flatMap(GearMaterial.ArrowStats::shaft);
    }

    /** Limb durability (crossbows x1.2, as the sheet says). */
    public static int durability(ItemStack bow) {
        int d = limbs(bow).map(GearMaterial.Limbs::durability).orElse(384);
        return GearStats.type(bow) == GearType.CROSSBOW ? Math.round(d * 1.2F) : d;
    }

    /** Seconds to a full draw (bow) or a full charge (crossbow): the limbs' draw time, faster with the bowstring's draw speed. */
    public static float drawSeconds(ItemStack bow) {
        float base = GearStats.type(bow) == GearType.CROSSBOW ? CROSSBOW_CHARGE : BOW_DRAW;
        float time = limbs(bow).map(GearMaterial.Limbs::drawTime).orElse(1F);
        float speed = string(bow).map(GearMaterial.BowString::drawSpeed).orElse(0F);
        return Math.max(0.1F, base * time / (1 + speed));
    }

    public static int drawTicks(ItemStack bow) {
        return Math.max(2, Math.round(drawSeconds(bow) * 20));
    }

    /** Draw power multiplier: the limbs', raised by levels. */
    public static float drawPower(ItemStack bow) {
        return limbs(bow).map(GearMaterial.Limbs::drawPower).orElse(1F) * GearStats.statMultiplier(bow);
    }

    /** Arrow speed multiplier from the bowstring. */
    public static float stringSpeed(ItemStack bow) {
        return 1 + string(bow).map(GearMaterial.BowString::arrowSpeed).orElse(0F);
    }

    /** Spread multiplier (vanilla 1): better accuracy shrinks it. */
    public static float inaccuracy(ItemStack bow) {
        return Math.max(0F, 1 - string(bow).map(GearMaterial.BowString::accuracy).orElse(0F));
    }

    /** An arrow's base damage (vanilla 2), from its head. */
    public static float arrowDamage(ItemStack arrow) {
        return mat(arrow, PartType.Slot.HEAD).flatMap(GearMaterial::arrow).flatMap(GearMaterial.ArrowStats::head).orElse(ARROW_DAMAGE);
    }

    public static float arrowSpeed(ItemStack arrow) {
        return 1 + shaft(arrow).map(GearMaterial.Shaft::arrowSpeed).orElse(0F);
    }

    public static float arrowInaccuracy(ItemStack arrow) {
        return Math.max(0F, 1 - shaft(arrow).map(GearMaterial.Shaft::accuracy).orElse(0F));
    }

    /** Chance the arrow can be picked up again after it lands (vanilla 1). */
    public static float recovery(ItemStack arrow) {
        return Math.min(1F, Math.max(0F, 1 + shaft(arrow).map(GearMaterial.Shaft::recovery).orElse(0F)));
    }

    public static boolean isGearArrow(ItemStack s) {
        return GearStats.isGear(s) && GearStats.type(s) == GearType.ARROW;
    }

    public static ResourceLocation head(ItemStack s) {
        GearParts p = GearStats.parts(s);
        return p == null ? null : p.head();
    }

    private RangedStats() {}
}
