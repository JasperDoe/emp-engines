package dev.empengines.tieredfoundry.client.ponder;

import dev.empengines.tieredfoundry.Registry;
import dev.empengines.tieredfoundry.TieredFoundry;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

/**
 * Hold W over: the controller or a solid fuel heater (building a foundry), a fluid port, tap or casting table (getting
 * the metal out), a lava heater or fire bricks (lava heaters), an air intake (fans), the agitator or controller (alloying),
 * the melter or a solid fuel heater (the Melter).
 */
public class FoundryPonderPlugin implements PonderPlugin {
    @Override
    public String getModId() { return TieredFoundry.MODID; }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Registry.CONTROLLER.getId(), Registry.SOLID_HEATER.getId())
                .addStoryBoard("foundry", FoundryScenes::build);
        helper.forComponents(Registry.DRAIN.getId(), Registry.TAP.getId(), Registry.CASTING_TABLE.getId())
                .addStoryBoard("foundry", FoundryScenes::fluidPort);
        helper.forComponents(Registry.LAVA_HEATER.getId(), Registry.FIRE_BRICKS.getId(), Registry.FIRE_BRICK_WALL.getId())
                .addStoryBoard("foundry_t2", FoundryScenes::lavaHeater);
        helper.forComponents(Registry.AIR_DUCT.getId())
                .addStoryBoard("foundry", FoundryScenes::airIntake);
        helper.forComponents(Registry.AGITATOR.getId(), Registry.CONTROLLER.getId())
                .addStoryBoard("foundry_agitator", FoundryScenes::agitator);
        helper.forComponents(Registry.MELTER.getId(), Registry.SOLID_HEATER.getId())
                .addStoryBoard("melter", FoundryScenes::melter);
    }
}
