package dev.empengines.tieredgear.convert;

import dev.empengines.tieredgear.Config;
import dev.empengines.tieredgear.data.Conversion;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.gear.GearParts;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Vanilla tools in a player's inventory (crafted, looted, traded or dropped by mobs) quietly become the matching
 * Tiered Gear, keeping enchantments, name, other mods' data and how worn they were. The mapping is datapack JSON.
 */
public final class VanillaConversion {
    /** Components worked out again from the parts rather than copied over. */
    private static final Set<DataComponentType<?>> RECOMPUTED = Set.of(DataComponents.MAX_DAMAGE, DataComponents.DAMAGE,
            DataComponents.TOOL, DataComponents.ATTRIBUTE_MODIFIERS,
            DataComponents.TRIM);   // armour trims come in a later slice: Tiered Gear armour has no trim textures yet

    public static ItemStack convert(ItemStack old, Conversion c) {
        GearType type = GearType.byId(c.gear());
        if (type == null || GearData.material(c.head()) == null) return null;
        ItemStack out = GearStats.build(type, new GearParts(c.head(), c.handle(), c.binding()));
        DataComponentPatch.Builder patch = DataComponentPatch.builder();
        for (var e : old.getComponentsPatch().entrySet()) {
            if (RECOMPUTED.contains(e.getKey())) continue;
            copy(patch, e.getKey(), e.getValue());
        }
        out.applyComponents(patch.build());
        GearStats.recalculate(out);
        if (old.isDamageableItem() && old.getMaxDamage() > 0 && old.getDamageValue() > 0) {
            double worn = (double) old.getDamageValue() / old.getMaxDamage();
            out.setDamageValue(Math.min(out.getMaxDamage() - 1, (int) Math.round(worn * out.getMaxDamage())));
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static <T> void copy(DataComponentPatch.Builder patch, DataComponentType<T> type, Optional<?> value) {
        if (value.isPresent()) patch.set(type, (T) value.get());
        else patch.remove(type);
    }

    private static Conversion find(ItemStack s) {
        if (s.isEmpty()) return null;
        for (Conversion c : GearData.conversions().values()) if (s.is(c.item())) return c;
        return null;
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % Config.CONVERT_INTERVAL.get() != 0) return;
        if (GearData.conversions().isEmpty()) return;
        for (NonNullList<ItemStack> list : List.of(p.getInventory().items, p.getInventory().armor, p.getInventory().offhand)) {
            for (int i = 0; i < list.size(); i++) {
                ItemStack s = list.get(i);
                if (unfitted(s)) GearStats.recalculate(s);
                Conversion c = find(s);
                if (c == null) continue;
                ItemStack out = convert(s, c);
                if (out != null) list.set(i, out);
            }
        }
    }

    /** Gear that has parts but no stats yet: made by a plain recipe that only sets the parts (wool lining pieces). */
    private static boolean unfitted(ItemStack s) {
        return GearStats.isGear(s) && s.getComponentsPatch().get(DataComponents.MAX_DAMAGE) == null;
    }

    @SubscribeEvent
    public static void crafted(net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemCraftedEvent e) {
        if (unfitted(e.getCrafting())) GearStats.recalculate(e.getCrafting());
    }

    /** Stats are stored on each stack; work them out again at login in case the datapack changed. */
    @SubscribeEvent
    public static void login(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        for (ItemStack s : p.getInventory().items) if (GearStats.isGear(s)) GearStats.recalculate(s);
        for (ItemStack s : p.getInventory().armor) if (GearStats.isGear(s)) GearStats.recalculate(s);
        for (ItemStack s : p.getInventory().offhand) if (GearStats.isGear(s)) GearStats.recalculate(s);
    }

    private VanillaConversion() {}
}
