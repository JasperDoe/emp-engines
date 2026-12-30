package dev.empengines.tieredgear.client;

import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.attribute.AttributeEvents;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Buoyant: swimming up is faster, and nothing else about water changes. It only counts while your head is under water
 * and you are going up on purpose: holding jump, or swimming forward while looking up.
 */
@EventBusSubscriber(modid = TieredGear.MODID, value = Dist.CLIENT)
public final class SwimClient {
    @SubscribeEvent
    public static void swim(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof LocalPlayer p) || !p.isUnderWater() || p.getAbilities().flying || p.isPassenger()) return;
        boolean up = p.input.jumping || p.isSwimming() && p.input.hasForwardImpulse() && p.getLookAngle().y > 0.1;
        if (!up) return;
        double v = AttributeEvents.buoyancy(p);
        if (v > 0) p.setDeltaMovement(p.getDeltaMovement().add(0, v, 0));
    }

    private SwimClient() {}
}
