package dev.empengines.tieredgear.metal;

import dev.empengines.tieredgear.Config;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.attribute.AttributeEvents;
import dev.empengines.tieredgear.gear.GearAttributes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The new ores make the trip to get them harder. Items in {@code #tieredgear:searing} (raw cinder iron) set you on fire
 * when you pick them up, unless your gear is Flame-resistant (a wool lining). Items in {@code #tieredgear:lifting}
 * (azure) make you levitate while they're in your inventory: each config azurePerLevel adds a level, up to
 * azureMaxLevel; {@code #tieredgear:lifting_blocks} count as azureBlockWeight each. Heavy gear (lead) cancels a level
 * per Heavy level. Items inside a container item (a shulker box, a backpack) don't count. Each warns once per player.
 */
public final class OreChallenges {
    public static final TagKey<Item> SEARING = TagKey.create(Registries.ITEM, TieredGear.id("searing"));
    public static final TagKey<Item> LIFTING = TagKey.create(Registries.ITEM, TieredGear.id("lifting"));
    public static final TagKey<Item> LIFTING_BLOCKS = TagKey.create(Registries.ITEM, TieredGear.id("lifting_blocks"));
    private static final String TOLD = "tieredgear:ore_told";

    @SubscribeEvent
    public static void pickup(ItemEntityPickupEvent.Post e) {
        Player p = e.getPlayer();
        if (p.level().isClientSide || p.isCreative() || p.isSpectator()) return;
        if (!e.getOriginalStack().is(SEARING) || e.getCurrentStack().getCount() >= e.getOriginalStack().getCount()) return;
        if (GearAttributes.held(p, AttributeEvents.FLAME_RESISTANT) > 0 || p.fireImmune()) return;
        p.igniteForSeconds(Config.CINDER_BURN_SECONDS.get().floatValue());
        tellOnce(p, "seared");
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || p.isCreative() || p.isSpectator()) return;
        int count = 0;
        for (ItemStack s : p.getInventory().items) count += weight(s);
        for (ItemStack s : p.getInventory().offhand) count += weight(s);
        if (count == 0) return;
        int level = Math.min(Config.AZURE_MAX_LEVEL.get(), count / Config.AZURE_PER_LEVEL.get());
        level -= GearAttributes.held(p, AttributeEvents.HEAVY);
        if (level <= 0) return;
        p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, level - 1, true, true));
        tellOnce(p, "lifted");
    }

    private static int weight(ItemStack s) {
        if (s.is(LIFTING_BLOCKS)) return s.getCount() * Config.AZURE_BLOCK_WEIGHT.get();
        return s.is(LIFTING) ? s.getCount() : 0;
    }

    private static void tellOnce(Player p, String what) {
        CompoundTag keep = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag told = keep.getCompound(TOLD);
        if (told.getBoolean(what)) return;
        told.putBoolean(what, true);
        keep.put(TOLD, told);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
        p.sendSystemMessage(Component.translatable("message.tieredgear.ore." + what));
    }

    private OreChallenges() {}
}
