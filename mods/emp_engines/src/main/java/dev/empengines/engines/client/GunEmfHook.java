package dev.empengines.engines.client;

import com.vicmatskiv.pointblank.item.GunItem;
import net.minecraft.world.entity.player.Player;
import traben.entity_model_features.EMFAnimationApi;

/** Only loaded when EMF and Point Blank are both present (see {@link GunEmfCompat}). */
final class GunEmfHook {
    static void register() throws Exception {
        EMFAnimationApi.registerPauseCondition(entity -> (Object) entity instanceof Player p
                && (p.getMainHandItem().getItem() instanceof GunItem || p.getOffhandItem().getItem() instanceof GunItem));
    }

    private GunEmfHook() {}
}
