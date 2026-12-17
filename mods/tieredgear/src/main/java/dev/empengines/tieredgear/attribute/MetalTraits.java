package dev.empengines.tieredgear.attribute;

import dev.empengines.tieredgear.Config;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.gear.GearAttributes;
import dev.empengines.tieredgear.gear.GearStats;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Traits of the Nether and End metals and bronze (slice 4). Values come from the attribute data; times and caps from
 * the server config (traits section).
 * <ul>
 * <li>Crushing: hits do more per armour point the target has; worn, an armoured attacker's hits do less.</li>
 * <li>Rending: hits take armour points off the target for a while (not stacking); worn, Keen and Rending don't
 * work on you.</li>
 * <li>Lofting: hits knock the target straight up, about the value in blocks, instead of back.</li>
 * <li>Drifting (armour): falling while sneaking is slowed by the value, and doesn't hurt.</li>
 * <li>Eclipse: hits do more at night or in the dark; worn, you take less in daylight. Both count everywhere outside
 * the Overworld, and on gear with Resonant.</li>
 * <li>Ringing: hits (or being hit, worn) ring out and make hostile mobs within the value in blocks glow.</li>
 * <li>Resonant: a stronger Precious (GearAttributes.value); conditions of the gear's other traits count as met.</li>
 * </ul>
 * Lofting, Crushing, Rending and Eclipse also work through arrows (the bow's or the arrow's, whichever is stronger).
 */
public final class MetalTraits {
    public static final ResourceLocation CRUSHING = TieredGear.id("crushing");
    public static final ResourceLocation RENDING = TieredGear.id("rending");
    public static final ResourceLocation LOFTING = TieredGear.id("lofting");
    public static final ResourceLocation DRIFTING = TieredGear.id("drifting");
    public static final ResourceLocation ECLIPSE = TieredGear.id("eclipse");
    public static final ResourceLocation RINGING = TieredGear.id("ringing");
    public static final ResourceLocation RESONANT = TieredGear.id("resonant");
    private static final ResourceLocation RENT = TieredGear.id("rending");

    private static final Map<UUID, Double> LOFT = new ConcurrentHashMap<>();
    private record Rent(ServerLevel level, UUID id, long until) {}
    private static final Map<UUID, Rent> RENT_UNTIL = new ConcurrentHashMap<>();

    /** Resonant on this gear: its other traits' conditions count as met. */
    public static boolean resonant(ItemStack s) {
        return GearStats.isGear(s) && GearAttributes.level(s, RESONANT) > 0;
    }

