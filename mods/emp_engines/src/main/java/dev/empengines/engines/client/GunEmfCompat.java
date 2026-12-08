package dev.empengines.engines.client;

import dev.empengines.engines.EmpyreanEngines;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Point Blank guns in third person with Fresh Animations: Player Extension. Point Blank poses the arms through vanilla's
 * arm pose (it only has its own third-person animations with Player Animator), but EMF replaces the player's animation
 * with the resource pack's, so the gun ends up floating in an idle-swinging arm. While a player holds a gun, EMF's custom
 * player animations are paused (the same EMF API NEA's EMF compat uses), so the vanilla pose Point Blank sets is used.
 */
@EventBusSubscriber(modid = EmpyreanEngines.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class GunEmfCompat {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        if (!ModList.get().isLoaded("entity_model_features") || !ModList.get().isLoaded("pointblank")) return;
        e.enqueueWork(() -> {
            try {
                GunEmfHook.register();
            } catch (Throwable t) {
                EmpyreanEngines.LOGGER.error("Couldn't hook Point Blank guns into EMF", t);
            }
        });
    }

    private GunEmfCompat() {}
}
