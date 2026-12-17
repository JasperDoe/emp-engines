package dev.empengines.tieredgear.compat.emi;

import dev.empengines.tieredgear.TieredGear;
import net.neoforged.fml.ModList;

/**
 * The gear data the Tinkering Table pages are built from reaches the client after EMI has already loaded its
 * recipes, so EMI is reloaded when the data arrives. EMI is reached by reflection, so this is safe without it.
 */
public final class EmiReload {
    public static void afterGearData() {
        if (!ModList.get().isLoaded("emi")) return;
        try {
            Class.forName("dev.emi.emi.runtime.EmiReloadManager").getMethod("reload").invoke(null);
        } catch (ReflectiveOperationException ex) {
            TieredGear.LOGGER.warn("Could not reload EMI after the gear data arrived", ex);
        }
    }

    private EmiReload() {}
}
