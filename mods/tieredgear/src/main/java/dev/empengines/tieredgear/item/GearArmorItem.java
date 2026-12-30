package dev.empengines.tieredgear.item;


import dev.empengines.tieredgear.TieredGear;
import dev.empengines.tieredgear.data.GearData;
import dev.empengines.tieredgear.data.GearMaterial;
import dev.empengines.tieredgear.gear.GearAttributes;
import dev.empengines.tieredgear.gear.GearStats;
import dev.empengines.tieredgear.gear.GearType;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Tiered Gear armour: a lining worn alone, or plates and rivets over a lining. Stats come from the parts
 * ({@link GearStats}); the armour material only carries the equip sound and enchantability. The worn texture is a
 * tinted placeholder: plated or lining, coloured by the plates' (or lining's) material.
 */
public class GearArmorItem extends ArmorItem implements TieredGearItem {
    private final GearType gearType;

    /** A worn texture shortened (plates) and recoloured (a palette); the client makes them (client.ArmourTextures). */
    /** Where worn plates are cut short so the lining shows: the chest's hem and sleeves, or the edges of the other pieces
     * (helmet rim and boot tops on the outer layer, leg cuffs on the inner one). */
    public enum Trim { NONE, CHEST, OUTER_EDGES, INNER_EDGES }

    public interface WornTextures {
        /** {@code plates}: null, or the plate texture this lining is worn under: only what the cut plates leave open is kept. */
        ResourceLocation get(ResourceLocation base, Trim trim, java.util.Optional<GearMaterial.Palette> palette, @Nullable ResourceLocation plates);
    }

    public static WornTextures WORN = (base, trim, palette, plates) -> base;

    public GearArmorItem(GearType gearType, Holder<ArmorMaterial> material, Item.Properties props) {
        super(material, gearType.armourType(), props);
        this.gearType = gearType;
    }

    @Override
    public GearType gearType() {
        return gearType;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearItems.name(gearType, stack);
    }

    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken) {
        return GearItems.damageItem(stack, amount, entity);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return false; // repaired at the Tinkering Table
    }

    /** Insulated (leather) boots walk on powder snow, like vanilla leather boots. */
    @Override
    public boolean canWalkOnPowderedSnow(ItemStack stack, LivingEntity wearer) {
        return GearAttributes.level(stack, INSULATED) > 0;
    }

    private static final ResourceLocation INSULATED = TieredGear.id("insulated");

    /**
     * Worn textures by layer (the material's layers in order: 0 lining, 1 plating; Registry.GEAR_ARMOR):
     * <ul>
     * <li>plated: the lining's look under plates on the helmet, boots and leggings (the chest and arms are the mail
     * model, client.MailLayer), the plates' worn texture shortened on the body. Leather and wool are worn whole
     * under the other pieces too, whose plates stop a pixel or two short so the lining and its dye show at the edges;</li>
     * <li>a lining alone: the lining's worn texture, nothing else.</li>
     * </ul>
     * Each may be recoloured by its palette. Colours: see ClientSetup.
     */
    @Override
    public @Nullable ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean inner) {
        boolean alone = GearStats.liningOnly(stack);
        int index = dev.empengines.tieredgear.Registry.GEAR_ARMOR.value().layers().indexOf(layer);
        GearMaterial.Lining lining = lining(stack);
        return switch (index) {
            case 1 -> {
                if (alone) yield own("empty", inner);
                GearMaterial.Worn w = plates(stack).worn();
                yield WORN.get(w.layer(inner), plateTrim(stack, inner), w.palette(), null);
            }
            default -> {
                GearMaterial.Worn w = lining == null ? (alone ? GearMaterial.Worn.LINING_ALONE : GearMaterial.Worn.MAIL)
                        : alone || slot != EquipmentSlot.CHEST && lining.dyeable() ? lining.worn() : lining.under();
                if (!alone && slot == EquipmentSlot.CHEST && w.shape().isPresent()) yield own("empty", inner);   // drawn by MailLayer
                boolean edges = !alone && slot != EquipmentSlot.CHEST && lining != null && lining.dyeable();
                yield WORN.get(w.layer(inner), !edges ? Trim.NONE : inner ? Trim.INNER_EDGES : Trim.OUTER_EDGES, w.palette(),
                        edges ? plates(stack).worn().layer(inner) : null);
            }
        };
    }

    /** Where this piece's plates are cut short. */
    public Trim plateTrim(ItemStack stack, boolean inner) {
        if (getEquipmentSlot() == EquipmentSlot.CHEST) return Trim.CHEST;
        GearMaterial.Lining lining = lining(stack);
        return lining == null || !lining.dyeable() ? Trim.NONE : inner ? Trim.INNER_EDGES : Trim.OUTER_EDGES;
    }

    private static ResourceLocation own(String kind, boolean inner) {
        return TieredGear.id("textures/models/armor/" + kind + "_layer_" + (inner ? 2 : 1) + ".png");
    }

    public static @Nullable GearMaterial.Lining lining(ItemStack stack) {
        var parts = GearStats.parts(stack);
        GearMaterial m = parts == null ? null : GearData.material(parts.handle());
        return m == null ? null : m.lining().orElse(null);
    }

    /** Armour whose lining dyes like leather, alone or under plates. */
    public static boolean dyeable(ItemStack stack) {
        GearMaterial.Lining l = stack.getItem() instanceof GearArmorItem ? lining(stack) : null;
        return l != null && l.dyeable();
    }

    /** The dye on a dyeable lining, or null. */
    public static @Nullable Integer dye(ItemStack stack) {
        var d = stack.get(net.minecraft.core.component.DataComponents.DYED_COLOR);
        return d != null && dyeable(stack) ? d.rgb() : null;
    }

    public static GearMaterial.Plates plates(ItemStack stack) {
        var parts = GearStats.parts(stack);
        GearMaterial m = parts == null ? null : GearData.material(parts.head());
        return m == null || m.plates().isEmpty() ? new GearMaterial.Plates(0, 0, 0, 0, GearMaterial.Worn.PLATES) : m.plates().get();
    }
}
