package dev.empengines.tieredgear.client;

import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.attribute.AttributeEvents;
import dev.empengines.tieredgear.gear.GearAttributes;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.gear.RangedStats;
import dev.empengines.tieredgear.item.GearCrossbowItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/** Bows and crossbows on the client: the draw and charge model states, and Nimble's movement while drawing. */
@EventBusSubscriber(modid = TieredGear.MODID, value = Dist.CLIENT)
public final class RangedClient {
    /** Vanilla's model predicates over this bow's draw time and this crossbow's charge time (FMLClientSetupEvent). */
    public static void registerProperties() {
        ResourceLocation pull = ResourceLocation.withDefaultNamespace("pull"), pulling = ResourceLocation.withDefaultNamespace("pulling");
        ItemProperties.register(Registry.BOW.get(), pull, (s, l, e, i) -> e == null || e.getUseItem() != s ? 0F
                : (s.getUseDuration(e) - e.getUseItemRemainingTicks()) / (RangedStats.drawSeconds(s) * 20F));
        ItemProperties.register(Registry.BOW.get(), pulling, (s, l, e, i) -> e != null && e.isUsingItem() && e.getUseItem() == s ? 1F : 0F);
        ItemProperties.register(Registry.CROSSBOW.get(), pull, (s, l, e, i) -> e == null || CrossbowItem.isCharged(s) ? 0F
                : (float) (s.getUseDuration(e) - e.getUseItemRemainingTicks()) / GearCrossbowItem.chargeTicks(s, e));
        ItemProperties.register(Registry.CROSSBOW.get(), pulling, (s, l, e, i) ->
                e != null && e.isUsingItem() && e.getUseItem() == s && !CrossbowItem.isCharged(s) ? 1F : 0F);
        ItemProperties.register(Registry.CROSSBOW.get(), ResourceLocation.withDefaultNamespace("charged"), (s, l, e, i) -> CrossbowItem.isCharged(s) ? 1F : 0F);
        ItemProperties.register(Registry.CROSSBOW.get(), ResourceLocation.withDefaultNamespace("firework"), (s, l, e, i) -> {
            ChargedProjectiles c = s.get(DataComponents.CHARGED_PROJECTILES);
            return c != null && c.contains(Items.FIREWORK_ROCKET) ? 1F : 0F;
        });
    }

    /**
     * Nimble: vanilla cuts your movement to a fifth while drawing; this runs just before that cut and scales the input
     * up so you keep that share of the lost speed (0.3 at level I: 20% + 30% of the other 80%).
     */
    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent e) {
        var p = e.getEntity();
        if (!p.isUsingItem() || p.isPassenger()) return;
        ItemStack used = p.getUseItem();
        GearType t = GearStats.type(used);
        if (t == null || !t.isRanged() || !GearStats.isGear(used)) return;
        double v = Math.min(1, GearAttributes.value(used, AttributeEvents.NIMBLE));
        if (v <= 0) return;
        float scale = (float) ((0.2 + 0.8 * v) / 0.2);
        e.getInput().leftImpulse *= scale;
        e.getInput().forwardImpulse *= scale;
    }

    private RangedClient() {}
}
