package dev.empengines.tieredgear.compat;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Apotheosis gem sockets, through its {@code apotheosis:sockets} component (no Apotheosis classes needed). */
public final class ApothSockets {
    private static final ResourceLocation SOCKETS = ResourceLocation.fromNamespaceAndPath("apotheosis", "sockets");

    @SuppressWarnings("unchecked")
    private static DataComponentType<Integer> type() {
        DataComponentType<?> t = BuiltInRegistries.DATA_COMPONENT_TYPE.get(SOCKETS);
        return (DataComponentType<Integer>) t;
    }

    public static void add(ItemStack stack, int count) {
        DataComponentType<Integer> t = type();
        if (t == null || count <= 0) return;
        stack.set(t, stack.getOrDefault(t, 0) + count);
    }

    private ApothSockets() {}
}
