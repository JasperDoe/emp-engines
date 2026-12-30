package dev.empengines.tieredgear.attribute;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.empengines.tieredgear.gear.GearAttributes;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/** Gilded from level II: a piglin bartering near someone who holds or wears it sometimes (the value) rolls twice. */
public final class GildedBarter extends LootModifier {
    public static final MapCodec<GildedBarter> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, GildedBarter::new));
    private static final double RANGE = 8;

    public GildedBarter(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    @SuppressWarnings("deprecation")   // the raw roll skips global loot modifiers, so this one doesn't run on its own extra roll
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        Entity piglin = ctx.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (piglin == null) return loot;
        double chance = 0;
        for (Player p : ctx.getLevel().players())
            if (p.distanceToSqr(piglin) <= RANGE * RANGE) chance = Math.max(chance, GearAttributes.heldValue(p, AttributeEvents.GILDED));
        if (chance > 0 && ctx.getRandom().nextDouble() < chance)
            ctx.getLevel().getServer().reloadableRegistries().getLootTable(BuiltInLootTables.PIGLIN_BARTERING).getRandomItemsRaw(ctx, loot::add);
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
