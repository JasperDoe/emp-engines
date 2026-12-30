package dev.empengines.tieredgear.attribute;

import dev.empengines.tieredgear.Config;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.gear.GearAttributes;
import dev.empengines.tieredgear.gear.GearStats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What each attribute does. The numbers come from the attribute JSON ({@link GearAttributes#value}); an attribute
 * on a weapon works from the main hand, one that protects or helps the player works from any hand or armour slot.
 */
public final class AttributeEvents {
    // materials
    public static final ResourceLocation BUOYANT = TieredGear.id("buoyant");
    public static final ResourceLocation CRUMBLING = TieredGear.id("crumbling");
    public static final ResourceLocation CONDUCTIVE = TieredGear.id("conductive");
    public static final ResourceLocation MAGNETIC = TieredGear.id("magnetic");
    public static final ResourceLocation GILDED = TieredGear.id("gilded");
    public static final ResourceLocation PERFECT = TieredGear.id("perfect");
    public static final ResourceLocation HARDENED = TieredGear.id("hardened");
    public static final ResourceLocation KEEN = TieredGear.id("keen");
    public static final ResourceLocation MOLTEN = TieredGear.id("molten");
    public static final ResourceLocation NON_SPARKING = TieredGear.id("non_sparking");
    public static final ResourceLocation STEADFAST = TieredGear.id("steadfast");
    public static final ResourceLocation SPLINTERING = TieredGear.id("splintering");
    public static final ResourceLocation SEARING = TieredGear.id("searing");
    public static final ResourceLocation KINDLING = TieredGear.id("kindling");
    public static final ResourceLocation DEFLECTING = TieredGear.id("deflecting");
    public static final ResourceLocation OVERGROWN = TieredGear.id("overgrown");
    public static final ResourceLocation INSULATED = TieredGear.id("insulated");
    public static final ResourceLocation MUFFLED = TieredGear.id("muffled");
    public static final ResourceLocation CUT_PROOF = TieredGear.id("cut_proof");
    public static final ResourceLocation JINGLING = TieredGear.id("jingling");
    public static final ResourceLocation HEAVY = TieredGear.id("heavy");
    public static final ResourceLocation QUIET = TieredGear.id("quiet");
    public static final ResourceLocation NIMBLE = TieredGear.id("nimble");
    public static final ResourceLocation JAGGED = TieredGear.id("jagged");
    public static final ResourceLocation STRIKING = TieredGear.id("striking");
    public static final ResourceLocation STEADY = TieredGear.id("steady");
    public static final ResourceLocation STATIC = TieredGear.id("static");
    public static final ResourceLocation STURDY = TieredGear.id("sturdy");
    public static final ResourceLocation FLAME_RESISTANT = TieredGear.id("flame_resistant");
    private static final ResourceLocation HEAVY_GRAVITY = TieredGear.id("heavy_gravity");
    /** Static: ticks of sprinting built up (persistent data), full at the configured charge time. */
    public static final String STATIC_KEY = "tieredgear:static_charge";
    // upgrades
    public static final ResourceLocation STARBORN = TieredGear.id("starborn");
    public static final ResourceLocation BLESSED = TieredGear.id("blessed");
    public static final ResourceLocation LAST_STAND = TieredGear.id("last_stand");
    public static final ResourceLocation ECHOING = TieredGear.id("echoing");
    public static final ResourceLocation LINGERING = TieredGear.id("lingering");
    public static final ResourceLocation SHOCKWAVE = TieredGear.id("shockwave");
    public static final ResourceLocation WITHERING = TieredGear.id("withering");
    public static final ResourceLocation TIDAL = TieredGear.id("tidal");

    private static final ResourceLocation CRUMBLING_SPEED = TieredGear.id("crumbling_speed");
    private static final String LAST_STAND_KEY = "tieredgear.last_stand";
    /** Share of durability left below which Crumbling kicks in. */
    private static final double CRUMBLING_BELOW = 0.25;

    private static final Map<UUID, Boolean> FULL_CHARGE = new ConcurrentHashMap<>();
    /** The entity a player last attacked directly, and when: hits on anything else that tick are sweeps. */
    private static final Map<UUID, long[]> LAST_TARGET = new ConcurrentHashMap<>();
    private static final Map<UUID, int[]> SEARING_CHAIN = new ConcurrentHashMap<>(); // target id, hits, tick of last hit
    private static final Map<UUID, Integer> ECHO_COUNT = new ConcurrentHashMap<>();
    /** Entities a player muffled to level II hit, and when: that hit makes no vibration. */
    private static final Map<UUID, Long> MUFFLED_HITS = new ConcurrentHashMap<>();
    /** Burning mobs whose next hit on Molten armour misses, and until when. */
    private static final Map<UUID, Long> MOLTEN_MISS = new ConcurrentHashMap<>();
    /** A little over a mob's second between swings, so exactly one is lost. */
    private static final int MOLTEN_MISS_TICKS = 30;
    /** Chance of that miss, per point of Molten's value (25% at level I). */
    private static final double MOLTEN_MISS_CHANCE = 2.5;
    private static final List<Zone> ZONES = new ArrayList<>();

    private record Zone(ServerLevel level, Vec3 pos, UUID owner, int[] ticksLeft, float damage) {}

    private static double weapon(Player p, ResourceLocation id) {
        ItemStack s = p.getMainHandItem();
        return GearStats.isGear(s) ? GearAttributes.value(s, id) : 0;
    }

    /** Highest level of an attribute on the armour an entity wears (hands don't count). */
    private static int worn(LivingEntity e, ResourceLocation id) {
        int best = 0;
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            if (!slot.isArmor()) continue;
            ItemStack s = e.getItemBySlot(slot);
            if (GearStats.isGear(s)) best = Math.max(best, GearAttributes.level(s, id));
        }
        return best;
    }

    /** Strongest value of an attribute on the armour an entity wears (Precious counted per piece). */
    private static double wornValue(LivingEntity e, ResourceLocation id) {
        double best = 0;
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            if (!slot.isArmor()) continue;
            ItemStack s = e.getItemBySlot(slot);
            if (GearStats.isGear(s)) best = Math.max(best, GearAttributes.value(s, id));
        }
        return best;
    }

    /** Jingling worn, unless Galvanising on any worn piece cancels it. */
    private static boolean jingles(LivingEntity e) {
        return worn(e, JINGLING) > 0 && worn(e, GearAttributes.GALVANISING) <= 0;
    }

    /** Strongest value of an attribute on the gear in an entity's hands. */
    private static double inHandValue(LivingEntity e, ResourceLocation id) {
        double best = 0;
        for (ItemStack s : new ItemStack[]{e.getMainHandItem(), e.getOffhandItem()})
            if (GearStats.isGear(s)) best = Math.max(best, GearAttributes.value(s, id));
        return best;
    }

    /** Highest level of an attribute on the gear in an entity's hands. */
    private static int inHand(LivingEntity e, ResourceLocation id) {
        int best = 0;
        for (ItemStack s : new ItemStack[]{e.getMainHandItem(), e.getOffhandItem()}) {
            if (GearStats.isGear(s)) best = Math.max(best, GearAttributes.level(s, id));
        }
        return best;
    }

    private static boolean lowDurability(ItemStack stack) {
        return stack.isDamageableItem() && stack.getMaxDamage() > 0
                && (stack.getMaxDamage() - stack.getDamageValue()) < stack.getMaxDamage() * CRUMBLING_BELOW;
    }

    // ---- Crumbling: faster as it wears down ----------------------------------------------------------------------

    @SubscribeEvent
    public static void modifiers(ItemAttributeModifierEvent e) {
        ItemStack s = e.getItemStack();
        if (!GearStats.isGear(s)) return;
        // Heavy: you fall and sink faster while holding or wearing it. One id, so several heavy items don't add up.
        if (GearAttributes.value(s, HEAVY) > 0) {
            EquipmentSlotGroup group = s.getItem() instanceof net.minecraft.world.item.ArmorItem a
                    ? EquipmentSlotGroup.bySlot(a.getEquipmentSlot()) : EquipmentSlotGroup.MAINHAND;
            e.addModifier(Attributes.GRAVITY, new AttributeModifier(HEAVY_GRAVITY, Config.HEAVY_GRAVITY.get(),
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), group);
        }
        if (!lowDurability(s) && !MetalTraits.resonant(s)) return;
        double v = GearAttributes.value(s, CRUMBLING);
        if (v > 0) e.addModifier(Attributes.ATTACK_SPEED,
                new AttributeModifier(CRUMBLING_SPEED, v, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.MAINHAND);
    }

    @SubscribeEvent
    public static void breakSpeed(PlayerEvent.BreakSpeed e) {
        ItemStack s = e.getEntity().getMainHandItem();
        if (!GearStats.isGear(s) || !lowDurability(s) && !MetalTraits.resonant(s)) return;
        double v = GearAttributes.value(s, CRUMBLING);
        if (v > 0) e.setNewSpeed((float) (e.getNewSpeed() * (1 + v)));
    }

    // ---- melee ---------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void attackStart(AttackEntityEvent e) {
        FULL_CHARGE.put(e.getEntity().getUUID(), e.getEntity().getAttackStrengthScale(0.5F) >= 0.95F);
        LAST_TARGET.put(e.getEntity().getUUID(), new long[]{e.getTarget().getId(), e.getEntity().level().getGameTime()});
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void incoming(LivingIncomingDamageEvent e) {
        LivingEntity target = e.getEntity();
        if (target.level().isClientSide) return;

        // Molten armour: a burning mob that hit you sometimes misses its next hit
        double moltenWorn = wornValue(target, MOLTEN);
        Mob burner = moltenWorn > 0 && e.getSource().getEntity() instanceof Mob m && e.getSource().getDirectEntity() == m ? m : null;
        if (burner != null) {
            long now = target.level().getGameTime();
            Long until = MOLTEN_MISS.remove(burner.getUUID());
            if (until != null && now < until) {
                e.setCanceled(true);
                return;
            }
            if (burner.isOnFire() && target.getRandom().nextDouble() < moltenWorn * MOLTEN_MISS_CHANCE) {
                if (MOLTEN_MISS.size() > 256) MOLTEN_MISS.clear();
                MOLTEN_MISS.put(burner.getUUID(), now + MOLTEN_MISS_TICKS);
            }
        }
        // Muffled at level II: your melee hits make no vibration
        if (e.getSource().getEntity() instanceof Player p && e.getSource().getDirectEntity() == p && worn(p, MUFFLED) >= 2) {
            if (MUFFLED_HITS.size() > 256) MUFFLED_HITS.clear();
            MUFFLED_HITS.put(target.getUUID(), target.level().getGameTime());
        }

        // Melee hits by a player with Tiered Gear in hand
        if (e.getSource().getEntity() instanceof Player p && e.getSource().getDirectEntity() == p && GearStats.isGear(p.getMainHandItem())) {
            float amount = e.getAmount();
            boolean full = FULL_CHARGE.getOrDefault(p.getUUID(), false);
            boolean res = MetalTraits.resonant(p.getMainHandItem());   // Resonant: conditions count as met

            double perfect = weapon(p, PERFECT);
            if (perfect > 0 && (full || res)) amount *= (float) (1 + perfect);
            double molten = weapon(p, MOLTEN);
            if (molten > 0 && (res || target.isOnFire())) amount *= (float) (1 + molten);
            double splinter = weapon(p, SPLINTERING);
            if (splinter > 0 && (res || target.getArmorValue() == 0)) amount *= (float) (1 + splinter);
            double tidal = weapon(p, TIDAL);
            if (tidal > 0 && (res || p.isInWaterOrRain())) amount *= (float) (1 + tidal);

            double echo = weapon(p, ECHOING);
            if (echo > 0) {
                int n = ECHO_COUNT.merge(p.getUUID(), 1, Integer::sum);
                if (n >= 5) {
                    ECHO_COUNT.put(p.getUUID(), 0);
                    amount *= (float) (1 + echo);
                }
            }

            double searing = weapon(p, SEARING);
            if (searing > 0) {
                int tick = p.tickCount;
                int[] chain = SEARING_CHAIN.get(p.getUUID());
                if (chain == null || chain[0] != target.getId() || tick - chain[2] > 60) chain = new int[]{target.getId(), 0, tick};
                chain[1]++;
                chain[2] = tick;
                SEARING_CHAIN.put(p.getUUID(), chain);
                if (chain[1] > 1) amount += (float) (searing * Math.min(chain[1] - 1, 3));
            }

            double keen = weapon(p, KEEN);
            if (keen > 0 && !MetalTraits.rendProof(target)) e.addReductionModifier(net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.ARMOR,
                    (container, reduction) -> (float) (reduction * (1 - keen)));

            e.setAmount(amount);

            if (weapon(p, NON_SPARKING) > 0 && target instanceof Creeper c) c.setSwellDir(-1);

            double wither = weapon(p, WITHERING);
            if (wither > 0) target.addEffect(new MobEffectInstance(MobEffects.WITHER, (int) (wither * 20), 0), p);

            double blessed = weapon(p, BLESSED);
            if (blessed > 0 && p.getRandom().nextDouble() < blessed) {
                List<Holder<MobEffect>> buffs = List.of(MobEffects.MOVEMENT_SPEED, MobEffects.DAMAGE_BOOST, MobEffects.REGENERATION, MobEffects.ABSORPTION, MobEffects.DIG_SPEED);
                p.addEffect(new MobEffectInstance(buffs.get(p.getRandom().nextInt(buffs.size())), 100, 0));
            }

            double stat = weapon(p, STATIC);
            if (stat > 0 && staticFull(p) && target.level() instanceof ServerLevel sl) {
                p.getPersistentData().putInt(STATIC_KEY, 0);
                shockChain(sl, p, target, (float) stat);
            }

            double shock = weapon(p, SHOCKWAVE);
            if (shock > 0 && p.fallDistance > 1.5F && target.level() instanceof ServerLevel sl) {
                float splash = amount * (float) shock;
                for (LivingEntity near : sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3),
                        le -> le != target && le != p && le instanceof Enemy)) {
                    near.hurt(sl.damageSources().playerAttack(p), splash);
                }
                sl.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY(), target.getZ(), 1, 0, 0, 0, 0);
            }
        }

        // Arrow hits by a player: the bow's traits and the arrow's own (the stronger of the two counts)
        if (e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow
                && e.getSource().getEntity() instanceof Player p) {
            float amount = e.getAmount();
            ItemStack bowUsed = arrow.getWeaponItem();
            boolean res = bowUsed != null && MetalTraits.resonant(bowUsed);
            boolean crit = arrow.isCritArrow() || res;
            double perfect = shot(arrow, PERFECT);
            if (perfect > 0 && crit) amount *= (float) (1 + perfect);
            double heavy = shot(arrow, HEAVY);
            if (heavy > 0 && crit) amount *= (float) (1 + heavy);
            double molten = shot(arrow, MOLTEN);
            if (molten > 0 && (res || target.isOnFire())) amount *= (float) (1 + molten);
            double splinter = shot(arrow, SPLINTERING);
            if (splinter > 0 && (res || target.getArmorValue() == 0)) amount *= (float) (1 + splinter);
            double jagged = shot(arrow, JAGGED);
            if (jagged > 0 && (res || target.getHealth() < target.getMaxHealth() / 2)) amount *= (float) (1 + jagged);
            double keen = shot(arrow, KEEN);
            if (keen > 0 && !MetalTraits.rendProof(target)) e.addReductionModifier(net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.ARMOR,
                    (container, reduction) -> (float) (reduction * (1 - keen)));
            e.setAmount(amount);
            double stat = shot(arrow, STATIC);
            if (stat > 0 && staticFull(p) && target.level() instanceof ServerLevel sl) {
                p.getPersistentData().putInt(STATIC_KEY, 0);
                shockChain(sl, p, target, (float) stat);
            }
        }

        // Armour worn by the one being hit
        if (worn(target, CUT_PROOF) > 0 && (e.getSource().is(net.minecraft.world.damagesource.DamageTypes.CACTUS)
                || e.getSource().is(net.minecraft.world.damagesource.DamageTypes.SWEET_BERRY_BUSH) || isSweep(e, target))) {
            e.setCanceled(true);
            return;
        }
        if (e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) && worn(target, NON_SPARKING) > 0) {
            e.setAmount((float) (e.getAmount() * (1 - Config.NON_SPARKING_EXPLOSION.get())));
        }
        // Static armour: a full charge goes into the next mob that hits you
        if (target instanceof Player tp && e.getSource().getEntity() instanceof LivingEntity attacker && attacker != tp
                && e.getSource().getDirectEntity() == attacker && staticFull(tp) && tp.level() instanceof ServerLevel sl) {
            double v = wornValue(tp, STATIC);
            if (v > 0) {
                tp.getPersistentData().putInt(STATIC_KEY, 0);
                shock(sl, tp, attacker, (float) v);
            }
        }
        if (moltenWorn > 0 && e.getSource().getEntity() instanceof LivingEntity attacker && e.getSource().getDirectEntity() == attacker) {
            attacker.igniteForSeconds((float) (moltenWorn * Config.MOLTEN_FIRE_SECONDS.get()));
        }
    }

    /** Hardened armour: an explosion or fire takes one durability from it, however strong it is. */
    @SubscribeEvent
    public static void armourWear(net.neoforged.neoforge.event.entity.living.ArmorHurtEvent e) {
        if (!e.getDamageSource().is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) && !e.getDamageSource().is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) return;
        for (var slot : e.getArmorMap().keySet()) {
            ItemStack s = e.getArmorItemStack(slot);
            if (GearStats.isGear(s) && GearAttributes.level(s, HARDENED) > 0) e.setNewDamage(slot, Math.min(1F, e.getNewDamage(slot)));
        }
    }

    /** Non-sparking armour: a creeper's fuse burns at half speed while someone wearing it is near. */
    @SubscribeEvent
    public static void creeperFuse(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre e) {
        if (!(e.getEntity() instanceof Creeper c) || c.level().isClientSide || c.getSwellDir() <= 0 || c.isIgnited() || c.tickCount % 2 != 0) return;
        for (Player p : c.level().players()) {
            if (p.distanceToSqr(c) <= 64 && worn(p, NON_SPARKING) > 0) {
                c.setSwellDir(0);   // no fuse this tick; its goal lights it again
                return;
            }
        }
    }

    // ---- bows and arrows -------------------------------------------------------------------------------------------

    /** An attribute on a shot: the stronger of the bow that fired it and the arrow itself. */
    public static double shot(net.minecraft.world.entity.projectile.AbstractArrow arrow, ResourceLocation id) {
        double v = 0;
        ItemStack bow = arrow.getWeaponItem();
        if (bow != null && GearStats.isGear(bow)) v = GearAttributes.value(bow, id);
        ItemStack ammo = arrow.getPickupItemStackOrigin();
        if (GearStats.isGear(ammo)) v = Math.max(v, GearAttributes.value(ammo, id));
        return v;
    }

    private static final String ARROW_SET = "tieredgear:arrow_set";

    /** A Tiered Gear arrow entering the world (fired by anything) once: its shaft's speed, and its recovery chance. */
    @SubscribeEvent
    public static void arrowJoins(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide || e.loadedFromDisk() || !(e.getEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow)) return;
        ItemStack ammo = arrow.getPickupItemStackOrigin();
        if (!dev.empengines.tieredgear.gear.RangedStats.isGearArrow(ammo) || arrow.getPersistentData().getBoolean(ARROW_SET)) return;
        arrow.getPersistentData().putBoolean(ARROW_SET, true);
        arrow.setDeltaMovement(arrow.getDeltaMovement().scale(dev.empengines.tieredgear.gear.RangedStats.arrowSpeed(ammo)));
        if (arrow.pickup == net.minecraft.world.entity.projectile.AbstractArrow.Pickup.ALLOWED
                && arrow.getRandom().nextFloat() >= dev.empengines.tieredgear.gear.RangedStats.recovery(ammo))
            arrow.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
    }

    /** Magnetic on the bow or arrow: drops from a mob the shot kills fly to the shooter. */
    @SubscribeEvent
    public static void shotDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow)
                || !(e.getSource().getEntity() instanceof Player p) || shot(arrow, MAGNETIC) <= 0) return;
        for (ItemEntity item : e.getDrops()) {
            item.setPos(p.getX(), p.getY() + 0.5, p.getZ());
            item.setNoPickUpDelay();
        }
    }

    /** Striking: an arrow that hits a campfire or candle lights it, and lights TNT. */
    @SubscribeEvent
    public static void strike(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) || arrow.level().isClientSide
                || !(e.getRayTraceResult() instanceof net.minecraft.world.phys.BlockHitResult hit) || shot(arrow, STRIKING) <= 0) return;
        var level = arrow.level();
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if ((CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state))) {
            level.setBlock(pos, state.setValue(BlockStateProperties.LIT, true), 11);
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1F, 1F);
        } else if (state.getBlock() instanceof net.minecraft.world.level.block.TntBlock) {
            state.onCaughtFire(level, pos, hit.getDirection(), arrow.getOwner() instanceof LivingEntity le ? le : null);
            level.removeBlock(pos, false);
        }
    }

    /** Steady: arrows keep more of their speed underwater (vanilla keeps 60% a tick). */
    @SubscribeEvent
    public static void arrowTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow) || !arrow.isInWater()
                || arrow.getDeltaMovement().lengthSqr() < 1.0E-4) return;
        ItemStack ammo = arrow.getPickupItemStackOrigin();
        if (!GearStats.isGear(ammo)) return;
        double v = GearAttributes.value(ammo, STEADY);
        if (v > 0) arrow.setDeltaMovement(arrow.getDeltaMovement().scale((0.6 + Math.min(1, v) * 0.39) / 0.6));
    }

    // ---- Static: sprinting charges; a full charge shocks -----------------------------------------------------------

    private static boolean staticFull(Player p) {
        return p.getPersistentData().getInt(STATIC_KEY) >= Config.STATIC_CHARGE_TICKS.get();
    }

    /** The mob you hit and up to the configured number of other hostile mobs near it each take the shock. */
    private static void shockChain(ServerLevel sl, Player p, LivingEntity first, float damage) {
        shock(sl, p, first, damage);
        double r = Config.STATIC_RADIUS.get();
        List<LivingEntity> near = sl.getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(r),
                le -> le != first && le != p && le instanceof Enemy && le.isAlive());
        near.sort(java.util.Comparator.comparingDouble(le -> le.distanceToSqr(first)));
        LivingEntity from = first;
        for (LivingEntity le : near.subList(0, Math.min(near.size(), Config.STATIC_TARGETS.get()))) {
            arc(sl, from.position().add(0, from.getBbHeight() / 2, 0), le.position().add(0, le.getBbHeight() / 2, 0));
            shock(sl, p, le, damage);
            from = le;
        }
    }

    private static void shock(ServerLevel sl, Player p, LivingEntity target, float damage) {
        target.invulnerableTime = 0;   // the shock lands on top of the hit
        target.hurt(sl.damageSources().indirectMagic(p, p), damage);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 12, 0.3, 0.4, 0.3, 0.1);
        sl.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.25F, 1.8F);
    }

    private static void arc(ServerLevel sl, Vec3 a, Vec3 b) {
        int n = (int) Math.max(2, a.distanceTo(b) * 3);
        for (int i = 0; i <= n; i++) {
            Vec3 v = a.lerp(b, (double) i / n);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, v.x, v.y, v.z, 1, 0.05, 0.05, 0.05, 0);
        }
    }

    // ---- Heavy: harder crits from it in hand, softer crits on you while worn --------------------------------------

    @SubscribeEvent
    public static void crit(net.neoforged.neoforge.event.entity.player.CriticalHitEvent e) {
        if (!e.isCriticalHit()) return;
        double heavy = weapon(e.getEntity(), HEAVY);
        float mult = e.getDamageMultiplier();
        if (heavy > 0) mult *= (float) (1 + heavy);
        if (e.getTarget() instanceof LivingEntity t) {
            double worn = wornValue(t, HEAVY);
            if (worn > 0) mult = 1 + (mult - 1) * (float) Math.max(0, 1 - worn);
        }
        e.setDamageMultiplier(mult);
    }

    /** A hit from a player's melee that tick on something other than what the player attacked: a sweep. */
    private static boolean isSweep(LivingIncomingDamageEvent e, LivingEntity target) {
        if (!(e.getSource().getEntity() instanceof Player p) || e.getSource().getDirectEntity() != p) return false;
        long[] last = LAST_TARGET.get(p.getUUID());
        return last != null && last[1] == p.level().getGameTime() && last[0] != target.getId();
    }

    // ---- protection and utility ----------------------------------------------------------------------------------

    @SubscribeEvent
    public static void knockback(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof Player p && p.isShiftKeyDown()) {
            double v = GearAttributes.heldValue(p, STEADFAST);
            if (v > 0) e.setStrength((float) (e.getStrength() * Math.max(0, 1 - v)));
        }
    }

    @SubscribeEvent
    public static void target(LivingChangeTargetEvent e) {
        if (e.getEntity() instanceof AbstractPiglin && e.getNewAboutToBeSetTarget() instanceof Player p
                && GearAttributes.held(p, GILDED) > 0) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void effect(MobEffectEvent.Applicable e) {
        if (e.getEffectInstance() != null && e.getEffectInstance().getEffect().value() == MobEffects.WITHER.value()
                && GearAttributes.held(e.getEntity(), STARBORN) > 0) {
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Conductive: lightning doesn't hurt; for a while after, in hand it makes your attacks stronger, worn your armour. */
    @SubscribeEvent
    public static void lightning(EntityStruckByLightningEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        int held = (int) (inHandValue(p, CONDUCTIVE) * 20), worn = (int) (wornValue(p, CONDUCTIVE) * 20);
        if (held <= 0 && worn <= 0) return;
        e.setCanceled(true);
        if (held > 0) {
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, held, 0));
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, held, 0));
        }
        if (worn > 0) p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, worn, 1));
    }

    @SubscribeEvent
    public static void projectile(ProjectileImpactEvent e) {
        if (!(e.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player p)) return;
        double v = GearAttributes.heldValue(p, DEFLECTING);
        if (v <= 0 || p.getRandom().nextDouble() >= v) return;
        Projectile proj = e.getProjectile();
        e.setCanceled(true);
        proj.setDeltaMovement(proj.getDeltaMovement().scale(-0.3));
        p.level().playSound(null, p.blockPosition(), SoundEvents.BREEZE_DEFLECT, SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    @SubscribeEvent
    public static void rightClick(PlayerInteractEvent.RightClickBlock e) {
        ItemStack s = e.getItemStack();
        if (!GearStats.isGear(s) || GearAttributes.level(s, KINDLING) <= 0) return;
        BlockPos pos = e.getPos();
        BlockState state = e.getLevel().getBlockState(pos);
        if (!(CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state))) return;
        if (!e.getLevel().isClientSide) {
            e.getLevel().setBlock(pos, state.setValue(BlockStateProperties.LIT, true), 11);
            e.getLevel().playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1F, 1F);
            int cost = (int) Math.max(1, Math.round(GearAttributes.value(s, KINDLING)));
            s.hurtAndBreak(cost, e.getEntity(), net.minecraft.world.entity.LivingEntity.getSlotForHand(e.getHand()));
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead.level().isClientSide) return;

        if (dead instanceof ServerPlayer p && GearAttributes.held(p, LAST_STAND) > 0) {
            long now = p.level().getGameTime();
            long last = p.getPersistentData().getLong(LAST_STAND_KEY);
            if (last == 0 || now - last >= Config.LAST_STAND_COOLDOWN.get() * 20L) {
                e.setCanceled(true);
                p.setHealth(2.0F);
                p.getPersistentData().putLong(LAST_STAND_KEY, now);
                p.level().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1F, 1F);
                p.displayClientMessage(Component.translatable("message.tieredgear.last_stand"), true);
                return;
            }
        }

        if (e.getSource().getEntity() instanceof Player p && dead.level() instanceof ServerLevel sl) {
            double v = weapon(p, LINGERING);
            if (v > 0) {
                synchronized (ZONES) {
                    ZONES.add(new Zone(sl, dead.position(), p.getUUID(), new int[]{(int) (v * 20)}, 2.0F));
                }
            }
        }
    }

    // ---- ticking -------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void playerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = p.serverLevel();

        if (p.tickCount % 5 == 0) {
            double range = GearAttributes.heldValue(p, MAGNETIC);   // hands or armour
            if (range > 0) {
                for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(range), i -> !i.hasPickUpDelay())) {
                    Vec3 pull = p.position().add(0, 0.5, 0).subtract(item.position());
                    if (pull.lengthSqr() > 0.25) item.setDeltaMovement(pull.normalize().scale(0.35));
                }
            }
        }

        if (worn(p, INSULATED) > 0 && p.getTicksFrozen() > 0) p.setTicksFrozen(0);

        // Static: sprinting with it in hand or worn builds a charge, kept until it's released
        if (p.isSprinting() && (weapon(p, STATIC) > 0 || worn(p, STATIC) > 0)) {
            int c = p.getPersistentData().getInt(STATIC_KEY), full = Config.STATIC_CHARGE_TICKS.get();
            if (c < full) {
                p.getPersistentData().putInt(STATIC_KEY, c + 1);
                if (c + 1 == full) level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 1.6F);
            } else if (p.tickCount % 4 == 0) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 1, 0.3, 0.5, 0.3, 0.02);
            }
        }

        int every = Config.JINGLING_STEP_TICKS.get();
        if (p.tickCount % every == 0 && p.isShiftKeyDown() && p.onGround() && p.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4
                && jingles(p)) {
            level.gameEvent(p, net.minecraft.world.level.gameevent.GameEvent.ENTITY_ACTION, p.position());   // heard even while sneaking
        }

        if (p.tickCount % 20 == 0) {
            boolean sunny = level.isDay() && !level.isRaining() && level.canSeeSky(p.blockPosition().above());
            for (ItemStack s : p.getInventory().items) {
                if (!GearStats.isGear(s) || GearStats.broken(s) || !s.isDamaged() || !sunny) continue;
                double seconds = GearAttributes.value(s, OVERGROWN);
                if (seconds > 0 && p.getRandom().nextDouble() < 1 / seconds) s.setDamageValue(s.getDamageValue() - 1);
            }
        }

        if (level.isThundering() && p.getRandom().nextInt(20 * 60) == 0 && (inHand(p, CONDUCTIVE) > 0 || worn(p, CONDUCTIVE) > 0)
                && level.canSeeSky(p.blockPosition().above())) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(Vec3.atBottomCenterOf(p.blockPosition()));
                level.addFreshEntity(bolt);
            }
        }
    }

    /** Buoyant: extra upward speed while swimming up. Players move themselves, so client.SwimClient applies it. */
    public static double buoyancy(Player p) {
        return inHandValue(p, BUOYANT);
    }

    /** Muffled: your steps and landings make no vibration, nor (from level II) do your hits. */
    @SubscribeEvent
    public static void vibration(net.neoforged.neoforge.event.VanillaGameEvent e) {
        if (e.getCause() instanceof LivingEntity hit && !e.getLevel().isClientSide && (e.getVanillaEvent().is(net.minecraft.world.level.gameevent.GameEvent.ENTITY_DAMAGE)
                || e.getVanillaEvent().is(net.minecraft.world.level.gameevent.GameEvent.ENTITY_DIE))) {
            Long at = MUFFLED_HITS.get(hit.getUUID());
            if (at != null && at == e.getLevel().getGameTime()) e.setCanceled(true);
            return;
        }
        if (!(e.getCause() instanceof Player p) || p.level().isClientSide) return;
        var ev = e.getVanillaEvent();
        if ((ev.is(net.minecraft.world.level.gameevent.GameEvent.STEP) || ev.is(net.minecraft.world.level.gameevent.GameEvent.HIT_GROUND))
                && worn(p, MUFFLED) > 0) e.setCanceled(true);
    }

    /** Jingling: mobs notice you from further away. */
    @SubscribeEvent
    public static void visibility(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent e) {
        if (e.getEntity() instanceof Player p && jingles(p)) e.modifyVisibility(Config.JINGLING_VISIBILITY.get());
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post e) {
        synchronized (ZONES) {
            for (Iterator<Zone> it = ZONES.iterator(); it.hasNext(); ) {
                Zone z = it.next();
                if (--z.ticksLeft()[0] <= 0) {
                    it.remove();
                    continue;
                }
                if (z.ticksLeft()[0] % 10 != 0) continue;
                z.level().sendParticles(ParticleTypes.DRAGON_BREATH, z.pos().x, z.pos().y + 0.3, z.pos().z, 8, 1.0, 0.2, 1.0, 0.01);
                Entity owner = z.level().getEntity(z.owner());
                for (LivingEntity le : z.level().getEntitiesOfClass(LivingEntity.class, new AABB(z.pos(), z.pos()).inflate(2.5), le -> le instanceof Enemy)) {
                    le.hurt(owner instanceof Player op ? z.level().damageSources().indirectMagic(op, op) : z.level().damageSources().magic(), z.damage());
                }
            }
        }
    }

    private AttributeEvents() {}
}
