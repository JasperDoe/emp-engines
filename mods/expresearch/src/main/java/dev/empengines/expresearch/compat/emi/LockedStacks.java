package dev.empengines.expresearch.compat.emi;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.Set;

/** Item ids still locked behind research, as of EMI's last reload (it reloads on every research change). */
public final class LockedStacks {
    private static volatile Set<ResourceLocation> locked = Set.of();

    private LockedStacks() {}

    static void set(Set<ResourceLocation> ids) {
        locked = Set.copyOf(ids);
    }

    public static boolean isLocked(Item item) {
        Set<ResourceLocation> l = locked;
        return !l.isEmpty() && l.contains(BuiltInRegistries.ITEM.getKey(item));
    }
}
