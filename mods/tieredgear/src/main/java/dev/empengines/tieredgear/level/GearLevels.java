package dev.empengines.tieredgear.level;

import dev.empengines.tieredgear.Config;
import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.compat.ApothSockets;
import dev.empengines.tieredgear.compat.CreateCompat;
import dev.empengines.tieredgear.gear.GearAttributes;
import dev.empengines.tieredgear.gear.GearLevel;
import dev.empengines.tieredgear.gear.GearParts;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.gear.PartType;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.List;

/**
 * Gear levels. Tools gain XP from mining (more for ores), weapons from damage to monsters plus a kill bonus. The
 * rewards rotate: levels 1, 4 and 7 raise base stats, 2, 5 and 8 raise every attribute a level, 3, 6 and 9 add an
 * Apotheosis gem socket. The cap is 9 (config maxLevel); world tiers don't limit it.
 * Oxidising (copper) and Machined (brass) raise the XP gained.
 */
public final class GearLevels {
    private static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores"));
    public static final ResourceLocation OXIDISING = TieredGear.id("oxidising");
    public static final ResourceLocation MACHINED = TieredGear.id("machined");
    /** Game ticks for Oxidising to reach its full bonus (five in-game days). */
    private static final double OXIDISING_FULL = 24000 * 5;

    public static int xpForNext(int level) {
        double scale = Config.SERVER_SPEC.isLoaded() ? Config.XP_SCALE.get() : 1.0;
        return (int) Math.round(100 * Math.pow(level + 1, 1.5) * scale);
    }

    public static int cap() {
        return Config.MAX_LEVEL.get();
    }

    /** XP multiplier from Oxidising (time the copper parts have been fitted) and Machined (Deployers, machines). */
    private static double multiplier(ItemStack stack, ServerPlayer player) {
        double mult = 1;
        double ox = GearAttributes.value(stack, OXIDISING);
        if (ox > 0) {
            long now = player.level().getGameTime();
            List<Long> fitted = stack.getOrDefault(Registry.FITTED.get(), List.of());
            GearParts parts = GearStats.parts(stack);
            long oldest = now;
            if (parts != null) {
                for (PartType.Slot slot : PartType.Slot.values()) {
                    GearMaterial m = GearData.material(parts.get(slot));
                    if (m == null || !m.attributes().contains(OXIDISING)) continue;
                    long t = slot.ordinal() < fitted.size() ? fitted.get(slot.ordinal()) : now;
                    oldest = Math.min(oldest, t);
                }
            }
            mult += ox * Math.min(1.0, Math.max(0, now - oldest) / OXIDISING_FULL);
        }
        double machined = GearAttributes.value(stack, MACHINED);
        if (machined > 0 && (CreateCompat.isDeployer(player) || CreateCompat.nearRunningMachine(player))) mult += machined;
        return mult;
    }

    /** Adds XP, levelling the item up to the cap. */
    public static void addXp(ItemStack stack, double amount, ServerPlayer player) {
        if (amount <= 0 || !GearStats.isGear(stack) || GearStats.broken(stack)) return;
        GearType type = GearStats.type(stack);
        if (type != null && type.isAmmo()) return;   // arrows don't level
        amount *= multiplier(stack, player);
        int whole = (int) amount;
        if (player.getRandom().nextDouble() < amount - whole) whole++;
        if (whole <= 0) return;

        GearLevel old = GearStats.level(stack);
        int cap = cap();
        int level = old.level();
        long xp = (long) old.xp() + whole;
        while (level < cap && xp >= xpForNext(level)) {
            xp -= xpForNext(level);
            level++;
        }
        if (level >= cap) xp = Math.min(xp, xpForNext(level) - 1L);
        stack.set(Registry.LEVEL.get(), new GearLevel(level, (int) Math.min(Integer.MAX_VALUE, xp)));
        if (level > old.level()) levelledUp(stack, old.level(), level, player);
    }

    /** Sets the level directly (commands). */
    public static void setLevel(ItemStack stack, int level, ServerPlayer player) {
        int old = GearStats.level(stack).level();
        stack.set(Registry.LEVEL.get(), new GearLevel(level, 0));
        if (level > old) levelledUp(stack, old, level, player);
        else GearStats.recalculate(stack);
    }

    private static void levelledUp(ItemStack stack, int from, int to, ServerPlayer player) {
        int sockets = new GearLevel(to, 0).socketLevels() - new GearLevel(from, 0).socketLevels();
        if (sockets > 0) ApothSockets.add(stack, sockets);
        GearStats.recalculate(stack);
        if (player instanceof FakePlayer) return;
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
        player.displayClientMessage(Component.translatable("message.tieredgear.level_up", stack.getHoverName(), to), true);
    }

    public static final class Events {
        @SubscribeEvent(priority = EventPriority.LOW)
        public static void mined(BlockEvent.BreakEvent e) {
            if (e.isCanceled() || !(e.getPlayer() instanceof ServerPlayer p) || p.isCreative()) return;
            ItemStack tool = p.getMainHandItem();
            if (!GearStats.isGear(tool)) return;
            BlockState state = e.getState();
            if (state.getDestroySpeed(e.getLevel(), e.getPos()) <= 0 || !tool.isCorrectToolForDrops(state)) return;
            addXp(tool, state.is(ORES) ? Config.XP_ORE.get() : Config.XP_BLOCK.get(), p);
        }

        /** The stack that earns XP for a hit: for an arrow, the bow or crossbow in the shooter's hands (the arrow only
         * carries a copy of it); otherwise the weapon the hit was made with, or the main hand. */
        private static ItemStack weapon(net.minecraft.world.damagesource.DamageSource src, ServerPlayer p) {
            if (src.getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow) {
                for (ItemStack s : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) {
                    GearType t = GearStats.type(s);
                    if (t != null && t.isRanged()) return s;
                }
                return ItemStack.EMPTY;
            }
            ItemStack weapon = src.getWeaponItem();
            return weapon == null || weapon.isEmpty() ? p.getMainHandItem() : weapon;
        }

        @SubscribeEvent
        public static void damaged(LivingDamageEvent.Post e) {
            LivingEntity victim = e.getEntity();
            if (victim.level().isClientSide) return;
            float dealt = e.getNewDamage();
            if (victim instanceof Enemy && e.getSource().getEntity() instanceof ServerPlayer p && !p.isCreative() && dealt > 0) {
                addXp(weapon(e.getSource(), p), Math.min(dealt, 40f) * Config.XP_DAMAGE.get(), p);
            }
            if (victim instanceof ServerPlayer p && !p.isCreative() && e.getSource().getEntity() instanceof LivingEntity attacker && attacker != p) {
                float taken = Math.min(e.getOriginalDamage(), 40f);
                if (taken <= 0) return;
                for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    addXp(p.getItemBySlot(slot), Math.max(1f, taken * Config.XP_DAMAGE.get()), p);
                }
            }
        }

        @SubscribeEvent
        public static void killed(LivingDeathEvent e) {
            if (e.getEntity() instanceof Enemy && e.getSource().getEntity() instanceof ServerPlayer p && !p.isCreative()) {
                addXp(weapon(e.getSource(), p), Math.min(e.getEntity().getMaxHealth() / 2f, 50f), p);
            }
        }
    }

    private GearLevels() {}
}
