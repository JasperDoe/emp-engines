package dev.empengines.tieredgear.client;

import dev.empengines.tieredgear.Registry;
import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.gear.GearParts;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import dev.empengines.tieredgear.gear.PartType;
import dev.empengines.tieredgear.item.GearArmorItem;
import dev.empengines.tieredgear.item.PartItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Part and gear tinting, and the Tinkering Table screen. */
@EventBusSubscriber(modid = TieredGear.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {

    private static int color(ResourceLocation material) {
        GearMaterial m = GearData.material(material);
        return FastColor.ARGB32.opaque(m == null ? 0xFFFFFF : m.color());
    }

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Item e) {
        Item[] parts = Registry.PART_ITEMS.values().stream().map(d -> (Item) d.get()).toArray(Item[]::new);
        e.register((stack, tint) -> tint == 0 ? color(PartItem.material(stack)) : -1, parts);

        Item[] gear = new Item[GearType.values().length];
        for (GearType t : GearType.values()) gear[t.ordinal()] = Registry.gearItem(t);
        // model layers: 0 handle, 1 head, 2 binding (armour: 0 lining, 1 plates, 2 rivets)
        e.register((stack, tint) -> {
            GearParts p = GearStats.parts(stack);
            if (p == null) return -1;
            if (stack.getItem() instanceof GearArmorItem) return switch (tint) {   // 0 lining, 1 plating (or a vanilla icon's overlay)
                case 0 -> liningIconTint(stack, p);
                case 1 -> GearStats.liningOnly(stack) ? -1 : color(p.get(PartType.Slot.HEAD));
                default -> -1;
            };
            return switch (tint) {
                case 0 -> color(p.get(PartType.Slot.HANDLE));
                case 1 -> color(p.get(PartType.Slot.HEAD));
                case 2 -> color(p.get(PartType.Slot.BINDING));
                default -> -1;
            };
        }, gear);
    }

    /**
     * Worn armour layers are tinted by their part's material: 0 lining (its under_color under plates, if it has one),
     * 1 plates, 2 bolts (rivets). A vanilla texture worn untinted (iron plates, chainmail alone) gets white.
     */
    @SubscribeEvent
    public static void extensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) {
        net.neoforged.neoforge.client.extensions.common.IClientItemExtensions tint = new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public int getArmorLayerTintColor(net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.LivingEntity entity,
                                              net.minecraft.world.item.ArmorMaterial.Layer layer, int layerIdx, int fallbackColor) {
                GearParts p = GearStats.parts(stack);
                if (p == null) return fallbackColor;
                boolean alone = GearStats.liningOnly(stack);
                switch (layerIdx) {
                    case 1: return GearArmorItem.plates(stack).worn().tint() ? color(p.get(PartType.Slot.HEAD)) : -1;
                    case 2: return color(p.get(PartType.Slot.BINDING));
                    default: return liningTint(stack);
                }
            }
        };
        for (GearType t : GearType.armour()) e.registerItem(tint, Registry.gearItem(t));
    }

    /** The lining icon's colour: its dye, else its look's own colour (alone: worn, plated: under), else none for a
     * look worn untinted (chain), else the material's. */
    private static int liningIconTint(net.minecraft.world.item.ItemStack stack, GearParts p) {
        Integer dye = GearArmorItem.dye(stack);
        if (dye != null) return FastColor.ARGB32.opaque(dye);
        GearMaterial.Lining l = GearArmorItem.lining(stack);
        if (l == null) return color(p.get(PartType.Slot.HANDLE));
        GearMaterial.Worn w = GearStats.liningOnly(stack) ? l.worn() : l.under();
        if (w.colour().isPresent()) return FastColor.ARGB32.opaque(w.colour().get());
        return w.tint() ? color(p.get(PartType.Slot.HANDLE)) : -1;
    }

    /** The worn lining layer's colour: its dye, else its look's own colour if it sets one, else the material's when tinted, else white. */
    public static int liningTint(net.minecraft.world.item.ItemStack stack) {
        GearParts p = GearStats.parts(stack);
        if (p == null) return -1;
        Integer dye = GearArmorItem.dye(stack);
        if (dye != null) return FastColor.ARGB32.opaque(dye);
        GearMaterial.Lining l = GearArmorItem.lining(stack);
        if (l == null) return color(p.get(PartType.Slot.HANDLE));
        GearMaterial.Worn w = GearStats.liningOnly(stack) ? l.worn() : l.under();
        if (w.colour().isPresent()) return FastColor.ARGB32.opaque(w.colour().get());
        return w.tint() ? color(p.get(PartType.Slot.HANDLE)) : -1;
    }

    /** "tieredgear:lining" is 1 on armour worn without plates: its item model shows only the lining. */
    @SubscribeEvent
    public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) {
        GearArmorItem.WORN = ArmourTextures::get;
        e.enqueueWork(() -> {
            RangedClient.registerProperties();
            for (GearType t : GearType.armour()) {
                net.minecraft.client.renderer.item.ItemProperties.register(Registry.gearItem(t), TieredGear.id("lining"),
                        (stack, level, entity, seed) -> GearStats.liningOnly(stack) ? 1F : 0F);
            }
        });
    }

    /** Plated armour icons of modded metals: vanilla's iron icon recoloured when the atlas is built. */
    @SubscribeEvent
    public static void spriteSources(net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent e) {
        e.register(TieredGear.id("recoloured"), RecolouredSprite.TYPE);
    }

    @SubscribeEvent
    public static void reloadListeners(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm -> {
            ArmourTextures.clear();
            MailLayer.clear();
        });
    }

    /** The mail model on players and on every mob or stand drawn with a humanoid model. */
    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void layers(net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers e) {
        for (var skin : e.getSkins()) {
            var r = e.getSkin(skin);
            if (r instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer lr) lr.addLayer(new MailLayer(lr));
        }
        for (var type : e.getEntityTypes()) {
            var r = e.getRenderer(type);
            if (r instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer lr
                    && lr.getModel() instanceof net.minecraft.client.model.HumanoidModel) lr.addLayer(new MailLayer(lr));
        }
    }

    @SubscribeEvent
    public static void loaders(ModelEvent.RegisterGeometryLoaders e) {
        e.register(TieredGear.id("gear_layers"), GearLayerModel.Loader.INSTANCE);
    }

    @SubscribeEvent
    public static void screens(RegisterMenuScreensEvent e) {
        e.register(Registry.TINKERING_MENU.get(), TinkeringTableScreen::new);
    }

    private ClientSetup() {}
}
