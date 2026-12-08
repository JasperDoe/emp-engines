package dev.empengines.engines.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.silentchaos512.gear.api.item.GearItem;
import net.silentchaos512.gear.api.material.Material;
import net.silentchaos512.gear.api.part.PartType;
import net.silentchaos512.gear.gear.material.MaterialInstance;
import net.silentchaos512.gear.gear.part.PartInstance;
import net.silentchaos512.gear.setup.SgRegistries;
import net.silentchaos512.gear.setup.gear.PartTypes;
import net.silentchaos512.gear.util.GearData;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Loot modifier "emp_engines:silent_gear_swap": every tool, weapon and piece of armour that comes out of a loot table
 * and is in one of the {@code swaps} tags becomes the Silent Gear item given for that tag, made of the material the
 * original is repaired with (iron armour and chainmail: iron; a golden sword: gold; a flint knife: flint). The material
 * is looked up in Silent Gear's own materials, so new metals work without changes here. Other parts (a pickaxe's rod)
 * use {@code rod_material}. Damage (as a share of durability) and enchantments carry over. Items that are already
 * Silent Gear, or whose material Silent Gear doesn't allow as that item's head (netherite), stay as they are.
 */
public class SilentGearSwapModifier extends LootModifier {
    public record Swap(TagKey<Item> tag, Item gear) {
        public static final Codec<Swap> CODEC = RecordCodecBuilder.create(i -> i.group(
                TagKey.codec(Registries.ITEM).fieldOf("tag").forGetter(Swap::tag),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("gear").forGetter(Swap::gear)
        ).apply(i, Swap::new));
    }

    public static final MapCodec<SilentGearSwapModifier> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).and(i.group(
            Swap.CODEC.listOf().fieldOf("swaps").forGetter(m -> m.swaps),
            ResourceLocation.CODEC.optionalFieldOf("rod_material", ResourceLocation.parse("silentgear:wood")).forGetter(m -> m.rodMaterial)
    )).apply(i, SilentGearSwapModifier::new));

    private final List<Swap> swaps;
    private final ResourceLocation rodMaterial;

    public SilentGearSwapModifier(LootItemCondition[] conditions, List<Swap> swaps, ResourceLocation rodMaterial) {
        super(conditions);
        this.swaps = swaps;
        this.rodMaterial = rodMaterial;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        for (int n = 0; n < loot.size(); n++) {
            ItemStack stack = loot.get(n);
            if (stack.isEmpty() || stack.getItem() instanceof GearItem) continue;
            for (Swap swap : swaps) {
                if (!stack.is(swap.tag())) continue;
                ItemStack made = swap(stack, swap.gear());
                if (!made.isEmpty()) loot.set(n, made);
                break;
            }
        }
        return loot;
    }

    private ItemStack swap(ItemStack from, Item gearItem) {
        if (!(gearItem instanceof GearItem gear)) return ItemStack.EMPTY;
        Optional<ItemStack> repair = repairItem(from.getItem());
        if (repair.isEmpty()) return ItemStack.EMPTY;
        Material main = SgRegistries.MATERIAL.fromItem(repair.get());
        if (main == null) return ItemStack.EMPTY;
        MaterialInstance mainInst = MaterialInstance.of(main);
        if (!mainInst.isCraftingAllowed(PartTypes.MAIN.get(), gear.getGearType())) return ItemStack.EMPTY;
        Object rod = SgRegistries.MATERIAL.get(rodMaterial);
        MaterialInstance rodInst = rod instanceof Material m ? MaterialInstance.of(m) : mainInst;

        List<PartInstance> parts = new ArrayList<>();
        for (PartType type : gear.getRequiredParts()) {
            MaterialInstance mat = type == PartTypes.ROD.get() ? rodInst : mainInst;
            Optional<PartInstance> part = type.getCompoundPartItem(gear.getGearType()).map(p -> PartInstance.from(p.create(mat)));
            if (part.isEmpty()) return ItemStack.EMPTY;
            parts.add(part.get());
        }
        ItemStack out = new ItemStack(gearItem);
        GearData.writeConstructionParts(out, parts);
        GearData.recalculateGearData(out, null);

        if (from.isDamageableItem() && from.getMaxDamage() > 0 && out.isDamageableItem()) {
            float worn = (float) from.getDamageValue() / from.getMaxDamage();
            out.setDamageValue(Math.min(out.getMaxDamage() - 1, Math.round(worn * out.getMaxDamage())));
        }
        var enchants = from.get(DataComponents.ENCHANTMENTS);
        if (enchants != null && !enchants.isEmpty()) out.set(DataComponents.ENCHANTMENTS, enchants);
        return out;
    }

    /** The item the original is repaired with: its tool tier's or armour material's repair ingredient. */
    private static Optional<ItemStack> repairItem(Item item) {
        Ingredient ing = null;
        if (item instanceof TieredItem tiered) ing = tiered.getTier().getRepairIngredient();
        else if (item instanceof ArmorItem armor) ing = armor.getMaterial().value().repairIngredient().get();
        if (ing == null || ing.isEmpty()) return Optional.empty();
        ItemStack[] stacks = ing.getItems();
        return stacks.length == 0 ? Optional.empty() : Optional.of(stacks[0].copy());
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
