package dev.empengines.engines.compat;

import dev.empengines.engines.EmpyreanEngines;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Soulbound items worn in Accessories or Curios slots stay with the player. YAGM puts everything in those slots into
 * the grave without checking Soulbound (it only checks the main inventory), so here, before YAGM runs (it listens at
 * the lowest priority), any item there with an enchantment in #c:soulbound is taken out of its slot and kept in the
 * player's persisted data, then put back in the same slot on respawn (or in the inventory if that slot is gone).
 */
@EventBusSubscriber(modid = EmpyreanEngines.MODID)
public final class SoulboundSlots {
    private static final TagKey<Enchantment> SOULBOUND = TagKey.create(Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath("c", "soulbound"));
    private static final String KEY = "emp_engines_soulbound_slots";

    private SoulboundSlots() {}

    static boolean soulbound(ItemStack stack) {
        return !stack.isEmpty() && stack.getEnchantments().keySet().stream().anyMatch(e -> e.is(SOULBOUND));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.isCanceled()) return;
        if (player.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY)) return;
        ListTag kept = new ListTag();
        if (ModList.get().isLoaded("accessories")) AccessoriesSlots.take(player, kept);
        if (ModList.get().isLoaded("curios")) CuriosSlots.take(player, kept);
        if (kept.isEmpty()) return;
        CompoundTag persisted = persisted(player);
        ListTag all = persisted.getList(KEY, Tag.TAG_COMPOUND);
        all.addAll(kept);
        persisted.put(KEY, all);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag persisted = persisted(player);
        if (!persisted.contains(KEY)) return;
        ListTag all = persisted.getList(KEY, Tag.TAG_COMPOUND);
        persisted.remove(KEY);
        for (int i = 0; i < all.size(); i++) {
            CompoundTag entry = all.getCompound(i);
            ItemStack stack = ItemStack.parseOptional(player.registryAccess(), entry.getCompound("item"));
            if (stack.isEmpty()) continue;
            String mod = entry.getString("mod");
            boolean placed = switch (mod) {
                case "accessories" -> ModList.get().isLoaded("accessories") && AccessoriesSlots.put(player, entry, stack);
                case "curios" -> ModList.get().isLoaded("curios") && CuriosSlots.put(player, entry, stack);
                default -> false;
            };
            if (!placed && !player.getInventory().add(stack)) player.drop(stack, false);
        }
    }

    static CompoundTag persisted(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG)) data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }

    static CompoundTag entry(ServerPlayer player, String mod, String slot, int index, boolean cosmetic, ItemStack stack) {
        CompoundTag e = new CompoundTag();
        e.putString("mod", mod);
        e.putString("slot", slot);
        e.putInt("index", index);
        e.putBoolean("cosmetic", cosmetic);
        e.put("item", stack.save(player.registryAccess()));
        return e;
    }

    /** Accessories (wispforest) slots; only loaded when the mod is. */
    static final class AccessoriesSlots {
        static void take(ServerPlayer player, ListTag kept) {
            var cap = io.wispforest.accessories.api.AccessoriesCapability.get(player);
            if (cap == null) return;
            cap.getContainers().forEach((name, container) -> {
                for (int pass = 0; pass < 2; pass++) {
                    boolean cosmetic = pass == 1;
                    var inv = cosmetic ? container.getCosmeticAccessories() : container.getAccessories();
                    for (int i = 0; i < inv.getContainerSize(); i++) {
                        ItemStack stack = inv.getItem(i);
                        if (!soulbound(stack)) continue;
                        kept.add(entry(player, "accessories", name, i, cosmetic, stack));
                        inv.setItem(i, ItemStack.EMPTY);
                    }
                }
                container.markChanged();
            });
        }

        static boolean put(ServerPlayer player, CompoundTag entry, ItemStack stack) {
            var cap = io.wispforest.accessories.api.AccessoriesCapability.get(player);
            if (cap == null) return false;
            var container = cap.getContainers().get(entry.getString("slot"));
            if (container == null) return false;
            var inv = entry.getBoolean("cosmetic") ? container.getCosmeticAccessories() : container.getAccessories();
            int i = entry.getInt("index");
            if (i >= inv.getContainerSize() || !inv.getItem(i).isEmpty()) return false;
            inv.setItem(i, stack);
            container.markChanged();
            return true;
        }
    }

    /** Curios slots; only loaded when the mod is. */
    static final class CuriosSlots {
        static void take(ServerPlayer player, ListTag kept) {
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).ifPresent(handler ->
                    handler.getCurios().forEach((name, stacks) -> {
                        for (int pass = 0; pass < 2; pass++) {
                            boolean cosmetic = pass == 1;
                            var inv = cosmetic ? stacks.getCosmeticStacks() : stacks.getStacks();
                            for (int i = 0; i < inv.getSlots(); i++) {
                                ItemStack stack = inv.getStackInSlot(i);
                                if (!soulbound(stack)) continue;
                                kept.add(entry(player, "curios", name, i, cosmetic, stack.copy()));
                                inv.setStackInSlot(i, ItemStack.EMPTY);
                            }
                        }
                    }));
        }

        static boolean put(ServerPlayer player, CompoundTag entry, ItemStack stack) {
            return top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).map(handler -> {
                var stacks = handler.getCurios().get(entry.getString("slot"));
                if (stacks == null) return false;
                var inv = entry.getBoolean("cosmetic") ? stacks.getCosmeticStacks() : stacks.getStacks();
                int i = entry.getInt("index");
                if (i >= inv.getSlots() || !inv.getStackInSlot(i).isEmpty()) return false;
                inv.setStackInSlot(i, stack);
                return true;
            }).orElse(false);
        }
    }
}
