package dev.empengines.tieredgear.client;

import dev.empengines.tieredgear.Config;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.AttributeDef;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.data.UpgradeDef;
import dev.empengines.tieredgear.gear.GearAttributes;
import dev.empengines.tieredgear.gear.GearParts;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.gear.PartType;
import dev.empengines.tieredgear.item.PartItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Tooltips stay vanilla. Gear only adds "Broken" and a "Hold Alt for details" hint; holding Alt shows the level,
 * each part's material and attributes (hidden until the team records the material in the Smithing Journal) and the
 * upgrades.
 */
@EventBusSubscriber(modid = TieredGear.MODID, value = Dist.CLIENT)
public final class GearTooltips {
    private static final String[] ROMAN = {"", "", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        List<Component> lines = e.getToolTip();
        if (lines.isEmpty()) return;
        // the ore challenges (metal/OreChallenges): items in the tags say what they do
        if (stack.is(dev.empengines.tieredgear.metal.OreChallenges.SEARING))
            lines.add(1, Component.translatable("tooltip.tieredgear.searing").withStyle(ChatFormatting.GOLD));
        if (stack.is(dev.empengines.tieredgear.metal.OreChallenges.LIFTING) || stack.is(dev.empengines.tieredgear.metal.OreChallenges.LIFTING_BLOCKS))
            lines.add(1, Component.translatable("tooltip.tieredgear.lifting").withStyle(ChatFormatting.AQUA));
        if (stack.getItem() instanceof PartItem) {
            partTooltip(stack, lines);
            return;
        }
        if (!GearStats.isGear(stack)) return;

        int at = 1;
        if (GearStats.broken(stack)) lines.add(at++, Component.translatable("tooltip.tieredgear.broken").withStyle(ChatFormatting.RED));
        if (!Screen.hasAltDown()) {
            if (Config.ALT_HINT.get()) lines.add(at, Component.translatable("tooltip.tieredgear.alt").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }

        List<Component> details = new ArrayList<>();
        GearType type = GearStats.type(stack);
        if (type == null || !type.isAmmo())
            details.add(Component.translatable("tooltip.tieredgear.level", GearStats.level(stack).level()).withStyle(ChatFormatting.GOLD));
        if (type != null && type.area() != GearType.Area.NONE) {
            details.add(Component.translatable("tooltip.tieredgear.area." + type.id()).withStyle(ChatFormatting.GRAY));
        }
        if (type == GearType.KNIFE) details.add(Component.translatable("tooltip.tieredgear.knife").withStyle(ChatFormatting.GRAY));
        rangedStats(stack, type, details);
        details.add(Component.empty());
        GearParts parts = GearStats.parts(stack);
        Map<ResourceLocation, Integer> levels = GearAttributes.of(stack);
        int attrLevel = 1 + GearStats.level(stack).attributeLevels();
        boolean unknown = false;
        for (PartType.Slot slot : lines(stack, type)) {
            ResourceLocation m = parts.get(slot);
            String label = type != null && type.isArmour() ? "tooltip.tieredgear.armour_part." + ARMOUR_LABEL[slot.ordinal()]
                    : type != null && type.isRanged() ? "tooltip.tieredgear.bow_part." + BOW_LABEL[slot.ordinal()]
                    : type != null && type.isAmmo() ? "tooltip.tieredgear.arrow_part." + ARROW_LABEL[slot.ordinal()]
                    : "tooltip.tieredgear.part." + slot.key();
            MutableComponent line = Component.translatable(label, GearMaterial.name(m)).withStyle(ChatFormatting.GRAY);
            line.append(" ").append(traits(m, levels, attrLevel));
            if (!ClientJournal.knows(m) && hasTraits(m)) unknown = true;
            details.add(line);
        }
        List<ResourceLocation> ups = GearStats.upgrades(stack);
        if (!ups.isEmpty()) {
            details.add(Component.empty());
            MutableComponent names = Component.empty();
            for (int i = 0; i < ups.size(); i++) {
                if (i > 0) names.append(", ");
                names.append(UpgradeDef.name(ups.get(i)));
            }
            details.add(Component.translatable("tooltip.tieredgear.upgrades", names).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (unknown) {
            details.add(Component.empty());
            details.add(Component.translatable("tooltip.tieredgear.unknown_hint").withStyle(ChatFormatting.DARK_AQUA));
        }
        lines.addAll(at, details);
    }

    /** Part names by slot (head, handle, binding) for armour, bows and crossbows, and arrows. */
    private static final String[] ARMOUR_LABEL = {"plates", "lining", "rivets"};
    private static final String[] BOW_LABEL = {"limbs", "bowstring", "grip"};
    private static final String[] ARROW_LABEL = {"head", "shaft", "fletching"};

    private static String num(double v) {
        return v == Math.rint(v) ? String.valueOf((int) v) : String.format(java.util.Locale.ROOT, "%.2f", v).replaceAll("0+$", "");
    }

    private static String pct(double v) {
        long p = Math.round(v * 100);
        return (p > 0 ? "+" : "") + p + "%";
    }

    /** Bows: draw power and time, and the bowstring's arrow speed and accuracy. Arrows: damage, speed, accuracy, recovery. */
    private static void rangedStats(ItemStack stack, GearType type, List<Component> out) {
        if (type == null || !(type.isRanged() || type.isAmmo())) return;
        java.util.function.BiConsumer<String, String> line = (key, value) ->
                out.add(Component.translatable("tooltip.tieredgear." + key, value).withStyle(ChatFormatting.GRAY));
        if (type.isRanged()) {
            line.accept("draw_power", num(Math.round(dev.empengines.tieredgear.gear.RangedStats.drawPower(stack) * 100) / 100.0));
            line.accept("draw_time", num(Math.round(dev.empengines.tieredgear.gear.RangedStats.drawSeconds(stack) * 100) / 100.0));
            double sp = dev.empengines.tieredgear.gear.RangedStats.stringSpeed(stack) - 1, acc = 1 - dev.empengines.tieredgear.gear.RangedStats.inaccuracy(stack);
            if (sp != 0) line.accept("arrow_speed", pct(sp));
            if (acc != 0) line.accept("accuracy", pct(acc));
        } else {
            line.accept("arrow_damage", num(dev.empengines.tieredgear.gear.RangedStats.arrowDamage(stack)));
            double sp = dev.empengines.tieredgear.gear.RangedStats.arrowSpeed(stack) - 1, acc = 1 - dev.empengines.tieredgear.gear.RangedStats.arrowInaccuracy(stack);
            if (sp != 0) line.accept("arrow_speed", pct(sp));
            if (acc != 0) line.accept("accuracy", pct(acc));
            line.accept("recovery", Math.round(dev.empengines.tieredgear.gear.RangedStats.recovery(stack) * 100) + "%");
        }
    }

    /** Which part lines to show, in order: tools head/handle/binding; armour plates/rivets/lining; a lining alone just the lining. */
    private static List<PartType.Slot> lines(ItemStack stack, GearType type) {
        if (type == null || !type.isArmour()) return List.of(PartType.Slot.values());
        if (GearStats.liningOnly(stack)) return List.of(PartType.Slot.HANDLE);
        return List.of(PartType.Slot.HEAD, PartType.Slot.BINDING, PartType.Slot.HANDLE);
    }

    private static boolean hasTraits(ResourceLocation material) {
        GearMaterial gm = GearData.material(material);
        return gm != null && !gm.attributes().isEmpty();
    }

    /** "[Magnetic II]", "[Sacrificial, Galvanising]" or "[trait unknown]". */
    private static Component traits(ResourceLocation material, Map<ResourceLocation, Integer> levels, int attrLevel) {
        GearMaterial gm = GearData.material(material);
        if (gm == null || gm.attributes().isEmpty()) return Component.empty();
        if (!ClientJournal.knows(material)) {
            return Component.literal("[").append(Component.translatable("tooltip.tieredgear.unknown")).append("]").withStyle(ChatFormatting.DARK_GRAY);
        }
        MutableComponent out = Component.literal("[");
        boolean first = true;
        for (ResourceLocation a : gm.attributes()) {
            if (!first) out.append(", ");
            first = false;
            out.append(AttributeDef.name(a));
            int l = levels.getOrDefault(a, GearData.attribute(a).downside() ? 1 : attrLevel);
            if (l >= 2 && l < ROMAN.length) out.append(" " + ROMAN[l]);
        }
        return out.append("]").withStyle(ChatFormatting.AQUA);
    }

    private static void partTooltip(ItemStack stack, List<Component> lines) {
        float wear = PartItem.wear(stack);
        if (wear >= 1) lines.add(1, Component.translatable("tooltip.tieredgear.broken").withStyle(ChatFormatting.RED));
        else if (wear > 0) lines.add(1, Component.translatable("tooltip.tieredgear.part_durability", Math.max(1, Math.round((1 - wear) * 100)) + "%").withStyle(ChatFormatting.GRAY));
        ResourceLocation m = PartItem.material(stack);
        if (m == null || !hasTraits(m)) return;
        lines.add(1, traits(m, Map.of(), 1));
    }

    private GearTooltips() {}
}
