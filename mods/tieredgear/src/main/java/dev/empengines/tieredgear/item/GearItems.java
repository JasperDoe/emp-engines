package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.gear.GearAttributes;
import dev.empengines.tieredgear.gear.GearParts;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * What every Tiered Gear tool shares: gear never breaks away, it becomes unusable ("broken") one point short of its
 * max durability and is repaired at a Tinkering Table. Sacrificial saves it once before that.
 */
public final class GearItems {
    public static final ResourceLocation SACRIFICIAL = TieredGear.id("sacrificial");
    public static final ResourceLocation STURDY = TieredGear.id("sturdy");

    /** How much durability to actually take, after handling Sacrificial and breaking. */
    public static int damageItem(ItemStack stack, int amount, LivingEntity entity) {
        if (amount <= 0 || !GearStats.isGear(stack)) return amount;
        if (GearStats.broken(stack)) return 0;
        // Sturdy: each point of wear has this chance not to happen
        double sturdy = GearAttributes.value(stack, STURDY);
        if (sturdy > 0) {
            var rand = entity != null ? entity.getRandom() : net.minecraft.util.RandomSource.create();
            int kept = 0;
            for (int i = 0; i < amount; i++) if (rand.nextDouble() >= sturdy) kept++;
            amount = kept;
            if (amount <= 0) return 0;
        }
        int max = stack.getMaxDamage();
        int cur = stack.getDamageValue();
        if (cur + amount < max - 1) return amount;

        // About to break. A Sacrificial part corrodes instead, once.
        double saved = GearAttributes.value(stack, SACRIFICIAL);
        if (saved > 0 && !Boolean.TRUE.equals(stack.get(Registry.CORRODED.get()))) {
            stack.set(Registry.CORRODED.get(), true);
            stack.setDamageValue((int) Math.round(max * (1 - saved)));
            if (entity instanceof ServerPlayer p) {
                p.displayClientMessage(Component.translatable("message.tieredgear.sacrificial", stack.getHoverName()), true);
                p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.4F, 1.4F);
            }
            return 0;
        }

        stack.set(Registry.BROKEN.get(), true);
        GearStats.recalculate(stack);
        if (entity instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable("message.tieredgear.broke", stack.getHoverName()), true);
            p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.8F, 1.0F);
        }
        return Math.max(0, max - 1 - cur);
    }

    /**
     * "Iron Pickaxe", "Wooden Sword", "Iron Chestplate": the head (or plates) material's prefix and the gear name.
     * A lining piece worn alone has its own name per lining, "item.tieredgear.&lt;piece&gt;.lining.&lt;ns&gt;.&lt;material&gt;"
     * ("Leather Tunic", "Chainmail Helmet").
     */
    public static Component name(GearType type, ItemStack stack) {
        GearParts parts = GearStats.parts(stack);
        if (parts == null) return Component.translatable("item.tieredgear." + type.id());
        if (GearStats.liningOnly(stack)) {
            ResourceLocation m = parts.handle();   // gen.py writes a name for every lining and piece
            return Component.translatable("item.tieredgear." + type.id() + ".lining." + m.getNamespace() + "." + m.getPath());
        }
        return Component.translatable("item.tieredgear." + type.id() + ".named", GearMaterial.prefix(parts.head()));
    }

    private GearItems() {}
}
