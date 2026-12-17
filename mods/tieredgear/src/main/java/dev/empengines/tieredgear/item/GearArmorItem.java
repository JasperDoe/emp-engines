package dev.empengines.tieredgear.item;

import dev.empengines.tieredgear.Config;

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
    public interface WornTextures {
        ResourceLocation get(ResourceLocation base, boolean trim, java.util.Optional<GearMaterial.Palette> palette);
    }

    public static WornTextures WORN = (base, trim, palette) -> base;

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
     * Worn textures by layer (the material's layers in order: 0 lining, 1 plating, 2 bolts; Registry.GEAR_ARMOR):
     * <ul>
     * <li>plated: the lining's look under plates on the helmet, boots and leggings (the chest and arms are the mail
     * model, client.MailLayer), the plates' worn texture shortened on the body, the bolts;</li>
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
                yield WORN.get(w.layer(inner), !inner, w.palette());
            }
            case 2 -> alone || !Config.ARMOUR_BOLTS.get() ? own("empty", inner) : own("rivets", inner);   // bolts off by default for now
            default -> {
                GearMaterial.Worn w = lining == null ? (alone ? GearMaterial.Worn.LINING_ALONE : GearMaterial.Worn.MAIL)
                        : alone ? lining.worn() : lining.under();
                if (!alone && slot == EquipmentSlot.CHEST && w.shape().isPresent()) yield own("empty", inner);   // drawn by MailLayer
                yield WORN.get(w.layer(inner), false, w.palette());
            }
        };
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