    private static double best(LivingEntity e, ResourceLocation id, boolean armour) {
        double v = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() != armour) continue;
            if (!armour && slot != EquipmentSlot.MAINHAND) continue;
            ItemStack s = e.getItemBySlot(slot);
            if (GearStats.isGear(s)) v = Math.max(v, GearAttributes.value(s, id));
        }
        return v;
    }

    private static boolean anyResonantArmour(LivingEntity e) {
        for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor() && resonant(e.getItemBySlot(slot))) return true;
        return false;
    }

    /** Night or dark where the target is, or anywhere outside the Overworld. */
    private static boolean dark(LivingEntity target) {
        Level l = target.level();
        if (l.dimension() != Level.OVERWORLD) return true;
        return l.isNight() || l.getMaxLocalRawBrightness(target.blockPosition()) <= Config.ECLIPSE_DARK_LIGHT.get();
    }

    private static boolean daylight(LivingEntity e) {
        Level l = e.level();
        return l.dimension() != Level.OVERWORLD || l.isDay();
    }

    /** Wears Rending: Keen and Rending don't work on it. */
    public static boolean rendProof(LivingEntity e) {
        return best(e, RENDING, true) > 0;
    }

    @SubscribeEvent
    public static void incoming(LivingIncomingDamageEvent e) {
        LivingEntity target = e.getEntity();
        if (!(target.level() instanceof ServerLevel sl)) return;
        float amount = e.getAmount();

        // the attacker's gear: a melee hit, or an arrow from a player
        ItemStack weapon = ItemStack.EMPTY;
        java.util.function.ToDoubleFunction<ResourceLocation> v = null;
        if (e.getSource().getEntity() instanceof Player p && e.getSource().getDirectEntity() == p && GearStats.isGear(p.getMainHandItem())) {
            weapon = p.getMainHandItem();
            ItemStack w = weapon;
            v = id -> GearAttributes.value(w, id);
        } else if (e.getSource().getDirectEntity() instanceof AbstractArrow arrow && e.getSource().getEntity() instanceof Player) {
            v = id -> AttributeEvents.shot(arrow, id);
            ItemStack bow = arrow.getWeaponItem();
            if (bow != null) weapon = bow;
        }
        if (v != null) {
            boolean res = resonant(weapon);
            double crush = v.applyAsDouble(CRUSHING);
            if (crush > 0) amount *= (float) (1 + crush * target.getArmorValue());
            double eclipse = v.applyAsDouble(ECLIPSE);
            if (eclipse > 0 && (res || dark(target))) amount *= (float) (1 + eclipse);
            double rend = v.applyAsDouble(RENDING);
            if (rend > 0 && !rendProof(target)) rend(sl, target, rend);
            double loft = v.applyAsDouble(LOFTING);
            if (loft > 0) LOFT.put(target.getUUID(), loft);
            if (e.getSource().getDirectEntity() instanceof Player p) {
                double ring = v.applyAsDouble(RINGING);
                if (ring > 0) ring(sl, p, target.position(), ring);
            }
        }

        // the target's armour
        if (e.getSource().getEntity() instanceof LivingEntity attacker && attacker != target) {
            double crush = best(target, CRUSHING, true);
            if (crush > 0 && e.getSource().getDirectEntity() == attacker)
                amount *= (float) (1 - Math.min(Config.CRUSHING_ARMOUR_CAP.get(), crush * attacker.getArmorValue()));
            double eclipse = best(target, ECLIPSE, true);
            if (eclipse > 0 && (daylight(target) || anyResonantArmour(target))) amount *= (float) (1 - eclipse);
            double ring = best(target, RINGING, true);
            if (ring > 0 && target instanceof Player tp) ring(sl, tp, target.position(), ring);
        }
        e.setAmount(amount);
    }

    private static void rend(ServerLevel sl, LivingEntity target, double points) {
        AttributeInstance armour = target.getAttribute(Attributes.ARMOR);
        if (armour == null) return;
        AttributeModifier old = armour.getModifier(RENT);
        if (old == null || -old.amount() < points)
            armour.addOrUpdateTransientModifier(new AttributeModifier(RENT, -points, AttributeModifier.Operation.ADD_VALUE));
        RENT_UNTIL.put(target.getUUID(), new Rent(sl, target.getUUID(), sl.getGameTime() + Config.RENDING_TICKS.get()));
    }

    private static void ring(ServerLevel sl, Player p, Vec3 at, double radius) {
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.7F, 1.2F);
        for (Mob m : sl.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(radius), m -> m instanceof Enemy && m.isAlive()))
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, Config.RINGING_GLOW_TICKS.get(), 0), p);
    }

    /** Lofting: the hit's knockback goes straight up instead. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void knockback(LivingKnockBackEvent e) {
        Double h = LOFT.remove(e.getEntity().getUUID());
        if (h == null || e.isCanceled()) return;
        e.setCanceled(true);
        LivingEntity t = e.getEntity();
        double kb = t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        double up = Math.sqrt(2 * 0.08 * h) * 1.1 * Math.max(0, 1 - kb);
        Vec3 m = t.getDeltaMovement();
        t.setDeltaMovement(m.x * 0.2, Math.max(m.y, up), m.z * 0.2);
        t.hasImpulse = true;
        t.hurtMarked = true;
    }

    /** Drifting: falling while sneaking is slowed, and the fall doesn't count. Runs on both sides (players move
     * themselves on the client). */
    @SubscribeEvent
    public static void drift(PlayerTickEvent.Post e) {
        Player p = e.getEntity();
        if (!p.isShiftKeyDown() || p.onGround() || p.getAbilities().flying || p.isInWater()) return;
        Vec3 m = p.getDeltaMovement();
        if (m.y >= 0) return;
        double v = best(p, DRIFTING, true);
        if (v <= 0) return;
        p.setDeltaMovement(m.x, m.y * (1 - v), m.z);
        p.resetFallDistance();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        for (Iterator<Rent> it = RENT_UNTIL.values().iterator(); it.hasNext(); ) {
            Rent r = it.next();
            if (r.level().getGameTime() < r.until()) continue;
            it.remove();
            if (r.level().getEntity(r.id()) instanceof LivingEntity le) {
                AttributeInstance armour = le.getAttribute(Attributes.ARMOR);
                if (armour != null) armour.removeModifier(RENT);
            }
        }
        if (LOFT.size() > 256) LOFT.clear();
    }

    private MetalTraits() {}
}
