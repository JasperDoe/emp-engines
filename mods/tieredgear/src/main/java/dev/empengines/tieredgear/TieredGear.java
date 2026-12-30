package dev.empengines.tieredgear;

import com.mojang.logging.LogUtils;
import dev.empengines.tieredgear.attribute.AttributeEvents;
import dev.empengines.tieredgear.compat.FoundryCompat;
import dev.empengines.tieredgear.convert.VanillaConversion;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.journal.JournalService;
import dev.empengines.tieredgear.level.GearLevels;
import dev.empengines.tieredgear.net.Network;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Tiered Gear: three-part tools (head, handle, binding) that look and play like vanilla. Materials, attributes,
 * upgrades and vanilla conversions are datapack JSON; only the attribute effects themselves are code.
 */
@Mod(TieredGear.MODID)
public final class TieredGear {
    public static final String MODID = "tieredgear";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TieredGear(IEventBus modBus, ModContainer container) {
        Registry.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, Config.SERVER_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT_SPEC);
        modBus.addListener(Network::register);
        modBus.addListener(this::setup);

        NeoForge.EVENT_BUS.addListener(GearData::addReloadListeners);
        NeoForge.EVENT_BUS.addListener(GearData::onDatapackSync);
        NeoForge.EVENT_BUS.register(GearLevels.Events.class);
        NeoForge.EVENT_BUS.register(AttributeEvents.class);
        NeoForge.EVENT_BUS.register(dev.empengines.tieredgear.attribute.MetalTraits.class);
        NeoForge.EVENT_BUS.register(dev.empengines.tieredgear.metal.OreChallenges.class);
        NeoForge.EVENT_BUS.register(VanillaConversion.class);
        NeoForge.EVENT_BUS.register(JournalService.class);
    }

    private void setup(FMLCommonSetupEvent e) {
        e.enqueueWork(() -> {
            if (ModList.get().isLoaded("tieredfoundry")) FoundryCompat.register();
            if (ModList.get().isLoaded("ftbquests")) dev.empengines.tieredgear.compat.QuestFilter.Adapter.register();
            // dispensers fire Tiered Gear arrows like vanilla ones
            net.minecraft.world.level.block.DispenserBlock.registerProjectileBehavior(Registry.ARROW.get());
            for (var t : dev.empengines.tieredgear.gear.GearType.armour())   // washing dye out, as leather armour
                net.minecraft.core.cauldron.CauldronInteraction.WATER.map().put(Registry.gearItem(t), dev.empengines.tieredgear.recipe.LiningDyeRecipe.WASH);
        });
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
