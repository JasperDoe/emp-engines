package dev.empengines.estrogendeer.client;

import dev.empengines.estrogendeer.EstrogenDeer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;

/** Water's textures, tinted: the same look as Estrogen's urines, darker. Buckets and the bottle take the tint too. */
@EventBusSubscriber(modid = EstrogenDeer.MODID, value = Dist.CLIENT)
public final class ClientSetup {
    private static final ResourceLocation STILL = ResourceLocation.withDefaultNamespace("block/water_still"),
            FLOW = ResourceLocation.withDefaultNamespace("block/water_flow"),
            OVERLAY = ResourceLocation.withDefaultNamespace("block/water_overlay");

    private ClientSetup() {}

    private static IClientFluidTypeExtensions tinted(int argb) {
        return new IClientFluidTypeExtensions() {
            @Override public ResourceLocation getStillTexture() { return STILL; }
            @Override public ResourceLocation getFlowingTexture() { return FLOW; }
            @Override public ResourceLocation getOverlayTexture() { return OVERLAY; }
            @Override public int getTintColor() { return argb; }
        };
    }

    @SubscribeEvent
    public static void extensions(RegisterClientExtensionsEvent e) {
        e.registerFluidType(tinted(EstrogenDeer.DEER_URINE_COLOR), EstrogenDeer.DEER_URINE.type.get());
        e.registerFluidType(tinted(EstrogenDeer.FILTRATED_DEER_URINE_COLOR), EstrogenDeer.FILTRATED_DEER_URINE.type.get());
    }

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Item e) {
        e.register(new DynamicFluidContainerModel.Colors(), EstrogenDeer.DEER_URINE.bucket.get(), EstrogenDeer.FILTRATED_DEER_URINE.bucket.get());
        // the bottle is vanilla's potion model: layer 0 is the liquid
        e.register((stack, layer) -> layer == 0 ? EstrogenDeer.DEER_URINE_COLOR : -1, EstrogenDeer.DEER_URINE_BOTTLE.get());
    }
}
